package ru.mifi.practice.vol5.graph.algorithms;

import ru.mifi.practice.commons.Counter;
import ru.mifi.practice.vol5.graph.Graph;
import ru.mifi.practice.vol5.graph.Weight;

/** Сравнение всех пар и демонстрация ошибки Дейкстры на отрицательных весах без циклов. */
public final class ShortestPathsComparison {
    private ShortestPathsComparison() {
    }

    public static void main(String[] args) {
        Graph<String, Integer> graph = graph();
        var dijkstra = new DijkstraShortestPath<String, Integer>(Integer.MAX_VALUE, 0, Weight.ofInteger());
        var ford = new BellmanFordShortestPath<String, Integer>(Integer.MAX_VALUE, 0, Weight.ofInteger());
        var floyd = new FloydWarshallShortestPath<String, Integer>(Integer.MAX_VALUE, 0, Weight.ofInteger());
        Counter dijkstraCount = Counter.create();
        Counter fordCount = Counter.create();
        Counter floydCount = Counter.create();
        var table = floyd.distances(graph, floydCount);
        int mismatches = 0;
        System.out.println("Граф A–J: 10 вершин, отрицательные дуги, циклов нет.");
        for (var source : graph.getVertices()) {
            var expected = table.get(source);
            if (!expected.equals(ford.distances(graph, source, fordCount))) {
                throw new IllegalStateException("Беллман — Форд и Флойд — Уоршелл расходятся для " + source.label());
            }
            var actual = dijkstra.distances(graph, source, dijkstraCount);
            for (var target : graph.getVertices()) {
                if (!expected.get(target).equals(actual.get(target))) {
                    mismatches++;
                    System.out.printf("%s→%s: Дейкстра=%d, Беллман — Форд / Флойд — Уоршелл=%d%n",
                        source.label(), target.label(), actual.get(target), expected.get(target));
                }
            }
        }
        if (mismatches == 0) {
            throw new IllegalStateException("Пример должен показывать ошибку Дейкстры на отрицательных весах");
        }
        System.out.println("Беллман — Форд и Флойд — Уоршелл совпали для всех пар.");
        System.out.println("Ошибочных расстояний Дейкстры: " + mismatches);
        System.out.println("Попытки релаксации (все пары; ответ Дейкстры неверен):");
        System.out.println("Дейкстра: " + dijkstraCount.count());
        System.out.println("Беллман — Форд: " + fordCount.count());
        System.out.println("Флойд — Уоршелл: " + floydCount.count());
    }

    static Graph<String, Integer> graph() {
        Graph<String, Integer> graph = new Graph.Standard<>();
        final var a = graph.addVertex("A", "A");
        final var b = graph.addVertex("B", "B");
        final var c = graph.addVertex("C", "C");
        final var d = graph.addVertex("D", "D");
        final var e = graph.addVertex("E", "E");
        final var f = graph.addVertex("F", "F");
        final var g = graph.addVertex("G", "G");
        final var h = graph.addVertex("H", "H");
        final var i = graph.addVertex("I", "I");
        final var j = graph.addVertex("J", "J");
        // Дейкстра закрывает B с расстоянием 2 раньше C и пропускает путь A→C→B весом −1.
        a.addEdge(b, 2);
        a.addEdge(c, 5);
        a.addEdge(d, 12);
        c.addEdge(b, -6);
        c.addEdge(e, 4);
        b.addEdge(d, 3);
        b.addEdge(e, 7);
        d.addEdge(e, -2);
        d.addEdge(f, 6);
        e.addEdge(f, 2);
        e.addEdge(g, 5);
        f.addEdge(g, -1);
        f.addEdge(h, 4);
        g.addEdge(h, 2);
        g.addEdge(i, 6);
        h.addEdge(i, -3);
        h.addEdge(j, 8);
        i.addEdge(j, 2);
        return graph;
    }
}
