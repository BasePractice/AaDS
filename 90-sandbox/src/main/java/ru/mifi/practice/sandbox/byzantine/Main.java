package ru.mifi.practice.sandbox.byzantine;

import ru.mifi.practice.commons.Counter;
import ru.mifi.practice.sandbox.byzantine.Byzantine.Order;

import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;

/**
 * Демонстрация задачи византийских генералов: OM(0) при всеобщей честности,
 * OM(1) с предателем-лейтенантом и предателем-командующим, OM(2) с двумя предателями
 * и граница 3m+1 — раскол на 3 генералах с одним предателем.
 * Запуск из корня проекта на JDK 17:
 *
 * <pre>mvn -pl 90-sandbox -am -q package -DskipTests
 *java -cp 90-sandbox/target/classes:00-commons/target/classes ru.mifi.practice.sandbox.byzantine.Main</pre>
 */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        System.out.println("Командующий — генерал 1, приказ: атака. Предатель врёт чётным адресатам,"
            + " нечётным говорит правду.");
        System.out.println();
        System.out.println("=== OM(0): 4 генерала, все честные ===");
        Counter zero = Counter.create();
        Byzantine honest = new Byzantine(4, Set.of(), zero);
        verdict(honest, honest.oralMessages(0, Order.ATTACK), Order.ATTACK, zero);
        System.out.println();
        System.out.println("=== OM(1): 4 генерала, предатель-лейтенант 3 ===");
        Counter lieutenant = Counter.create();
        Byzantine traitorLieutenant = new Byzantine(4, Set.of(3), lieutenant);
        verdict(traitorLieutenant, traitorLieutenant.oralMessages(1, Order.ATTACK), Order.ATTACK, lieutenant);
        System.out.println();
        System.out.println("=== OM(1): 4 генерала, предатель-командующий 1 ===");
        Counter commander = Counter.create();
        Byzantine traitorCommander = new Byzantine(4, Set.of(1), commander);
        verdict(traitorCommander, traitorCommander.oralMessages(1, Order.ATTACK), Order.ATTACK, commander);
        System.out.println();
        System.out.println("=== OM(2): 7 генералов, предатели 3 и 6 ===");
        Counter two = Counter.create();
        Byzantine twoTraitors = new Byzantine(7, Set.of(3, 6), two);
        verdict(twoTraitors, twoTraitors.oralMessages(2, Order.ATTACK), Order.ATTACK, two);
        System.out.println();
        System.out.println("=== Граница 3m+1: 3 генерала, 1 предатель ===");
        System.out.println("--- OM(0), предатель-командующий 1 ---");
        Counter split = Counter.create();
        Byzantine splitByzantine = new Byzantine(3, Set.of(1), split);
        verdict(splitByzantine, splitByzantine.oralMessages(0, Order.ATTACK), Order.ATTACK, split);
        System.out.println("--- OM(1), честный командующий, предатель-лейтенант 3 ---");
        Counter broken = Counter.create();
        Byzantine brokenByzantine = new Byzantine(3, Set.of(3), broken);
        verdict(brokenByzantine, brokenByzantine.oralMessages(1, Order.ATTACK), Order.ATTACK, broken);
        System.out.println();
        System.out.println("Честные модели (Raft, Paxos, ZAB) выдерживают только отказы узлов:"
            + " молчащий узел — не лжец. Византийская устойчивость требует большинства"
            + " голосов на каждом уровне и 3m+1 генералов, а платой идёт экспоненциальный"
            + " рост числа сообщений: OM(2) на 7 генералах — уже 156.");
    }

    private static void verdict(Byzantine byzantine, Map<Integer, Order> decisions, Order order, Counter counter) {
        for (String event : byzantine.events()) {
            System.out.println("    " + event);
        }
        StringBuilder verdict = new StringBuilder();
        if (byzantine.agreed(decisions)) {
            Order decision = decisions.values().iterator().next();
            verdict.append("согласие (IC1): все честные лейтенанты решили «").append(decision).append("»");
        } else {
            verdict.append("РАСКОЛ (IC1 нарушен): ").append(join(decisions));
        }
        if (byzantine.traitorCommander()) {
            verdict.append("; командующий — предатель, IC2 не применим");
        } else if (byzantine.agreed(decisions) && decisions.values().iterator().next() == order) {
            verdict.append("; приказ исполнен (IC2)");
        } else {
            verdict.append("; приказ «").append(order).append("» не исполнен (IC2 нарушен)");
        }
        System.out.println("Вердикт: " + verdict + ". Сообщений: " + counter.count() + ".");
    }

    private static String join(Map<Integer, Order> decisions) {
        StringJoiner joiner = new StringJoiner(", ");
        decisions.forEach((id, decision) -> joiner.add(id + ":" + decision));
        return joiner.toString();
    }
}
