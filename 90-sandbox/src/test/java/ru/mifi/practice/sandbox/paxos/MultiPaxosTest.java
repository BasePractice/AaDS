package ru.mifi.practice.sandbox.paxos;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import ru.mifi.practice.commons.Counter;
import ru.mifi.practice.sandbox.paxos.MultiPaxos.Ballot;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.is;

/**
 * Инварианты Multi-Paxos: согласованность журнала у learner’ов, монотонность
 * ballot’ов, восстановление принятого меньшинством значения после смены лидера.
 */
@DisplayName("Multi-Paxos: журнал последовательными ballot’ами")
final class MultiPaxosTest {

    @DisplayName("Один prepare, затем журнал растёт слотами без новых prepare")
    @Test
    @Timeout(1)
    void onePrepareCoversTheWholeJournal() {
        MultiPaxos paxos = new MultiPaxos(3, 2, Counter.create());
        assertThat(paxos.prepare(1), is(true));
        paxos.propose("первый");
        paxos.propose("второй");
        paxos.propose("третий");
        assertThat("журнал должен содержать три слота", paxos.journal().size(), is(3));
        assertThat("learner 1 не выучил журнал", paxos.learned(1), is(paxos.journal()));
        assertThat("learner 2 не выучил журнал", paxos.learned(2), is(paxos.journal()));
    }

    @DisplayName("Значение, принятое меньшинством, до-предлагается новым лидером")
    @Test
    @Timeout(1)
    void recoversValueAcceptedByMinority() {
        MultiPaxos paxos = new MultiPaxos(3, 2, Counter.create());
        paxos.prepare(1);
        paxos.propose("первый");
        paxos.propose("второй");
        assertThat("accept дошёл только до акцептора 1, слот не должен коммититься",
            paxos.propose("старое", 1), is(-1));
        assertThat(paxos.prepare(2), is(true));
        paxos.propose("новое");
        assertThat("слот 3 должен сохранить значение прошлого лидера",
            paxos.journal().get(3), is("старое"));
        assertThat("слот 4 должен получить новое значение",
            paxos.journal().get(4), is("новое"));
        assertThat("learner’ы должны сойтись в журнале",
            paxos.learned(1), is(paxos.journal()));
    }

    @DisplayName("Ballot’ы растут и обещания акцепторов не откатываются")
    @Test
    @Timeout(1)
    void promisedBallotsNeverRegress() {
        MultiPaxos paxos = new MultiPaxos(3, 2, Counter.create());
        paxos.prepare(1);
        Ballot afterFirst = paxos.promisedOf(2);
        paxos.prepare(2);
        Ballot afterSecond = paxos.promisedOf(2);
        assertThat("обещание акцептора не выросло",
            afterSecond.compareTo(afterFirst) > 0, is(true));
        paxos.prepare(1);
        assertThat("обещание акцептора откатилось",
            paxos.promisedOf(2).compareTo(afterSecond) > 0, is(true));
    }

    @DisplayName("Новый лидер не меняет уже принятые слоты")
    @Test
    @Timeout(1)
    void committedSlotsAreImmutable() {
        MultiPaxos paxos = new MultiPaxos(3, 2, Counter.create());
        paxos.prepare(1);
        paxos.propose("первый");
        paxos.propose("второй");
        paxos.prepare(2);
        paxos.propose("третий");
        assertThat("слот 1 изменился при смене лидера", paxos.journal().get(1), is("первый"));
        assertThat("слот 2 изменился при смене лидера", paxos.journal().get(2), is("второй"));
    }

    @DisplayName("Акцепторы журналируют принятые значения")
    @Test
    @Timeout(1)
    void acceptorsRecordAcceptedValues() {
        MultiPaxos paxos = new MultiPaxos(3, 1, Counter.create());
        paxos.prepare(1);
        paxos.propose("первый");
        assertThat("акцептор 1 не записал слот 1", paxos.accepted(1).get(1), is("первый"));
        assertThat("акцептор 3 не записал слот 1", paxos.accepted(3).get(1), is("первый"));
    }

    @DisplayName("Каждое предложение стоит сообщений: счётчик растёт")
    @Test
    @Timeout(1)
    void countsMessages() {
        Counter counter = Counter.create();
        MultiPaxos paxos = new MultiPaxos(3, 2, counter);
        paxos.prepare(1);
        int afterPrepare = counter.count();
        paxos.propose("первый");
        assertThat("accept и accepted должны считаться", counter.count(), greaterThan(afterPrepare));
    }
}
