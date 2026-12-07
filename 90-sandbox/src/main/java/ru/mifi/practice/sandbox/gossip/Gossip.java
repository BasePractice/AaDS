package ru.mifi.practice.sandbox.gossip;

import ru.mifi.practice.commons.Counter;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

/**
 * Gossip — эпидемическое распространение значений без лидера. Каждый «инфицированный»
 * узел раз в раунд выбирает случайного соседа и делится значениями: PUSH отправляет
 * только свои значения, PUSH_PULL вдобавок получает значения соседа. Слух расходится
 * по популяции как эпидемия: раундов нужно O(log n), сообщений — заметно меньше,
 * чем при рассылке всем, но гарантий кворума нет: сходимость вероятностная.
 *
 * <p>Модель детерминированная: случайность только в выборе соседа, и выбор задаёт
 * генератор с фиксированным зерном (seed). Один и тот же сид даёт тот же порядок
 * раундов и то же число сообщений — на этом держатся и демонстрация, и тесты.
 *
 * <p>Счётчик считает сообщения: PUSH — по одному на раунд от каждого узла со значением,
 * PUSH_PULL — по два (значения туда и обратно).
 */
public final class Gossip {
    private final List<Node> nodes;
    private final Counter counter;
    private final Random random;
    private final Mode mode;
    private final List<String> events;
    private int round;

    public Gossip(int nodeCount, Mode mode, long seed, Counter counter) {
        this.counter = counter;
        this.mode = mode;
        this.random = new Random(seed);
        this.nodes = new ArrayList<>();
        this.events = new ArrayList<>();
        for (int id = 0; id < nodeCount; id++) {
            nodes.add(new Node(id));
        }
    }

    /** Значение появляется у узла: слух пошёл. */
    public void infect(int nodeId, String value) {
        node(nodeId).values.add(value);
        events.add("узел " + nodeId + " узнаёт значение " + value);
    }

    /** Одна раунда обмена: каждый узел со значениями зовёт случайного соседа. */
    public void round() {
        round++;
        events.clear();
        for (Node node : nodes) {
            if (node.values.isEmpty()) {
                continue;
            }
            Node peer = peerOf(node);
            events.add("раунд " + round + ": " + node.id + " → " + peer.id);
            counter.increment();
            peer.values.addAll(node.values);
            if (mode == Mode.PUSH_PULL) {
                counter.increment();
                node.values.addAll(peer.values);
            }
        }
    }

    /** Все узлы знают одно и то же: слух дошёл до всех. */
    public boolean converged() {
        Set<String> first = null;
        for (Node node : nodes) {
            if (first == null) {
                first = new TreeSet<>(node.values);
            } else if (!first.equals(node.values)) {
                return false;
            }
        }
        return true;
    }

    /** Значения узла по порядку, для вывода и тестов. */
    public Set<String> valuesOf(int nodeId) {
        return new TreeSet<>(node(nodeId).values);
    }

    /** Сколько узлов уже знают хотя бы одно значение. */
    public long infectedCount() {
        return nodes.stream().filter(n -> !n.values.isEmpty()).count();
    }

    /** События последнего раунда. */
    public List<String> events() {
        return List.copyOf(events);
    }

    /** Номер раунда. */
    public int rounds() {
        return round;
    }

    /** Счётчик сообщений. */
    public Counter counter() {
        return counter;
    }

    public int size() {
        return nodes.size();
    }

    private Node peerOf(Node node) {
        int peer = random.nextInt(nodes.size());
        if (peer == node.id) {
            peer = (peer + 1) % nodes.size();
        }
        return nodes.get(peer);
    }

    private Node node(int id) {
        return nodes.get(id);
    }

    public enum Mode {
        PUSH, PUSH_PULL
    }

    static final class Node {
        final int id;
        final Set<String> values = new TreeSet<>();

        Node(int id) {
            this.id = id;
        }
    }

    /**
     * Демонстрация: два слуха в сети из 10 узлов, PUSH и PUSH_PULL на одном зерне,
     * затем другие зерна — раунды другие, сходимость вероятностная.
     */
    public static void main(String[] args) {
        System.out.println("Сеть из 10 узлов, узел 0 узнаёт «alpha», узел 5 — «beta».");
        System.out.println();
        demo(1L, "зерно 1");
        demo(2L, "зерно 2");
        demo(3L, "зерно 3");
    }

    private static void demo(long seed, String title) {
        System.out.println("=== PUSH, " + title + " ===");
        Counter push = Counter.create();
        Gossip gossip = new Gossip(10, Mode.PUSH, seed, push);
        gossip.infect(0, "alpha");
        gossip.infect(5, "beta");
        while (!gossip.converged()) {
            gossip.round();
            System.out.println("раунд " + gossip.rounds() + ": знают " + gossip.infectedCount()
                + "/10, сообщений " + push.count());
        }
        System.out.println("PUSH сошёлся за " + gossip.rounds() + " раундов, сообщений " + push.count());
        System.out.println();
        System.out.println("=== PUSH_PULL, " + title + " ===");
        Counter pull = Counter.create();
        Gossip both = new Gossip(10, Mode.PUSH_PULL, seed, pull);
        both.infect(0, "alpha");
        both.infect(5, "beta");
        while (!both.converged()) {
            both.round();
            System.out.println("раунд " + both.rounds() + ": знают " + both.infectedCount()
                + "/10, сообщений " + pull.count());
        }
        System.out.println("PUSH_PULL сошёлся за " + both.rounds() + " раундов, сообщений " + pull.count());
        System.out.println("У всех узлов одинаковый набор: " + both.valuesOf(0));
        System.out.println();
    }
}
