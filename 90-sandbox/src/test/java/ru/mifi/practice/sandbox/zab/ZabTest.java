package ru.mifi.practice.sandbox.zab;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import ru.mifi.practice.commons.Counter;
import ru.mifi.practice.sandbox.zab.Zab.Entry;
import ru.mifi.practice.sandbox.zab.Zab.Zxid;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.is;

/**
 * Инварианты ZAB: строгое порядка zxid в журнале, одинаковый committed-префикс у всех
 * узлов, выравнивание отставшего узла фазой sync, рост эпохи при смене лидера.
 */
@DisplayName("ZAB: атомарный широковещательный журнал")
final class ZabTest {

    @DisplayName("Записи получают последовательные zxid в пределах эпохи")
    @Test
    @Timeout(1)
    void assignsSequentialZxidsWithinEpoch() {
        Zab zab = new Zab(4, Counter.create());
        zab.discover();
        assertThat(zab.epoch(), is(1L));
        assertThat(zab.propose("a"), is(new Zxid(1, 1)));
        assertThat(zab.propose("b"), is(new Zxid(1, 2)));
        assertThat(zab.propose("c"), is(new Zxid(1, 3)));
        assertThat("журнал узла 2 должен держать порядок zxid",
            zab.history(2).stream().map(Entry::zxid).toList(),
            is(zab.history(1).stream().map(Entry::zxid).toList()));
    }

    @DisplayName("Committed-префикс одинаков у всех узлов кворума")
    @Test
    @Timeout(1)
    void committedPrefixIsTheSameAcrossQuorum() {
        Zab zab = new Zab(4, Counter.create());
        zab.discover();
        zab.sync();
        zab.propose("a");
        zab.propose("b");
        for (int id = 1; id <= 4; id++) {
            assertThat("у узла " + id + " не коммитится запись a",
                zab.committed(id).size(), is(2));
        }
        assertThat("zxid не растёт по порядку в committed узла 3",
            zab.committed(3).get(0).zxid().compareTo(zab.committed(3).get(1).zxid()) < 0,
            is(true));
    }

    @DisplayName("Кворум ACK коммитит, а отставший узел догоняется в sync")
    @Test
    @Timeout(1)
    void laggingPeerCatchesUpInSyncPhase() {
        Zab zab = new Zab(4, Counter.create());
        zab.discover();
        zab.sync();
        zab.propose("a");
        zab.propose("b");
        zab.fail(4);
        zab.propose("c");
        zab.propose("d");
        assertThat("отказавший узел не должен коммитить новые записи",
            zab.committed(4).size(), is(2));
        zab.fail(1);
        zab.recover(4);
        zab.discover();
        zab.sync();
        assertThat("после sync узел 4 должен догнать журнал",
            zab.committed(4).size(), is(4));
        assertThat("после sync committed узла 4 должен совпасть с committed узла 2",
            zab.committed(4), is(zab.committed(2)));
    }

    @DisplayName("Смена лидера поднимает эпоху и продолжает нумерацию с нуля")
    @Test
    @Timeout(1)
    void leaderChangeRaisesEpochAndRestartsCounter() {
        Zab zab = new Zab(4, Counter.create());
        zab.discover();
        zab.sync();
        zab.propose("a");
        zab.propose("b");
        zab.fail(1);
        zab.discover();
        assertThat("эпоха должна вырасти до 2", zab.epoch(), is(2L));
        assertThat(zab.propose("c"), is(new Zxid(2, 1)));
        assertThat("новый лидер должен продолжить, а не перезаписать журнал",
            zab.committed(2).size(), is(3));
    }

    @DisplayName("Кворум собирается из живых: без кворума записи висят")
    @Test
    @Timeout(1)
    void withoutQuorumNothingCommits() {
        Zab zab = new Zab(3, Counter.create());
        zab.discover();
        zab.sync();
        zab.fail(2);
        zab.fail(3);
        zab.propose("одиноко");
        assertThat("без кворума commit не должен проходить",
            zab.committed(1).size(), is(0));
        assertThat("запись должна остаться в журнале как ожидающая",
            zab.history(1).size(), is(1));
        assertThat("события должны сказать про не собранный кворум",
            String.join("; ", zab.events()), containsString("кворум"));
    }

    @DisplayName("Сообщения считаются: propose и ack двигают счётчик")
    @Test
    @Timeout(1)
    void countsMessages() {
        Counter counter = Counter.create();
        Zab zab = new Zab(3, counter);
        zab.discover();
        zab.sync();
        int before = counter.count();
        zab.propose("a");
        assertThat("propose, ACK и COMMIT должны считаться", counter.count(), greaterThan(before));
    }
}
