package demo;

import demo.model.Block;
import demo.model.GenesisConfig;
import demo.model.Merkle;
import demo.model.blockstore.BlockStore;
import demo.model.blockstore.InMemoryBlockStore;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * MVP11: index rebuild must be order-independent
 *
 * @author yanfucheng created on 2026-01-05
 */
public class BlockchainMvp11IndexRebuildTest {

    @Test
    void index_rebuild_should_be_order_independent() {
        BlockStore store = new InMemoryBlockStore();

        GenesisConfig genesis = new GenesisConfig(
            0L,
            1L,
            Merkle.merkleRoot(List.of()),
            "0".repeat(64)
        );

        // --- build a chain normally ---
        Blockchain chain = new Blockchain(store, 0, 0L, 0, genesis);

        chain.mineOnTip();               // A1
        chain.mineOnTip();               // A2
        String forkPoint = chain.getBestTipHash();

        chain.mineOnTip();               // A3 (light chain)

        // heavier fork
        chain.mineOn(forkPoint);         // B2
        chain.mineOn(chain.getBestTipHash()); // B3
        chain.mineOn(chain.getBestTipHash()); // B4 (heavier)

        String expectedBestTip = chain.getBestTipHash();

        // --- simulate disk disorder ---
        List<String> allHashes = new ArrayList<>(store.loadAllBlocks().stream()
            .map(Block::getHash)
            .toList());

        Collections.shuffle(allHashes);

        BlockStore shuffledStore = new InMemoryBlockStore();
        for (String h : allHashes) {
            shuffledStore.saveBlock(store.loadBlock(h));
        }

        // --- rebuild from shuffled blocks ---
        Blockchain rebuilt = new Blockchain(shuffledStore, 0, 0L, 0, genesis);

        rebuilt.loadFromBlockStore();
        rebuilt.rebuildIndexFromBlocks();   // ⭐ MVP11 核心方法

        assertEquals(
            expectedBestTip,
            rebuilt.getBestTipHash(),
            "best tip must be deterministic regardless of block load order"
        );
    }

    @Test
    void orphan_first_blocks_should_attach_after_rebuild() {
        BlockStore store = new InMemoryBlockStore();

        GenesisConfig genesis = new GenesisConfig(
            0L,
            1L,
            Merkle.merkleRoot(List.of()),
            "0".repeat(64)
        );

        // --- build a simple chain ---
        Blockchain chain = new Blockchain(store, 0, 0L, 0, genesis);

        chain.mineOnTip();               // A1
        chain.mineOnTip();               // A2
        chain.mineOnTip();               // A3

        String expectedBestTip = chain.getBestTipHash();

        // collect blocks
        List<Block> blocks = new ArrayList<>(store.loadAllBlocks());

        // --- simulate orphan-first arrival ---
        // reverse order: child blocks arrive before parents
        Collections.reverse(blocks);

        BlockStore orphanFirstStore = new InMemoryBlockStore();
        for (Block b : blocks) {
            orphanFirstStore.saveBlock(b);
        }

        // --- rebuild from orphan-first store ---
        Blockchain rebuilt = new Blockchain(orphanFirstStore, 0, 0L, 0, genesis);

        rebuilt.loadFromBlockStore();
        rebuilt.rebuildIndexFromBlocks();

        assertEquals(
            expectedBestTip,
            rebuilt.getBestTipHash(),
            "orphan-first blocks should attach correctly after index rebuild"
        );
    }

    @Test
    void fork_orphan_and_rebuild_should_choose_correct_best_tip() {
        BlockStore store = new InMemoryBlockStore();

        GenesisConfig genesis = new GenesisConfig(
            0L,
            1L,
            Merkle.merkleRoot(List.of()),
            "0".repeat(64)
        );

        // --- build chain normally ---
        Blockchain chain = new Blockchain(store, 0, 0L, 0, genesis);

        chain.mineOnTip();               // A1
        chain.mineOnTip();               // A2
        String forkPoint = chain.getBestTipHash();

        chain.mineOnTip();               // A3 (light chain)

        // heavier fork
        chain.mineOn(forkPoint);         // B3
        chain.mineOn(chain.getBestTipHash()); // B4
        chain.mineOn(chain.getBestTipHash()); // B5 (heaviest)

        String expectedBestTip = chain.getBestTipHash();

        // --- collect all blocks ---
        List<Block> allBlocks = new ArrayList<>(store.loadAllBlocks());

        // --- simulate extreme disorder ---
        Collections.shuffle(allBlocks);

        BlockStore shuffledStore = new InMemoryBlockStore();
        for (Block b : allBlocks) {
            shuffledStore.saveBlock(b);
        }

        // --- rebuild from shuffled blocks ---
        Blockchain rebuilt = new Blockchain(shuffledStore, 0, 0L, 0, genesis);
        rebuilt.loadFromBlockStore();
        rebuilt.rebuildIndexFromBlocks();

        assertEquals(
            expectedBestTip,
            rebuilt.getBestTipHash(),
            "fork + orphan + rebuild must converge to the heaviest chain"
        );
    }

}
