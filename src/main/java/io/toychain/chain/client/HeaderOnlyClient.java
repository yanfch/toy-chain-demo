package io.toychain.chain.client;

import io.toychain.chain.header.HeaderIndex;
import io.toychain.chain.network.Peer;

/**
  * @author yanfucheng created on 2026-01-12
  */
public interface HeaderOnlyClient {
    void syncFrom(Peer peer);

    HeaderIndex getBestHeaderTip();
}
