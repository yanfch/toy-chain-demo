# Toy Blockchain —— 客户端演进式实现（MVP1–MVP14）

## 项目学习目标（Why）

这个项目**不是**为了实现一个“可上线的区块链系统”，  
而是为了**系统性理解一个真实区块链客户端是如何一步一步演进出来的**。

核心学习目标包括：

- 从“最小可运行模型”开始，而不是一开始就做复杂系统
- 理解区块链**客户端（client）**真正的职责，而不仅是链上协议
- 逐步引入真实世界中不可避免的复杂性：
    - fork / reorg
    - PoW 与难度调整
    - undo / redo
    - snapshot / replay
- 明确区分：
    - **共识数据**：block / index / fork-choice
    - **执行数据**：state / snapshot / undo

一句话总结：

> **每一个 MVP，都是为了解决上一个 MVP 在真实环境下必然暴露的问题。**

---

## MVP 演进总览

| MVP | 主题 | 解决的核心问题 |
|---|---|---|
| MVP1 | 基础链结构 | 最小区块链模型 |
| MVP2 | 交易与状态 | 状态如何随区块演进 |
| MVP3 | Fork / Reorg | 多分支链 |
| MVP4 | Confirmation | 交易何时可信 |
| MVP5 | 累计工作量 | 正确的 fork-choice |
| MVP6 | Proof of Work | 抗垃圾区块 |
| MVP7 | Difficulty Retarget | 稳定出块 |
| MVP8 | Undo / Redo | 高效 reorg |
| MVP9 | Snapshot / Replay | 冷启动恢复 |
| MVP10 | BlockStore | 区块持久化与重启恢复 |
| MVP11 | Index Rebuild | 索引重建（加载顺序无关） |
| MVP12 | Snapshot-aware Reorg | 使用快照优化分叉重组 |
| MVP13 | Snapshot 策略与保留 | Snapshot 自动生成与生命周期管理 |
| MVP14 | Header-First 同步 / 轻客户端 | 仅基于区块头的 canonical chain 与确认判断 |

---

## MVP1 – 基础链结构（Basic Chain）

**问题：**  
区块链最少需要什么才能“跑起来”？

**设计：**
- Block：hash / parent / height
- Genesis block
- 单链结构

```
Genesis -> B1 -> B2 -> B3
```

**能力：**
- 顺序出块
- parent 校验
- best tip 维护

---

## MVP2 – 交易与状态（Transactions & State）

**MVP1 的不足：**
- 区块没有“业务含义”
- 没有状态变化

**设计：**
- Transaction（from / to / amount / nonce / signature）
- State（balances / nonces）
- 基础交易校验

```
B1: faucet(Alice, 100)
B2: Alice -> Bob (10)
```

**能力：**
- 区块驱动状态变化
- nonce 防止双花

---

## MVP3 – Fork / Reorg（分叉与重组）

**问题：**
- 网络中可能同时出现多个合法区块

**设计：**
- DAG 结构
- parent / children
- orphan block 处理

```
      B2
     /
B1 -
     \
      C2
```

**能力：**
- 多分支链
- reorg 的结构基础

---

## MVP4 – Confirmation（确认数）

**问题：**
- 最新区块不稳定，随时可能被 reorg

**设计：**
- confirmation 概念
- light client 视角

```
Tx in B3
Confirmations = bestTip.height - B3.height
```

**能力：**
- pending / confirmed 区分
- 解释“为什么要等确认数”

---

## MVP5 – 累计工作量（Cumulative Work）

**问题：**
- 最长链 ≠ 最安全链

**设计：**
- 每个区块携带 work
- 累计 work 作为 fork-choice

```
Chain A: height=5, work=5
Chain B: height=4, work=10  <- win
```

**能力：**
- 正确选择 canonical chain

---

## MVP6 – Proof of Work（工作量证明）

**问题：**
- 出块成本过低，容易被攻击

**设计：**
- difficulty
- nonce
- hash 校验

```
hash(block) < target
```

**能力：**
- 非法区块拒绝
- 抗垃圾分支

---

## MVP7 – Difficulty Retarget（难度调整）

**问题：**
- 固定难度导致出块不稳定

**设计：**
- retarget interval
- 时间统计
- 难度动态调整

```
actualTime / expectedTime -> adjust difficulty
```

**能力：**
- 出块速率稳定
- PoW 安全性自适应

---

## MVP8 – Undo / Redo（快速 Reorg）

**问题：**
- reorg 时全量重算 state 成本过高

**设计：**
- 每个 block 记录 undo log
- reorg 时 undo / redo

```
Old chain: A1 -> A2 -> A3
New chain: A1 -> B2 -> B3

undo A3, A2
redo B2, B3
```

