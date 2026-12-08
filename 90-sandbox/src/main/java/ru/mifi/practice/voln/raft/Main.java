package ru.mifi.practice.voln.raft;

import ru.mifi.practice.commons.Counter;

import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Демонстрация учебной модели Raft: пять сценариев с пошаговым выводом
 * (такт, срок, роль, журнал, commitIndex) и общий счётчик сообщений.
 *
 * <p>Все сценарии детерминированы: одни и те же таймауты и отказы дают один и тот же вывод.
 */
public final class Main {

    public static void main(String[] args) {
        Counter counter = Counter.create();
        scenarioElectionOnLeaderCrash(counter);
        scenarioReplicationAndCommit(counter);
        scenarioLaggingFollowerCatchUp(counter);
        scenarioNoProgressWithoutQuorum(counter);
        scenarioSplitVote(counter);
        System.out.printf(Locale.ROOT, "Всего сообщений за все сценарии: %d%n", counter.count());
    }

    /**
     * Сценарий 1. Отказ лидера: три узла, после остановки лидера остальные выбирают нового
     * с большим сроком.
     */
    private static void scenarioElectionOnLeaderCrash(Counter counter) {
        System.out.println();
        System.out.println("=== Сценарий 1. Выборы при отказе лидера (a, b, c) ===");
        RaftCluster cluster = RaftCluster.of(counter, 3, "a", "b", "c");
        ticks(cluster, 5);
        System.out.println("-- команда клиента 'x=1' -> лидеру, затем два такта на репликацию --");
        cluster.clientAdd("x=1");
        ticks(cluster, 2);
        System.out.println("-- лидер a останавливается --");
        cluster.stop("a");
        ticks(cluster, 6);
        System.out.println("-- новый лидер принимает команду 'y=2' --");
        cluster.clientAdd("y=2");
        ticks(cluster, 2);
        summary(counter, "выборы при отказе лидера");
    }

    /**
     * Сценарий 2. Репликация и коммит по большинству: пять узлов, запись считается
     * закоммиченной, когда её видят трое из пяти.
     */
    private static void scenarioReplicationAndCommit(Counter counter) {
        System.out.println();
        System.out.println("=== Сценарий 2. Репликация и коммит по majority (a..e) ===");
        RaftCluster cluster = RaftCluster.of(counter, 3, "a", "b", "c", "d", "e");
        ticks(cluster, 5);
        System.out.println("-- команда 'x=1': коммит наступает при 3 репликах из 5 --");
        cluster.clientAdd("x=1");
        ticks(cluster, 3);
        System.out.println("-- отказ двух follower (меньшинство), команда 'y=2' всё равно коммитится --");
        cluster.stop("d");
        cluster.stop("e");
        cluster.clientAdd("y=2");
        ticks(cluster, 3);
        summary(counter, "репликация и коммит по majority");
    }

    /**
     * Сценарий 3. Догонка отстающего follower: узел e пропускает две записи, после возврата
     * получает их одним AppendEntries.
     */
    private static void scenarioLaggingFollowerCatchUp(Counter counter) {
        System.out.println();
        System.out.println("=== Сценарий 3. Догонка отстающего follower (a..e) ===");
        RaftCluster cluster = RaftCluster.of(counter, 3, "a", "b", "c", "d", "e");
        ticks(cluster, 5);
        cluster.clientAdd("x=1");
        ticks(cluster, 3);
        System.out.println("-- e отключён, кластер коммитит 'y=2' и 'z=3' без него --");
        cluster.stop("e");
        cluster.clientAdd("y=2");
        ticks(cluster, 1);
        cluster.clientAdd("z=3");
        ticks(cluster, 3);
        System.out.println("-- e возвращается и догоняет журнал --");
        cluster.start("e");
        ticks(cluster, 3);
        summary(counter, "догонка отстающего follower");
    }

    /**
     * Сценарий 4. Запрет прогресса без кворума: лидер a отрезан от b и c; он принимает запись,
     * но не может закоммитить, а большинство выбирает нового лидера. После сращивания
     * a откатывает незакоммиченную запись и принимает журнал нового лидера.
     */
    private static void scenarioNoProgressWithoutQuorum(Counter counter) {
        System.out.println();
        System.out.println("=== Сценарий 4. Запрет прогресса без кворума (a, b, c) ===");
        RaftCluster cluster = RaftCluster.of(counter, 3, "a", "b", "c");
        ticks(cluster, 5);
        cluster.clientAdd("x=1");
        ticks(cluster, 3);
        System.out.println("-- раскол: {a} против {b, c}, изолированный лидер a пишет 'lost=9' --");
        cluster.partition(Set.of("a"), Set.of("b", "c"));
        cluster.clientAdd("lost=9");
        ticks(cluster, 6);
        System.out.println("-- большинство выбирает нового лидера и коммитит 'safe=1' --");
        cluster.clientAdd("safe=1");
        ticks(cluster, 3);
        System.out.println("-- сеть сращена: a видит больший срок и откатывает 'lost=9' --");
        cluster.heal();
        ticks(cluster, 3);
        summary(counter, "запрет прогресса без кворума");
    }

    /**
     * Сценарий 5. Расщепление голосов: четыре узла разбиты на пары, у каждой стороны
     * по два голоса из четырёх — большинства нет, лидера нет. После сращивания
     * побеждает кандидат с большим сроком.
     */
    private static void scenarioSplitVote(Counter counter) {
        System.out.println();
        System.out.println("=== Сценарий 5. Расщепление голосов (a..d, пары {a,b} и {c,d}) ===");
        RaftCluster cluster = RaftCluster.of(counter, 3, "a", "b", "c", "d");
        ticks(cluster, 5);
        System.out.println("-- раскол на пары: ни одна сторона не набирает 3 голоса из 4 --");
        cluster.partition(Set.of("a", "b"), Set.of("c", "d"));
        ticks(cluster, 12);
        System.out.println("-- сеть сращена: следующий кандидат собирает все голоса --");
        cluster.heal();
        ticks(cluster, 7);
        summary(counter, "расщепление голосов");
    }

    private static void ticks(RaftCluster cluster, int count) {
        for (int i = 0; i < count; i++) {
            cluster.tickOnce();
            printState(cluster);
        }
    }

    private static void printState(RaftCluster cluster) {
        StringBuilder line = new StringBuilder();
        line.append(String.format(Locale.ROOT, "такт %2d:", cluster.tick()));
        for (RaftNode.Default node : cluster.nodes()) {
            line.append(String.format(
                Locale.ROOT, "  %s[%9s t%d журнал=%20s commit=%d]",
                node.id(), role(node.role()), node.term(), log(node.log()), node.commitIndex()
            ));
        }
        System.out.println(line);
    }

    private static String role(RaftNode.Role role) {
        return switch (role) {
            case FOLLOWER -> "follower";
            case CANDIDATE -> "candidate";
            case LEADER -> "LEADER";
        };
    }

    private static String log(List<LogEntry> entries) {
        if (entries.isEmpty()) {
            return "-";
        }
        return entries.stream()
            .map(LogEntry::toString)
            .reduce((left, right) -> left + "," + right)
            .orElse("-");
    }

    private static void summary(Counter counter, String title) {
        System.out.printf(
            Locale.ROOT,
            "Итог «%s»: сообщений с начала запуска %d%n",
            title,
            counter.count()
        );
    }

    private Main() {
        throw new UnsupportedOperationException("демонстрационный класс");
    }
}
