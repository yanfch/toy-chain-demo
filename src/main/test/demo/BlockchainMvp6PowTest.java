package demo;

import demo.model.Block;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * @author yanfucheng created on 2025-12-26
 */
public class BlockchainMvp6PowTest {

    @Test
    void invalid_pow_block_should_be_rejected() {
        // Given: difficulty > 0
        Blockchain bc = new Blockchain(2); // hash 前 2 个 hex 必须是 0

        String genesisHash = bc.genesis().getHash();

        Block invalid = bc.buildBlock(genesisHash, 1L);

        assertFalse(
            invalid.getHash().startsWith("00"),
            "precondition failed: block accidentally satisfies PoW"
        );

        String bestBefore = bc.getBestTipHash();

        assertThrows(
            IllegalArgumentException.class,
            () -> bc.addBlock(invalid),
            "block without valid PoW must be rejected"
        );

        assertEquals(bestBefore, bc.getBestTipHash());
    }

    @Test
    void valid_pow_block_should_extend_chain() {
        // Given
        Blockchain bc = new Blockchain(2); // 前 2 个 hex 为 0
        String genesisHash = bc.genesis().getHash();

        // When: 使用 mineOnTip 挖一个块
        Block mined = bc.mineOnTip();

        // Then: hash 必须满足 PoW
        assertTrue(
            mined.getHash().startsWith("00"),
            "mined block must satisfy PoW difficulty"
        );

        // Then: 区块高度 +1
        assertEquals(1, mined.getHeight());

        // Then: tip 应该更新为该 block
        assertEquals(
            mined.getHash(),
            bc.getBestTipHash(),
            "valid PoW block should extend the chain"
        );

        // And: parent 正确
        assertEquals(
            genesisHash,
            mined.getParentHash(),
            "mined block must extend from genesis"
        );
    }

    @Test
    void heavier_pow_fork_should_win() {
        // Given
        Blockchain bc = new Blockchain(1); // 简单一点，prefix = "0"

        String genesis = bc.genesis().getHash();

        // A 链：两个低难度块
        Block a1 = bc.mineOn(genesis, 1L);
        Block a2 = bc.mineOn(a1.getHash(), 1L);

        String tipAfterA = bc.getBestTipHash();
        assertEquals(a2.getHash(), tipAfterA);

        // B 链：一个更高 work 的块（模拟更强算力）
        Block b1 = bc.mineOn(genesis, 5L);

        // Then：B 链应该胜出
        assertEquals(
            b1.getHash(),
            bc.getBestTipHash(),
            "fork with higher cumulative PoW should win"
        );

        assertTrue(
            bc.getScore(b1.getHash()) > bc.getScore(a2.getHash()),
            "cumulative PoW must be higher on heavier fork"
        );
    }

}
