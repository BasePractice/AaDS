package ru.mifi.practice.sandbox.zab;

import ru.mifi.practice.commons.Counter;

import java.util.ArrayList;
import java.util.List;
import java.util.StringJoiner;

/**
 * ZAB (ZooKeeper Atomic Broadcast): атомарный широковещательный журнал. Лидер —
 * единственный, кто предлагает записи; порядок задаёт zxid (epoch, counter): эпоха
 * растёт при каждой смене лидера, счётчик — внутри эпохи. Журнал — очередь
 * предложений: PROPOSE уходит последователям по порядку, кворум ACK двигает commit,
 * и commit применяется строго по порядку zxid: дыр в журнале не бывает.
 *
 * <p>Фазы учебно упрощённые, но честные по смыслу: discovery — узлы сообщают последний
 * zxid и лидером становится узел с самым свежим журналом (новая эпоха = его эпоха + 1);
 * sync — лидер досылает последователям недостающие записи, расходящиеся хвосты
 * отбрасываются, так что у всех выравнивается общий префикс; broadcast — обычный
 * цикл propose → ACK кворума → commit.
 *
 * <p>От Multi-Paxos отличается порядком фаз и первичностью порядка: Paxos допускает
 * выбор значения на слот и пере-предложение чужих ballot’ов, ZAB сначала выбирает
 * лидера с самым свежим журналом и потом только добавляет записи в хвост, поэтому
 * доставка и commit идут в строгом порядке zxid без повторных голосований по слотам.
 * Симуляция детерминированная и синхронная; счётчик считает каждое сообщение:
 * NEWLEADER, REPORT, SYNC-запись, PROPOSE, ACK, COMMIT.
 */
public final class Zab {
    private final List<Peer> peers;
    private final Counter counter;
    private final List<String> events;
    private int leaderId = -1;
    private long epoch;
    private long lastCounter;

    public Zab(int peerCount, Counter counter) {
        this.counter = counter;
        this.peers = new ArrayList<>();
        this.events = new ArrayList<>();
        for (int id = 1; id <= peerCount; id++) {
            peers.add(new Peer(id));
        }
    }

    /**
     * Фаза discovery: узлы сообщают последний zxid, лидером становится самый свежий,
     * эпоха — на единицу больше его. Отказавший узел не отвечает.
     */
    public int discover() {
        leaderId = -1;
        Zxid freshest = new Zxid(0, 0);
        int firstAlive = -1;
        for (Peer peer : peers) {
            if (!peer.alive) {
                continue;
            }
            if (firstAlive < 0) {
                firstAlive = peer.id;
            }
            counter.increment();
            Zxid last = peer.lastZxid();
            events.add("REPORT " + peer.id + ": последний committed zxid " + last);
            if (last.compareTo(freshest) > 0) {
                freshest = last;
                leaderId = peer.id;
            }
        }
        if (aliveCount() < quorum()) {
            events.add("кворума нет, лидер не выбран");
            return -1;
        }
        if (leaderId < 0) {
            leaderId = firstAlive;
        }
        epoch = freshest.epoch() + 1;
        lastCounter = 0;
        counter.increment();
        events.add("лидер — узел " + leaderId + ", эпоха " + epoch + " (NEWLEADER)");
        return leaderId;
    }

    /**
     * Фаза sync: лидер рассылает записи, которых не хватает последователям,
     * и их общий префикс выравнивается до committed-хвоста лидера.
     */
    public void sync() {
        Peer leader = peer(leaderId);
        int committed = leader.committedCount;
        List<Entry> canonical = new ArrayList<>(leader.history.subList(0, committed));
        for (Peer peer : peers) {
            if (!peer.alive) {
                continue;
            }
            counter.increment();
            int common = 0;
            while (common < committed && common < peer.history.size()
                && peer.history.get(common).zxid().equals(canonical.get(common).zxid())) {
                common++;
            }
            for (int i = peer.history.size() - 1; i >= common; i--) {
                peer.history.remove(i);
            }
            for (int i = peer.history.size(); i < committed; i++) {
                counter.increment();
                peer.history.add(canonical.get(i));
            }
            peer.committedCount = committed;
            events.add("SYNC узлу " + peer.id + ": журнал выровнен до " + committed + " записей");
        }
    }

    /**
     * Фаза broadcast: предложение в хвост журнала, ACK кворума, commit по порядку zxid.
     * Возвращает zxid записи.
     */
    public Zxid propose(String value) {
        if (leaderId < 0) {
            throw new IllegalStateException("нет лидера: сначала discovery");
        }
        Peer leader = peer(leaderId);
        lastCounter++;
        Zxid zxid = new Zxid(epoch, lastCounter);
        Entry entry = new Entry(zxid, value);
        leader.history.add(entry);
        events.add("PROPOSE " + zxid + " = «" + value + "»");
        int acks = 1;
        for (Peer peer : peers) {
            if (peer.id == leaderId || !peer.alive) {
                continue;
            }
            counter.increment();
            peer.history.add(entry);
            counter.increment();
            acks++;
            events.add("ACK " + peer.id + " на " + zxid);
        }
        if (acks >= quorum()) {
            commitThrough(zxid);
        } else {
            events.add("кворум ACK не собран, " + zxid + " висит не-committed");
        }
        return zxid;
    }

