package io.toychain.chain.blockstore;

import io.toychain.chain.Block;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

/**
 * @author yanfucheng created on 2026-01-04
 */
public class InMemoryBlockStore implements BlockStore {

    private final Map<String, Block> blocks = new HashMap<>();

    @Override
    public void saveBlock(Block block) {
        blocks.put(block.getHash(), block);
    }

    @Override
    public Block loadBlock(String hash) {
        return blocks.get(hash);
    }

    @Override
    public Collection<Block> loadAllBlocks() {
        return blocks.values();
    }

}
