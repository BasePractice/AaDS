package ru.mifi.practice.voln.raft;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import ru.mifi.practice.commons.Counter;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;

/** Проверка выборов: единственный лидер на срок, победа большего срока, перевыборы после отказа. */
@DisplayName("Выборы Raft")
final class RaftElectionTest {

    @DisplayName("Стартовый кластер выбирает ровно одного лидера")
    @Test
    @Timeout(1)
    void electsExactlyOneLeaderOnStart() {
        RaftCluster cluster = RaftCluster.of(Counter.create(), 3, "a", "b", "c");
        for (int i = 0; i < 5 && cluster.leader().isEmpty(); i++) {
            cluster.tickOnce();
        }
        assertThat("the cluster dont elect a leader", cluster.leader().isPresent(), is(true));
        long leaders = cluster.nodes().stream()
            .filter(node -> node.role() == RaftNode.Role.LEADER)
            .count();
        assertThat("there is more than one leader", leaders, is(1L));
        assertThat("the leader dont advance the term", cluster.leader().get().term(), is(1));
    }

    @DisplayName("Отказ лидера приводит к перевыборам с большим сроком")
    @Test
    @Timeout(1)
    void reelectsWithHigherTermAfterLeaderCrash() {
        RaftCluster cluster = RaftCluster.of(Counter.create(), 3, "a", "b", "c");
        runUntilLeader(cluster);
        RaftNode.Default first = cluster.leader().orElseThrow();
        cluster.stop(first.id());
        for (int i = 0; i < 10 && cluster.leader().isEmpty(); i++) {
            cluster.tickOnce();
        }
        RaftNode.Default second = cluster.leader().orElseThrow();
        assertThat("the new leader dont win a higher term", second.term() > first.term(), is(true));
        assertThat("the crashed node is elected again", second.id().equals(first.id()), is(false));
    }

    @DisplayName("В каждый момент на срок не больше одного лидера")
    @Test
    @Timeout(1)
    void keepsAtMostOneLeaderPerTerm() {
        RaftCluster cluster = RaftCluster.of(Counter.create(), 3, "a", "b", "c");
        runUntilLeader(cluster);
        cluster.stop(cluster.leader().orElseThrow().id());
        for (int i = 0; i < 15; i++) {
            cluster.tickOnce();
            for (RaftNode.Default node : cluster.nodes()) {
                if (node.role() != RaftNode.Role.LEADER) {
                    continue;
                }
                for (RaftNode.Default other : cluster.nodes()) {
                    if (other == node) {
                        continue;
                    }
                    boolean sameTermLeader =
                        other.role() == RaftNode.Role.LEADER && other.term() == node.term();
                    assertThat("two leaders share term " + node.term(), sameTermLeader, is(false));
                }
            }
            if (i == 8 && cluster.leader().isPresent()) {
                cluster.stop(cluster.leader().orElseThrow().id());
            }
        }
    }

    @DisplayName("Изолированный лидер уступает большему сроку после сращивания")
    @Test
    @Timeout(1)
    void stepsDownOnHigherTermAfterHeal() {
        RaftCluster cluster = RaftCluster.of(Counter.create(), 3, "a", "b", "c");
        runUntilLeader(cluster);
        RaftNode.Default isolated = cluster.leader().orElseThrow();
        cluster.partition(java.util.Set.of(isolated.id()), java.util.Set.of("b", "c"));
        int majorityTerm = isolated.term();
        for (int i = 0; i < 10 && majorityTerm == isolated.term(); i++) {
            cluster.tickOnce();
            majorityTerm = Math.max(majorityTerm, cluster.leader().orElseThrow().term());
        }
        assertThat("the majority side dont elect a new leader",
            majorityTerm > isolated.term(), is(true));
        cluster.heal();
        cluster.tickOnce();
        final int winnerTerm = majorityTerm;
        assertThat("the isolated leader dont step down",
            isolated.role(), is(RaftNode.Role.FOLLOWER));
        assertThat("the isolated leader dont accept the higher term",
            isolated.term() >= winnerTerm, is(true));
    }

    @DisplayName("Нет лидера — клиентская запись отклонена")
    @Test
    @Timeout(1)
    void rejectsClientCommandWithoutLeader() {
        Counter counter = Counter.create();
        RaftCluster cluster = RaftCluster.of(counter, 5, "a", "b", "c", "d");
        assertThat("a leaderless cluster accepts a command", cluster.clientAdd("x=1"), is(false));
        assertThat("someone still leads the fresh cluster",
            cluster.leader().isPresent(), is(false));
        assertThat("the counter counts something without messages", counter.count(), is(0));
    }

    @DisplayName("Голос за срок отдаётся один раз")
    @Test
    @Timeout(1)
    void grantsOneVotePerTerm() {
        RaftNode.Default voter = new RaftNode.Default("v", 10);
        assertThat("the first vote is not granted",
            voter.grantVote(2, "one", 0, 0), is(true));
        assertThat("the second vote of the same term is granted",
            voter.grantVote(2, "two", 0, 0), is(false));
        assertThat("a higher term beats the promise",
            voter.grantVote(3, "three", 0, 0), is(true));
        assertThat("the stale term wins a vote",
            voter.grantVote(1, "one", 0, 0), is(false));
    }

    @DisplayName("Голос отдаётся только кандидату с не меньшим журналом")
    @Test
    @Timeout(1)
    void refusesVotesForStaleLogs() {
        RaftNode.Default voter = new RaftNode.Default("v", 10);
        voter.appendLocal("x=1");
        assertThat("a shorter log of the same term wins a vote",
            voter.grantVote(2, "one", 0, 0), is(false));
        assertThat("a longer log of the same term is refused",
            voter.grantVote(2, "one", 1, 0), is(true));
    }

    private static void runUntilLeader(RaftCluster cluster) {
        for (int i = 0; i < 10 && cluster.leader().isEmpty(); i++) {
            cluster.tickOnce();
        }
        assertThat("the cluster dont elect a leader", cluster.leader().isPresent(), is(true));
    }
}
