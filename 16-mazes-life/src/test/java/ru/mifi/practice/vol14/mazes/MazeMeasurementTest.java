package ru.mifi.practice.vol14.mazes;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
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
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.function.BiFunction;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Лабиринты: измеримые и воспроизводимые шаги")
final class MazeMeasurementTest {
    @Test
    @DisplayName("В коридоре генераторы считают известное число кандидатов")
    void countsCandidatesIncludingRejectedOnes() {
        for (int length = 2; length < 12; length++) {
            assertEquals(4 * length - 5, generated(NodeGenerator::new, 1, length));
            assertEquals(length - 1, generated(PrimGenerator::new, 1, length));
            assertEquals(length - 1, generated(KruskalGenerator::new, 1, length));
            assertEquals(0, generated(RecursiveDivisionGenerator::new, 1, length));
            assertEquals(2 * (length - 1), generated(RecursiveDivisionGenerator::new, 2, length));
        }
    }

    @Test
    @DisplayName("Одинаковые seed дают то же поле и то же число операций")
    void reproducesSeededGenerators() {
        for (BiFunction<Random, Counter, Maze.Generator> factory : generators()) {
            Counter first = Counter.create();
            Counter second = Counter.create();
            Maze.Grid a = factory.apply(new Random(4127), first).generate(7, 5);
            Maze.Grid b = factory.apply(new Random(4127), second).generate(7, 5);
            assertTrue(Arrays.deepEquals(a.data(), b.data()));
            assertEquals(first.count(), second.count());
        }
    }

    @Test
    @DisplayName("Поисковики считают обработку клеток, включая цель, и не сбрасывают счётчик")
    void countsExtractedCellsAndAccumulates() {
        List<Integer> expected = List.of(5, 5, 4, 5);
        List<Function<Counter, Maze.Finder>> factories = finders();
        for (int index = 0; index < factories.size(); index++) {
            Counter counter = Counter.create();
            counter.increment();
            Maze.Finder finder = factories.get(index).apply(counter);
            assertEquals(5, finder.findPath(new Maze.Grid(5, 1)).length);
            assertEquals(expected.get(index) + 1, counter.count());
            finder.findPath(new Maze.Grid(1, 1));
            assertEquals(expected.get(index) + 2, counter.count());
        }
    }

    @Test
    @DisplayName("Генераторы не сбрасывают переданный счётчик")
    void accumulatesGeneratorMeasurements() {
        for (BiFunction<Random, Counter, Maze.Generator> factory : generators()) {
            Counter counter = Counter.create();
            counter.increment();
            Maze.Generator generator = factory.apply(new Random(1), counter);
            generator.generate(2, 2);
            int once = counter.count();
            generator.generate(2, 2);
            assertEquals(2 * once - 1, counter.count());
        }
    }

    @Test
    @DisplayName("Копия поля независима даже при изменении массива строки")
    void copiesAllRows() {
        Maze.Grid source = new Maze.Grid(2, 2);
        Maze.Grid copy = source.copy();
        copy.data()[0][0] = 15;
        assertNotEquals(copy.data(0, 0), source.data(0, 0));
    }

    private static int generated(BiFunction<Random, Counter, Maze.Generator> factory, int rows, int cols) {
        Counter counter = Counter.create();
        factory.apply(new Random(1), counter).generate(rows, cols);
        return counter.count();
    }

    private static List<BiFunction<Random, Counter, Maze.Generator>> generators() {
        return List.of(NodeGenerator::new, PrimGenerator::new, KruskalGenerator::new, RecursiveDivisionGenerator::new);
    }

    private static List<Function<Counter, Maze.Finder>> finders() {
        return List.of(c -> new DfsFinder(null, Color.BLUE, c), c -> new NodeFinder(null, Color.BLUE, c),
            c -> new BidirectionalBfsFinder(null, Color.BLUE, Color.MAGENTA, c),
            c -> new AStarFinder(null, Color.BLUE, c));
    }
}
