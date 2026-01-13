package io.toychain.chain.client;

import io.toychain.chain.header.HeaderChain;

/**
 * ConfirmationView provides an SPV-style confirmation check
 * based on the canonical header chain.
 *
 * It does NOT maintain headers or fork-choice by itself.
 * It delegates all chain truth to HeaderChain.
 */
public class ConfirmationView {

    private final HeaderChain headerChain;
    private final int confirmationThreshold;

    public ConfirmationView(HeaderChain headerChain, int confirmationThreshold) {
        this.headerChain = headerChain;
        this.confirmationThreshold = confirmationThreshold;
    }

    /**
     * Whether a tx is trusted based on the block it is included in.
     *
     * @param blockHash the block containing the tx
     */
    public boolean isTxTrusted(String blockHash) {
        return headerChain.isConfirmed(blockHash, confirmationThreshold);
    }
}
