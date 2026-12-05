package ru.mifi.practice.vol14.cells;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Демонстрации клеточных автоматов")
final class CellsDemoTest {
    @Test
    @DisplayName("CLI экспортирует начальное состояние и все поколения правила 90")
    void exportsElementaryFrames() {
        assertEquals("RULE 90 BOUNDARY ring WIDTH 9\nFRAME 0\n000010000\nFRAME 1\n000101000\n", output("rule", "90", "9", "1"));
    }

    @Test
    @DisplayName("CLI экспортирует отсортированное неограниченное поле муравья")
    void exportsAntSnapshot() {
        assertEquals("ANT BOUNDARY unbounded DIRECTION 0=up,1=right,2=down,3=left\n"
            + "FRAME 2\nPOSITION 1 1 2\nBLACK 0 0\nBLACK 0 1\n", output("ant", "2"));
    }

    @Test
    @DisplayName("Начальные снимки Life и parity содержат явные размеры и поколение")
    void exportsMatrixMetadata() {
        String life = output("life", "glider", "0", "32", "64");
        assertTrue(life.startsWith("LIFE glider BOUNDARY torus ROWS 32 COLS 64\nFRAME 0\n"));
        assertEquals(34, life.lines().count());
        assertTrue(output("parity", "tromino", "0").startsWith("PARITY tromino BOUNDARY torus ROWS 96 COLS 96\nFRAME 0\n"));
    }

    @Test
    @DisplayName("CLI отвергает неизвестные команды, лишние аргументы и опасные размеры")
    void rejectsMalformedCommands() {
        for (String[] args : new String[][]{{}, {"unknown"}, {"rule", "90", "-1", "2"}, {"rule", "90", "9", "2", "extra"},
            {"life", "glider", "1", "32"}, {"life", "glider", "1", "0", "64"}, {"life", "glider", "1", "32", "999999"},
            {"parity", "glider", "1"}, {"ant", "-1"}, {"ant", "1000001"}, {"ant", "words"}}) {
            assertThrows(IllegalArgumentException.class, () -> output(args));
        }
    }

    private static String output(String... args) {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (PrintStream stream = new PrintStream(buffer, false, StandardCharsets.UTF_8)) {
            CellsDemo.run(args, stream);
        }
        return buffer.toString(StandardCharsets.UTF_8).replace("\r\n", "\n");
    }
}
