package ru.mifi.practice.vol14.mazes.implementation.finder;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ru.mifi.practice.vol14.mazes.Maze;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

@DisplayName("Двунаправленный BFS: непрерывный путь")
final class BidirectionalBfsRegressionTest {
    @Test
    @DisplayName("Одноклеточный лабиринт уже содержит выход")
    void findsTheSingleCell() {
        assertArrayEquals(new Maze.Point[]{new Maze.Point(0, 0)},
            new BidirectionalBfsFinder().findPath(new Maze.Grid(1, 1)));
    }

    @Test
    @DisplayName("Обратная половина коридора идёт от встречи к выходу")
    void joinsTheBackwardHalfInWalkingOrder() {
        assertArrayEquals(new Maze.Point[]{new Maze.Point(0, 0), new Maze.Point(1, 0),
            new Maze.Point(2, 0), new Maze.Point(3, 0), new Maze.Point(4, 0)},
            new BidirectionalBfsFinder().findPath(new Maze.Grid(5, 1)));
    }
}
