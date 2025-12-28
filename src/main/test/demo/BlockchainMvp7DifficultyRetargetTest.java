package demo;

import demo.model.Block;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * @author yanfucheng created on 2025-12-28
 */
public class BlockchainMvp7DifficultyRetargetTest {

    @Test
    void difficulty_should_increase_when_blocks_mined_too_fast() {
        // Given
        Blockchain bc = new Blockchain(
            1,      // initial difficulty
            10_000,         // expected block time = 10s
            5               // retarget every 5 blocks
        );

        // 人为控制时间：快速挖 5 个块（每个 1s）
        long t = System.currentTimeMillis();
        for (int i = 0; i < 5; i++) {
            Block b = bc.mineOnTip(t);
            t += 1_000; // 1 秒一块，明显过快
        }

        int difficultyAfter = bc.getDifficulty();

        // Then
        assertEquals(
            2,
            difficultyAfter,
            "difficulty should increase when blocks are mined too fast"
        );
    }

    @Test
    void difficulty_should_decrease_when_blocks_mined_too_slow() {
        // Given
        Blockchain bc = new Blockchain(
            2,              // initial difficulty = 2
            10_000,         // expected block time = 10s
            5               // retarget every 5 blocks
        );

        // 人为控制时间：非常慢地挖 5 个块（每个 40s）
        long t = System.currentTimeMillis();
        for (int i = 0; i < 5; i++) {
            bc.mineOnTip(t);
            t += 40_000; // 40 秒一块，明显过慢
        }

        int difficultyAfter = bc.getDifficulty();

        // Then
        assertEquals(
            1,
            difficultyAfter,
            "difficulty should decrease when blocks are mined too slowly"
        );
    }

}