**能力：**
- 快速链切换
- 状态可逆

---

## MVP9 – Snapshot / Replay（冷启动恢复）

**问题：**
- 节点重启后 state 丢失
- 从 genesis replay 成本不可接受

**设计：**
- Snapshot（绝对 state）
- ReplayEngine
- 多 snapshot 存储
- reorg-aware snapshot fallback

```
Snapshot @ B3
Restart
Replay B4, B5
```

### 核心原则

- snapshot **不参与共识**
- snapshot 必须在 canonical chain 上
- replay 从 snapshot.height + 1 开始
- 若 snapshot 在 fork 上，自动 fallback

### 关键测试用例

- `restart_should_restore_state_from_snapshot_and_blocks`
- `snapshot_replay_should_start_strictly_after_snapshot_height`
- `snapshot_reorg_should_fallback_to_latest_ancestor_snapshot`

**能力：**
- 冷启动 state 恢复
- reorg 场景下 snapshot 安全失效
- 客户端可长期运行并安全重启

---

## MVP10 – BlockStore（区块持久化）

**问题：**  
仅依赖 snapshot 无法完整恢复区块链结构。  
真实客户端必须将 **共识数据（区块）** 持久化，而不是只保存执行结果。

**设计：**
- BlockStore 抽象（区块的事实存储）
- 确定性的 Genesis 配置（跨重启一致）
- 启动时仅重建区块索引与 fork-choice
- Snapshot + Replay 作为执行恢复路径

```
BlockStore
   ↓
区块索引 / fork-choice
   ↓
Snapshot 恢复
   ↓
重放剩余区块
```

**核心原则：**
- 区块是共识事实，必须持久化
- State 只能通过 replay 构建，不能直接信任
- 加载区块 ≠ 执行区块

**能力：**
- 节点冷启动无需外部注入区块
- 重启后可正确恢复 canonical chain
- 支持 reorg + restart 的一致性恢复
- 严格分离：
  - 共识数据（block / index）
  - 执行数据（state / snapshot）

---

## MVP11 – Index Rebuild（索引重建，顺序无关）

**问题：**  
在真实网络环境中，区块的到达顺序是不可假设的：
- 可能先收到子块（orphan-first）
- 可能乱序加载
- 可能同时存在多条 fork

如果索引构建依赖加载顺序，将导致 fork-choice 不确定，
snapshot / undo / replay 等逻辑也将失去语义基础。

**设计：**
- 将区块视为不可变的共识事实统一加载
- BlockIndex 作为派生结构整体重建
- orphan block 视为正常状态，延迟 attach
- fork-choice 在索引构建完成后统一执行

```
原始区块集合（BlockStore）
   ↓
索引重建（BlockIndex DAG）
   ↓
fork-choice（累计工作量）
```

**核心原则：**
- Index 是派生结构，不做持久化
- orphan 是常态，而不是异常
- fork-choice 必须与区块加载顺序无关

**能力：**
- 区块乱序 / orphan-first 加载仍可正确恢复链结构
- fork + orphan + rebuild 后结果确定唯一
- 为 snapshot / undo / P2P 同步提供稳定语义基础

---

## MVP12 – Snapshot-aware Reorg（基于快照的分叉重组优化）

**问题：**  
在深度分叉（deep reorg）场景下，即使已经存在合法的状态快照，
客户端仍然需要执行大量 undo / redo，性能和工程体验都不可接受。

**设计：**
- 在 reorg 发生时，查找 new best tip 的最近祖先 snapshot
- 若 snapshot 合法（ancestor），直接恢复 snapshot 对应的 state
- 从 snapshot.height + 1 开始 replay 到 new best tip
- 若不存在合法 snapshot，则自动 fallback 到 undo / redo

```
A1 -> A2 -> A3 -> A4
        ^
     Snapshot

Fork:
A4 -> A5
A4 -> B5 -> B6  (heavier)
```

**核心原则：**
- snapshot 是执行优化手段，不参与共识
- snapshot 必须是 new canonical chain 的祖先
- 多 snapshot 时，优先选择“最近”的合法 snapshot
- snapshot-aware reorg 不得破坏原有 undo / redo 语义

**能力：**
- 深度 reorg 时显著减少状态回滚成本
- snapshot 与 fork / reorg 安全协作
- 保持客户端行为确定性与一致性

---

## MVP13 – Snapshot 策略与保留（Snapshot Strategy & Retention）

**问题：**  
在 MVP9–MVP12 中，snapshot 主要作为一种“被动的执行优化手段”存在，
由系统在特定场景（重启 / reorg）中使用。
但真实区块链客户端还必须解决两个长期运行问题：

- snapshot **什么时候生成**
- snapshot **如何被管理与淘汰**