    /** Записи узла: журнал целиком, committed и ожидающие. */
    public List<Entry> history(int peerId) {
        return List.copyOf(peer(peerId).history);
    }

    /** Committed-префикс узла: слоты строго по порядку zxid. */
    public List<Entry> committed(int peerId) {
        Peer peer = peer(peerId);
        return List.copyOf(peer.history.subList(0, peer.committedCount));
    }

    /** События с последнего вызова. */
    public List<String> events() {
        List<String> copy = List.copyOf(events);
        events.clear();
        return copy;
    }

    /** Номер лидера или -1. */
    public int leader() {
        return leaderId;
    }

    /** Текущая эпоха. */
    public long epoch() {
        return epoch;
    }

    /** Счётчик сообщений. */
    public Counter counter() {
        return counter;
    }

    /** Узел отказывает: молчит, пока не вернётся. */
    public void fail(int peerId) {
        peer(peerId).alive = false;
        events.add("отказ узла " + peerId);
    }

    /** Узел возвращается: журнал сохранился, знания устарели. */
    public void recover(int peerId) {
        peer(peerId).alive = true;
        events.add("возврат узла " + peerId);
    }

    private void commitThrough(Zxid zxid) {
        for (Peer peer : peers) {
            if (!peer.alive) {
                continue;
            }
            counter.increment();
            for (int i = peer.committedCount; i < peer.history.size(); i++) {
                if (peer.history.get(i).zxid().compareTo(zxid) > 0) {
                    break;
                }
                peer.committedCount = i + 1;
            }
        }
        events.add("COMMIT " + zxid + " у кворума, commit идёт по порядку zxid");
    }

    private int quorum() {
        return peers.size() / 2 + 1;
    }

    private long aliveCount() {
        return peers.stream().filter(p -> p.alive).count();
    }

    private Peer peer(int id) {
        return peers.get(id - 1);
    }

    /**
     * Демонстрация: эпоха 1 и три записи, отставание узла 4, отказ лидера,
     * discovery + sync в эпохе 2 и продолжение журнала.
     */
    public static void main(String[] args) {
        System.out.println("4 узла, кворум = 3. Запускаем кластер.");
        System.out.println();
        System.out.println("=== Эпоха 1: узел 1 становится лидером ===");
        Counter counter = Counter.create();
        Zab zab = new Zab(4, counter);
        zab.discover();
        print(zab);
        zab.sync();
        print(zab);
        zab.propose("создать /app");
        print(zab);
        zab.propose("записать /app/x = 1");
        print(zab);
        System.out.println();
        System.out.println("=== Узел 4 отстаёт: отказ на двух записях ===");
        zab.fail(4);
        zab.propose("записать /app/y = 2");
        print(zab);
        zab.propose("создать /lock");
        print(zab);
        System.out.println();
        System.out.println("=== Лидер 1 отказал, узел 4 вернулся: эпоха 2 ===");
        zab.fail(1);
        zab.recover(4);
        zab.discover();
        print(zab);
        zab.sync();
        print(zab);
        System.out.println("Узел 4 после sync: " + zab.committed(4).size() + " committed записей");
        zab.propose("удалить /lock");
        print(zab);
        System.out.println();
        System.out.println("Committed узла 2: " + join(zab.committed(2)));
        System.out.println("Committed узла 4: " + join(zab.committed(4)));
        System.out.println("Сообщений отправлено: " + counter.count());
        System.out.println("Commit всегда по порядку zxid: у всех одинаковый префикс журнала.");
    }

    private static void print(Zab zab) {
        for (String event : zab.events()) {
            System.out.println("    " + event);
        }
    }

    private static String join(List<Entry> entries) {
        StringJoiner joiner = new StringJoiner(", ");
        for (Entry entry : entries) {
            joiner.add(entry.zxid() + "=" + entry.value());
        }
        return joiner.toString();
    }

    /**
     * zxid: эпоха и счётчик в ней. Старше по эпохе, при равенстве — по счётчику.
     */
    public record Zxid(long epoch, long counter) implements Comparable<Zxid> {
        @Override
        public int compareTo(Zxid other) {
            int byEpoch = Long.compare(epoch, other.epoch);
            return byEpoch != 0 ? byEpoch : Long.compare(counter, other.counter);
        }

        @Override
        public String toString() {
            return "(" + epoch + "." + counter + ")";
        }
    }

    record Entry(Zxid zxid, String value) {
    }

    static final class Peer {
        final int id;
        boolean alive = true;
        final List<Entry> history = new ArrayList<>();
        int committedCount;

        Peer(int id) {
            this.id = id;
        }

        Zxid lastZxid() {
            if (committedCount == 0) {
                return new Zxid(0, 0);
            }
            return history.get(committedCount - 1).zxid();
        }
    }
}
