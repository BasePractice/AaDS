package ru.mifi.practice.vol14.cells;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ru.mifi.practice.vol14.life.BytesMatrix;
import ru.mifi.practice.vol14.life.GoL;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DisplayName("Фигуры игры «Жизнь» из лекции")
final class LifePatternsTest {
    @Test
    @DisplayName("Блок, улей и пожиратель остаются неподвижными")
    void preservesStillLifes() {
        for (String name : new String[]{"block", "beehive", "eater"}) {
            BytesMatrix initial = LifePatterns.scene(name, 96, 96);
            assertEquals(cells(initial), cells(advance(initial, 5)));
        }
    }

    @Test
    @DisplayName("Мигалка и пульсар имеют минимальные периоды 2 и 3")
    void verifiesOscillatorPeriods() {
        for (String name : new String[]{"blinker", "pulsar"}) {
            BytesMatrix initial = LifePatterns.scene(name, 96, 96);
            int period = "blinker".equals(name) ? 2 : 3;
            for (int tick = 1; tick < period; tick++) {
                assertNotEquals(cells(initial), cells(advance(initial, tick)));
            }
            assertEquals(cells(initial), cells(advance(initial, period)));
        }
    }

    @Test
    @DisplayName("Глайдер за четыре поколения сдвигается вниз-вправо")
    void verifiesGliderDisplacement() {
        BytesMatrix initial = LifePatterns.scene("glider", 96, 96);
        assertEquals(shifted(cells(initial), 1, 1), cells(advance(initial, 4)));
    }

    @Test
    @DisplayName("Лёгкий корабль за четыре поколения сдвигается на две клетки вправо")
    void verifiesSpaceshipDisplacement() {
        BytesMatrix initial = LifePatterns.scene("lwss", 96, 96);
        assertEquals(shifted(cells(initial), 0, 2), cells(advance(initial, 4)));
    }

    @Test
    @DisplayName("Ружьё добавляет пять клеток каждые тридцать поколений")
    void verifiesGunPopulation() {
        BytesMatrix initial = LifePatterns.scene("gosper-gun", 128, 128);
        assertEquals(36, cells(initial).size());
        assertEquals(41, cells(advance(initial, 30)).size());
        assertEquals(46, cells(advance(initial, 60)).size());
        assertEquals(51, cells(advance(initial, 90)).size());
    }

    @Test
    @DisplayName("Пожиратель после столкновения восстанавливается, глайдер исчезает")
    void absorbsGlider() {
        BytesMatrix initial = LifePatterns.scene("eater-glider", 96, 96);
        BytesMatrix target = BytesMatrix.defaults(96, 96);
        LifePatterns.place(target, "eater", 19, 19);
        assertEquals(12, cells(initial).size());
        assertEquals(cells(target), cells(advance(initial, 40)));
    }

    @Test
    @DisplayName("Глайдер пересекает край тора, а исходное поле не меняется")
    void wrapsGliderWithoutChangingInput() {
        BytesMatrix initial = BytesMatrix.defaults(8, 8);
        LifePatterns.place(initial, "glider", 5, 5);
        Set<LangtonAnt.Cell> before = cells(initial);
        Set<LangtonAnt.Cell> expected = new HashSet<>();
        for (LangtonAnt.Cell cell : before) {
            expected.add(new LangtonAnt.Cell((cell.row() + 1) % 8, (cell.col() + 1) % 8));
        }
        assertEquals(expected, cells(advance(initial, 4)));
        assertEquals(before, cells(initial));
    }

    @Test
    @DisplayName("Неизвестная фигура и размещение за границей отвергаются")
    void rejectsInvalidPlacement() {
        BytesMatrix field = BytesMatrix.defaults(4, 4);
        assertThrows(IllegalArgumentException.class, () -> LifePatterns.pattern("unknown"));
        assertThrows(IllegalArgumentException.class, () -> LifePatterns.place(field, "block", -1, 0));
        assertThrows(IllegalArgumentException.class, () -> LifePatterns.place(field, "block", 3, 3));
        assertThrows(IllegalArgumentException.class, () -> LifePatterns.place(field, "block", Integer.MAX_VALUE, 0));
        assertThrows(IllegalArgumentException.class, () -> LifePatterns.scene("block", 0, 0));
    }

    private static BytesMatrix advance(BytesMatrix initial, int steps) {
        BytesMatrix[] snapshot = {initial};
        GoL game = new GoL(initial);
        for (int tick = 0; tick < steps; tick++) {
            game.tick((number, matrix) -> snapshot[0] = matrix);
        }
        return snapshot[0];
    }

    private static Set<LangtonAnt.Cell> cells(BytesMatrix field) {
        Set<LangtonAnt.Cell> result = new HashSet<>();
        for (int row = 0; row < field.rows(); row++) {
            for (int col = 0; col < field.cols(); col++) {
                if (field.get(row, col) == 1) {
                    result.add(new LangtonAnt.Cell(row, col));
                }
            }
        }
        return result;
    }

    private static Set<LangtonAnt.Cell> shifted(Set<LangtonAnt.Cell> initial, int row, int col) {
        Set<LangtonAnt.Cell> result = new HashSet<>();
        for (LangtonAnt.Cell cell : initial) {
            result.add(new LangtonAnt.Cell(cell.row() + row, cell.col() + col));
        }
        return result;
    }
}
