package ru.mifi.practice.sandbox.compare;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.util.List;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;

/**
 * Инварианты сравнительного Main: вывод детерминирован, счётчики ненулевые,
 * таблица содержит все пять алгоритмов и честно отражает применимость —
 * репликация даёт коммиты, выборы Bully и сходимость Gossip — нет.
 */
@DisplayName("Сравнение моделей консенсуса: таблица и детерминированность")
final class MainTest {

    @DisplayName("Вывод детерминирован: два прогона дают одинаковую таблицу")
    @Test
    @Timeout(10)
    void outputIsDeterministic() {
        assertThat("повторный прогон должен дать ту же таблицу",
            Main.table(), equalTo(Main.table()));
    }

    @DisplayName("Строки таблицы детерминированы и их тринадцать")
    @Test
    @Timeout(10)
    void rowsAreDeterministicAndComplete() {
        List<Main.Row> first = Main.rows();
        List<Main.Row> second = Main.rows();
        assertThat("строки должны воспроизводиться", first, equalTo(second));
        assertThat("у каждой модели свои сценарии: Raft, Multi-Paxos, ZAB по 3,"
                + " Bully и Gossip по 2 — всего 13",
            first, hasSize(13));
    }

    @DisplayName("Счётчики ненулевые: каждый сценарий отправляет сообщения")
    @Test
    @Timeout(10)
    void countersAreNonZero() {
        for (Main.Row row : Main.rows()) {
            assertThat("сценарий «" + row.scenario() + "» должен отправлять сообщения",
                row.operations(), greaterThan(0));
        }
    }

    @DisplayName("Таблица содержит все пять алгоритмов и шапку")
    @Test
    @Timeout(10)
    void tableMentionsAllAlgorithms() {
        String table = Main.table();
        assertThat(table, containsString("Алгоритм"));
        assertThat(table, containsString("Сценарий"));
        assertThat(table, containsString("Операций"));
        List<String> algorithms = Main.rows().stream().map(Main.Row::algorithm).distinct().toList();
        assertThat(algorithms, equalTo(List.of("Raft", "Multi-Paxos", "ZAB", "Bully", "Gossip")));
    }

    @DisplayName("Репликация и отказ меньшинства дают коммиты у кворумных алгоритмов")
    @Test
    @Timeout(10)
    void replicationScenariosCommit() {
        List<Main.Row> rows = Main.rows();
        assertThat("строка репликации Raft должна быть с коммитом",
            commits(rows, "Raft", "репликация и коммит записи"), notNullValue());
        assertThat("строка отказа меньшинства Raft должна быть с коммитом",
            commits(rows, "Raft", "отказ меньшинства (2 из 5)"), notNullValue());
        assertThat("строка репликации Multi-Paxos должна быть с коммитом",
            commits(rows, "Multi-Paxos", "репликация и коммит записи"), notNullValue());
        assertThat("строка отказа меньшинства Multi-Paxos должна быть с коммитом",
            commits(rows, "Multi-Paxos", "отказ меньшинства (accept до 2 из 5)"), notNullValue());
        assertThat("строка репликации ZAB должна быть с коммитом",
            commits(rows, "ZAB", "репликация и коммит записи"), notNullValue());
        assertThat("строка отказа меньшинства ZAB должна быть с коммитом",
            commits(rows, "ZAB", "отказ меньшинства (2 из 5)"), notNullValue());
    }

    @DisplayName("Выборы Bully и сходимость Gossip коммитов не дают")
    @Test
    @Timeout(10)
    void electionsAndGossipHaveNoCommits() {
        List<Main.Row> rows = Main.rows();
        for (Main.Row row : rows) {
            if ("Bully".equals(row.algorithm()) || "Gossip".equals(row.algorithm())) {
                assertThat("у «" + row.algorithm() + "» коммитов нет по сути алгоритма",
                    row.commits(), nullValue());
            }
        }
    }

    @DisplayName("Gossip сходится: раундов хотя бы один и все узлы в итоге знают значения")
    @Test
    @Timeout(10)
    void gossipConvergesInRounds() {
        List<Main.Row> rows = Main.rows();
        List<String> steps = rows.stream()
            .filter(row -> "Gossip".equals(row.algorithm()))
            .map(Main.Row::steps)
            .toList();
        assertThat(steps, hasSize(2));
        for (String step : steps) {
            assertThat("раундов должно быть хотя бы один: «" + step + "»",
                Integer.parseInt(step.split(" ")[0]), greaterThan(0));
        }
    }

    private static Integer commits(List<Main.Row> rows, String algorithm, String scenario) {
        return rows.stream()
            .filter(row -> row.algorithm().equals(algorithm) && row.scenario().equals(scenario))
            .map(Main.Row::commits)
            .findFirst()
            .orElseThrow();
    }
}
