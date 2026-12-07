package ru.mifi.practice.sandbox.paxos;

import ru.mifi.practice.commons.Counter;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;
import java.util.TreeMap;

/**
 * Multi-Paxos: репликация журнала последовательными ballot’ами. Одиночный Paxos
 * выбирает одно значение в один «слот» — слот 1 и готово. Multi-Paxos запускает
 * ту же машину для слотов 1, 2, 3, … и строит журнал, а фаза prepare выполняется
 * один раз: пока лидер держит обещания акцепторов, последующие записи идут сразу
 * фазой accept.
 *
 * <p>Роли разделены: proposer предлагает (prepare/promise, accept/accepted),
 * acceptor обещает и принимает не больше одного значения на ballot,
 * learner узнаёт принятое по кворуму accepted. Ballot старше, если больше номер
 * раунда, при равенстве — больше номер proposer’а. Кворум — большинство акцепторов:
 * любые два кворума пересекаются, поэтому на слот нельзя принять два разных значения.
 *
 * <p>Симуляция детерминированная, в памяти, синхронная: каждое сообщение — плюс
 * к счётчику. Метод propose(value, reached...) позволяет «уронить» часть сообщений
 * accept, чтобы показать восстановление: значение, принятое меньшинством, новый лидер
 * обязан пере-предложить по итогам promise, иначе в журнале появилась бы дыра.
 */
public final class MultiPaxos {
    private final List<Acceptor> acceptors;
    private final List<Learner> learners;
    private final Counter counter;
    private final Map<Integer, String> committed;
    private final List<String> events;
    private final Map<Integer, Proposer> proposers;
    private Proposer leader;
    private int maxSlot;

    public MultiPaxos(int acceptorCount, int learnerCount, Counter counter) {
        this.counter = counter;
        this.acceptors = new ArrayList<>();
        this.learners = new ArrayList<>();
        this.committed = new TreeMap<>();
        this.events = new ArrayList<>();
        this.proposers = new LinkedHashMap<>();
        for (int id = 1; id <= acceptorCount; id++) {
            acceptors.add(new Acceptor(id));
        }
        for (int id = 1; id <= learnerCount; id++) {
            learners.add(new Learner(id));
        }
    }

    /**
     * Фаза prepare: proposer набирает кворум обещаний и становится лидером.
     * Обещания приходят с уже принятыми значениями — будущий журнал не потеряется.
     */
    public boolean prepare(int proposerId) {
        Proposer proposer = proposers.computeIfAbsent(proposerId, Proposer::new);
        Ballot ballot = proposer.nextBallot();
        events.add("PREPARE " + ballot + " от proposer " + proposerId);
        Map<Integer, Ballot> votes = new LinkedHashMap<>();
        Map<Integer, Entry> reported = new TreeMap<>();
        int promises = 0;
        for (Acceptor acceptor : acceptors) {
            counter.increment();
            if (ballot.compareTo(acceptor.promised) > 0) {
                acceptor.promised = ballot;
                counter.increment();
                promises++;
                votes.put(acceptor.id, ballot);
                acceptor.accepted.forEach((slot, entry) -> reported.merge(
                    slot, entry, (a, b) -> a.ballot().compareTo(b.ballot()) >= 0 ? a : b));
            }
        }
        boolean won = promises >= quorum();
        events.add("promise " + promises + "/" + acceptors.size()
            + (won ? " — лидер " + ballot : " — кворума нет"));
        if (won) {
            proposer.leading = true;
            proposer.reported.putAll(reported);
            leader = proposer;
        }
        return won;
    }

    /**
     * Фаза accept для значения: сначала до-предлагаются слоты, принятые прошлым лидером
     * лишь меньшинством, затем значение занимает следующий слот. Возвращает слот или -1.
     *
     * @param reached идентификаторы акцепторов, до которых дошёл accept (урок обрыва)
     */
    public int propose(String value, int... reached) {
        if (leader == null) {
            throw new IllegalStateException("нет лидера: сначала prepare");
        }
        int slot = reproposePending();
        if (slot > 0) {
            acceptAt(slot, leader.reported.get(slot).value(), reached);
        }
        maxSlot++;
        slot = maxSlot;
        acceptAt(slot, value, reached);
        if (committed.containsKey(slot)) {
            return slot;
        }
        return -1;
    }

    /** Журнал принятых значений: слот → значение. */
    public Map<Integer, String> journal() {
        return new TreeMap<>(committed);
    }

    /** Знание отдельного learner’а: слот → значение. */
    public Map<Integer, String> learned(int learnerId) {
        return new TreeMap<>(learner(learnerId).learned);
    }

    /** Журнал отдельного акцептора: слот → значение (без ballot’ов). */
    public Map<Integer, String> accepted(int acceptorId) {
        Map<Integer, String> plain = new TreeMap<>();
        acceptor(acceptorId).accepted.forEach((slot, entry) -> plain.put(slot, entry.value()));
        return plain;
    }

    /** Баллот, обещанный акцептором. */
    public Ballot promisedOf(int acceptorId) {
        return acceptor(acceptorId).promised;
    }

    /** События с последнего вызова: сообщения и решения. */
    public List<String> events() {
        List<String> copy = List.copyOf(events);
        events.clear();
        return copy;
    }

