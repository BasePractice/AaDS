package ru.mifi.practice.vol14.cells;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ru.mifi.practice.vol14.life.BytesMatrix;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DisplayName("Правило чётности Фредкина")
final class ParityAutomatonTest {
    @Test
    @DisplayName("Одна клетка даёт крест без центральной клетки")
    void reproducesTheFourNeighbors() {
        BytesMatrix initial = BytesMatrix.defaults(7, 7);
        initial.set(3, 3, (byte) 1);
        ParityAutomaton automaton = new ParityAutomaton(initial);
        automaton.step();
        assertEquals(Set.of("2,3", "3,2", "3,4", "4,3"), cells(automaton.snapshot()));
        assertEquals(Set.of("3,3"), cells(initial));
    }

    @Test
    @DisplayName("Через четыре шага тримино даёт четыре непересекающиеся копии")
    void reproducesTrominoAtPowerOfTwo() {
        BytesMatrix initial = BytesMatrix.defaults(20, 20);
        LifePatterns.place(initial, "tromino", 8, 8);
        ParityAutomaton automaton = new ParityAutomaton(initial);
        for (int tick = 0; tick < 4; tick++) {
            automaton.step();
        }
        BytesMatrix expected = BytesMatrix.defaults(20, 20);
        LifePatterns.place(expected, "tromino", 4, 8);
        LifePatterns.place(expected, "tromino", 12, 8);
        LifePatterns.place(expected, "tromino", 8, 4);
        LifePatterns.place(expected, "tromino", 8, 12);
        assertEquals(cells(expected), cells(automaton.snapshot()));
    }

    @Test
    @DisplayName("Соседи за краем берутся с противоположного края тора")
    void wrapsTheNeighborhood() {
        BytesMatrix initial = BytesMatrix.defaults(5, 5);
        initial.set(0, 0, (byte) 1);
        ParityAutomaton automaton = new ParityAutomaton(initial);
        automaton.step();
        assertEquals(Set.of("0,1", "1,0", "0,4", "4,0"), cells(automaton.snapshot()));
        BytesMatrix snapshot = automaton.snapshot();
        snapshot.set(0, 1, (byte) 0);
        assertEquals(4, cells(automaton.snapshot()).size());
    }

    @Test
    @DisplayName("Пустые размеры и недвоичное состояние отвергаются")
    void rejectsInvalidField() {
        assertThrows(IllegalArgumentException.class, () -> new ParityAutomaton(BytesMatrix.defaults(0, 4)));
        BytesMatrix invalid = BytesMatrix.defaults(4, 4);
        invalid.set(1, 1, (byte) 2);
        assertThrows(IllegalArgumentException.class, () -> new ParityAutomaton(invalid));
    }

    private static Set<String> cells(BytesMatrix field) {
        Set<String> result = new HashSet<>();
        for (int row = 0; row < field.rows(); row++) {
            for (int col = 0; col < field.cols(); col++) {
                if (field.get(row, col) == 1) {
                    result.add(row + "," + col);
                }
            }
        }
        return result;
    }
}
