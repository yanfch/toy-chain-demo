package demo.model.blockstore;

import demo.model.Block;

import java.util.Collection;

/**
 * @author yanfucheng created on 2026-01-04
 */
public interface BlockStore {

    void saveBlock(Block block);

    Block loadBlock(String hash);

    Collection<Block> loadAllBlocks();

}
