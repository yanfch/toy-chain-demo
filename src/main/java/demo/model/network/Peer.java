package demo.model.network;

import demo.model.Block;
import demo.model.header.BlockHeader;

import java.util.List;

/**
 * @author yanfucheng created on 2026-01-12
 */
public interface Peer {

    /**
     * Return headers after fromHash (exclusive), ordered by height.
     * If fromHash is null, start from genesis.
     */
    List<BlockHeader> getHeaders(String fromHash, int limit);

    /**
     * Optional: full block fetch (for full sync / proof)
     */
    Block getBlock(String blockHash);
}
