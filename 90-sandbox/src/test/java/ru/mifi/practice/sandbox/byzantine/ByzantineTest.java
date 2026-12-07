package ru.mifi.practice.sandbox.byzantine;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import ru.mifi.practice.commons.Counter;
import ru.mifi.practice.sandbox.byzantine.Byzantine.Order;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasEntry;
import static org.hamcrest.Matchers.is;

/**
 * Инварианты задачи византийских генералов: IC1/IC2 при честном командующем,
 * сходимость OM(m) при 3m+1 генералах и m предателях, раскол на 3 генералах
 * с 1 предателем и ограниченность знания честных лейтенантов.
 */
@DisplayName("Византийские генералы: алгоритм OM(m) Лампорта")
final class ByzantineTest {

    @DisplayName("OM(0) при честных генералах: приказ доходит и исполняется")
    @Test
    @Timeout(1)
    void honestOmZeroDeliversOrder() {
        Counter counter = Counter.create();
        Byzantine byzantine = new Byzantine(4, Set.of(), counter);
        Map<Integer, Order> decisions = byzantine.oralMessages(0, Order.ATTACK);
        assertThat("все лейтенанты должны решить атаковать", decisions,
            is(Map.of(2, Order.ATTACK, 3, Order.ATTACK, 4, Order.ATTACK)));
        assertThat("IC1: лейтенанты согласны", byzantine.agreed(decisions), is(true));
        assertThat("OM(0) на 4 генералах — 3 сообщения", counter.count(), is(3));
    }

    @DisplayName("OM(1) с предателем-лейтенантом: IC1 и IC2 держатся при 4 генералах")
    @Test
    @Timeout(1)
    void omOneToleratesTraitorLieutenant() {
        Counter counter = Counter.create();
        Byzantine byzantine = new Byzantine(4, Set.of(3), counter);
        Map<Integer, Order> decisions = byzantine.oralMessages(1, Order.ATTACK);
        assertThat("честные лейтенанты должны решить атаковать", decisions,
            is(Map.of(2, Order.ATTACK, 4, Order.ATTACK)));
        assertThat("IC1: честные лейтенанты согласны", byzantine.agreed(decisions), is(true));
        decisions.forEach((id, decision) -> assertThat(
            "IC2: лейтенант " + id + " должен исполнить приказ честного командующего",
            decision, is(Order.ATTACK)));
        assertThat("ложные приказы предателя должны быть видны в событиях",
            String.join("; ", byzantine.events()), containsString("ложь"));
        assertThat("OM(1) на 4 генералах — 9 сообщений", counter.count(), is(9));
    }

    @DisplayName("OM(1) с предателем-командующим: честные лейтенанты сходятся")
    @Test
    @Timeout(1)
    void omOneAgreesUnderTraitorCommander() {
        Counter counter = Counter.create();
        Byzantine byzantine = new Byzantine(4, Set.of(1), counter);
        Map<Integer, Order> decisions = byzantine.oralMessages(1, Order.ATTACK);
        assertThat("командующий должен быть предателем", byzantine.traitorCommander(), is(true));
        assertThat("IC1: честные лейтенанты сходятся даже при предателе-командующем",
            byzantine.agreed(decisions), is(true));
        assertThat("сошлись на отступлении: ложь командующего перевешивает приказ",
            decisions, is(Map.of(2, Order.RETREAT, 3, Order.RETREAT, 4, Order.RETREAT)));
        assertThat("OM(1) на 4 генералах — 9 сообщений", counter.count(), is(9));
    }

    @DisplayName("OM(2) с двумя предателями: сходимость при 7 генералах")
    @Test
    @Timeout(1)
    void omTwoToleratesTwoTraitors() {
        Counter counter = Counter.create();
        Byzantine byzantine = new Byzantine(7, Set.of(3, 6), counter);
        Map<Integer, Order> decisions = byzantine.oralMessages(2, Order.ATTACK);
        assertThat("лейтенантов 6, из них честных 4", decisions.size(), is(4));
        assertThat("IC1: честные лейтенанты согласны", byzantine.agreed(decisions), is(true));
        decisions.forEach((id, decision) -> assertThat(
            "лейтенант " + id + " должен исполнить приказ честного командующего",
            decision, is(Order.ATTACK)));
        assertThat("OM(2) на 7 генералах — 156 сообщений", counter.count(), is(156));
    }

    @DisplayName("Граница 3m+1: 3 генерала и предатель-командующий дают раскол")
    @Test
    @Timeout(1)
    void threeGeneralsSplitUnderTraitorCommander() {
        Counter counter = Counter.create();
        Byzantine byzantine = new Byzantine(3, Set.of(1), counter);
        Map<Integer, Order> decisions = byzantine.oralMessages(0, Order.ATTACK);
        assertThat("IC1 нарушен: лейтенанты решили по-разному", byzantine.agreed(decisions), is(false));
        assertThat(decisions, hasEntry(2, Order.RETREAT));
        assertThat(decisions, hasEntry(3, Order.ATTACK));
        assertThat("OM(0) на 3 генералах — 2 сообщения", counter.count(), is(2));
    }

    @DisplayName("Граница 3m+1: OM(1) на 3 генералах не спасает честного лейтенанта")
    @Test
    @Timeout(1)
    void threeGeneralsOmOneViolatesOrder() {
        Counter counter = Counter.create();
        Byzantine byzantine = new Byzantine(3, Set.of(3), counter);
        Map<Integer, Order> decisions = byzantine.oralMessages(1, Order.ATTACK);
        assertThat("IC2 нарушен: единственный честный лейтенант решил не приказ, а ничью голосов",
            decisions, is(Map.of(2, Order.RETREAT)));
        assertThat("OM(1) на 3 генералах — 4 сообщения", counter.count(), is(4));
    }

    @DisplayName("Честные не видят лишнего: ровно по одному голосу от каждого генерала")
    @Test
    @Timeout(1)
    void honestLieutenantsHearExactlyOneVotePerGeneral() {
        Counter counter = Counter.create();
        Byzantine byzantine = new Byzantine(4, Set.of(3), counter);
        byzantine.oralMessages(1, Order.ATTACK);
        for (int id = 2; id <= 4; id++) {
            assertThat("лейтенант " + id + " должен услышать ровно n-1 голосов",
                byzantine.votes(id).size(), is(3));
        }
        assertThat("от командующего — настоящий приказ", byzantine.votes(2), hasEntry(1, Order.ATTACK));
        assertThat("от честного лейтенанта 4 — настоящий приказ", byzantine.votes(2), hasEntry(4, Order.ATTACK));
        assertThat("от предателя 3 — ложь", byzantine.votes(2), hasEntry(3, Order.RETREAT));
    }

    @DisplayName("Сценарий воспроизводим: два прогона дают одинаковые события и числа")
    @Test
    @Timeout(1)
    void scenarioIsDeterministic() {
        Counter first = Counter.create();
        Counter second = Counter.create();
        Byzantine one = new Byzantine(4, Set.of(3), first);
        Byzantine another = new Byzantine(4, Set.of(3), second);
        Map<Integer, Order> firstDecisions = one.oralMessages(1, Order.ATTACK);
        Map<Integer, Order> secondDecisions = another.oralMessages(1, Order.ATTACK);
        List<String> firstEvents = one.events();
        List<String> secondEvents = another.events();
        assertThat("решения должны совпадать", firstDecisions, is(secondDecisions));
        assertThat("события должны совпадать слово в слово", firstEvents, is(secondEvents));
        assertThat("счётчики должны совпадать", first.count(), is(second.count()));
    }
}
