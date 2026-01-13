package io.toychain.chain;

import io.toychain.chain.blockstore.BlockStore;
import io.toychain.chain.blockstore.InMemoryBlockStore;
import io.toychain.chain.config.Config;
import io.toychain.chain.snapshot.*;
import org.bouncycastle.math.ec.ECPoint;

import java.util.*;

/**
 * @author yanfucheng created on 2025-12-19
 */
public class Blockchain {

    private final Map<String, BlockIndex> indexByHash = new HashMap<>();
    private final Map<String, Block> blocksByHash = new HashMap<>();
    private final Map<String, List<String>> childrenByHash = new HashMap<>();
    private final Map<String, Long> faucetBalances = new HashMap<>();
    private final String genesisHash;
    private BlockIndex bestTip;

    private final List<Transaction> mempool = new ArrayList<>();
    private State state = new State();

    private int difficulty;
    private final long expectedBlockTimeMillis;
    private final int retargetInterval;

    private final BlockStore blockStore;
    private final SnapshotStore snapshotStore;
    private final SnapshotPolicy snapshotPolicy;
    private final SnapshotRetentionPolicy snapshotRetentionPolicy;
    private final StateSnapshotter snapshotter = new StateSnapshotter();

    public Blockchain(BlockStore blockStore, SnapshotStore snapshotStore, Config config) {
        this.blockStore = blockStore;
        this.snapshotStore = snapshotStore;
        this.difficulty = config.difficulty();
        this.expectedBlockTimeMillis = config.expectedBlockTimeMillis();
        this.retargetInterval = config.retargetInterval();
        this.snapshotPolicy = config.snapshotPolicy();
        this.snapshotRetentionPolicy = config.snapshotRetentionPolicy();

        // genesis
        Block genesis = new Block(
            0,
            config.genesisConfig().parentHash(),
            config.genesisConfig().timestamp(),
            List.of(),
            config.genesisConfig().txRoot(),
            config.genesisConfig().work()
        );
        genesis.hash = genesis.computeHash();
        blocksByHash.put(genesis.hash, genesis);
        childrenByHash.put(genesis.hash, new ArrayList<>());
        genesisHash = genesis.hash;

        BlockIndex genesisIndex = new BlockIndex(
            genesis.hash,
            genesis.getParentHash(),
            0L,
            0L,
            null
        );
        indexByHash.put(genesis.hash, genesisIndex);
        bestTip = genesisIndex;
    }

    public Blockchain(int difficulty) {
        this(new InMemoryBlockStore(), new InMemorySnapshotStore(), Config.ofDifficulty(difficulty));
    }

    public Blockchain(int difficulty, long expectedBlockTime, int retargetInterval) {
        this(new InMemoryBlockStore(), new InMemorySnapshotStore(),
            Config.ofRetarget(difficulty, expectedBlockTime, retargetInterval));
    }

    public Blockchain(BlockStore blockStore, int difficulty, long expectedBlockTime, int retargetInterval,
                      GenesisConfig genesisConfig) {
        this(blockStore, new InMemorySnapshotStore(),
            new Config(difficulty, expectedBlockTime, retargetInterval, genesisConfig, null, null));
    }

    public Blockchain(BlockStore blockStore, SnapshotStore snapshotStore, int difficulty,
                      long expectedBlockTime, int retargetInterval, GenesisConfig genesisConfig) {
        this(blockStore, snapshotStore,
            new Config(difficulty, expectedBlockTime, retargetInterval, genesisConfig, null, null));
    }

    public int getDifficulty() {
        return difficulty;
    }

    public State getState() {
        return state;
    }

    /**
     * Restore absolute state from snapshot.
     * Used only during cold start (MVP9).
     */
    public void restoreState(State restored) {
        if (restored == null) {
            throw new IllegalArgumentException("restored state must not be null");
        }
        this.state = restored;
    }

    public Block genesis() {
        return blocksByHash.get(genesisHash);
    }

    public Block tip() {
        return blocksByHash.get(bestTip.hash());
    }

    public Block getBlockByHash(String hash) {
        return blocksByHash.get(hash);
    }

