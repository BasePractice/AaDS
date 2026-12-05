package ru.mifi.practice.vol14.cells;

import ru.mifi.practice.vol14.life.BytesMatrix;
import ru.mifi.practice.vol14.life.GoL;

import java.io.PrintStream;
import java.util.Comparator;

/** Детерминированные кадры для лекции: вывод можно перенаправить в текстовый файл. */
public final class CellsDemo {
    private CellsDemo() { }

    public static void main(String[] args) {
        run(args, System.out);
    }

    public static void run(String[] args, PrintStream out) {
        if (args.length == 0) {
            throw new IllegalArgumentException("Команды: rule <0..255> <ширина> <шаги>; "
                + "life <фигура> <шаги> [строки столбцы]; parity tromino <шаги>; ant <шаги>");
        }
        switch (args[0]) {
            case "rule" -> rule(args, out);
            case "life" -> life(args, out);
            case "parity" -> parity(args, out);
            case "ant" -> ant(args, out);
            default -> throw new IllegalArgumentException("Неизвестная команда: " + args[0]);
        }
    }

    private static void rule(String[] args, PrintStream out) {
        arity(args, 4, 4);
        int number = integer(args[1], 0, 255);
        int width = integer(args[2], 1, 1024);
        int steps = integer(args[3], 0, 10000);
        ElementaryAutomaton automaton = ElementaryAutomaton.single(number, width);
        out.println("RULE " + number + " BOUNDARY ring WIDTH " + width);
        for (int tick = 0; tick <= steps; tick++) {
            out.println("FRAME " + tick);
            out.println(automaton.state());
            if (tick < steps) {
                automaton.step();
            }
        }
    }

    private static void life(String[] args, PrintStream out) {
        arity(args, 3, 5);
        if (args.length == 4) {
            throw new IllegalArgumentException("Размер поля задаётся парой: строки столбцы");
        }
        int steps = integer(args[2], 0, 1000);
        int rows = args.length == 5 ? integer(args[3], 32, 512) : 96;
        int cols = args.length == 5 ? integer(args[4], 64, 512) : 96;
        BytesMatrix initial = LifePatterns.scene(args[1], rows, cols);
        out.println("LIFE " + args[1] + " BOUNDARY torus ROWS " + rows + " COLS " + cols);
        printFrame(out, 0, initial);
        GoL game = new GoL(initial);
        for (int tick = 0; tick < steps; tick++) {
            game.tick((number, matrix) -> printFrame(out, number, matrix));
        }
    }

    private static void parity(String[] args, PrintStream out) {
        arity(args, 3, 3);
        if (!"tromino".equals(args[1])) {
            throw new IllegalArgumentException("Для parity используется фигура tromino");
        }
        int steps = integer(args[2], 0, 1000);
        ParityAutomaton automaton = new ParityAutomaton(LifePatterns.scene("tromino", 96, 96));
        out.println("PARITY tromino BOUNDARY torus ROWS 96 COLS 96");
        for (int tick = 0; tick <= steps; tick++) {
            printFrame(out, tick, automaton.snapshot());
            if (tick < steps) {
                automaton.step();
            }
        }
    }

    private static void ant(String[] args, PrintStream out) {
        arity(args, 2, 2);
        int steps = integer(args[1], 0, 1000000);
        LangtonAnt automaton = new LangtonAnt();
        for (int tick = 0; tick < steps; tick++) {
            automaton.step();
        }
        out.println("ANT BOUNDARY unbounded DIRECTION 0=up,1=right,2=down,3=left");
        out.println("FRAME " + steps);
        out.println("POSITION " + automaton.row() + " " + automaton.col() + " " + automaton.direction());
        automaton.blackCells().stream().sorted(Comparator.comparingInt(LangtonAnt.Cell::row)
            .thenComparingInt(LangtonAnt.Cell::col)).forEach(cell -> out.println("BLACK " + cell.row() + " " + cell.col()));
    }

    private static void printFrame(PrintStream out, int tick, BytesMatrix matrix) {
        out.println("FRAME " + tick);
        for (int row = 0; row < matrix.rows(); row++) {
            StringBuilder line = new StringBuilder(matrix.cols());
            for (int col = 0; col < matrix.cols(); col++) {
                line.append(matrix.get(row, col));
            }
            out.println(line);
        }
    }

    private static int integer(String value, int minimum, int maximum) {
        int parsed = Integer.parseInt(value);
        if (parsed < minimum || parsed > maximum) {
            throw new IllegalArgumentException("Число должно быть от " + minimum + " до " + maximum + ": " + value);
        }
        return parsed;
    }

    private static void arity(String[] args, int minimum, int maximum) {
        if (args.length < minimum || args.length > maximum) {
            throw new IllegalArgumentException("Неверное число аргументов команды " + args[0]);
        }
    }
}
