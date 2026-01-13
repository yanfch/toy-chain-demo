package io.toychain.chain.client;

import io.toychain.chain.header.BlockHeader;
import io.toychain.chain.header.HeaderChain;
import io.toychain.chain.header.HeaderIndex;
import io.toychain.chain.network.Peer;

/**
 * @author yanfucheng created on 2026-01-12
 */
public class SimpleHeaderOnlyClient implements HeaderOnlyClient {

    private final HeaderChain headerChain;

    public SimpleHeaderOnlyClient(BlockHeader genesisHeader) {
        this.headerChain = new HeaderChain(genesisHeader);
    }

    @Override
    public void syncFrom(Peer peer) {
        // Header-first sync: repeatedly fetch headers and add to headerChain
        String fromHash = null;
        final int BATCH_SIZE = 2000; // arbitrary large batch for MVP14

        while (true) {
            var headers = peer.getHeaders(fromHash, BATCH_SIZE);
            if (headers == null || headers.isEmpty()) {
                break;
            }

            for (var header : headers) {
                headerChain.addHeader(header);
                fromHash = header.getHash();
            }
        }
    }

    @Override
    public HeaderIndex getBestHeaderTip() {
        return headerChain.getBestTip();
    }

}
