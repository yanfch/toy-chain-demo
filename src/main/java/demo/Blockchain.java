package demo;

import demo.model.Block;
import demo.model.Crypto;
import demo.model.State;
import demo.model.Transaction;
import org.bouncycastle.math.ec.ECPoint;

import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

/**
 * @author yanfucheng created on 2025-12-19
 */
public class Blockchain {

    private final List<Block> chain = new ArrayList<>();
    private final List<Transaction> mempool = new ArrayList<>();
    private State state = new State();

    // toy PoW：hash 前 difficulty 个 hex 为 '0'
    private final int difficulty;

    public Blockchain(int difficulty) {
        this.difficulty = Math.max(0, difficulty);
        // genesis
        Block genesis = new Block(0, "0".repeat(64), System.currentTimeMillis(), List.of());
        genesis.hash = genesis.computeHash();
        chain.add(genesis);
    }

    public State getState() {
        return state;
    }

    public Block tip() {
        return chain.getLast();
    }

    public List<Block> blocks() {
        return List.copyOf(chain);
    }

    /** for demo */
    public void faucet(String address, long amount) {
        state.credit(address, amount);
    }

    public void submitTransaction(Transaction transaction) {
        if (!validateTxAgainstState(transaction, state)) {
            throw new IllegalArgumentException("invalid tx: " + transaction);
        }
        mempool.add(transaction);
    }

    /** 挖一个块：把 mempool 打包并执行 */
    public Block mineBlock() {
        long height = tip().getHeight() + 1;
        Block block = new Block(height, tip().getHash(), System.currentTimeMillis(), List.copyOf(mempool));

        if (difficulty > 0) {
            String prefix = "0".repeat(difficulty);
            while (true) {
                String h = block.computeHash();
                if (h.startsWith(prefix)) {
                    block.hash = h;
                    break;
                }
                block.nonce++;
            }
        } else {
            block.hash = block.computeHash();
        }

        State next = state.copy();
        for (Transaction transaction : block.getTransactions()) {
            if (!validateTxAgainstState(transaction, next)) {
                throw new IllegalStateException("block contains invalid tx at execution time: " + transaction);
            }
            applyTransaction(transaction, next);
        }
        // append
        chain.add(block);
        state = next;
        mempool.clear();
        return block;
    }

    private boolean validateTxAgainstState(Transaction transaction, State state) {
        if (!transaction.basicSanity()) {
            return false;
        }
        // pubKey -> address 必须等于 from（证明“我就是 from 的私钥持有者”）
        ECPoint pub = transaction.pubKeyPoint();
        String derived = Crypto.addressFromPublic(pub);
        if (!derived.equalsIgnoreCase(transaction.from())) {
            return false;
        }
        // 签名必须正确
        if (!Crypto.verify(pub, transaction.signingHash32(), transaction.signature())) {
            return false;
        }
        // nonce 必须等于 state 中的 nonce + 1（简单起见用递增）
        long expected = state.nonceOf(transaction.from()) + 1;
        if (transaction.nonce() != expected) {
            return false;
        }
        // 余额足够
        return state.balanceOf(transaction.from()) >= transaction.amount();
    }

    private void applyTransaction(Transaction transaction, State state) {
        state.debit(transaction.from(), transaction.amount());
        state.credit(transaction.to(), transaction.amount());
        state.setNonce(transaction.from(), transaction.nonce());
    }

    public List<Transaction> getMempool() {
        return mempool;
    }

    public static String pubKeyHex(ECPoint pub) {
        return HexFormat.of().formatHex(pub.getEncoded(true));
    }

}
