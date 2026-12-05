package ru.mifi.practice.vol14.cells;

/** Двоичный одномерный автомат Вольфрама на кольце. */
public final class ElementaryAutomaton {
    private final int rule;
    private String state;

    public ElementaryAutomaton(int rule, String initial) {
        if (rule < 0 || rule > 255) {
            throw new IllegalArgumentException("Номер правила должен быть от 0 до 255");
        }
        if (initial == null || !initial.matches("[01]+")) {
            throw new IllegalArgumentException("Начальное состояние — непустая строка из 0 и 1");
        }
        this.rule = rule;
        this.state = initial;
    }

    public static ElementaryAutomaton single(int rule, int width) {
        if (width < 1) {
            throw new IllegalArgumentException("Ширина должна быть положительной");
        }
        return new ElementaryAutomaton(rule, "0".repeat(width / 2) + "1" + "0".repeat(width - width / 2 - 1));
    }

    /** Номер окрестности — двоичное число «левый, центр, правый». */
    public int transition(int neighborhood) {
        if (neighborhood < 0 || neighborhood > 7) {
            throw new IllegalArgumentException("Окрестность должна быть от 0 до 7");
        }
        return (rule >> neighborhood) & 1;
    }

    public String state() {
        return state;
    }

    public void step() {
        StringBuilder next = new StringBuilder(state.length());
        for (int index = 0; index < state.length(); index++) {
            int left = state.charAt(Math.floorMod(index - 1, state.length())) - '0';
            int self = state.charAt(index) - '0';
            int right = state.charAt((index + 1) % state.length()) - '0';
            next.append(transition(4 * left + 2 * self + right));
        }
        state = next.toString();
    }
}
