package ru.mifi.practice.voln.raft;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import ru.mifi.practice.commons.Counter;

import java.util.List;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;

/**
 * Проверка журнала: репликация и коммит по большинству, согласованность префиксов
 * после конфликта, полнота журнала нового лидера, догонка отстающего.
 */
@DisplayName("Журнал Raft")
final class RaftLogTest {

    @DisplayName("Запись коммитится большинством и доходит до всех живых узлов")
    @Test
    @Timeout(1)
    void commitsEntryByMajority() {
        RaftCluster cluster = RaftCluster.of(Counter.create(), 3, "a", "b", "c", "d", "e");
        runUntilLeader(cluster);
        assertThat("the leader dont accept the command", cluster.clientAdd("x=1"), is(true));
        cluster.tickOnce();
        RaftNode.Default leader = cluster.leader().orElseThrow();
        assertThat("the leader dont commit after replication",
            leader.commitIndex(), is(1));
        cluster.tickOnce();
        for (RaftNode.Default node : cluster.nodes()) {
            assertThat("node " + node.id() + " dont see the committed entry",
                node.commitIndex(), is(1));
            assertThat("node " + node.id() + " dont store the entry",
                node.log(), is(List.of(new LogEntry(1, "x=1"))));
        }
    }

    @DisplayName("Запись коммитится при отказе меньшинства")
    @Test
    @Timeout(1)
    void commitsWithMinorityDown() {
        RaftCluster cluster = RaftCluster.of(Counter.create(), 3, "a", "b", "c", "d", "e");
        runUntilLeader(cluster);
        cluster.stop("d");
        cluster.stop("e");
        assertThat("the leader dont accept the command", cluster.clientAdd("x=1"), is(true));
        cluster.tickOnce();
        cluster.tickOnce();
        assertThat("the minority failure blocks the commit",
            cluster.leader().orElseThrow().commitIndex(), is(1));
    }

    @DisplayName("Лидер с прошлым сроком коммитит запись только вместе с записью текущего срока")
    @Test
    @Timeout(1)
    void commitsOldTermEntriesTogetherWithCurrentTerm() {
        RaftCluster cluster = RaftCluster.of(Counter.create(), 3, "a", "b", "c");
        runUntilLeader(cluster);
        RaftNode.Default first = cluster.leader().orElseThrow();
        first.appendLocal("x=1");
        cluster.tickOnce();
        cluster.tickOnce();
        assertThat("the first entry is not committed everywhere",
            cluster.node("b").commitIndex(), is(1));
        cluster.stop(first.id());
        runUntilLeader(cluster);
        RaftNode.Default second = cluster.leader().orElseThrow();
        second.appendLocal("y=2");
        cluster.tickOnce();
        assertThat("the leader dont commit both entries",
            second.commitIndex(), is(2));
        cluster.tickOnce();
        assertThat("the follower dont see the commit",
            cluster.node("c").commitIndex(), is(2));
    }

    @DisplayName("AppendEntries обрезает конфликтующий хвост и сохраняет общий префикс")
    @Test
    @Timeout(1)
    void truncatesConflictingSuffixOnAppendEntries() {
        RaftNode.Default follower = new RaftNode.Default("f", 10);
        assertThat("the follower refuses the initial replication",
            follower.appendEntries(1, 0, 0,
                List.of(new LogEntry(1, "x=1"), new LogEntry(1, "lost=9")), 1),
            is(true));
        boolean accepted = follower.appendEntries(
            2, 1, 1,
            List.of(new LogEntry(2, "safe=1")),
            2
        );
        assertThat("the follower refuses a valid append", accepted, is(true));
        assertThat("the conflicting entry survives",
            follower.log(), is(List.of(new LogEntry(1, "x=1"), new LogEntry(2, "safe=1"))));
        assertThat("the commit index dont follow the leader", follower.commitIndex(), is(2));
    }

    @DisplayName("AppendEntries с чужим предыдущим сроком отклоняется без правки журнала")
    @Test
    @Timeout(1)
    void rejectsMismatchedPrevTermWithoutTouchingTheLog() {
        RaftNode.Default follower = new RaftNode.Default("f", 10);
        assertThat("the follower refuses the initial replication",
            follower.appendEntries(1, 0, 0, List.of(new LogEntry(1, "x=1")), 1),
            is(true));
        boolean accepted = follower.appendEntries(2, 1, 9, List.of(new LogEntry(2, "y=2")), 0);
        assertThat("the follower accepts a mismatched prev term", accepted, is(false));
        assertThat("the rejected append changes the log",
            follower.log(), is(List.of(new LogEntry(1, "x=1"))));
    }