    /**
     * Return the next block hash on the current canonical chain after the given hash.
     * If the given hash is the best tip or not on the canonical chain, returns null.
     *
     * This method is intentionally simple and only serves MVP14 header-first sync.
     */
    public String getNextBlockHash(String hash) {
        BlockIndex index = indexByHash.get(hash);
        if (index == null) {
            return null;
        }

        // walk forward by checking children and picking the one on the best chain
        List<String> children = childrenByHash.get(hash);
        if (children == null || children.isEmpty()) {
            return null;
        }

        for (String childHash : children) {
            BlockIndex childIndex = indexByHash.get(childHash);
            if (childIndex == null) {
                continue;
            }

            // canonical chain check: child must be ancestor of bestTip
            BlockIndex cursor = bestTip;
            while (cursor != null) {
                if (cursor.hash().equals(childHash)) {
                    return childHash;
                }
                cursor = cursor.parent();
            }
        }

        return null;
    }

    public BlockIndex getBestTipIndex() {
        return bestTip;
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
        return mineOnTip(System.currentTimeMillis(), 1L);
    }

    public Block mineOnTip(long timestampMillis) {
        return mineOnTip(timestampMillis, 1L);
    }

    public Block mineOnTip(long timestampMills, Long work) {
        Block parent = tip();
        long height = parent.getHeight() + 1;

        List<Merkle.Hash32> leaves = mempool.stream()
            .map(tx -> new Merkle.Hash32(HexFormat.of().parseHex(tx.txId())))
            .toList();
        var root = Merkle.merkleRoot(leaves);

        Block block = new Block(height, parent.hash, timestampMills, List.copyOf(mempool), root, work);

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
        BlockIndex parentIndex = indexByHash.get(block.getParentHash());
        if (parentIndex == null) {
            return;
        }

        long cumulativeWork = parentIndex.cumulativeWork() + block.getWork();

        BlockIndex index = new BlockIndex(
            block.getHash(),
            block.getParentHash(),
            parentIndex.height() + 1,
            cumulativeWork,
            parentIndex
        );

        indexByHash.put(block.getHash(), index);
        if (bestTip == null || index.cumulativeWork() > bestTip.cumulativeWork()) {
            BlockIndex oldTip = bestTip;
            bestTip = index;

            if (oldTip != null && oldTip.hash().equals(parentIndex.hash())) {
                UndoLog undo = applyBlock(block, state);
                index.setUndo(undo);
            } else {
                handleReorg(oldTip, index);
            }

            maybeCreateSnapshot(bestTip);

            maybeRetargetDifficulty(block);
            processOrphans(block.getHash());
        }
        blockStore.saveBlock(block);
    }

    private void processOrphans(String parentHash) {
        List<String> children = childrenByHash.get(parentHash);
        if (children == null) return;

        for (String childHash : children) {
            Block child = blocksByHash.get(childHash);
            if (child == null) {
                continue;
            }

            BlockIndex parentIndex = indexByHash.get(parentHash);
            if (parentIndex == null) {
                continue;
            }

            if (indexByHash.containsKey(childHash)) {
                continue;
            }

            long cumulativeWork = parentIndex.cumulativeWork() + child.getWork();
            BlockIndex childIndex = new BlockIndex(
                childHash,
                parentHash,
                parentIndex.height() + 1,
                cumulativeWork,
                parentIndex
            );
            indexByHash.put(childHash, childIndex);

            if (bestTip == null || childIndex.cumulativeWork() > bestTip.cumulativeWork()) {
                BlockIndex oldTip = bestTip;
                bestTip = childIndex;
                if (oldTip != null) {
                    handleReorg(oldTip, childIndex);
                }
            }
            processOrphans(childHash);
        }
    }

