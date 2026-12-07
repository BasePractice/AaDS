package ru.mifi.practice.voln.raft;

/**
 * Одна запись журнала Raft: срок, в котором лидер её добавил, и команда клиента.
 * Пара (index, term) снимка журнала: индекс даёт позицию, срок — кто и когда её записал.
 */
public record LogEntry(int term, String command) {

    @Override
    public String toString() {
        return "t" + term + ":" + command;
    }
}
