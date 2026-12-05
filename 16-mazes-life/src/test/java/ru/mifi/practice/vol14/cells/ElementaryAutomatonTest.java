package ru.mifi.practice.vol14.cells;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DisplayName("Элементарные автоматы")
final class ElementaryAutomatonTest {
    @Test
    @DisplayName("Правила 30, 90 и 110 имеют таблицы из лекции")
    void usesLectureTruthTables() {
        for (String entry : List.of("30:00011110", "90:01011010", "110:01101110")) {
            String[] parts = entry.split(":");
            ElementaryAutomaton automaton = new ElementaryAutomaton(Integer.parseInt(parts[0]), "0");
            StringBuilder table = new StringBuilder();
            for (int neighborhood = 7; neighborhood >= 0; neighborhood--) {
                table.append(automaton.transition(neighborhood));
            }
            assertEquals(parts[1], table.toString());
        }
    }

    @Test
    @DisplayName("Первые поколения правила 90 рассчитаны синхронно")
    void producesSierpinskiRows() {
        ElementaryAutomaton automaton = ElementaryAutomaton.single(90, 9);
        for (String expected : List.of("000010000", "000101000", "001000100", "010101010", "100000001")) {
            assertEquals(expected, automaton.state());
            automaton.step();
        }
    }

    @Test
    @DisplayName("Правила 0 и 255 гасят и заполняют поле")
    void handlesConstantRules() {
        ElementaryAutomaton empty = new ElementaryAutomaton(0, "10101");
        ElementaryAutomaton full = new ElementaryAutomaton(255, "10101");
        empty.step();
        full.step();
        assertEquals("00000", empty.state());
        assertEquals("11111", full.state());
    }

    @Test
    @DisplayName("Правило сдвига переносит последний бит через край кольца")
    void wrapsTheRing() {
        ElementaryAutomaton automaton = new ElementaryAutomaton(170, "10000");
        automaton.step();
        assertEquals("00001", automaton.state());
        ElementaryAutomaton one = new ElementaryAutomaton(90, "1");
        one.step();
        assertEquals("0", one.state());
    }

    @Test
    @DisplayName("Некорректные правила и состояния отвергаются")
    void rejectsInvalidModels() {
        assertThrows(IllegalArgumentException.class, () -> new ElementaryAutomaton(-1, "0"));
        assertThrows(IllegalArgumentException.class, () -> new ElementaryAutomaton(256, "0"));
        assertThrows(IllegalArgumentException.class, () -> new ElementaryAutomaton(90, ""));
        assertThrows(IllegalArgumentException.class, () -> new ElementaryAutomaton(90, "012"));
        assertThrows(IllegalArgumentException.class, () -> new ElementaryAutomaton(90, null));
        assertThrows(IllegalArgumentException.class, () -> ElementaryAutomaton.single(90, 0));
        assertThrows(IllegalArgumentException.class, () -> ElementaryAutomaton.single(90, 3).transition(8));
    }
}
