package ru.mifi.practice.vol14.cells;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DisplayName("Муравей Лэнгтона")
final class LangtonAntTest {
    @Test
    @DisplayName("Первые четыре шага обходят квадрат и перекрашивают клетки")
    void visitsTheFirstSquare() {
        LangtonAnt ant = new LangtonAnt();
        int[][] expected = {{0, 1, 1}, {1, 1, 2}, {1, 0, 3}, {0, 0, 0}, {0, -1, 3}};
        for (int[] position : expected) {
            ant.step();
            assertEquals(position[0], ant.row());
            assertEquals(position[1], ant.col());
            assertEquals(position[2], ant.direction());
        }
        assertEquals(Set.of(new LangtonAnt.Cell(0, 1), new LangtonAnt.Cell(1, 1), new LangtonAnt.Cell(1, 0)), ant.blackCells());
    }

    @Test
    @DisplayName("На чёрной клетке поворачивает налево и стирает её")
    void turnsLeftOnBlack() {
        LangtonAnt ant = new LangtonAnt(Set.of(new LangtonAnt.Cell(0, 0)));
        ant.step();
        assertEquals(0, ant.row());
        assertEquals(-1, ant.col());
        assertEquals(3, ant.direction());
        assertEquals(Set.of(), ant.blackCells());
    }

    @Test
    @DisplayName("Снимок не позволяет изменить состояние муравья")
    void protectsSnapshots() {
        LangtonAnt ant = new LangtonAnt();
        ant.step();
        Set<LangtonAnt.Cell> snapshot = ant.blackCells();
        assertThrows(UnsupportedOperationException.class, snapshot::clear);
        ant.step();
        assertEquals(1, snapshot.size());
    }

    @Test
    @DisplayName("На пустом поле шоссе повторяет сдвиг за 104 шага после 11000")
    void observesHighwayOnEmptyField() {
        LangtonAnt ant = new LangtonAnt();
        for (int step = 0; step < 11000; step++) {
            ant.step();
        }
        int row = ant.row();
        int col = ant.col();
        int direction = ant.direction();
        for (int cycle = 1; cycle <= 5; cycle++) {
            for (int step = 0; step < 104; step++) {
                ant.step();
            }
            assertEquals(row + 2 * cycle, ant.row());
            assertEquals(col - 2 * cycle, ant.col());
            assertEquals(direction, ant.direction());
        }
    }
}
