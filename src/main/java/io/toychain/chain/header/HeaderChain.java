package io.toychain.chain.header;

import java.util.HashMap;
import java.util.Map;

/**
  * @author yanfucheng created on 2026-01-12
  */
public class HeaderChain {

    private final Map<String, HeaderIndex> indexByHash = new HashMap<>();
    private HeaderIndex bestTip;
    private final int defaultConfirmationThreshold;

    public HeaderChain(BlockHeader genesisHeader) {
        this(genesisHeader, 1);
    }

    public HeaderChain(BlockHeader genesisHeader, int defaultConfirmationThreshold) {
        HeaderIndex genesisIndex = new HeaderIndex(genesisHeader, null);
        indexByHash.put(genesisHeader.getHash(), genesisIndex);
        bestTip = genesisIndex;
        this.defaultConfirmationThreshold =  defaultConfirmationThreshold;
    }

    public void addHeader(BlockHeader header) {
        String hash = header.getHash();

        // ignore duplicate headers
        if (indexByHash.containsKey(hash)) {
            return;
        }

        HeaderIndex parentIndex = null;
        String parentHash = header.getParentHash();

        // genesis header (parentHash == null or empty)
        if (parentHash != null) {
            parentIndex = indexByHash.get(parentHash);
            if (parentIndex == null) {
                // parent unknown: orphan header, ignore for MVP14
                return;
            }
        }

        HeaderIndex index = new HeaderIndex(header, parentIndex);
        indexByHash.put(hash, index);

        // fork-choice: pick the header with the largest cumulative work
        if (bestTip == null || index.getCumulativeWork() > bestTip.getCumulativeWork()) {
            bestTip = index;
        }
    }

    public HeaderIndex getBestTip() {
        return bestTip;
    }

    public HeaderIndex getIndexByHash(String blockHash) {
        return indexByHash.get(blockHash);
    }

    public boolean isOnBestChain(HeaderIndex index) {
        if (index == null || bestTip == null) {
            return false;
        }

        HeaderIndex cur = bestTip;
        while (cur != null) {
            if (cur.getHeader().getHash().equals(index.getHeader().getHash())) {
                return true;
            }
            cur = cur.getParent();
        }
        return false;
    }

    public boolean isConfirmed(String blockHash) {
        return isConfirmed(blockHash, defaultConfirmationThreshold);
    }

    public boolean isConfirmed(String blockHash, int confirmationThreshold) {
        HeaderIndex index = getIndexByHash(blockHash);
        if (index == null) {
            return false;
        }

        if (!isOnBestChain(index)) {
            return false;
        }

        long confirmations =
            bestTip.getHeader().getHeight()
                - index.getHeader().getHeight();

        return confirmations >= confirmationThreshold;
    }
}
