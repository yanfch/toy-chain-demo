package demo.model.client;

import demo.model.header.HeaderIndex;
import demo.model.network.Peer;

/**
  * @author yanfucheng created on 2026-01-12
  */
public interface HeaderOnlyClient {
    void syncFrom(Peer peer);

    HeaderIndex getBestHeaderTip();
}
