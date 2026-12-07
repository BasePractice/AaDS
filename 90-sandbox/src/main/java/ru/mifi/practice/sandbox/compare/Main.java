package ru.mifi.practice.sandbox.compare;

import ru.mifi.practice.commons.Counter;
import ru.mifi.practice.sandbox.bully.Bully;
import ru.mifi.practice.sandbox.gossip.Gossip;
import ru.mifi.practice.sandbox.paxos.MultiPaxos;
import ru.mifi.practice.sandbox.zab.Zab;
import ru.mifi.practice.voln.raft.RaftCluster;
import ru.mifi.practice.voln.raft.RaftNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Сравнение пяти учебных моделей консенсуса и распространения на сопоставимых
 * детерминированных сценариях: Raft, Multi-Paxos и ZAB проходят выборы лидера,
 * репликацию записи и коммит по кворуму при отказе меньшинства; Bully — только
 * выборы и смену лидера; Gossip — только сходимость слухов. У всех кластер
 * из пяти участников, у всех своя детерминированность: таймауты по номеру узла
 * у Raft и Bully, зерно генератора у Gossip, синхронные фазы у Paxos и ZAB.
 *
 * <p>Единица сравнения общая — сообщения по счётчику {@link Counter}: операция
 * в строке таблицы — это сообщения, отправленные в измеряемой фазе сценария,
 * от начального действия (выборы, prepare, discovery, команда клиента, слух)
 * до решения (лидер выбран, запись закоммичена, слух дошёл до всех).
 *
 * <p>Запуск из корня проекта на JDK 17:
 *
 * <pre>mvn -pl 90-sandbox -am -q package -DskipTests
 *java -cp 90-sandbox/target/classes:00-commons/target/classes ru.mifi.practice.sandbox.compare.Main</pre>
 */
public final class Main {

    /** Сколько участников в кластере у каждого алгоритма: одинаково для сравнимости. */
    private static final int CLUSTER_SIZE = 5;

    /** Зерно генератора Gossip: фиксированное, вывод воспроизводим. */
    private static final long GOSSIP_SEED = 2026L;

    /**
     * Демонстрация: печатает таблицу сравнения всех пяти моделей.
     *
     * @param args аргументы командной строки (не используются)
     */
    public static void main(String[] args) {
        System.out.println("Кластеры по " + CLUSTER_SIZE + " участников. Единица подсчёта — сообщение (Counter).");
        System.out.println();
        System.out.print(table());
    }

    /**
     * Таблица сравнения как текст: шапка и все строки моделей.
     *
     * @return текст таблицы с завершающим переводом строки
     */
    public static String table() {
        List<Row> rows = rows();
        StringBuilder text = new StringBuilder();
        text.append(String.format(Locale.ROOT,
            "%-11s | %-38s | %8s | %-14s | %s%n",
            "Алгоритм", "Сценарий", "Операций", "Раунды/такты", "Коммиты"));
        text.append(String.format(Locale.ROOT,
            "%-11s-+-%-38s-+-%8s-+-%-14s-+-%s%n",
            "-", "-", "-", "-", "-").replace(' ', '-'));
        for (Row row : rows) {
            text.append(String.format(Locale.ROOT,
                "%-11s | %-38s | %8d | %-14s | %s%n",
                row.algorithm(), row.scenario(), row.operations(), row.steps(),
                row.commits() == null ? "-" : String.valueOf(row.commits())));
        }
        return text.toString();
    }

    /**
     * Русская форма множественного числа: 1 такт, 2 такта, 5 тактов.
     *
     * @param count число
     * @param one форма для одного
     * @param few форма для двух-четырёх
     * @param many форма для пяти и больше
     * @return число с правильной формой
     */
    private static String plural(long count, String one, String few, String many) {
        long mod10 = count % 10;
        long mod100 = count % 100;
        String form = (mod10 == 1 && mod100 != 11) ? one
            : (mod10 >= 2 && mod10 <= 4 && (mod100 < 12 || mod100 > 14)) ? few : many;
        return count + " " + form;
    }

    /**
     * Строки сравнения: по одной на сценарий каждого алгоритма.
     * Порядок фиксирован, сценарии детерминированы — список воспроизводим.
     *
     * @return немодифицируемый список строк таблицы
     */
    public static List<Row> rows() {
        List<Row> rows = new ArrayList<>();
        rows.add(raftElection());
        rows.add(raftReplication());
        rows.add(raftMinorityFailure());
        rows.add(paxosLeadership());
        rows.add(paxosReplication());
        rows.add(paxosMinorityFailure());
        rows.add(zabElection());
        rows.add(zabReplication());
        rows.add(zabMinorityFailure());
        rows.add(bullyColdStart());
        rows.add(bullyLeaderFailure());
        rows.add(gossipConvergence(Gossip.Mode.PUSH));
        rows.add(gossipConvergence(Gossip.Mode.PUSH_PULL));
        return List.copyOf(rows);
    }

