package ru.mifi.practice.voln.raft;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Узел Raft: состояние роли, срока, журнала и голоса на текущий срок.
 *
 * <p>Модель учебная и синхронная: вместо сети методы-обработчики вызываются кластером напрямую
 * и возвращают ответ сразу. Таймер выбора — счётчик тактов, который сбрасывается действием
 * лидера или выдачей голоса; так один и тот же сценарий всегда даёт один и тот же результат.
 */
public interface RaftNode {

    String id();

    RaftNode.Role role();

    int term();

    List<LogEntry> log();

    int commitIndex();

    enum Role {
        FOLLOWER,
        CANDIDATE,
        LEADER
    }

    final class Default implements RaftNode {
        private final String id;
        private final int electionTimeout;
        private int timer;
        private int term;
        private String votedFor;
        private RaftNode.Role role = RaftNode.Role.FOLLOWER;
        private final List<LogEntry> log = new ArrayList<>();
        private int commitIndex;
        private final Map<String, Integer> nextIndex = new HashMap<>();
        private final Map<String, Integer> matchIndex = new HashMap<>();

        public Default(String id, int electionTimeout) {
            this.id = id;
            this.electionTimeout = electionTimeout;
            this.timer = electionTimeout;
        }

        @Override
        public String id() {
            return id;
        }

        @Override
        public RaftNode.Role role() {
            return role;
        }

        @Override
        public int term() {
            return term;
        }

        @Override
        public List<LogEntry> log() {
            return List.copyOf(log);
        }

        @Override
        public int commitIndex() {
            return commitIndex;
        }

        int electionTimeout() {
            return electionTimeout;
        }

        int lastLogIndex() {
            return log.size();
        }

        int lastLogTerm() {
            return log.isEmpty() ? 0 : log.get(log.size() - 1).term();
        }

        void tickTimer() {
            timer--;
        }

        boolean expired() {
            return timer <= 0;
        }

        void startElection() {
            term++;
            role = RaftNode.Role.CANDIDATE;
            votedFor = id;
            timer = electionTimeout;
        }

        /**
         * Обработка RequestVote: голос отдаётся один раз за срок и только кандидату
         * с журналом не короче нашего. Голос и более крупный срок переводят узел в follower.
         */
        boolean grantVote(int candidateTerm, String candidateId, int candidateLogIndex, int candidateLogTerm) {
            if (candidateTerm > term) {
                term = candidateTerm;
                role = RaftNode.Role.FOLLOWER;
                votedFor = null;
            }
            if (candidateTerm < term) {
                return false;
            }
            boolean upToDate = candidateLogTerm > lastLogTerm()
                || (candidateLogTerm == lastLogTerm() && candidateLogIndex >= lastLogIndex());
            boolean notYetVoted = votedFor == null || votedFor.equals(candidateId);
            if (upToDate && notYetVoted) {
                role = RaftNode.Role.FOLLOWER;
                votedFor = candidateId;
                timer = electionTimeout;
                return true;
            }
            return false;
        }

        void becomeLeader(List<String> peers) {
            role = RaftNode.Role.LEADER;
            nextIndex.clear();
            matchIndex.clear();
            for (String peer : peers) {
                nextIndex.put(peer, log.size() + 1);
                matchIndex.put(peer, 0);
            }
        }

        /**
         * Обработка AppendEntries: проверка предыдущей записи, обрезка конфликтующего
         * хвоста, дозапись новых записей и перенос границы коммита. Действие лидера
         * текущего срока переводит узел в follower и сбрасывает таймер.
         */
        boolean appendEntries(int leaderTerm, int prevLogIndex, int prevLogTerm,
                              List<LogEntry> entries, int leaderCommit) {
            if (leaderTerm < term) {
                return false;
            }
            if (leaderTerm > term) {
                term = leaderTerm;
                votedFor = null;
            }
            if (prevLogIndex > log.size() || termAt(prevLogIndex) != prevLogTerm) {
                return false;
            }
            role = RaftNode.Role.FOLLOWER;
            timer = electionTimeout;
            int index = prevLogIndex;
            for (LogEntry entry : entries) {
                index++;
                if (index <= log.size() && log.get(index - 1).term() != entry.term()) {
                    log.subList(index - 1, log.size()).clear();
                }
                if (index > log.size()) {
                    log.add(entry);
                }
            }
            if (leaderCommit > commitIndex) {
                commitIndex = Math.min(leaderCommit, log.size());
            }
            return true;
        }

        void appendLocal(String command) {
            log.add(new LogEntry(term, command));
        }

        void stepDown(int newTerm) {
            if (newTerm > term) {
                term = newTerm;
                role = RaftNode.Role.FOLLOWER;
                votedFor = null;
            }
        }

        int nextIndexOf(String peer) {
            return nextIndex.getOrDefault(peer, log.size() + 1);
        }

        void backedUp(String peer) {
            nextIndex.put(peer, Math.max(1, nextIndexOf(peer) - 1));
        }

        void succeeded(String peer, int lastMatched) {
            nextIndex.put(peer, lastMatched + 1);
            matchIndex.put(peer, lastMatched);
        }

        /**
         * Правило коммита: продвигаем commitIndex до самой длинной записи текущего срока,
         * которую видит большинство узлов кластера. Записи прошлых сроков коммитятся
         * только заодно с записью текущего срока (раздел 5.4.2 статьи Raft).
         */
        void advanceCommit(int clusterSize) {
            int majority = clusterSize / 2 + 1;
            for (int index = log.size(); index > commitIndex; index--) {
                if (log.get(index - 1).term() != term) {
                    continue;
                }
                int replicas = 1;
                for (int matched : matchIndex.values()) {
                    if (matched >= index) {
                        replicas++;
                    }
                }
                if (replicas >= majority) {
                    commitIndex = index;
                    return;
                }
            }
        }

        private int termAt(int index) {
            return index == 0 ? 0 : log.get(index - 1).term();
        }
    }
}
