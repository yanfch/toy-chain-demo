# Toy Blockchain – Incremental Client Evolution (MVP1–MVP13)

## Project Goal

This project is not intended to build a production-ready blockchain.
Instead, it is a **learning-oriented blockchain client**, designed to
systematically explore how a real blockchain client evolves step by step.

The main goals are:

- Understand the responsibilities of a blockchain *client*, not just protocol rules
- Incrementally introduce real-world concepts:
    - forks / reorgs
    - proof of work
    - cumulative work fork-choice
    - undo / redo
    - snapshot / replay
    - snapshot-aware reorg optimization
- Clearly separate **consensus data** (blocks, indexes)
  from **execution data** (state, snapshots)
- End with a restartable, reorg-aware client core

Each MVP exists because the previous one exposed a real limitation.

---

## MVP Evolution Overview

| MVP | Focus | Problem Solved |
|----|------|----------------|
| MVP1 | Basic Chain | Minimal blockchain structure |
| MVP2 | Transactions & State | Executable state transitions |
| MVP3 | Fork / Reorg | Multiple competing chains |
| MVP4 | Confirmation | Transaction stability |
| MVP5 | Cumulative Work | Correct fork-choice |
| MVP6 | Proof of Work | Block spam resistance |
| MVP7 | Difficulty Retarget | Stable block production |
| MVP8 | Undo / Redo | Efficient reorg handling |
| MVP9 | Snapshot / Replay | Cold restart recovery |
| MVP10 | BlockStore | Persistent block recovery |
| MVP11 | Index Rebuild | Order-independent block index |
| MVP12 | Snapshot-Aware Reorg Optimization | Efficient reorg using snapshots |
| MVP13 | Snapshot Strategy & Retention | Automatic snapshot creation and lifecycle management |
| MVP14 | Header-First Sync & Light Client | Canonical chain tracking without full blocks |

---

## MVP1 – Basic Chain

**Problem**

What is the smallest structure required to form a blockchain?

**Design**

- Block with hash, parent, height
- Linear chain with a genesis block

```
Genesis -> B1 -> B2 -> B3
```

**Capabilities**

- Sequential block production
- Parent validation
- Best tip tracking

---

## MVP2 – Transactions & State

**Problem**

Blocks alone have no meaning without state changes.

**Design**

- Transaction model (from, to, amount, nonce, signature)
- Account-based state
- Transaction validation and execution

```
B1: faucet(Alice, 100)
B2: Alice -> Bob (10)
```

**Capabilities**

- Blocks carry transactions
- State evolves with blocks
- Basic double-spend protection

---

## MVP3 – Fork / Reorg

**Problem**

Multiple valid blocks may exist at the same height.

**Design**

- DAG-style block organization
- Parent / children relationships
- Orphan block handling

```
      B2
     /
B1 -
     \
      C2
```

**Capabilities**

- Forked chains
- Reorg foundation
- Late parent resolution

---

## MVP4 – Confirmation

**Problem**

Latest blocks are unstable under reorg.

**Design**

- Confirmation depth concept
- Light-client style validation

```
Tx in B3
Confirmations = bestTip.height - B3.height
```

**Capabilities**

- Pending vs confirmed transactions
- Explanation of confirmation security

---

## MVP5 – Cumulative Work

**Problem**

The longest chain is not always the most secure.

**Design**

- Per-block work
- Cumulative work fork-choice

```
Chain A: height=5, work=5
Chain B: height=4, work=10  <- winner
```

**Capabilities**

- Heaviest chain selection
- Short but stronger chains can win

---

## MVP6 – Proof of Work

**Problem**

Block creation must be economically costly.

**Design**

- Difficulty target
- Nonce-based PoW

```
hash(block) < target
```

**Capabilities**

- Invalid PoW rejection
- Spam resistance

---

## MVP7 – Difficulty Retarget

**Problem**

Fixed difficulty leads to unstable block times.

**Design**

- Retarget interval
- Time-based difficulty adjustment

```
actualTime / expectedTime -> adjust difficulty
```

**Capabilities**

- Stable block production
- Adaptive security

---

## MVP8 – Undo / Redo

**Problem**

Recomputing state on reorg is too expensive.

**Design**

- Undo logs per block
- Deterministic redo

```
Old chain: A1 -> A2 -> A3
New chain: A1 -> B2 -> B3

undo A3, A2
redo B2, B3
```

**Capabilities**

- Fast reorg switching
- Reversible state transitions

---

## MVP9 – Snapshot / Replay

**Problem**

State is lost on node restart.

**Design**

- Absolute state snapshots
- Replay engine
- Multi-snapshot storage
- Reorg-aware snapshot fallback

```
Snapshot @ B3
Restart
Replay B4, B5
```

**Key Principles**

- Snapshots are not consensus data
- Snapshot must be ancestor of the canonical chain
- Replay starts strictly after snapshot height

**Capabilities**

- Cold restart recovery
- Snapshot fallback under reorg
- Restart-safe state reconstruction

---

## MVP10 – BlockStore (Persistent Blocks)

**Problem**

Snapshots alone are insufficient to reconstruct the blockchain after restart.
A real client must persist **consensus facts (blocks)** independently of execution state.

**Design**

- BlockStore abstraction for persistent block storage
- Deterministic genesis configuration
- Index-only chain reconstruction on startup
- Snapshot + replay layered on top of stored blocks

```
BlockStore
   ↓
BlockIndex / Fork-choice
   ↓
Snapshot restore
   ↓
Replay remaining blocks
```

**Key Principles**

- Blocks are consensus facts and must be persisted
- State is reconstructed via replay, never trusted blindly
- Loading blocks must not execute transactions

**Capabilities**