    /**
     * Raft: выборы при холодном старте — от первого такта до живого лидера.
     *
     * @return строка с числом сообщений и тактов до лидера
     */
    private static Row raftElection() {
        Counter counter = Counter.create();
        RaftCluster cluster = RaftCluster.of(counter, 3, "a", "b", "c", "d", "e");
        int ticks = 0;
        while (cluster.leader().isEmpty() && ticks < 50) {
            cluster.tickOnce();
            ticks++;
        }
        return new Row("Raft", "выборы лидера (холодный старт)",
            counter.count(), plural(ticks, "такт", "такта", "тактов"), null);
    }

    /**
     * Raft: репликация одной записи — от команды клиента до коммита по majority.
     *
     * @return строка с числом сообщений, тактов и одним коммитом
     */
    private static Row raftReplication() {
        Counter counter = Counter.create();
        RaftCluster cluster = RaftCluster.of(counter, 3, "a", "b", "c", "d", "e");
        electLeader(cluster);
        counter.reset();
        cluster.clientAdd("x=1");
        int ticks = 0;
        while (leaderCommit(cluster) < 1 && ticks < 50) {
            cluster.tickOnce();
            ticks++;
        }
        return new Row("Raft", "репликация и коммит записи",
            counter.count(), plural(ticks, "такт", "такта", "тактов"), 1);
    }

    /**
     * Raft: отказ меньшинства (2 follower из 5) — запись всё равно коммитится по majority.
     *
     * @return строка с числом сообщений, тактов и одним коммитом
     */
    private static Row raftMinorityFailure() {
        Counter counter = Counter.create();
        RaftCluster cluster = RaftCluster.of(counter, 3, "a", "b", "c", "d", "e");
        electLeader(cluster);
        cluster.clientAdd("x=1");
        tickUntil(cluster, 1);
        List<RaftNode.Default> nodes = cluster.nodes();
        String leader = cluster.leader().orElseThrow().id();
        int stopped = 0;
        for (RaftNode.Default node : nodes) {
            if (!node.id().equals(leader) && stopped < 2) {
                cluster.stop(node.id());
                stopped++;
            }
        }
        counter.reset();
        cluster.clientAdd("y=2");
        int ticks = 0;
        while (leaderCommit(cluster) < 2 && ticks < 50) {
            cluster.tickOnce();
            ticks++;
        }
        return new Row("Raft", "отказ меньшинства (2 из 5)",
            counter.count(), plural(ticks, "такт", "такта", "тактов"), 1);
    }

    /**
     * Multi-Paxos: захват лидерства — один prepare набирает кворум promise.
     *
     * @return строка с числом сообщений фазы prepare
     */
    private static Row paxosLeadership() {
        Counter counter = Counter.create();
        MultiPaxos paxos = new MultiPaxos(CLUSTER_SIZE, 3, counter);
        paxos.prepare(1);
        return new Row("Multi-Paxos", "захват лидерства (prepare)",
            counter.count(), "1 ballot", null);
    }

    /**
     * Multi-Paxos: репликация записи — один accept после prepare, коммит по кворуму.
     *
     * @return строка с числом сообщений на одну запись и одним коммитом
     */
    private static Row paxosReplication() {
        Counter counter = Counter.create();
        MultiPaxos paxos = new MultiPaxos(CLUSTER_SIZE, 3, counter);
        paxos.prepare(1);
        counter.reset();
        paxos.propose("x=1");
        return new Row("Multi-Paxos", "репликация и коммит записи",
            counter.count(), "1 accept", 1);
    }

    /**
     * Multi-Paxos: отказ меньшинства — accept дошёл до 2 акцепторов из 5, кворума нет;
     * новый лидер в prepare видит принятое меньшинством значение и до-предлагает его.
     *
     * @return строка с числом сообщений восстановления и двумя коммитами
     */
    private static Row paxosMinorityFailure() {
        Counter counter = Counter.create();
        MultiPaxos paxos = new MultiPaxos(CLUSTER_SIZE, 3, counter);
        paxos.prepare(1);
        paxos.propose("x=1");
        counter.reset();
        paxos.propose("y=2", 1, 2);
        paxos.prepare(2);
        paxos.propose("z=3");
        return new Row("Multi-Paxos", "отказ меньшинства (accept до 2 из 5)",
            counter.count(), "2 ballot'а", 2);
    }

