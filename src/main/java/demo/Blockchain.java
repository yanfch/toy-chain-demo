package demo;

import demo.model.*;
import org.bouncycastle.math.ec.ECPoint;

import java.util.*;

/**
 * @author yanfucheng created on 2025-12-19
 */
public class Blockchain {

    private final Map<String, Block> blocksByHash = new HashMap<>();
    private final Map<String, List<String>> childrenByHash = new HashMap<>();
    private final Map<String, Long> scoreByHash = new HashMap<>();
    private final Map<String, Long> faucetBalances = new HashMap<>();
    private final String genesisHash;
    private String bestTipHash;


    private final List<Transaction> mempool = new ArrayList<>();
    private State state = new State();

    // toy PoW：hash 前 difficulty 个 hex 为 '0'
    private final int difficulty;

    public Blockchain(int difficulty) {
        this.difficulty = Math.max(0, difficulty);
        // genesis
        var emptyRoot = Merkle.merkleRoot(List.of());
        Block genesis = new Block(0, "0".repeat(64), System.currentTimeMillis(), List.of(), emptyRoot, 1L);
        genesis.hash = genesis.computeHash();
        blocksByHash.put(genesis.hash, genesis);
        childrenByHash.put(genesis.hash, new ArrayList<>());
        scoreByHash.put(genesis.hash, 0L);
        genesisHash = genesis.hash;
        bestTipHash = genesis.hash;
    }

    public State getState() {
        return state;
    }

    public Block genesis() {
        return blocksByHash.get(genesisHash);
    }

    public Block tip() {
        return blocksByHash.get(bestTipHash);
    }

    public List<Block> blocks() {
        return List.copyOf(blocksByHash.values());
    }

    /** for demo */
    public void faucet(String address, long amount) {
        state.credit(address, amount);
        faucetBalances.merge(address, amount, Long::sum);
    }

    public void submitTransaction(Transaction transaction) {
        if (!validateTxAgainstState(transaction, state)) {
            throw new IllegalArgumentException("invalid tx: " + transaction);
        }
        mempool.add(transaction);
    }

    /** 挖一个块：把 mempool 打包并执行 */
    public Block mineOnTip() {
        return mineOnTip(1L);
    }

    public Block mineOnTip(Long work) {
        Block parent = tip();
        long height = parent.getHeight() + 1;

        List<Merkle.Hash32> leaves = mempool.stream()
            .map(tx -> new Merkle.Hash32(HexFormat.of().parseHex(tx.txId())))
            .toList();
        var root = Merkle.merkleRoot(leaves);

        Block block = new Block(height, parent.hash, System.currentTimeMillis(), List.copyOf(mempool), root, work);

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
        addBlock(block);
        mempool.clear();
        return block;
    }

    /** 挖块：指定 parent（用于模拟 fork） */
    public Block mineOn(String parentHash) {
        return mineOn(parentHash, 1L);
    }

    public Block mineOn(String parentHash, Long work) {
        Block parent = blocksByHash.get(parentHash);
        if (parent == null) {
            throw new IllegalArgumentException("unknown parent: " + parentHash);
        }
        long height = parent.getHeight() + 1;

        List<Merkle.Hash32> leaves = mempool.stream()
            .map(tx -> new Merkle.Hash32(HexFormat.of().parseHex(tx.txId())))
            .toList();
        var root = Merkle.merkleRoot(leaves);

        Block block = new Block(height, parent.hash, System.currentTimeMillis(), List.copyOf(mempool), root, work);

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

        addBlock(block);
        mempool.clear();
        return block;
    }