    /** Счётчик сообщений: prepare, promise, accept, accepted, learned. */
    public Counter counter() {
        return counter;
    }

    private int reproposePending() {
        if (leader == null) {
            return 0;
        }
        for (Map.Entry<Integer, Entry> report : leader.reported.entrySet()) {
            int slot = report.getKey();
            if (slot > maxSlot) {
                maxSlot = slot;
            }
            if (!committed.containsKey(slot)) {
                return slot;
            }
        }
        return 0;
    }

    private void acceptAt(int slot, String value, int... reached) {
        Ballot ballot = leader.ballot;
        Entry entry = new Entry(ballot, value);
        events.add("ACCEPT " + ballot + " слот " + slot + " = " + value);
        int acceptedCount = 0;
        for (Acceptor acceptor : acceptors) {
            if (!reached(reached, acceptor.id)) {
                continue;
            }
            counter.increment();
            if (ballot.compareTo(acceptor.promised) >= 0) {
                acceptor.accepted.put(slot, entry);
                counter.increment();
                acceptedCount++;
            }
        }
        events.add("accepted " + acceptedCount + "/" + acceptors.size() + " по слоту " + slot);
        if (acceptedCount >= quorum()) {
            committed.put(slot, value);
            for (Learner learner : learners) {
                counter.increment();
                learner.learned.put(slot, value);
            }
            events.add("слот " + slot + " принят кворумом: «" + value + "» выучен learner’ами");
        }
    }

    private boolean reached(int[] reached, int acceptorId) {
        if (reached.length == 0) {
            return true;
        }
        for (int id : reached) {
            if (id == acceptorId) {
                return true;
            }
        }
        return false;
    }

    private int quorum() {
        return acceptors.size() / 2 + 1;
    }

    private Acceptor acceptor(int id) {
        return acceptors.get(id - 1);
    }

    private Learner learner(int id) {
        return learners.get(id - 1);
    }

    /**
     * Демонстрация: журнал одним prepare, обрыв accept на меньшинстве,
     * смена лидера и восстановление незавершённого слота.
     */
    public static void main(String[] args) {
        System.out.println("3 акцептора, 2 learner’а, 2 proposer’а. Кворум = 2.");
        System.out.println();
        System.out.println("=== Proposer 1 забирает лидерство одним prepare ===");
        Counter counter = Counter.create();
        MultiPaxos paxos = new MultiPaxos(3, 2, counter);
        paxos.prepare(1);
        print(paxos);
        System.out.println("Записываем три значения: одни accept, без новых prepare.");
        paxos.propose("первый");
        print(paxos);
        paxos.propose("второй");
        print(paxos);
        System.out.println();
        System.out.println("=== Обрыв: accept третьего значения дошёл только до акцептора 1 ===");
        int slot = paxos.propose("третий-старый", 1);
        System.out.println("propose вернул " + slot + " (кворума нет, слот не принят)");
        print(paxos);
        System.out.println();
        System.out.println("=== Proposer 2 забирает лидерство ballot’ом выше ===");
        paxos.prepare(2);
        print(paxos);
        System.out.println("Новое значение: старый слот до-предлагается из promise, потом новый слот.");
        int committedSlot = paxos.propose("четвёртый-новый");
        print(paxos);
        System.out.println("Новое значение заняло слот " + committedSlot + ".");
        System.out.println();
        System.out.println("Журнал (слот → значение): " + join(paxos.journal()));
        System.out.println("Learner 1: " + join(paxos.learned(1)) + "; Learner 2: " + join(paxos.learned(2)));
        System.out.println("Сообщений отправлено: " + counter.count());
        System.out.println("Одиночный Paxos решил бы одно значение; Multi-Paxos — журнал слотами 1..N.");
    }

    private static void print(MultiPaxos paxos) {
        for (String event : paxos.events()) {
            System.out.println("    " + event);
        }
    }

    private static String join(Map<Integer, String> journal) {
        StringJoiner joiner = new StringJoiner(", ");
        journal.forEach((slot, value) -> joiner.add(slot + ":" + value));
        return joiner.toString();
    }

    /**
     * Ballot: раунд proposer’а и его номер. Старше по раунду, при равенстве — по номеру.
     */
    public record Ballot(int round, int proposerId) implements Comparable<Ballot> {
        @Override
        public int compareTo(Ballot other) {
            int byRound = Integer.compare(round, other.round);
            return byRound != 0 ? byRound : Integer.compare(proposerId, other.proposerId);
        }

        @Override
        public String toString() {
            return "(" + round + "." + proposerId + ")";
        }
    }

    record Entry(Ballot ballot, String value) {
    }

    static final class Acceptor {
        final int id;
        Ballot promised = new Ballot(0, 0);
        final Map<Integer, Entry> accepted = new TreeMap<>();

        Acceptor(int id) {
            this.id = id;
        }
    }

    static final class Learner {
        final int id;
        final Map<Integer, String> learned = new TreeMap<>();

        Learner(int id) {
            this.id = id;
        }
    }

    static final class Proposer {
        final int id;
        int round;
        boolean leading;
        Ballot ballot = new Ballot(0, 0);
        final Map<Integer, Entry> reported = new TreeMap<>();

        Proposer(int id) {
            this.id = id;
        }

        Ballot nextBallot() {
            round++;
            ballot = new Ballot(round, id);
            return ballot;
        }
    }
}
