package ru.mifi.practice.sandbox.byzantine;

import ru.mifi.practice.commons.Counter;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;
import java.util.TreeSet;

/**
 * Задача византийских генералов: командующий (генерал 1) рассылает приказ, и честные
 * лейтенанты должны прийти к согласию, хотя среди генералов до m предателей.
 * Основа — алгоритм устной передачи OM(m) Лампорта: командующий посылает приказ каждому
 * лейтенанту, затем каждый лейтенант выступает командующим OM(m-1) для остальных и
 * пересылает услышанное; при m=0 лейтенант верит прямому сообщению. Решение честного
 * лейтенанта — большинство голосов, при ничьей — отступление.
 *
 * <p>Инварианты: IC1 — все честные лейтенанты решают одинаково; IC2 — при честном
 * командующем честный лейтенант решает ровно его приказ. OM(m) держит оба инварианта,
 * когда генералов не меньше 3m+1; на 3 генералах с одним предателем согласие невозможно —
 * демонстрация показывает конкретный раскол.
 *
 * <p>Предатель врёт детерминированно: чётным адресатам отправляет противоположный приказ,
 * нечётным — настоящий, поэтому ложь разводит честных по разные стороны, но сценарий
 * воспроизводим. Симуляция в памяти, без сети и потоков; счётчик считает каждое
 * отправленное сообщение, включая ложные приказы предателей.
 */
public final class Byzantine {
    private static final int COMMANDER = 1;

    private final List<General> generals;
    private final Counter counter;
    private final List<String> events;
    private final Map<Integer, Map<Integer, Order>> lastVotes;

    public Byzantine(int generalCount, Set<Integer> traitors, Counter counter) {
        if (generalCount < 2) {
            throw new IllegalArgumentException("нужно минимум 2 генерала");
        }
        this.counter = counter;
        this.generals = new ArrayList<>();
        this.events = new ArrayList<>();
        this.lastVotes = new LinkedHashMap<>();
        for (int id = 1; id <= generalCount; id++) {
            generals.add(new General(id, traitors.contains(id)));
        }
    }

    /**
     * Один прогон OM(m): командующий рассылает приказ, лейтенанты обмениваются
     * услышанным. Возвращает решение каждого честного лейтенанта.
     */
    public Map<Integer, Order> oralMessages(int m, Order order) {
        if (m < 0) {
            throw new IllegalArgumentException("m не может быть отрицательным: " + m);
        }
        events.clear();
        lastVotes.clear();
        List<Integer> lieutenants = new ArrayList<>();
        for (General general : generals) {
            if (general.id != COMMANDER) {
                lieutenants.add(general.id);
            }
        }
        Map<Integer, Order> beliefs = om(m, COMMANDER, order, lieutenants, true);
        Map<Integer, Order> decisions = new LinkedHashMap<>();
        for (General general : generals) {
            if (general.id != COMMANDER && !general.traitor) {
                decisions.put(general.id, beliefs.get(general.id));
            }
        }
        for (Map.Entry<Integer, Order> decision : decisions.entrySet()) {
            events.add("лейтенант " + decision.getKey() + " решает: " + decision.getValue()
                + " (голоса: " + joinVotes(lastVotes.get(decision.getKey())) + ")");
        }
        return decisions;
    }

    /** IC1: все честные лейтенанты решили одинаково. */
    public boolean agreed(Map<Integer, Order> decisions) {
        return new TreeSet<>(decisions.values()).size() == 1;
    }

    /** Голоса лейтенанта из последнего прогона: генерал → что лейтенант от него услышал. */
    public Map<Integer, Order> votes(int lieutenantId) {
        Map<Integer, Order> votesOf = lastVotes.get(lieutenantId);
        if (votesOf == null) {
            throw new IllegalArgumentException("лейтенант " + lieutenantId + " не голосовал");
        }
        return new LinkedHashMap<>(votesOf);
    }

    /** События последнего прогона: каждое отправленное сообщение и решения честных. */
    public List<String> events() {
        return List.copyOf(events);
    }

    /** Предатель ли генерал. */
    public boolean traitor(int id) {
        return general(id).traitor;
    }

