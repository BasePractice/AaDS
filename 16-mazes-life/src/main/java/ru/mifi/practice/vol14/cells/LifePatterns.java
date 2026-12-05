package ru.mifi.practice.vol14.cells;

import ru.mifi.practice.vol14.life.BytesMatrix;

import java.util.List;

/** Начальные конфигурации лекции; строки направлены вниз, столбцы вправо. */
public final class LifePatterns {
    private LifePatterns() { }

    public static List<String> names() {
        return List.of("block", "beehive", "blinker", "pulsar", "glider", "lwss", "gosper-gun", "eater", "tromino");
    }

    public static List<String> pattern(String name) {
        return switch (name) {
            case "block" -> List.of("11", "11");
            case "beehive" -> List.of("0110", "1001", "0110");
            case "blinker" -> List.of("111");
            case "pulsar" -> List.of("0011100011100", "0000000000000", "1000010100001", "1000010100001",
                "1000010100001", "0011100011100", "0000000000000", "0011100011100", "1000010100001",
                "1000010100001", "1000010100001", "0000000000000", "0011100011100");
            case "glider" -> List.of("010", "001", "111");
            case "lwss" -> List.of("10010", "00001", "10001", "01111");
            case "eater" -> List.of("1100", "1010", "0010", "0011");
            case "tromino" -> List.of("11", "10");
            case "gosper-gun" -> List.of("000000000000000000000000100000000000", "000000000000000000000010100000000000",
                "000000000000110000001100000000000011", "000000000001000100001100000000000011",
                "110000000010000010001100000000000000", "110000000010001011000010100000000000",
                "000000000010000010000000100000000000", "000000000001000100000000000000000000",
                "000000000000110000000000000000000000");
            default -> throw new IllegalArgumentException("Неизвестная фигура: " + name + "; варианты: " + names());
        };
    }

    /** Размещает фигуру без заворачивания через край; прежние клетки сохраняются. */
    public static void place(BytesMatrix field, String name, int row, int col) {
        List<String> cells = pattern(name);
        if (row < 0 || col < 0 || row + (long) cells.size() > field.rows()
            || col + (long) cells.get(0).length() > field.cols()) {
            throw new IllegalArgumentException("Фигура не помещается в поле");
        }
        for (int y = 0; y < cells.size(); y++) {
            for (int x = 0; x < cells.get(y).length(); x++) {
                if (cells.get(y).charAt(x) == '1') {
                    field.set(row + y, col + x, (byte) 1);
                }
            }
        }
    }

    /** Сцена столкновения: глайдер идёт вниз-вправо к пожирателю. */
    public static BytesMatrix scene(String name, int rows, int cols) {
        if (rows < 32 || cols < 64) {
            throw new IllegalArgumentException("Для демонстраций нужны минимум 32 строки и 64 столбца");
        }
        BytesMatrix field = BytesMatrix.defaults(rows, cols);
        if ("eater-glider".equals(name)) {
            place(field, "glider", 12, 12);
            place(field, "eater", 19, 19);
        } else {
            place(field, name, 12, 12);
        }
        return field;
    }
}