    /**
     * ZAB: выборы — фазы discovery и sync выбирают лидера с самым свежим журналом.
     *
     * @return строка с числом сообщений обеих фаз
     */
    private static Row zabElection() {
        Counter counter = Counter.create();
        Zab zab = new Zab(CLUSTER_SIZE, counter);
        zab.discover();
        zab.sync();
        return new Row("ZAB", "выборы лидера (discovery + sync)",
            counter.count(), "1 эпоха", null);
    }

    /**
     * ZAB: репликация записи — PROPOSE, ACK кворума, COMMIT по порядку zxid.
     *
     * @return строка с числом сообщений на одну запись и одним коммитом
     */
    private static Row zabReplication() {
        Counter counter = Counter.create();
        Zab zab = new Zab(CLUSTER_SIZE, counter);
        zab.discover();
        zab.sync();
        counter.reset();
        zab.propose("x=1");
        return new Row("ZAB", "репликация и коммит записи",
            counter.count(), "1 propose", 1);
    }

    /**
     * ZAB: отказ меньшинства (2 узла из 5) — оставшийся кворум ACK коммитит запись.
     *
     * @return строка с числом сообщений и одним коммитом
     */
    private static Row zabMinorityFailure() {
        Counter counter = Counter.create();
        Zab zab = new Zab(CLUSTER_SIZE, counter);
        zab.discover();
        zab.sync();
        zab.propose("x=1");
        zab.fail(4);
        zab.fail(5);
        counter.reset();
        zab.propose("y=2");
        int committed = zab.committed(1).size();
        return new Row("ZAB", "отказ меньшинства (2 из 5)",
            counter.count(), "1 propose", committed - 1);
    }

    /**
     * Bully: выборы при холодном старте — до единого стабильного лидера.
     *
     * @return строка с числом сообщений и тиков до стабильности
     */
    private static Row bullyColdStart() {
        Counter counter = Counter.create();
        Bully bully = new Bully(CLUSTER_SIZE, 2, 2, counter);
        int before = bully.clock();
        runUntilStable(bully);
        return new Row("Bully", "выборы (холодный старт)",
            counter.count(), plural(bully.clock() - before, "тик", "тика", "тиков"), null);
    }

    /**
     * Bully: смена лидера — отказ лидера, перевыборы до нового стабильного лидера.
     *
     * @return строка с числом сообщений и тиков перевыборов
     */
    private static Row bullyLeaderFailure() {
        Counter counter = Counter.create();
        Bully bully = new Bully(CLUSTER_SIZE, 2, 2, counter);
        runUntilStable(bully);
        counter.reset();
        int before = bully.clock();
        bully.fail(bully.leader());
        runUntilStable(bully);
        return new Row("Bully", "смена лидера (отказ лидера)",
            counter.count(), plural(bully.clock() - before, "тик", "тика", "тиков"), null);
    }

    /**
     * Gossip: сходимость двух слухов по всей сети, без лидера и кворума.
     *
     * @param mode PUSH или PUSH_PULL
     * @return строка с числом раундов и сообщений до сходимости
     */
    private static Row gossipConvergence(Gossip.Mode mode) {
        Counter counter = Counter.create();
        Gossip gossip = new Gossip(CLUSTER_SIZE, mode, GOSSIP_SEED, counter);
        gossip.infect(0, "alpha");
        gossip.infect(2, "beta");
        while (!gossip.converged() && gossip.rounds() < 100) {
            gossip.round();
        }
        return new Row("Gossip", "сходимость (" + mode + ")",
            counter.count(), plural(gossip.rounds(), "раунд", "раунда", "раундов"), null);
    }

    private static void electLeader(RaftCluster cluster) {
        int guard = 0;
        while (cluster.leader().isEmpty() && guard++ < 50) {
            cluster.tickOnce();
        }
    }

    private static void tickUntil(RaftCluster cluster, int commitIndex) {
        int guard = 0;
        while (leaderCommit(cluster) < commitIndex && guard++ < 50) {
            cluster.tickOnce();
        }
    }

    private static int leaderCommit(RaftCluster cluster) {
        return cluster.leader().map(RaftNode.Default::commitIndex).orElse(0);
    }

    private static void runUntilStable(Bully bully) {
        int guard = 0;
        while (!bully.stable() && guard++ < 50) {
            bully.tick();
        }
    }

    /**
     * Строка таблицы: алгоритм, сценарий, операции по Counter, раунды/такты
     * до решения и число коммитов (null — коммитов в сценарии нет по сути алгоритма).
     *
     * @param algorithm название алгоритма
     * @param scenario название сценария
     * @param operations число сообщений в измеряемой фазе
     * @param steps раунды, такты или фазы до решения
     * @param commits число закоммиченных записей или null
     */
    record Row(String algorithm, String scenario, int operations, String steps, Integer commits) {
    }

    private Main() {
        throw new UnsupportedOperationException("демонстрационный класс");
    }
}
