package demo;

import demo.model.BlockHeader;

import java.util.HashMap;
import java.util.Map;

/**
 * LightClient implements a simplified payment verification (SPV) model.
 *
 * It does NOT execute transactions or maintain full state.
 * Trust is based on:
 *   - block inclusion (Merkle, assumed external)
 *   - best chain tracking
 *   - confirmation depth
 *
 * Trust can be REVOKED after reorg.
 *
 * @author yanfucheng created on 2025-12-25
 */
public class LightClient {

    private final int confirmationThreshold;

    // hash -> header
    private final Map<String, BlockHeader> headers = new HashMap<>();

    private BlockHeader bestTip;

    public LightClient(int confirmationThreshold) {
        this.confirmationThreshold = confirmationThreshold;
    }

    /**
     * Simulate receiving a new block header from network
     */
    public void onNewBlockHeader(BlockHeader header) {
        headers.put(header.getHash(), header);

        if (bestTip == null || header.getHeight() > bestTip.getHeight()) {
            bestTip = header;
        }
    }

    /**
     * Whether a tx is trusted based on its containing block
     */
    public boolean isTxTrusted(String txId, String blockHash) {
        BlockHeader header = headers.get(blockHash);
        if (header == null) {
            return false;
        }

        if (!isOnBestChain(header)) {
            return false;
        }

        long confirmations = confirmations(header);
        return confirmations >= confirmationThreshold;
    }

    /**
     * confirmations = bestTip.height - block.height
     */
    private long confirmations(BlockHeader header) {
        if (bestTip == null) return 0;
        return bestTip.getHeight() - header.getHeight();
    }

    /**
     * Walk back from bestTip to see if header is on best chain
     */
    private boolean isOnBestChain(BlockHeader header) {
        BlockHeader cur = bestTip;

        while (cur != null) {
            if (cur.getHash().equals(header.getHash())) {
                return true;
            }
            cur = headers.get(cur.getPrevHash());
        }
        return false;
    }


}