    @DisplayName("Изолированный лидер откатывает незакоммиченную запись после сращивания")
    @Test
    @Timeout(1)
    void rollsBackUncommittedEntryAfterHeal() {
        RaftCluster cluster = RaftCluster.of(Counter.create(), 3, "a", "b", "c");
        runUntilLeader(cluster);
        RaftNode.Default isolated = cluster.leader().orElseThrow();
        cluster.clientAdd("x=1");
        cluster.tickOnce();
        cluster.tickOnce();
        cluster.partition(java.util.Set.of(isolated.id()), java.util.Set.of("b", "c"));
        assertThat("the isolated leader dont accept the command",
            cluster.clientAdd("lost=9"), is(true));
        cluster.tickOnce();
        assertThat("the isolated leader commits without quorum",
            isolated.commitIndex(), is(1));
        RaftNode.Default elected = null;
        for (int i = 0; i < 10 && elected == null; i++) {
            cluster.tickOnce();
            for (RaftNode.Default node : cluster.nodes()) {
                boolean won = node.role() == RaftNode.Role.LEADER && node.term() > isolated.term();
                if (won) {
                    elected = node;
                }
            }
        }
        assertThat("the majority side dont elect a new leader", elected != null, is(true));
        assertThat("the new leader dont accept the command",
            cluster.clientAdd("safe=1"), is(true));
        cluster.tickOnce();
        cluster.tickOnce();
        cluster.heal();
        cluster.tickOnce();
        cluster.tickOnce();
        RaftNode.Default leader = cluster.leader().orElseThrow();
        assertThat("the rolled-back entry survives in the isolated log",
            isolated.log(), is(leader.log()));
        assertThat("the prefix of the isolated log diverges",
            isolated.commitIndex(), is(leader.commitIndex()));
    }

    @DisplayName("Новый лидер хранит все закоммиченные записи (leaderCompleteness)")
    @Test
    @Timeout(1)
    void keepsCommittedEntriesInTheNextLeaderLog() {
        RaftCluster cluster = RaftCluster.of(Counter.create(), 3, "a", "b", "c");
        runUntilLeader(cluster);
        cluster.clientAdd("x=1");
        cluster.clientAdd("y=2");
        cluster.tickOnce();
        cluster.tickOnce();
        int committed = cluster.leader().orElseThrow().commitIndex();
        assertThat("the entries are not committed", committed, is(2));
        cluster.stop(cluster.leader().orElseThrow().id());
        runUntilLeader(cluster);
        RaftNode.Default next = cluster.leader().orElseThrow();
        assertThat("the new leader misses committed entries",
            next.log().size() >= committed, is(true));
        assertThat("the new leader dont win a higher term", next.term() > 1, is(true));
    }

    @DisplayName("Отстающий follower догоняет журнал одним AppendEntries")
    @Test
    @Timeout(1)
    void catchesUpALaggingFollower() {
        RaftCluster cluster = RaftCluster.of(Counter.create(), 3, "a", "b", "c", "d", "e");
        runUntilLeader(cluster);
        cluster.clientAdd("x=1");
        cluster.tickOnce();
        cluster.tickOnce();
        cluster.stop("e");
        cluster.clientAdd("y=2");
        cluster.clientAdd("z=3");
        cluster.tickOnce();
        cluster.tickOnce();
        RaftNode.Default leader = cluster.leader().orElseThrow();
        assertThat("the cluster dont commit without the lagging node",
            leader.commitIndex(), is(3));
        assertThat("the stopped node catches up somehow",
            cluster.node("e").log().size(), is(1));
        cluster.start("e");
        cluster.tickOnce();
        cluster.tickOnce();
        assertThat("the lagging follower dont catch up",
            cluster.node("e").log(), is(leader.log()));
        assertThat("the lagging follower dont reach the commit",
            cluster.node("e").commitIndex(), is(3));
    }

    @DisplayName("Сердцебиение лидера считается сообщениями счётчика")
    @Test
    @Timeout(1)
    void countsHeartbeatsInTheCounter() {
        Counter counter = Counter.create();
        RaftCluster cluster = RaftCluster.of(counter, 3, "a", "b", "c");
        runUntilLeader(cluster);
        int before = counter.count();
        cluster.tickOnce();
        int oneTick = counter.count() - before;
        cluster.tickOnce();
        int secondTick = counter.count() - before - oneTick;
        assertThat("one heartbeat round to two followers is not 4 messages",
            oneTick, is(4));
        assertThat("the message count is not steady", secondTick, is(oneTick));
    }

    private static void runUntilLeader(RaftCluster cluster) {
        for (int i = 0; i < 10 && cluster.leader().isEmpty(); i++) {
            cluster.tickOnce();
        }
        assertThat("the cluster dont elect a leader", cluster.leader().isPresent(), is(true));
    }
}
