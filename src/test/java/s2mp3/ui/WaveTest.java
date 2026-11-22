package s2mp3.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WaveTest {

    @Test
    void matchesTheDesignAlgorithm() {
        // Saídas da função wave() do design (Claude Designer), calculadas com a mesma aritmética.
        assertEquals("▄▂▃▅▃▃▄▂▃▆▄▆▅▄▃▇▅▆▄▄▃▄▃▂", Wave.of(3, 24));
        assertEquals("▃▄▂▄▄▃▂▄█▃▇█▅▃▃▅▇▄▄▅▅▄▃▂", Wave.of(4, 24));
        assertEquals("▂▂▅▃▅▅▃▄▅█▆▄█▄▇▇▄▄▇▄▄▄▂▃", Wave.of(10, 24));
    }

    @Test
    void sameTrackAlwaysGetsTheSameWave() {
        assertEquals(Wave.of(7, 24), Wave.of(7, 24));
        assertNotEquals(Wave.of(7, 24), Wave.of(8, 24));
    }

    @Test
    void hasTheRequestedLengthAndOnlyBlockCharacters() {
        String wave = Wave.of(42, 30);

        assertEquals(30, wave.length());
        assertTrue(wave.chars().allMatch(c -> Wave.BLOCKS.indexOf(c) >= 0), wave);
    }
}
