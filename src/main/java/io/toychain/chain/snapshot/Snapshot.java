package io.toychain.chain.snapshot;

import io.toychain.chain.State;

import java.util.Map;

/**
 * @author yanfucheng created on 2025-12-31
 */
public class Snapshot {

    private final String blockHash;
    private final long height;

    private final Map<String, Long> balance;
    private final Map<String, Long> nonce;

    public Snapshot(String blockHash, long height, Map<String, Long> balance, Map<String, Long> nonce) {
        this.blockHash = blockHash;
        this.height = height;
        this.balance = balance;
        this.nonce = nonce;
    }

    public String getBlockHash() {
        return blockHash;
    }

    public long getHeight() {
        return height;
    }

    public Map<String, Long> getBalance() {
        return balance;
    }

    public Map<String, Long> getNonce() {
        return nonce;
    }

    public State toState() {
        State state = new State();

        for (Map.Entry<String, Long> e : balance.entrySet()) {
            state.setBalance(e.getKey(), e.getValue());
        }

        for (Map.Entry<String, Long> e : nonce.entrySet()) {
            state.setNonce(e.getKey(), e.getValue());
        }

        return state;
    }

}
