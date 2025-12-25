package demo;

import demo.model.Block;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * @author yanfucheng created on 2025-12-25
 */
public class BlockchainMvp5CumulativeWorkTest {

    @Test
    void heavier_chain_should_win_over_longer_chain() {
        Blockchain bc = new Blockchain(0);

        // ----- main chain: long but light -----

        Block a1 = bc.mineOnTip(); // work = 1
        Block a2 = bc.mineOnTip(); // work = 1
        Block a3 = bc.mineOnTip(); // work = 1

        String mainTip = bc.getBestTipHash();
        long mainScore = bc.getScore(mainTip);

        // sanity check
        assertEquals(3L, mainScore, "main chain cumulative work should be 3");

        // ----- fork chain: shorter but heavier -----

        // mine fork blocks with higher work
        Block b1 = bc.mineOn(bc.genesis().getHash(), 5L);
        Block b2 = bc.mineOn(b1.getHash(), 5L);

        String forkTip = b2.getHash();
        long forkScore = bc.getScore(forkTip);

        assertEquals(10L, forkScore, "fork chain cumulative work should be 10");

        // ----- assertion: heavier chain must win -----

        assertEquals(
            forkTip,
            bc.getBestTipHash(),
            "short but heavier chain should become best chain"
        );
    }

    @Test
    void orphan_heavy_chain_should_win_after_parent_arrives() {
        Blockchain bc = new Blockchain(0);

        // ----- build light main chain -----
        Block a1 = bc.mineOnTip(); // A1
        Block a2 = bc.mineOnTip(); // A2
        Block a3 = bc.mineOnTip(); // A3

        String mainTip = bc.getBestTipHash();
        assertEquals(3L, bc.getScore(mainTip));

        // ----- build heavy fork blocks WITHOUT auto-attaching -----
        String genesisHash = bc.genesis().getHash();

        // 注意：这里必须是“只构造，不入链”
        Block b1 = bc.buildBlock(genesisHash, 5L);      // parent
        Block b2 = bc.buildBlock(b1.getHash(), 5L);     // child (will arrive first)

        // ----- simulate network arrival order -----
        bc.addBlock(b2); // orphan arrives first
        bc.addBlock(b1); // parent arrives later

        // ----- assertions -----
        assertEquals(
            b2.getHash(),
            bc.getBestTipHash(),
            "orphan heavy chain should win after parent arrives"
        );

        assertEquals(
            10L,
            bc.getScore(b2.getHash()),
            "cumulative work of heavy orphan chain should be preserved"
        );
    }

}
