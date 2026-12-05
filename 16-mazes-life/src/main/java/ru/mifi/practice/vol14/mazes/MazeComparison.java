package ru.mifi.practice.vol14.mazes;

import ru.mifi.practice.commons.Counter;
import ru.mifi.practice.vol14.mazes.implementation.finder.AStarFinder;
import ru.mifi.practice.vol14.mazes.implementation.finder.BidirectionalBfsFinder;
import ru.mifi.practice.vol14.mazes.implementation.finder.DfsFinder;
import ru.mifi.practice.vol14.mazes.implementation.finder.NodeFinder;
import ru.mifi.practice.vol14.mazes.implementation.generator.KruskalGenerator;
import ru.mifi.practice.vol14.mazes.implementation.generator.NodeGenerator;
import ru.mifi.practice.vol14.mazes.implementation.generator.PrimGenerator;
import ru.mifi.practice.vol14.mazes.implementation.generator.RecursiveDivisionGenerator;

import java.awt.Color;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Воспроизводимое сравнение логических шагов генерации и поиска без записи файлов. */
public final class MazeComparison {
    private MazeComparison() {
    }

    public enum Generation {
        DFS, PRIM, KRUSKAL, DIVISION;

        Maze.Generator create(Random random, Counter counter) {
            return switch (this) {
                case DFS -> new NodeGenerator(random, counter);
                case PRIM -> new PrimGenerator(random, counter);
                case KRUSKAL -> new KruskalGenerator(random, counter);
                case DIVISION -> new RecursiveDivisionGenerator(random, counter);
            };
        }
    }

    public enum Search {
        DFS, BFS, BIDIR, ASTAR;

        Maze.Finder create(Counter counter) {
            return switch (this) {
                case DFS -> new DfsFinder(null, Color.ORANGE, counter);
                case BFS -> new NodeFinder(null, Color.BLUE, counter);
                case BIDIR -> new BidirectionalBfsFinder(null, Color.MAGENTA, Color.CYAN, counter);
                case ASTAR -> new AStarFinder(null, Color.GREEN, counter);
            };
        }
    }

    public record Result(String mazeId, String generator, int rows, int cols, long seed,
                         int generationOperations, Search solver, int searchOperations,
                         boolean found, int pathLength) {
    }

    public static List<Result> compare(Generation generator, int rows, int cols, long seed) {
        if (rows < 1 || cols < 1) {
            throw new IllegalArgumentException("Размеры лабиринта должны быть положительными");
        }
        Counter counter = Counter.create();
        Maze.Grid grid = generator.create(new Random(seed), counter).generate(rows, cols);
        String id = generator + "-" + rows + "x" + cols + "-" + seed;
        return measure(id, generator.name(), seed, counter.count(), grid, Search.values());
    }

    /** Готовое учебное поле: генерация отсутствует, поэтому GenOps равен нулю. */
    public static List<Result> search(String id, Maze.Grid grid, Search... solvers) {
        return measure(id, "fixture", 0, 0, grid, solvers.length == 0 ? Search.values() : solvers);
    }

    private static List<Result> measure(String id, String generator, long seed, int generationOperations,
                                        Maze.Grid grid, Search[] solvers) {
        List<Result> results = new ArrayList<>();
        for (Search solver : solvers) {
            Counter counter = Counter.create();
            Maze.Point[] path = solver.create(counter).findPath(grid.copy());
            results.add(new Result(id, generator, grid.rows(), grid.cols(), seed, generationOperations,
                solver, counter.count(), path.length > 0, path.length == 0 ? -1 : path.length - 1));
        }
        return List.copyOf(results);
    }

    /** A..I построчно: AB, BC, CF, FE, EH, HI, AD, DG, GH; старт A, цель I. */
    public static Maze.Grid cyclicMaze() {
        return new Maze.Grid(3, 3, new char[][]{{3, 10, 6}, {5, 3, 12}, {9, 8, 14}});
    }

    public static void print(PrintStream out, List<Result> results) {
        out.println("Логические шаги: GenOps — кандидаты стен/проходов; SearchOps — обработанные клетки.");
        out.println("RNG, инициализация, Union-Find и отрисовка вне счёта. GenOps и SearchOps не складываются.");
        out.println("mazeId\tgenerator\tsize\tseed\tGenOps\tsolver\tSearchOps\tfound\tlength(edges)");
        for (Result row : results) {
            boolean fixture = "fixture".equals(row.generator());
            out.printf("%s\t%s\t%dx%d\t%s\t%d\t%s\t%d\t%s\t%s%n", row.mazeId(), row.generator(),
                row.rows(), row.cols(), fixture ? "-" : Long.toString(row.seed()), row.generationOperations(),
                row.solver(), row.searchOperations(), row.found(), row.found() ? row.pathLength() : "-");
        }
    }

    public static void main(String[] args) {
        List<Result> results = new ArrayList<>();
        if (args.length == 0) {
            for (int size : new int[]{3, 10, 20}) {
                for (long seed : new long[]{1, 4127}) {
                    addGenerated(results, size, size, seed);
                }
            }
        } else if (args.length == 3) {
            addGenerated(results, Integer.parseInt(args[0]), Integer.parseInt(args[1]), Long.parseLong(args[2]));
        } else {
            throw new IllegalArgumentException("Использование: MazeComparison [строки столбцы seed]");
        }
        results.addAll(search("cycle-A-I", cyclicMaze()));
        print(System.out, results);
    }

    private static void addGenerated(List<Result> results, int rows, int cols, long seed) {
        for (Generation generator : Generation.values()) {
            results.addAll(compare(generator, rows, cols, seed));
        }
    }
}
