package ru.mifi.practice.sandbox.bully;

import ru.mifi.practice.commons.Counter;

import java.util.ArrayList;
import java.util.List;
import java.util.StringJoiner;

/**
 * Алгоритм Bully («задавака»): выбор лидера среди узлов с известными идентификаторами.
 * Узел, заметивший отсутствие лидера, рассылает ELECTION всем узлам с большим ID.
 * Каждый живой старший узел отвечает ANSWER и сам начинает выборы; если за таймаут
 * ответов не пришло — узел объявляет себя лидером и рассылает VICTORY. Побеждает
 * наибольший ID среди живых: старшие отвечают всегда, молчание старших означает отказ.
 *
 * <p>Важно: Bully решает только вопрос «кто лидер». Консенсуса по данным здесь нет —
 * значения, которые писал старый лидер, никак не реплицируются, и смена лидера ничего
 * не восстанавливает. Для реплицируемого журнала нужны Paxos, ZAB или Raft.
 *
 * <p>Симуляция детерминированная: время дискретное, сообщения доставляются в порядке
 * отправки на следующем тике, отказавший узел молча игнорирует всё. Узлы замечают
 * пропажу лидера с разбросом (таймаут обнаружения = база + ID узла), поэтому выборы
 * стартуют с младших и каскадом доходят до старших, как в классическом описании.
 * Счётчик считает каждое отправленное сообщение: ELECTION, ANSWER, VICTORY, HEARTBEAT.
 */
public final class Bully {
    private final List<Node> nodes;
    private final Counter counter;
    private final int detectBase;
    private final int answerTimeout;
    private final List<Message> inbox;
    private final List<String> events;
    private int clock;
    private int deliveredThisTick;

    public Bully(int nodeCount, int detectBase, int answerTimeout, Counter counter) {
        this.counter = counter;
        this.detectBase = detectBase;
        this.answerTimeout = answerTimeout;
        this.nodes = new ArrayList<>();
        this.inbox = new ArrayList<>();
        this.events = new ArrayList<>();
        for (int id = 1; id <= nodeCount; id++) {
            nodes.add(new Node(id));
        }
    }

    /**
     * Тик дискретного времени: лидер рассылает heartbeat, доставляются сообщения,
     * у каждого узла тикают таймауты.
     */
    public void tick() {
        clock++;
        deliveredThisTick = 0;
        Node leader = leaderNode();
        if (leader != null) {
            for (Node node : nodes) {
                if (node.id != leader.id) {
                    send(Kind.HEARTBEAT, leader.id, node.id);
                }
            }
        }
        deliver();
        timeouts();
    }

    /** Узел отказывает: молчит и игнорирует сообщения. */
    public void fail(int id) {
        node(id).alive = false;
        node(id).state = State.FOLLOWER;
        node(id).leader = null;
        events.add("отказ узла " + id);
    }

    /** Узел возвращается, ничего не зная о текущем лидере: ближайший тик начнёт выборы. */
    public void recover(int id) {
        Node node = node(id);
        node.alive = true;
        node.leader = null;
        node.silence = detectTimeout(node);
        events.add("возврат узла " + id);
    }

    /** Спокойно: один живой лидер, нет кандидатов, и каждый живой узел знает именно его. */
    public boolean stable() {
        Node leader = leaderNode();
        if (leader == null || aliveLeaders() != 1) {
            return false;
        }
        for (Node node : nodes) {
            if (node.alive && (node.state == State.CANDIDATE
                || node.leader == null || node.leader.intValue() != leader.id)) {
                return false;
            }
        }
        return true;
    }

    /** ID живого лидера или -1. */
    public int leader() {
        Node leader = leaderNode();
        return leader == null ? -1 : leader.id;
    }

    /** Текстовое состояние всех узлов для пошагового вывода. */
    public String snapshot() {
        StringJoiner joiner = new StringJoiner("; ");
        for (Node node : nodes) {
            String follows = node.leader == null ? "" : "→" + node.leader;
            joiner.add(node.id + ":" + (node.alive ? node.state + follows : "DOWN"));
        }
        return joiner.toString();
    }

    /** Сообщения, доставленные на последнем тике. */
    public List<String> delivered() {
        return events.subList(events.size() - deliveredThisTick, events.size());
    }

    /** Номер тика. */
    public int clock() {
        return clock;
    }

    /** Счётчик сообщений. */
    public Counter counter() {
        return counter;
    }

    private void deliver() {
        List<Message> batch = new ArrayList<>(inbox);
        inbox.clear();
        for (Message message : batch) {
            Node to = node(message.to());
            if (!to.alive) {
                continue;
            }
            events.add(message.kind() + " " + message.from() + "→" + message.to());
            deliveredThisTick++;
            switch (message.kind()) {
                case HEARTBEAT -> {
                    if (to.state == State.FOLLOWER && to.leader != null
                        && to.leader.intValue() == message.from()) {
                        to.silence = 0;
                    }
                }
                case ELECTION -> {
                    send(Kind.ANSWER, to.id, message.from());
                    if (to.state != State.CANDIDATE) {
                        startElection(to);
                    }
                }
                case ANSWER -> {
                    if (to.state == State.CANDIDATE) {
                        to.state = State.FOLLOWER;
                        to.answerWait = 0;
                    }
                }
                case VICTORY -> {
                    if (to.id > message.from()) {
                        startElection(to);
                    } else {
                        to.leader = message.from();
                        to.state = State.FOLLOWER;
                        to.silence = 0;
                    }
                }
                default -> throw new IllegalStateException("неизвестное сообщение " + message.kind());
            }
        }
    }

    private void timeouts() {
        for (Node node : nodes) {
            if (!node.alive || node.state == State.LEADER) {
                continue;
            }
            if (node.state == State.CANDIDATE) {
                node.answerWait--;
                if (node.answerWait <= 0) {
                    becomeLeader(node);
                }
                continue;
            }
            node.silence++;
            if (node.silence >= detectTimeout(node)) {
                node.silence = 0;
                startElection(node);
            }
        }
    }

    private void startElection(Node node) {
        node.state = State.CANDIDATE;
        node.answerWait = answerTimeout;
        for (Node other : nodes) {
            if (other.id > node.id) {
                send(Kind.ELECTION, node.id, other.id);
            }
        }
    }

    private void becomeLeader(Node node) {
        node.state = State.LEADER;
        node.leader = node.id;
        node.silence = 0;
        for (Node other : nodes) {
            if (other.id != node.id) {
                send(Kind.VICTORY, node.id, other.id);
            }
        }
    }

    private long aliveLeaders() {
        return nodes.stream().filter(n -> n.alive && n.state == State.LEADER).count();
    }

    private void send(Kind kind, int from, int to) {
        inbox.add(new Message(kind, from, to));
        counter.increment();
    }

    private Node node(int id) {
        return nodes.get(id - 1);
    }

    private Node leaderNode() {
        for (Node node : nodes) {
            if (node.alive && node.state == State.LEADER) {
                return node;
            }
        }
        return null;
    }

    private int detectTimeout(Node node) {
        return detectBase + node.id;
    }

    enum State {
        FOLLOWER, CANDIDATE, LEADER
    }

    enum Kind {
        ELECTION, ANSWER, VICTORY, HEARTBEAT
    }

    record Message(Kind kind, int from, int to) {
    }

    static final class Node {
        final int id;
        boolean alive = true;
        State state = State.FOLLOWER;
        Integer leader;
        int answerWait;
        int silence;

        Node(int id) {
            this.id = id;
        }
    }
}