    @Deprecated
    private void recomputeState() {
        List<Block> path = new ArrayList<>();
        BlockIndex current = bestTip;
        while (current != null) {
            Block block = blocksByHash.get(current.hash());
            path.add(block);
            current = current.parent();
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
        return bestTip.hash();
    }

    public Long getScore(String hash) {
        return indexByHash.get(hash).cumulativeWork();
    }

    public BlockIndex getIndexByHash(String blockHash) {
        return indexByHash.get(blockHash);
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

    private boolean retargetEnabled() {
        return expectedBlockTimeMillis > 0 && retargetInterval > 0;
    }

    private void maybeRetargetDifficulty(Block newBlock) {
        if (!retargetEnabled()) return;

        long height = newBlock.getHeight();
        if (height <= 0) return;
        if (height % retargetInterval != 0) return;

        // 向上回溯 retargetInterval 个 block（在当前 best chain 上）
        Block cursor = newBlock;
        for (int i = 0; i < retargetInterval; i++) {
            String p = cursor.getParentHash();
            if (p == null || p.equals("0".repeat(64))) return;
            Block parent = blocksByHash.get(p);
            if (parent == null) return;
            cursor = parent;
        }

        long actualTime = newBlock.getTimestamp() - cursor.getTimestamp();
        long expectedTime = expectedBlockTimeMillis * retargetInterval;
        if (expectedTime <= 0) return;

        double ratio = (double) actualTime / (double) expectedTime;

        if (ratio < 0.5d) {
            // 太快 → 调难
            difficulty += 1;
        } else if (ratio > 2.0d) {
            // 太慢 → 调易（下限 0）
            difficulty = Math.max(0, difficulty - 1);
        }
    }

    private UndoLog applyBlock(Block block, State state) {
        UndoLog undo = new UndoLog();

        for (Transaction tx : block.getTransactions()) {
            recordBeforeState(tx, state, undo);
            applyTransaction(tx, state);
        }

        return undo;
    }

    private void recordBeforeState(Transaction tx, State state, UndoLog undo) {
        String from = tx.from();
        String to = tx.to();

        undo.balanceBefore.putIfAbsent(from, state.balanceOf(from));
        undo.nonceBefore.putIfAbsent(from, state.nonceOf(from));

        undo.balanceBefore.putIfAbsent(to, state.balanceOf(to));
    }

    private void undoBlock(BlockIndex index, State state) {
        UndoLog undo = index.undo();
        if (undo == null) return;

        for (var e : undo.balanceBefore.entrySet()) {
            state.setBalance(e.getKey(), e.getValue());
        }
        for (var e : undo.nonceBefore.entrySet()) {
            state.setNonce(e.getKey(), e.getValue());
        }
    }

    public void redoBlock(BlockIndex index) {
        redoBlock(index, this.state);
    }

    private void redoBlock(BlockIndex index, State state) {
        Block block = blocksByHash.get(index.hash());
        if (block == null) return;

        UndoLog undo = applyBlock(block, state);
        index.setUndo(undo);
    }

    private void handleReorg(BlockIndex oldTip, BlockIndex newTip) {
        Snapshot snapshot = snapshotStore.findNearestAncestorSnapshot(newTip, indexByHash::get);
        if (snapshot != null) {
            restoreFromSnapshotAndReplay(snapshot, newTip);
            return;
        }

        // fallback

        // 1. 找最近公共祖先（fork point）
        BlockIndex fork = findForkPoint(oldTip, newTip);

        // 2. undo 旧主链（oldTip -> fork，不包含 fork）
        BlockIndex cur = oldTip;
        while (cur != fork) {
            undoBlock(cur, state);
            cur = cur.parent();
        }

        // 3. 收集新链需要 apply 的 blocks（fork -> newTip）
        List<BlockIndex> toApply = new ArrayList<>();
        cur = newTip;
        while (cur != fork) {
            toApply.add(cur);
            cur = cur.parent();
        }
        Collections.reverse(toApply);

        // 4. redo 新主链
        for (BlockIndex idx : toApply) {
            redoBlock(idx, state);
        }
    }

    private void restoreFromSnapshotAndReplay(Snapshot snapshot, BlockIndex newTip) {
        // 1️⃣ restore state
        this.state = snapshot.toState();

        // 2️⃣ locate snapshot block index
        BlockIndex cursor = indexByHash.get(snapshot.getBlockHash());
        if (cursor == null) {
            throw new IllegalStateException("snapshot block not found in index");
        }

        // 3️⃣ collect blocks to replay (backward)
        List<BlockIndex> toReplayBackward = new ArrayList<>();
        BlockIndex p = newTip;

        while (p != null && !p.hash().equals(cursor.hash())) {
            toReplayBackward.add(p);
            p = p.parent();
        }

        if (p == null) {
            throw new IllegalStateException("snapshot is not ancestor of new tip");
        }

        // 4️⃣ replay forward
        Collections.reverse(toReplayBackward);
        for (BlockIndex idx : toReplayBackward) {
            redoBlock(idx, state);
        }
    }

    private BlockIndex findForkPoint(BlockIndex a, BlockIndex b) {
        Set<String> visited = new HashSet<>();
        BlockIndex cur = a;
        while (cur != null) {
            visited.add(cur.hash());
            cur = cur.parent();
        }
        cur = b;
        while (cur != null) {
            if (visited.contains(cur.hash())) {
                return cur;
            }
            cur = cur.parent();
        }
        return null; // 理论上 genesis 一定会命中
    }

    public void importBlocksFrom(Blockchain other) {
        this.blocksByHash.clear();
        this.blocksByHash.putAll(other.blocksByHash);

        this.childrenByHash.clear();
        deepCopy(other.childrenByHash);

        this.indexByHash.clear();
        this.indexByHash.putAll(other.indexByHash);

        this.bestTip = other.bestTip;
    }

    private void deepCopy(Map<String, List<String>> source) {
        for (Map.Entry<String, List<String>> e : source.entrySet()) {
            this.childrenByHash.put(
                e.getKey(),
                new ArrayList<>(e.getValue())
            );
        }
    }

    public void loadFromBlockStore() {
        // 1. load all blocks into blocksByHash
        for (Block b : blockStore.loadAllBlocks()) {
            blocksByHash.put(b.getHash(), b);
        }

        // 2. rebuild index deterministically
        rebuildIndexFromBlocks();
    }

    public void rebuildIndexFromBlocks() {
        // Phase 0: clear existing index (keep blocksByHash)
        indexByHash.clear();
        childrenByHash.clear();

        // Phase 1: rebuild childrenByHash for all blocks
        for (Block block : blocksByHash.values()) {
            childrenByHash
                .computeIfAbsent(block.getParentHash(), k -> new ArrayList<>())
                .add(block.getHash());
        }

        // Phase 2: initialize genesis index
        Block genesis = blocksByHash.get(genesisHash);
        if (genesis == null) {
            throw new IllegalStateException("genesis block missing");
        }

        BlockIndex genesisIndex = new BlockIndex(
            genesis.hash,
            genesis.getParentHash(),
            0L,
            0L,
            null
        );
        indexByHash.put(genesis.hash, genesisIndex);

        // Phase 3: BFS attach children (order-independent)
        Queue<BlockIndex> queue = new ArrayDeque<>();
        queue.add(genesisIndex);

        while (!queue.isEmpty()) {
            BlockIndex parentIndex = queue.poll();
            String parentHash = parentIndex.hash();

            List<String> children = childrenByHash.getOrDefault(parentHash, List.of());
            for (String childHash : children) {
                if (indexByHash.containsKey(childHash)) {
                    continue;
                }

                Block child = blocksByHash.get(childHash);
                if (child == null) {
                    continue;
                }

                long cumulativeWork = parentIndex.cumulativeWork() + child.getWork();
                BlockIndex childIndex = new BlockIndex(
                    child.getHash(),
                    child.getParentHash(),
                    parentIndex.height() + 1,
                    cumulativeWork,
                    parentIndex
                );

                indexByHash.put(childHash, childIndex);
                queue.add(childIndex);
            }
        }

        // Phase 4: fork-choice (select best tip)
        bestTip = genesisIndex;
        for (BlockIndex idx : indexByHash.values()) {
            if (idx.cumulativeWork() > bestTip.cumulativeWork()) {
                bestTip = idx;
            }
        }
    }

    private void maybeCreateSnapshot(BlockIndex newTip) {
        if (!snapshotPolicy.shouldSnapshot(newTip)) {
            return;
        }
        Snapshot snapshot = snapshotter.take(newTip, state);
        snapshotStore.save(snapshot);
        snapshotRetentionPolicy.onSnapshotAdded(snapshotStore);
    }
}