package ru.mifi.practice.voln.raft;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import ru.mifi.practice.commons.Counter;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;

/**
 * Проверка сценариев отказов: изолированный лидер без кворума не двигает коммит,
 * расщепление голосов не выбирает лидера, отказ меньшинства не останавливает кластер.
 */
@DisplayName("Отказы в Raft")
final class RaftFailureTest {

    @DisplayName("Лидер без кворума не коммитит и не продвигает срок")
    @Test
    @Timeout(1)
    void noCommitWithoutQuorum() {
        RaftCluster cluster = RaftCluster.of(Counter.create(), 3, "a", "b", "c");
        runUntilLeader(cluster);
        final RaftNode.Default isolated = cluster.leader().orElseThrow();
        cluster.clientAdd("x=1");
        cluster.tickOnce();
        cluster.tickOnce();
        assertThat("the entry dont commit before the partition",
            isolated.commitIndex(), is(1));
        cluster.partition(java.util.Set.of(isolated.id()), java.util.Set.of("b", "c"));
        assertThat("the isolated leader dont accept the command",
            cluster.clientAdd("lost=9"), is(true));
        for (int i = 0; i < 10; i++) {
            cluster.tickOnce();
        }
        assertThat("the isolated leader commits without quorum",
            isolated.commitIndex(), is(1));
    }

    @DisplayName("Большинство без лидера выбирает нового и коммитит")
    @Test
    @Timeout(1)
    void majoritySideElectsAndCommits() {
        RaftCluster cluster = RaftCluster.of(Counter.create(), 3, "a", "b", "c");
        runUntilLeader(cluster);
        final RaftNode.Default isolated = cluster.leader().orElseThrow();
        cluster.partition(java.util.Set.of(isolated.id()), java.util.Set.of("b", "c"));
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
        assertThat("the wrong node leads the majority side",
            elected.id().equals("b") || elected.id().equals("c"), is(true));
        assertThat("the new leader dont accept the command",
            cluster.clientAdd("safe=1"), is(true));
        cluster.tickOnce();
        cluster.tickOnce();
        assertThat("the majority side dont commit", elected.commitIndex() >= 1, is(true));
    }

    @DisplayName("Расщепление голосов: пары не выбирают лидера из четырёх узлов")
    @Test
    @Timeout(1)
    void splitVotesElectNobody() {
        RaftCluster cluster = RaftCluster.of(Counter.create(), 3, "a", "b", "c", "d");
        runUntilLeader(cluster);
        cluster.partition(java.util.Set.of("a", "b"), java.util.Set.of("c", "d"));
        for (int i = 0; i < 20; i++) {
            cluster.tickOnce();
            long leaders = cluster.nodes().stream()
                .filter(node -> node.role() == RaftNode.Role.LEADER)
                .filter(node -> node.term() > 1)
                .count();
            assertThat("a side of two out of four elects a new leader", leaders, is(0L));
        }
    }

    @DisplayName("После сращивания расколотого кластера побеждает больший срок")
    @Test
    @Timeout(1)
    void higherTermWinsAfterHealOfSplitCluster() {
        RaftCluster cluster = RaftCluster.of(Counter.create(), 3, "a", "b", "c", "d");
        runUntilLeader(cluster);
        cluster.partition(java.util.Set.of("a", "b"), java.util.Set.of("c", "d"));
        for (int i = 0; i < 12; i++) {
            cluster.tickOnce();
        }
        cluster.heal();
        for (int i = 0; i < 10; i++) {
            cluster.tickOnce();
        }
        RaftNode.Default leader = cluster.leader().orElseThrow();
        long leaders = cluster.nodes().stream()
            .filter(node -> node.role() == RaftNode.Role.LEADER)
            .count();
        assertThat("the healed cluster dont elect a single leader", leaders, is(1L));
        assertThat("the healed cluster dont move past the old term", leader.term() > 1, is(true));
        for (RaftNode.Default node : cluster.nodes()) {
            assertThat("node " + node.id() + " dont follow the winner",
                node.term() >= leader.term(), is(true));
        }
    }

    @DisplayName("Отказ меньшинства не останавливает выборы и коммит")
    @Test
    @Timeout(1)
    void survivesMinorityFailure() {
        RaftCluster cluster = RaftCluster.of(Counter.create(), 3, "a", "b", "c", "d", "e");
        runUntilLeader(cluster);
        cluster.stop("d");
        cluster.stop("e");
        cluster.clientAdd("x=1");
        cluster.tickOnce();
        cluster.tickOnce();
        assertThat("the minority failure blocks the commit",
            cluster.leader().orElseThrow().commitIndex(), is(1));
        cluster.start("d");
        cluster.stop(cluster.leader().orElseThrow().id());
        for (int i = 0; i < 10 && cluster.leader().isEmpty(); i++) {
            cluster.tickOnce();
        }
        assertThat("three nodes of five dont reelect", cluster.leader().isPresent(), is(true));
    }

    private static void runUntilLeader(RaftCluster cluster) {
        for (int i = 0; i < 10 && cluster.leader().isEmpty(); i++) {
            cluster.tickOnce();
        }
        assertThat("the cluster dont elect a leader", cluster.leader().isPresent(), is(true));
    }
}
