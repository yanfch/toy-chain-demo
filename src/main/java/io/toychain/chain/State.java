package io.toychain.chain;

import java.util.HashMap;
import java.util.Map;

/**
 * @author yanfucheng created on 2025-12-19
 */
public class State {

    private final Map<String, Long> balance = new HashMap<>();
    private final Map<String, Long> nonce = new HashMap<>();

    public Long balanceOf(String address) {
        return balance.getOrDefault(address, 0L);
    }

    public Long nonceOf(String address) {
        return nonce.getOrDefault(address, 0L);
    }

    public void credit(String address, long amount) {
        balance.put(address, balanceOf(address) + amount);
    }

    public void debit(String address, long amount) {
        long b = balanceOf(address);
        if (b < amount) throw new IllegalStateException("insufficient balance: " + address);
        balance.put(address, b - amount);
    }

    public void setNonce(String address, Long n) {
        nonce.put(address, n);
    }

    public void setBalance(String address, Long value) {
        if (value == null || value <= 0) {
            balance.remove(address);
        } else {
            balance.put(address, value);
        }
    }

    public Map<String, Long> getBalance() {
        return balance;
    }

    public Map<String, Long> getNonce() {
        return nonce;
    }

    public State copy() {
        State s = new State();
        s.balance.putAll(this.balance);
        s.nonce.putAll(this.nonce);
        return s;
    }

    @Override public String toString() {
        return "State{balance=" + balance + ", nonce=" + nonce + "}";
    }

}
