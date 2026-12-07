package ru.mifi.practice.sandbox.gossip;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import ru.mifi.practice.commons.Counter;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;

/**
 * Инварианты Gossip: сходимость к согласованному состоянию без лидера,
 * детерминизм по зерну генератора, вероятностный характер числа раундов.
 */
@DisplayName("Gossip: эпидемическое распространение без лидера")
final class GossipTest {

    @DisplayName("Push-обмен сходится: все узлы знают все значения")
    @Test
    @Timeout(1)
    void pushConvergesToTheSameValues() {
        Gossip gossip = new Gossip(10, Gossip.Mode.PUSH, 1L, Counter.create());
        gossip.infect(0, "alpha");
        gossip.infect(5, "beta");
        run(gossip);
        assertThat("узел 3 не узнал все значения", gossip.valuesOf(3).size(), is(2));
        assertThat("узел 9 не узнал все значения", gossip.valuesOf(9).size(), is(2));
        assertThat("gossip не сошёлся", gossip.converged(), is(true));
    }

    @DisplayName("Push-pull сходится и не медленнее push на том же зерне")
    @Test
    @Timeout(1)
    void pushPullConvergesNoSlower() {
        Gossip push = new Gossip(10, Gossip.Mode.PUSH, 7L, Counter.create());
        push.infect(0, "alpha");
        push.infect(5, "beta");
        run(push);
        Gossip both = new Gossip(10, Gossip.Mode.PUSH_PULL, 7L, Counter.create());
        both.infect(0, "alpha");
        both.infect(5, "beta");
        run(both);
        assertThat("push-pull не сошёлся", both.converged(), is(true));
        assertThat("push-pull раундов не меньше push",
            both.rounds() <= push.rounds(), is(true));
    }

    @DisplayName("Одно зерно — один и тот же сценарий")
    @Test
    @Timeout(1)
    void sameSeedGivesTheSameRounds() {
        int first = rounds(42L);
        int second = rounds(42L);
        assertThat("одинаковое зерно дало разное число раундов", first, is(second));
    }

    @DisplayName("Разные зерна дают разное число раундов: сходимость вероятностная")
    @Test
    @Timeout(1)
    void differentSeedsMayDiffer() {
        boolean differ = false;
        int reference = rounds(1L);
        for (long seed = 2L; seed <= 20L && !differ; seed++) {
            differ = rounds(seed) != reference;
        }
        assertThat("на 20 зернах число раундов ни разу не изменилось", differ, is(true));
    }

    @DisplayName("Push-pull шлёт вдвое больше сообщений на тех же узлах")
    @Test
    @Timeout(1)
    void pushPullSendsTwoMessagesPerExchange() {
        Counter push = Counter.create();
        Counter pull = Counter.create();
        Gossip one = new Gossip(4, Gossip.Mode.PUSH, 5L, push);
        one.infect(0, "alpha");
        one.round();
        Gossip two = new Gossip(4, Gossip.Mode.PUSH_PULL, 5L, pull);
        two.infect(0, "alpha");
        two.round();
        assertThat("push-pull шлёт по два сообщения на каждый обмен",
            pull.count(), is(2 * push.count()));
        assertThat("за раунд хоть что-то отправилось", push.count() > 0, is(true));
    }

    private static int rounds(long seed) {
        Gossip gossip = new Gossip(10, Gossip.Mode.PUSH, seed, Counter.create());
        gossip.infect(0, "alpha");
        gossip.infect(5, "beta");
        return run(gossip);
    }

    private static int run(Gossip gossip) {
        int guard = 0;
        while (!gossip.converged() && guard++ < 100) {
            gossip.round();
        }
        assertThat("gossip не сошёлся за разумное число раундов", gossip.converged(), is(true));
        return gossip.rounds();
    }
}