    public void addBlock(Block block) {
        if (difficulty > 0) {
            String prefix = "0".repeat(difficulty);
            if (!block.getHash().startsWith(prefix)) {
                throw new IllegalArgumentException("invalid PoW: " + block.getHash());
            }
        }

        blocksByHash.put(block.getHash(), block);
        childrenByHash.computeIfAbsent(block.getParentHash(), k -> new ArrayList<>()).add(block.getHash());

        if (!blocksByHash.containsKey(block.getParentHash())) {
            return;
        }
        // parent exists: compute score and try to extend chain
        Long parentScore = scoreByHash.getOrDefault(block.getParentHash(), -1L);
        long cumulativeWork = parentScore + block.getWork();
        scoreByHash.put(block.getHash(), cumulativeWork);

        if (bestTipHash == null || cumulativeWork > scoreByHash.get(bestTipHash)) {
            bestTipHash = block.getHash();
            recomputeState();
            processOrphans(block.getHash());
        }
    }

    private void processOrphans(String parentHash) {
        List<String> children = childrenByHash.get(parentHash);
        if (children == null) return;

        for (String childHash : children) {
            if (scoreByHash.containsKey(childHash)) {
                continue; // already processed
            }
            Block child = blocksByHash.get(childHash);
            if (child == null) {
                continue;
            }
            long parentScore = scoreByHash.getOrDefault(parentHash, -1L);
            if (parentScore < 0) continue;

            long score = parentScore + child.getWork();
            scoreByHash.put(childHash, score);

            if (bestTipHash == null || score > scoreByHash.get(bestTipHash)) {
                bestTipHash = childHash;
                recomputeState();
            }
            processOrphans(childHash);
        }
    }

    private void recomputeState() {
        List<Block> path = new ArrayList<>();
        String current = bestTipHash;
        while (current != null) {
            Block block = blocksByHash.get(current);
            path.add(block);
            current = block.getParentHash().equals("0".repeat(64)) ? null : block.getParentHash();
        }
        State next = new State();
        for (var e : faucetBalances.entrySet()) {
            next.credit(e.getKey(), e.getValue());
        }

        for (int i = path.size() - 1; i >= 0; i--) {
            for (Transaction transaction : path.get(i).getTransactions()) {
                applyTransaction(transaction, next);
            }
        }
        this.state = next;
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

    public String getBestTipHash() {
        return bestTipHash;
    }

    public Long getScore(String hash) {
        return scoreByHash.get(hash);
    }

    public static String pubKeyHex(ECPoint pub) {
        return HexFormat.of().formatHex(pub.getEncoded(true));
    }

    public boolean verifyTxInBlock(String blockHash, String txId, Merkle.Proof proof) {
        Block block = blocksByHash.get(blockHash);
        return Merkle.verifyTxInBlock(txId, proof, block.getTxRoot());
    }

    public Merkle.Proof getTxProof(String blockHash, String txId) {
        Block block = blocksByHash.get(blockHash);

        List<Merkle.Hash32> leaves = block.getTransactions().stream()
            .map(tx -> new Merkle.Hash32(HexFormat.of().parseHex(tx.txId())))
            .toList();

        for (int i = 0; i < leaves.size(); i++) {
            if (block.getTransactions().get(i).txId().equals(txId)) {
                return Merkle.buildProof(leaves, i);
            }
        }

        throw new IllegalArgumentException("tx not found in block");
    }

    /**
     * Build a block WITHOUT adding it to the chain.
     * Used for testing orphan / arrival-order scenarios.
     */
    public Block buildBlock(String parentHash, long work) {
        Block parent = blocksByHash.get(parentHash);

        // 如果 parent 已知，用 parent.height + 1
        // 如果 parent 未知（orphan 场景），高度只是占位值
        long height = (parent != null)
            ? parent.getHeight() + 1
            : 0; // orphan 场景下高度并不影响共识（用work）

        List<Merkle.Hash32> leaves = mempool.stream()
            .map(tx -> new Merkle.Hash32(HexFormat.of().parseHex(tx.txId())))
            .toList();
        var root = Merkle.merkleRoot(leaves);

        Block block = new Block(
            height,
            parentHash,
            System.currentTimeMillis(),
            List.copyOf(mempool),
            root,
            work
        );

        block.nonce = new Random().nextLong(); // for test
        block.hash = block.computeHash();
        return block;
    }

}
