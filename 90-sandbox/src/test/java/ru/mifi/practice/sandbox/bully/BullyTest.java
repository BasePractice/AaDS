package ru.mifi.practice.sandbox.bully;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import ru.mifi.practice.commons.Counter;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.is;

/**
 * Инварианты Bully: единственность лидера, победа наибольшего живого ID,
 * поведение при отказе лидера и возврате старшего узла.
 */
@DisplayName("Bully: выбор лидера по наибольшему ID")
final class BullyTest {

    @DisplayName("На холодном старте побеждает наибольший ID")
    @Test
    @Timeout(1)
    void electsTheHighestIdFromColdStart() {
        Bully bully = new Bully(5, 2, 2, Counter.create());
        settle(bully);
        assertThat("лидером должен стать узел 5", bully.leader(), is(5));
        assertThat("после спокойных выборов система стабильна", bully.stable(), is(true));
    }

    @DisplayName("После отказа лидера побеждает наибольший из оставшихся")
    @Test
    @Timeout(1)
    void reelectsAfterLeaderFailure() {
        Bully bully = new Bully(5, 2, 2, Counter.create());
        settle(bully);
        bully.fail(5);
        settle(bully);
        assertThat("лидером должен стать узел 4", bully.leader(), is(4));
        bully.fail(4);
        settle(bully);
        assertThat("лидером должен стать узел 3", bully.leader(), is(3));
    }

    @DisplayName("Вернувшийся старший узел отбирает лидерство")
    @Test
    @Timeout(1)
    void recoveredHighestNodeTakesOver() {
        Bully bully = new Bully(5, 2, 2, Counter.create());
        settle(bully);
        bully.fail(5);
        settle(bully);
        assertThat(bully.leader(), is(4));
        bully.recover(5);
        settle(bully);
        assertThat("вернувшийся узел 5 снова лидер", bully.leader(), is(5));
    }

    @DisplayName("Лидер всегда один и это максимум живых ID")
    @Test
    @Timeout(1)
    void leaderIsUniqueAndMaximalAmongAlive() {
        Bully bully = new Bully(5, 2, 2, Counter.create());
        settle(bully);
        bully.fail(5);
        bully.fail(3);
        settle(bully);
        assertThat("при живых 1, 2, 4 лидер — 4", bully.leader(), is(4));
        int leaders = 0;
        for (int id = 1; id <= 5; id++) {
            if (bully.snapshot().contains(id + ":LEADER")) {
                leaders++;
            }
        }
        assertThat("живой лидер должен быть один", leaders, is(1));
    }

    @DisplayName("Выборы стоят сообщений: счётчик растёт при каждом отказе")
    @Test
    @Timeout(1)
    void countsMessagesPerElection() {
        Counter counter = Counter.create();
        Bully bully = new Bully(5, 2, 2, counter);
        settle(bully);
        int afterStart = counter.count();
        bully.fail(5);
        settle(bully);
        assertThat("после отказа лидера сообщения отправлялись", counter.count(), greaterThan(afterStart));
    }

    private static void settle(Bully bully) {
        int guard = 0;
        while (!bully.stable() && guard++ < 100) {
            bully.tick();
        }
        assertThat("выборы не сошлись за разумное число тиков", bully.stable(), is(true));
    }
}
