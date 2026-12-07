package ru.mifi.practice.sandbox.bully;

import ru.mifi.practice.commons.Counter;

import java.util.List;

/**
 * Демонстрация Bully: холодный старт, отказ лидера, возврат старшего узла.
 * Запуск из корня проекта на JDK 17:
 *
 * <pre>mvn -pl 90-sandbox -am -q package -DskipTests
 *java -cp 90-sandbox/target/classes:00-commons/target/classes ru.mifi.practice.sandbox.bully.Main</pre>
 */
public final class Main {

    public static void main(String[] args) {
        System.out.println("Узлы 1..5. Таймаут обнаружения = 2 + ID, ожидание ответа = 2.");
        System.out.println();
        System.out.println("=== Холодный старт ===");
        Counter counter = Counter.create();
        Bully bully = new Bully(5, 2, 2, counter);
        run(bully, counter, "старт");
        System.out.println();
        System.out.println("=== Отказ лидера 5 ===");
        bully.fail(5);
        run(bully, counter, "отказ");
        System.out.println();
        System.out.println("=== Возврат узла 5 ===");
        bully.recover(5);
        run(bully, counter, "возврат");
        System.out.println();
        System.out.println("Итог: лидер=" + bully.leader() + ", сообщений отправлено " + counter.count());
        System.out.println("Bully выбирает лидера, но не даёт консенсуса по данным: журнал не реплицируется.");
    }

    private static void run(Bully bully, Counter counter, String title) {
        int guard = 0;
        while (!bully.stable() && guard++ < 50) {
            bully.tick();
            List<String> delivered = bully.delivered();
            System.out.println("[" + title + "] тик " + bully.clock() + ": лидер=" + bully.leader()
                + " | " + bully.snapshot());
            if (!delivered.isEmpty()) {
                System.out.println("    доставлено: " + String.join(", ", delivered));
            }
        }
        System.out.println("[" + title + "] стабильно: лидер=" + bully.leader()
            + ", счётчик сообщений " + counter.count());
    }
}
