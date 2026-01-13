package io.toychain.chain;

import io.toychain.chain.client.HeaderOnlyClient;
import io.toychain.chain.client.SimpleHeaderOnlyClient;
import io.toychain.chain.header.BlockHeader;
import io.toychain.chain.header.HeaderIndex;
import io.toychain.chain.network.InMemoryPeer;
import io.toychain.chain.network.Peer;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * @author yanfucheng created on 2026-01-12
 */
class BlockchainMvp14HeaderOnlyClientSyncTest {

    @Test
    void light_client_should_choose_same_best_tip_as_full_node() {
        // --- Full node ---
        Blockchain fullNode = new Blockchain(0);

        Block b1 = fullNode.mineOnTip();
        Block b2 = fullNode.mineOnTip();
        Block b3 = fullNode.mineOnTip();

        String fullBestTipHash = b3.getHash();

        // --- Peer backed by full node ---
        Peer peer = new InMemoryPeer(fullNode);

        // --- Light client ---
        Block genesis = fullNode.genesis();
        HeaderOnlyClient headerOnlyClient = new SimpleHeaderOnlyClient(genesis.toHeader());
        headerOnlyClient.syncFrom(peer);

        HeaderIndex bestHeaderTip = headerOnlyClient.getBestHeaderTip();

        assertNotNull(bestHeaderTip);
        assertEquals(fullBestTipHash, bestHeaderTip.getHeader().getHash());
        assertEquals(4L, bestHeaderTip.getCumulativeWork());
    }


    @Test
    void light_client_should_choose_heavier_fork_by_cumulative_work() {
        // --- Full node ---
        Blockchain fullNode = new Blockchain(0);

        // canonical chain: genesis -> A1 -> A2 (work=1 each)
        Block a1 = fullNode.mineOnTip(); // height 1
        Block a2 = fullNode.mineOnTip(); // height 2

        // create a heavier fork off A1: genesis -> A1 -> B2 -> B3 (work=2 each)
        // switch mining parent to A1 and mine heavier blocks
        Block b2 = fullNode.mineOn(a1.getHash(), /*work*/ 2L);
        Block b3 = fullNode.mineOn(b2.getHash(), /*work*/ 2L);

        // ensure full node best tip is the heavier fork tip
        String fullBestTipHash = b3.getHash();

        // --- Peer backed by full node ---
        Peer peer = new InMemoryPeer(fullNode);

        // --- Light client ---
        Block genesis = fullNode.genesis();
        HeaderOnlyClient headerOnlyClient = new SimpleHeaderOnlyClient(genesis.toHeader());
        headerOnlyClient.syncFrom(peer);

        HeaderIndex bestHeaderTip = headerOnlyClient.getBestHeaderTip();

        assertNotNull(bestHeaderTip);
        assertEquals(fullBestTipHash, bestHeaderTip.getHeader().getHash());

        // cumulative work: genesis(1) + A1(1) + B2(2) + B3(2) = 6
        assertEquals(6L, bestHeaderTip.getCumulativeWork());
    }

    @Test
    void orphan_or_out_of_order_headers_should_be_ignored() {
        // --- Full node (only used to generate valid headers) ---
        Blockchain fullNode = new Blockchain(0);

        Block b1 = fullNode.mineOnTip();
        Block b2 = fullNode.mineOnTip();

        BlockHeader h1 = b1.toHeader();
        BlockHeader h2 = b2.toHeader();

        // --- Fake peer that returns headers out of order ---
        Peer fakePeer = new Peer() {

            private boolean firstCall = true;

            @Override
            public List<BlockHeader> getHeaders(String fromHash, int limit) {
                if (fromHash == null && firstCall) {
                    firstCall = false;
                    // 第一次返回乱序 header
                    return List.of(h2, h1);
                }
                // 之后返回空，表示“没有更多 header 了”
                return List.of();
            }

            @Override
            public Block getBlock(String blockHash) {
                throw new UnsupportedOperationException();
            }
        };

        // --- Light client ---
        Block genesis = fullNode.genesis();
        HeaderOnlyClient headerOnlyClient = new SimpleHeaderOnlyClient(genesis.toHeader());

        headerOnlyClient.syncFrom(fakePeer);

        HeaderIndex bestTip = headerOnlyClient.getBestHeaderTip();

        assertNotNull(bestTip);
        assertEquals(h1.getHash(), bestTip.getHeader().getHash());

        // genesis(1) + b1(1)
        assertEquals(2L, bestTip.getCumulativeWork());
    }
}
