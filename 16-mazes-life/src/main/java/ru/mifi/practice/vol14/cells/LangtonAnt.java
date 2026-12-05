package ru.mifi.practice.vol14.cells;

import java.util.HashSet;
import java.util.Set;

/** Мобильный агент Лэнгтона на разрежённом поле без искусственного края. */
public final class LangtonAnt {
    private final Set<Cell> black = new HashSet<>();
    private int row;
    private int col;
    private int direction;

    /** Координаты: строка растёт вниз, столбец вправо; старт (0, 0), лицом вверх. */
    public LangtonAnt() {
        this(Set.of());
    }

    public LangtonAnt(Set<Cell> initialBlack) {
        black.addAll(Set.copyOf(initialBlack));
    }

    public int row() {
        return row;
    }

    public int col() {
        return col;
    }

    /** 0 — вверх, 1 — вправо, 2 — вниз, 3 — влево. */
    public int direction() {
        return direction;
    }

    public Set<Cell> blackCells() {
        return Set.copyOf(black);
    }

    public void step() {
        Cell current = new Cell(row, col);
        boolean wasBlack = black.contains(current);
        int nextDirection = Math.floorMod(direction + (wasBlack ? -1 : 1), 4);
        final int nextRow = Math.addExact(row, nextDirection == 0 ? -1 : nextDirection == 2 ? 1 : 0);
        final int nextCol = Math.addExact(col, nextDirection == 1 ? 1 : nextDirection == 3 ? -1 : 0);
        if (wasBlack) {
            black.remove(current);
        } else {
            black.add(current);
        }
        direction = nextDirection;
        row = nextRow;
        col = nextCol;
    }

    public record Cell(int row, int col) { }
}
