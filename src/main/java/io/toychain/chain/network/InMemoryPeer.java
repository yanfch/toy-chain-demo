package io.toychain.chain.network;

import io.toychain.chain.Blockchain;
import io.toychain.chain.Block;
import io.toychain.chain.header.BlockHeader;

import java.util.ArrayList;
import java.util.List;

/**
  * @author yanfucheng created on 2026-01-12
  */
public class InMemoryPeer implements Peer {

    private final Blockchain fullNode;

    public InMemoryPeer(Blockchain fullNode) {
        this.fullNode = fullNode;
    }

    @Override
    public List<BlockHeader> getHeaders(String fromHash, int limit) {
        // delegate to full node: walk canonical chain forward
        List<BlockHeader> headers = new ArrayList<>();

        String currentHash;
        if (fromHash == null) {
            currentHash = fullNode.genesis().getHash();
        } else {
            currentHash = fromHash;
        }

        for (int i = 0; i < limit; i++) {
            String nextHash = fullNode.getNextBlockHash(currentHash);
            if (nextHash == null) {
                break;
            }

            Block block = fullNode.getBlockByHash(nextHash);
            headers.add(block.toHeader());
            currentHash = nextHash;
        }

        return headers;
    }

    @Override
    public Block getBlock(String blockHash) {
        return fullNode.getBlockByHash(blockHash);
    }

}