- Cold restart without external block injection
- Reorg-safe restart recovery
- Strict separation of:
  - consensus data (blocks, indexes)
  - execution data (state, snapshots)

---

## MVP11 – Index Rebuild (Order-Independent)

**Problem**

Block arrival order cannot be trusted in real networks.
Blocks may arrive out of order, as orphans, or across forks.

Index construction must therefore be deterministic and
independent of block load order.

**Design**

- Rebuild BlockIndex entirely from stored blocks
- Treat blocks as immutable consensus facts
- Attach blocks only when parent is present
- Perform fork-choice as a separate phase

```
Raw Blocks
   ↓
Rebuild BlockIndex (DAG)
   ↓
Fork-choice (cumulative work)
```

**Key Principles**

- Index is a derived structure, not persisted state
- Orphan blocks are normal, not exceptional
- Fork-choice must not depend on build order

**Capabilities**

- Order-independent block loading
- Correct orphan attachment
- Deterministic fork-choice
- Stable foundation for snapshot, undo, and P2P sync

---

## MVP12 – Snapshot-Aware Reorg Optimization

**Problem**

Undoing and redoing long chains during reorg is inefficient when a valid
state snapshot already exists.

**Design**

- Select the nearest ancestor snapshot of the new best tip during reorg
- Restore state directly from snapshot
- Replay blocks forward from snapshot to new tip
- Fallback to undo/redo when no valid snapshot is available

```
A1 -> A2 -> A3 -> A4
        ^
     Snapshot

Fork:
A4 -> A5
A4 -> B5 -> B6  (heavier)
```

**Key Principles**

- Snapshots are execution artifacts, not consensus facts
- Snapshot must be an ancestor of the new canonical chain
- Snapshot selection prefers the highest valid ancestor (nearest snapshot)
- Snapshot-based reorg must not break correctness guarantees

**Capabilities**

- Efficient reorg handling for deep forks
- Reduced undo/redo cost
- Seamless integration with existing fork-choice and undo logic

---

## MVP13 – Snapshot Strategy & Retention

**Problem**

Manual or ad-hoc snapshot creation does not reflect how real blockchain
clients manage execution state over long-running operation.
Snapshots must be created automatically and managed according to clear policies.

**Design**

- SnapshotPolicy determines *when* a snapshot should be created
- SnapshotRetentionPolicy controls *how many* snapshots are kept
- Snapshot creation is triggered **only when a block becomes the canonical best tip**
- Forks and orphan blocks must never produce snapshots

```
Canonical chain:
B1 -> B2 -> B3 -> B4
      ^         ^
   snapshot   snapshot

Fork:
B3 -> C4   (no snapshot)
```

**Key Principles**

- Snapshots are execution artifacts, not consensus data
- Only canonical chain progress may trigger snapshot creation
- Snapshot strategy is configurable and injectable via client configuration
- Retention policies must never compromise correctness

**Capabilities**

- Automatic snapshot generation
- Snapshot retention (e.g. max-count, LRU-style eviction)
- Fork-safe snapshot handling
- Clean separation between snapshot *policy*, *storage*, and *execution*

---

## Current State (After MVP13)

As of MVP12, the client supports:

- PoW-based fork-choice with cumulative work
- Safe reorg handling with undo / redo
- Snapshot-based cold restart recovery
- Persistent block storage with deterministic genesis
- Clear separation of consensus and execution data
- Order-independent BlockIndex rebuild with deterministic fork-choice
- Snapshot-aware reorg with nearest ancestor selection
- Automatic snapshot creation with configurable policies
- Snapshot retention and eviction strategies

---

## Planned Next Steps

- (Completed) MVP14: Header-First Synchronization & Light Client Architecture

---

**This project emphasizes correctness, clarity, and incremental reasoning over completeness.**

---

## MVP14 – Header-First Sync & Light Client Architecture

**Problem**

A blockchain client must be able to reason about the canonical chain
*without executing transactions or holding full blocks*.
This is required for:
- light clients (SPV)
- fast sync
- confirmation tracking independent of execution state

Earlier MVPs mixed block execution, confirmation logic, and fork-choice,
making it difficult to reason about client correctness under reorg.

---

**Design**

MVP14 introduces a strict separation between:

- **Block execution (Full Node concern)**
- **Chain truth (Header-only consensus view)**

A new `HeaderChain` becomes the *single source of truth* for:

- canonical chain selection
- fork-choice (based on cumulative work)
- confirmation depth

```
Block (Full Node)
   └─ toHeader()
        ↓
HeaderChain
   ├─ HeaderIndex (parent, cumulativeWork)
   ├─ bestTip (heaviest chain)
   ├─ isOnBestChain()
   └─ isConfirmed()
        ↓
ConfirmationView (read-only)
```

---

**Key Principles**

- **Block hash == Header hash**
  - Headers must live in the same hash space as blocks
  - Parent linkage must be consistent across block and header views
- **Fork-choice is header-only**
  - Execution state does not influence canonical chain selection
- **Confirmation is a chain property**
  - confirmations = `bestTip.height - block.height`
- **Reorg is always possible**
  - Confirmations may be invalidated if a heavier fork appears

---

**Capabilities**

- Header-first synchronization
- Light-client style confirmation tracking
- Reorg-safe confirmation invalidation
- Clean separation between:
  - consensus truth (`HeaderChain`)
  - execution (`Blockchain`)
  - business view (`ConfirmationView`)

---

**Why MVP14 is a Stopping Point**

At this stage, the client has achieved:

- Correct fork-choice under PoW
- Deterministic reorg behavior
- Snapshot-aware execution
- Restart-safe state recovery
- Header-only canonical chain reasoning

Further work (P2P gossip, mempool, networking) would increase code size
but not fundamentally change the client architecture.

This MVP intentionally concludes the **core client evolution**.

---