package ru.mifi.practice.vol5.graph.algorithms;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import ru.mifi.practice.vol5.graph.Weight;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

/** Проверка учебного контрпримера для Дейкстры на десяти вершинах. */
@DisplayName("Сравнение кратчайших путей с отрицательными весами")
@Timeout(2)
final class ShortestPathsComparisonTest {
    @Test
    @DisplayName("Беллман — Форд и Флойд находят все 100 ожидаемых расстояний")
    void findsExpectedDistancesForEveryPair() {
        var graph = ShortestPathsComparison.graph();
        int x = Integer.MAX_VALUE;
        int[][] expected = {
            {0, -1, 5, 2, 0, 2, 1, 3, 0, 2},
            {x, 0, x, 3, 1, 3, 2, 4, 1, 3},
            {x, -6, 0, -3, -5, -3, -4, -2, -5, -3},
            {x, x, x, 0, -2, 0, -1, 1, -2, 0},
            {x, x, x, x, 0, 2, 1, 3, 0, 2},
            {x, x, x, x, x, 0, -1, 1, -2, 0},
            {x, x, x, x, x, x, 0, 2, -1, 1},
            {x, x, x, x, x, x, x, 0, -3, -1},
            {x, x, x, x, x, x, x, x, 0, 2},
            {x, x, x, x, x, x, x, x, x, 0}
        };
        assertThat("число вершин примера", graph.size(), is(10));
        var ford = new BellmanFordShortestPath<String, Integer>(x, 0, Weight.ofInteger());
        var floyd = new FloydWarshallShortestPath<String, Integer>(x, 0, Weight.ofInteger()).distances(graph);
        for (var source : graph.getVertices()) {
            var row = ford.distances(graph, source);
            for (var target : graph.getVertices()) {
                String pair = source.label() + "→" + target.label();
                assertThat("Беллман — Форд: " + pair, row.get(target), is(expected[source.index()][target.index()]));
                assertThat("Флойд — Уоршелл: " + pair,
                    floyd.get(source).get(target), is(expected[source.index()][target.index()]));
            }
        }
    }

    @Test
    @DisplayName("Дейкстра закрывает B раньше улучшения через отрицательную дугу C→B")
    void demonstratesDijkstraFailure() {
        var graph = ShortestPathsComparison.graph();
        var row = new DijkstraShortestPath<String, Integer>(Integer.MAX_VALUE, 0, Weight.ofInteger())
            .distances(graph, graph.getVertex("A"));
        assertThat("Дейкстра должен пропустить путь A→C→B весом −1", row.get(graph.getVertex("B")), is(2));
        assertThat("ошибка должна распространиться до J", row.get(graph.getVertex("J")), is(5));
    }

    @Test
    @DisplayName("Демонстрация завершает сравнение, несмотря на ошибки Дейкстры")
    void completesComparisonDespiteDijkstraFailure() {
        assertDoesNotThrow(() -> ShortestPathsComparison.main(new String[0]));
    }
}
