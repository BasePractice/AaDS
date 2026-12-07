package ru.mifi.practice.voln.raft;

import ru.mifi.practice.commons.Counter;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Кластер Raft в памяти: детерминированная модель без сети и потоков.
 *
 * <p>Один вызов {@link #tick()} — один такт. Такт обрабатывает узлы по порядку их id:
 * сначала таймеры и выборы, затем репликация живых лидеров. Вместо случайных таймаутов узел
 * с номером i получает таймаут {@code base + i} тактов, поэтому сценарий всегда повторяется
 * одинаково. Отказы узлов и раскол сети задаются явно: {@link #stop(String)},
 * {@link #start(String)} и {@link #partition(Set[])}.
 *
 * <p>Счётчик считает доставленные сообщения: запрос и ответ — по одному {@link Counter#increment()}.
 */
public final class RaftCluster {

    private final List<RaftNode.Default> nodes = new ArrayList<>();
    private final Counter counter;
    private final Set<String> stopped = new HashSet<>();
    private List<Set<String>> groups;
    private int tick;

    private RaftCluster(Counter counter) {
        this.counter = counter;
    }

    /**
     * Кластер с таймаутами выбора base + i: узел с меньшим номером всегда инициирует выборы раньше.
     */
    public static RaftCluster of(Counter counter, int base, String... ids) {
        RaftCluster cluster = new RaftCluster(counter);
        for (int i = 0; i < ids.length; i++) {
            cluster.nodes.add(new RaftNode.Default(ids[i], base + i));
        }
        return cluster;
    }

    public List<RaftNode.Default> nodes() {
        return List.copyOf(nodes);
    }

    public RaftNode.Default node(String id) {
        return nodes.stream()
            .filter(node -> node.id().equals(id))
            .findFirst()
            .orElseThrow(() -> new IllegalArgumentException("нет узла " + id));
    }

    public int tick() {
        return tick;
    }

    /**
     * Живой лидер с наибольшим сроком. При расколе может существовать отрезанный лидер
     * со старым сроком — клиент идёт к тому, у кого срок больше.
     */
    public Optional<RaftNode.Default> leader() {
        RaftNode.Default best = null;
        for (RaftNode.Default node : nodes) {
            boolean isLeader = node.role() == RaftNode.Role.LEADER && alive(node.id());
            if (isLeader && (best == null || node.term() > best.term())) {
                best = node;
            }
        }
        return Optional.ofNullable(best);
    }

    /**
     * Один такт модели: таймеры и выборы, затем репликация лидеров.
     */
    public void tickOnce() {
        tick++;
        for (RaftNode.Default node : nodes) {
            if (!alive(node.id()) || node.role() == RaftNode.Role.LEADER) {
                continue;
            }
            node.tickTimer();
            if (node.expired()) {
                holdElection(node);
            }
        }
        for (RaftNode.Default node : nodes) {
            if (alive(node.id()) && node.role() == RaftNode.Role.LEADER) {
                replicate(node);
            }
        }
    }

    /**
     * Запись команды клиента в журнал текущего лидера. Возвращает false, если живого лидера нет.
     */
    public boolean clientAdd(String command) {
        Optional<RaftNode.Default> leader = leader();
        if (leader.isEmpty()) {
            return false;
        }
        leader.get().appendLocal(command);
        return true;
    }

    public void stop(String id) {
        stopped.add(id);
    }

    public void start(String id) {
        stopped.remove(id);
    }

    /**
     * Раскол сети: сообщения ходят только внутри групп. Покрыть все узлы — обязанность callers.
     */
    @SafeVarargs
    public final void partition(Set<String>... groups) {
        this.groups = List.of(groups);
    }

    public void heal() {
        this.groups = null;
    }

    private void holdElection(RaftNode.Default candidate) {
        candidate.startElection();
        int votes = 1;
        for (RaftNode.Default peer : nodes) {
            if (peer.id().equals(candidate.id()) || !alive(peer.id()) || !reachable(candidate.id(), peer.id())) {
                continue;
            }
            counter.increment();
            boolean granted = peer.grantVote(
                candidate.term(), candidate.id(),
                candidate.lastLogIndex(), candidate.lastLogTerm()
            );
            counter.increment();
            if (granted) {
                votes++;
            }
        }
        if (votes > nodes.size() / 2) {
            List<String> peers = new ArrayList<>();
            for (RaftNode.Default node : nodes) {
                if (!node.id().equals(candidate.id())) {
                    peers.add(node.id());
                }
            }
            candidate.becomeLeader(peers);
        }
    }

    private void replicate(RaftNode.Default leader) {
        for (RaftNode.Default peer : nodes) {
            if (peer.id().equals(leader.id()) || !alive(peer.id()) || !reachable(leader.id(), peer.id())) {
                continue;
            }
            int next = leader.nextIndexOf(peer.id());
            int prevIndex = next - 1;
            int prevTerm = prevIndex == 0 ? 0 : leader.log().get(prevIndex - 1).term();
            List<LogEntry> all = leader.log();
            List<LogEntry> entries = next <= all.size()
                ? List.copyOf(all.subList(next - 1, all.size()))
                : List.of();
            counter.increment();
            boolean accepted = peer.appendEntries(
                leader.term(), prevIndex, prevTerm,
                entries, leader.commitIndex()
            );
            counter.increment();
            if (peer.term() > leader.term()) {
                leader.stepDown(peer.term());
                return;
            }
            if (accepted) {
                leader.succeeded(peer.id(), prevIndex + entries.size());
            } else {
                leader.backedUp(peer.id());
            }
        }
        leader.advanceCommit(nodes.size());
    }

    private boolean alive(String id) {
        return !stopped.contains(id);
    }

    private boolean reachable(String from, String to) {
        if (groups == null) {
            return true;
        }
        for (Set<String> group : groups) {
            if (group.contains(from) && group.contains(to)) {
                return true;
            }
        }
        return false;
    }
}
