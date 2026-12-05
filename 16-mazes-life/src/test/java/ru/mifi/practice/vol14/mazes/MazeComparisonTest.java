package ru.mifi.practice.vol14.mazes;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Честное сравнение алгоритмов лабиринтов")
final class MazeComparisonTest {
    @Test
    @DisplayName("Каждый поисковик сравнивается на одном идентификаторе поля, повтор запуска воспроизводится")
    void sharesOneSeededMaze() {
        for (MazeComparison.Generation generator : MazeComparison.Generation.values()) {
            List<MazeComparison.Result> results = MazeComparison.compare(generator, 7, 5, 4127);
            assertEquals(4, results.size());
            assertEquals(1, results.stream().map(MazeComparison.Result::mazeId).distinct().count());
            assertEquals(1, results.stream().map(MazeComparison.Result::generationOperations).distinct().count());
            assertEquals(results, MazeComparison.compare(generator, 7, 5, 4127));
            assertTrue(results.stream().allMatch(MazeComparison.Result::found));
        }
    }

    @Test
    @DisplayName("На цикле DFS обрабатывает меньше клеток, но находит более длинный путь")
    void comparesTheLectureCycle() {
        List<MazeComparison.Result> results = MazeComparison.search("cycle", MazeComparison.cyclicMaze());
        assertEquals(List.of(6, 4, 4, 4), results.stream().map(MazeComparison.Result::pathLength).toList());
        assertEquals(List.of(7, 9, 5, 8), results.stream().map(MazeComparison.Result::searchOperations).toList());
    }

    @Test
    @DisplayName("Порядок запуска поисковиков не меняет результаты и исходное поле")
    void isolatesSearches() {
        Maze.Grid grid = MazeComparison.cyclicMaze();
        char[][] initial = grid.copy().data();
        List<MazeComparison.Result> first = MazeComparison.search("cycle", grid);
        List<MazeComparison.Result> reversed = MazeComparison.search("cycle", grid,
            MazeComparison.Search.ASTAR, MazeComparison.Search.BIDIR, MazeComparison.Search.BFS, MazeComparison.Search.DFS);
        for (MazeComparison.Result row : first) {
            assertTrue(reversed.contains(row));
        }
        assertTrue(Arrays.deepEquals(initial, grid.data()));
    }

    @Test
    @DisplayName("Нет пути отличается от нулевой длины пути в одной клетке")
    void distinguishesUnreachableFromStartAtGoal() {
        Maze.Grid blocked = new Maze.Grid(3, 3);
        for (char[] row : blocked.data()) {
            Arrays.fill(row, (char) 15);
        }
        assertTrue(MazeComparison.search("blocked", blocked).stream().noneMatch(MazeComparison.Result::found));
        assertTrue(MazeComparison.search("single", new Maze.Grid(1, 1)).stream()
            .allMatch(row -> row.found() && row.pathLength() == 0 && row.searchOperations() == 1));
    }

    @Test
    @DisplayName("Печать содержит раздельные счётчики и не подменяет отсутствие пути нулём")
    void printsExplicitMeasurementColumns() {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        MazeComparison.print(new PrintStream(bytes, true, StandardCharsets.UTF_8),
            MazeComparison.search("cycle", MazeComparison.cyclicMaze()));
        String text = bytes.toString(StandardCharsets.UTF_8);
        assertTrue(text.contains("GenOps"));
        assertTrue(text.contains("SearchOps"));
        assertTrue(text.contains("cycle"));
        assertFalse(text.contains("TotalOps"));
    }
}
