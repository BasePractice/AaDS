package ru.mifi.practice.vol14.cells;

import ru.mifi.practice.vol14.life.BytesMatrix;

/** Правило Фредкина: нечётное число четырёх соседей даёт живую клетку. */
public final class ParityAutomaton {
    private BytesMatrix matrix;

    public ParityAutomaton(BytesMatrix initial) {
        if (initial.rows() < 1 || initial.cols() < 1) {
            throw new IllegalArgumentException("Размеры поля должны быть положительными");
        }
        for (int row = 0; row < initial.rows(); row++) {
            for (int col = 0; col < initial.cols(); col++) {
                if (initial.get(row, col) != 0 && initial.get(row, col) != 1) {
                    throw new IllegalArgumentException("Состояние клетки должно быть 0 или 1");
                }
            }
        }
        matrix = initial.copy();
    }

    public BytesMatrix snapshot() {
        return matrix.copy();
    }

    public void step() {
        BytesMatrix next = BytesMatrix.defaults(matrix.rows(), matrix.cols());
        for (int row = 0; row < matrix.rows(); row++) {
            for (int col = 0; col < matrix.cols(); col++) {
                int neighbors = matrix.get(row - 1, col) + matrix.get(row + 1, col)
                    + matrix.get(row, col - 1) + matrix.get(row, col + 1);
                next.set(row, col, (byte) (neighbors % 2));
            }
        }
        matrix = next;
    }
}