---

**设计：**

引入两个独立、可组合的策略接口：

- **SnapshotPolicy**  
  决定在某个区块成为 canonical best tip 时，
  是否应该生成 snapshot（例如：每 N 个区块生成一次）

- **SnapshotRetentionPolicy**  
  决定系统中 snapshot 的保留数量与淘汰策略
  （例如：最多保留 K 个，超过则删除旧 snapshot）

关键约束：

- snapshot **只允许在 canonical chain（主链）上生成**
- fork / orphan 分支 **绝不能生成 snapshot**
- snapshot 策略通过客户端配置（Config）注入，而不是硬编码

```
Canonical chain:
B1 -> B2 -> B3 -> B4
      ^         ^
   snapshot   snapshot

Fork:
B3 -> C4   （不生成 snapshot）
```

---

**核心原则：**

- snapshot 属于 **执行层优化工具**，不参与共识
- snapshot 的生成必须严格绑定 fork-choice 的最终结果
- snapshot 策略必须是可配置、可替换的
- snapshot 的保留策略不得影响系统正确性

---

**能力：**

- snapshot 自动生成（无需手动触发）
- 支持多种生成策略（如 Every-N-Blocks）
- 支持 snapshot 保留 / 淘汰策略（如最大数量）
- fork / reorg 场景下 snapshot 行为安全、确定
- 为后续 P2P 同步与 light client 提供基础能力

---

## 当前状态（After MVP13）

截至 MVP13，客户端已经具备：

- 基于 PoW + cumulative work 的 fork-choice
- 完整的 reorg 处理（undo / redo）
- snapshot + replay 冷启动恢复
- 清晰的职责边界（共识 vs 执行）
- 支持区块持久化（BlockStore）与确定性 Genesis 的重启恢复
- 支持索引重建（Index Rebuild），区块加载顺序完全无关
- 支持基于最近祖先快照的 reorg 优化（Snapshot-aware Reorg）
- 支持 snapshot 自动生成策略（SnapshotPolicy）
- 支持 snapshot 保留与淘汰策略（SnapshotRetentionPolicy）

---

## 后续演进方向

> 本项目在 MVP14 **有意识地结束**。
> 后续如 P2P gossip、mempool、网络传播等内容，
> 将在新的学习项目中独立展开，而不继续扩展 toy-chain。

---

## MVP14 – Header-First 同步 / 轻客户端（Light Client）

**问题背景：**

在真实区块链系统中，客户端不能假设：
- 自己一定拥有完整区块
- 一定能够执行所有交易
- 一定依赖本地 state 判断链的正确性

这在以下场景中尤为重要：
- 轻客户端（Light Client / SPV）
- 快速同步（Fast Sync）
- 仅做确认判断的业务系统（如交易所充值确认）

---

**核心设计思想：**

MVP14 引入 **HeaderChain** 作为新的核心抽象：

> **HeaderChain 是“共识真相”的唯一来源。**

它只基于区块头（BlockHeader）工作，不依赖：
- 交易执行
- 状态（State）
- snapshot / undo

```
Block（Full Node）
   └─ toHeader()
        ↓
HeaderChain
   ├─ HeaderIndex（parent / cumulativeWork）
   ├─ fork-choice（累计工作量）
   ├─ isOnBestChain
   └─ isConfirmed
        ↓
ConfirmationView（只读视图）
```

---

**关键原则：**

- **Block hash == Header hash**
  - header 与 block 必须处在同一 hash 空间
  - parentHash 语义在 block / header 中完全一致
- **fork-choice 完全基于 header**
  - canonical chain 由累计工作量决定
- **confirmation 是链属性**
  - confirmations = bestTip.height − block.height
- **reorg 是常态**
  - 已确认交易在 reorg 后可能立刻失效

---

**能力总结：**

通过 MVP14，toy-chain 客户端已经具备：

- header-first 的 canonical chain 判断能力
- 不依赖 state 的交易确认数计算
- reorg 后确认状态自动失效
- 清晰的职责分层：
  - 共识层：HeaderChain
  - 执行层：Blockchain / State
  - 业务视图：ConfirmationView

---

**为什么在 MVP14 停止：**

到 MVP14 为止，toy-chain 已经完整覆盖了
一个真实区块链客户端在 **单机层面** 的核心复杂性：

- fork / reorg
- 正确的 fork-choice
- undo / redo
- snapshot / replay
- 冷启动 / 重启恢复
- header-first / light client 模型

继续引入 P2P 网络、gossip、mempool 等内容，
将更多是 **工程规模扩展**，
而不会再带来同等密度的架构认知提升。

因此，本项目在 MVP14 **有意识地收官**，
并将新的学习目标转移到下一个独立项目中。

```