    /** Командующий — генерал 1: предатель ли он. */
    public boolean traitorCommander() {
        return traitor(COMMANDER);
    }

    /** Счётчик сообщений. */
    public Counter counter() {
        return counter;
    }

    /**
     * OM(m) от {@code commander} с приказом {@code value} для {@code recipients}:
     * рассылка, затем пересылки OM(m-1) от каждого получателя остальным.
     * Возвращает мнение каждого получателя о приказе командующего.
     */
    private Map<Integer, Order> om(int m, int commander, Order value, List<Integer> recipients, boolean top) {
        Map<Integer, Order> received = new LinkedHashMap<>();
        for (int to : recipients) {
            received.put(to, send(commander, value, to));
        }
        if (m == 0) {
            if (top) {
                for (Map.Entry<Integer, Order> direct : received.entrySet()) {
                    Map<Integer, Order> own = new LinkedHashMap<>();
                    own.put(commander, direct.getValue());
                    lastVotes.put(direct.getKey(), own);
                }
            }
            return received;
        }
        Map<Integer, Map<Integer, Order>> heard = new LinkedHashMap<>();
        for (int lieutenant : recipients) {
            Map<Integer, Order> relayed = om(m - 1, lieutenant, received.get(lieutenant),
                without(recipients, lieutenant), false);
            for (Map.Entry<Integer, Order> relay : relayed.entrySet()) {
                heard.computeIfAbsent(relay.getKey(), id -> new LinkedHashMap<>())
                    .put(lieutenant, relay.getValue());
            }
        }
        Map<Integer, Order> beliefs = new LinkedHashMap<>();
        for (int lieutenant : recipients) {
            Map<Integer, Order> own = new LinkedHashMap<>();
            own.put(commander, received.get(lieutenant));
            own.putAll(heard.get(lieutenant));
            if (top) {
                lastVotes.put(lieutenant, own);
            }
            beliefs.put(lieutenant, decide(lieutenant, commander, own));
        }
        return beliefs;
    }

    /** Отправка сообщения: предатель врёт по своему правилу, каждое отправление — в счётчик. */
    private Order send(int from, Order value, int to) {
        boolean liar = general(from).traitor;
        Order sent = liar ? lie(value, to) : value;
        counter.increment();
        if (liar && sent != value) {
            events.add(from + "→" + to + ": " + sent + " (ложь, настоящий приказ «" + value + "»)");
        } else {
            events.add(from + "→" + to + ": " + sent);
        }
        return sent;
    }

    /** Правило предателя: чётным адресатам — противоположный приказ, нечётным — настоящий. */
    private Order lie(Order value, int to) {
        return to % 2 == 0 ? value.flip() : value;
    }

    /** Большинство голосов честного лейтенанта; ничья — отступление. */
    private Order decide(int lieutenant, int from, Map<Integer, Order> votesFor) {
        if (general(lieutenant).traitor) {
            return votesFor.get(from);
        }
        int attacks = 0;
        for (Order vote : votesFor.values()) {
            if (vote == Order.ATTACK) {
                attacks++;
            }
        }
        return attacks * 2 > votesFor.size() ? Order.ATTACK : Order.RETREAT;
    }

    private List<Integer> without(List<Integer> ids, int excluded) {
        List<Integer> others = new ArrayList<>(ids);
        others.remove(Integer.valueOf(excluded));
        return others;
    }

    private String joinVotes(Map<Integer, Order> votesFor) {
        StringJoiner joiner = new StringJoiner(", ");
        votesFor.forEach((id, order) -> joiner.add(id + ":" + order));
        return joiner.toString();
    }

    private General general(int id) {
        return generals.get(id - 1);
    }

    /** Приказ командующего: атака или отступление. */
    public enum Order {
        ATTACK("атака"),
        RETREAT("отступление");

        private final String title;

        Order(String title) {
            this.title = title;
        }

        Order flip() {
            return this == ATTACK ? RETREAT : ATTACK;
        }

        @Override
        public String toString() {
            return title;
        }
    }

    private static final class General {
        private final int id;
        private final boolean traitor;

        private General(int id, boolean traitor) {
            this.id = id;
            this.traitor = traitor;
        }
    }
}
