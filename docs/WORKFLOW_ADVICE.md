# Swarm 工作流改进建议（Workflow Advisor）

> 范围：只读分析 + 本文件。不改代码、不 commit、不碰手机。
> 依据：2026-12-17 快照 — `docs/AGENT_COORDINATION.md`、`docs/handoffs/{dungeon,items,stats}.md`、`docs/research/CHECK_REPORT.md`、`git status/log/diff --stat`、`.github/workflows/ci.yml`、`scripts/{verify,deploy-phone,hot-reload-dungeon}.ps1`、`termux/*`。

## 0. 现状诊断（有证据的问题）

| 问题 | 证据 | 后果 |
|---|---|---|
| 所有产出未提交，单点丢失风险 | `main` 上 39 个已改文件 + 约 30 个未跟踪文件，+3495/-839，全部堆在工作区 | 编译冲突无法二分定位；CI 完全不跑；手机部署来源不可追溯 |
| "任何人可改任何文件"过度放开 | 协调板第 6 行；`RoomTemplate*` 已出现 gameplay 改完、specialist 再接手的碰撞（`handoffs/dungeon.md:17-22`） | 重复返工、互相覆盖、谁的改动算数不清 |
| 无 in-progress 认领表 | 协调板只有静态 ownership，没有"谁正在改哪个文件/何时开始" | 两人同时改 `SkyblockPlayer`/`ItemCatalog` 等共享根，合并靠运气 |
| Handoff 未闭环 | `handoffs/items.md:19-23` 3 个 follow-up 无 owner；`handoffs/dungeon.md:20-22` relight helper "coordinate via reply" 无结论；`stats.md:8-9` 要求 dungeon 调 `setDungeonPaused` 无验证 | 功能半成品，下一轮又要重新发现 |
| Verification 目录不存在 | 协调板第 27 行要求 `docs/verification/<area>.md`，实际无此目录 | Done 无法判定，只能靠口头"完成" |
| 研究滞后于编码 | `docs/research/` 只有 `CHECK_REPORT.md`；R1–R6 文档均未出现，报告仍写"尚未存在"；但 items/dungeon 已成批实现 | 数值/文本可能无出处，返工成本高 |
| 已停止领域仍占编制 | 协调板第 17-18 行 Minions/Bazaar/Fishing "stopped/cancelled" 仍列在 Core systems 下 | 新 agent 误开工，浪费 token |
| Agent 数量膨胀 + 高频播报 | 约 30+ 角色（含 3 个 Flaw Finder、Research Checker、每 ~3 分钟 Informer、Tester、2 个 Verifier、6 个 Researcher） | 多数只读 agent 重复扫描同一代码；Informer 定时烧 token |
| 门禁脚本不完整 | `verify.ps1` 只编 `:server:shadowJar`，不编 `:core-proxy`、无测试、只查类名/字符串存在；`ci.yml` 只对 push/PR 生效，且本地改动未验证过 `ci.yml` 新改动（Gradle cache、`--parallel`、7z `-mx=5`） | "编过了"≠没破坏代理/行为；CI 提速未经一次实跑 |
| 交接文件覆盖不全 | 只有 dungeon/items/stats，没有 hotm/mining、core-systems、efficiency 的 handoff | Mining 新文件（`hotm/*` 8 个新类）无契约说明 |

## 1. 分组与角色配置（建议编制）

原则：**少量写者 + 专职只读验证**。写者并发 ≤ 4–6；只读角色按"当前 batch"临时拉起，batch 结束即解散。

| 小组 | 写者（1–2 人） | 只读/支撑（按需 1 人） | 负责范围 |
|---|---|---|---|
| G1 Dungeon 玩法 | Gameplay implementer | Likeness verifier（轮换） | `skyblock.dungeon/.../dungeon/**`（除 template/gui） |
| G2 Dungeon 渲染/菜单 | Lighting+RoomTemplate specialist；Menus 合并进同一人或串行 | 同上 verifier 复用 | `template/**`、`DungeonLighting`、`gui/Dungeon*` |
| G3 Items/Enchant | Items implementer（+ enchant 并入，避免两写者抢 `ItemCatalog`） | Items research checker（先查 R2） | `item/items/**`、`menus/command/blockGui/**`、`enchantment/**` |
| G4 Stats/Combat/HUD | Stats implementer | Stats verifier | `player/**`、`SkyblockPlayer`、`ActionBar*` |
| G5 Core/Mining | 每批只开 1 个领域写者（Slayers 或 Pets 或 Brewing 或 Accessories 或 Mining） | Researcher（先产出调研再开工） | 对应包；Mining 含 `hotm/**`、`Combat*` |
| 集成 | **Orchestrator 兼 Integrator**（唯一可改共享根和提交） | — | `ItemCatalog`、`Main`、`build.gradle*`、`.github/**`、`scripts/**`、`termux/**` |
| 观察 | — | Flaw Finder **只留 1 个**，每 batch 末跑一次；Informer 改为**事件驱动**（batch 开始/结束/阻塞时各 1 次），取消 3 分钟定时；Workflow Advisor 仅每 2–3 batch 复盘一次 | 只读 |

裁剪建议：
- 取消 3 个 Flaw Finder 并行 → 1 个，按 batch 轮换焦点（正确性 / 性能 / 体验），输出限 10 条内按严重度排序。
- Research Checker 与 Researcher 合并使用：R1–R6 文档未产出时，**不让对应 coder 开工数值类功能**；纯 UI/文案类可先做。
- 明确冻结 Minions/Bazaar/Fishing：协调板加一行 `FROZEN: 不分配 agent，除非用户点名`。
- Dungeon verifier、Stats verifier 合并为 1 个"Batch Verifier"，每 batch 串行验证，避免两个只读 agent 重复扫同一批文件。
- 每个写者只在**被分配任务时**读文件；禁止"先通读全仓等指令"。

## 2. 跨文件修改协议（替代"人人可改一切"）

把协调板第 6 行改为分级权限：

1. **自有文件**：直接改。
2. **共享根**（`SkyblockPlayer`、`ItemCatalog`、`CommandCatalog`、`EventCatalog`、`DungeonInstance`、`Main`、`build.gradle*`、`.github/**`、`scripts/**`、`termux/**`）：**只允许 Integrator 改**。写者需要改动时，在 `docs/handoffs/<area>.md` 写"请求块"（文件、行、期望签名、原因），由 Integrator 统一落笔或书面授权单人改。
3. **跨领域文件**（别人的包）：默认不改；必须改时先写 handoff 请求，得到 owner/Integrator 确认后再动，并在 `changes-<area>.md` 记 what/why/API。
4. **认领表**：协调板顶部加 `## Active claims`，每行 `agent | 文件/glob | 开始时间 | 预计完成`；开工先写，完成/超时删除。同一 glob 同时只允许一个写者。
5. **小 diff 纪律**：单次编辑不顺手格式化、不重命名别人符号；共享文件 diff 控制在必要行（建议 ≤ 30 行/次，超出先说明）。
6. **冲突处理**：写者发现文件在自己读后又被改（可对比 mtime 或 git diff），停止编辑，在 handoff 记一行 `CONFLICT: <file> by <agent?>`，交 Integrator 裁决；禁止自行 revert。

## 3. Done / 验收 / 超时 / 升级

### Done 定义（每个任务必须同时满足）
- [ ] 改动文件清单（精确路径）。
- [ ] 本地编译通过：`.\gradlew.bat :server:shadowJar :core-proxy:shadowJar --console=plain`（或至少 `:server:shadowJar` + 说明为何不涉及 proxy）。
- [ ] `.\scripts\verify.ps1 -SkipBuild` 通过（若新增关键类，把它加进 `verify.ps1` 的检查清单）。
- [ ] `docs/handoffs/<area>.md` 更新：新增/变更的公开签名、反射字段名、注册点、未完成事项（每项必须带 owner 或 "NONE"）。
- [ ] 验证记录写入 `docs/verification/<area>.md`：谁验的、命令/探针、结果、已知风险。**没有验证文件不算 Done。**
- [ ] 最终报告中文 ≤ 15 行：改了什么 / 证据 / 阻塞 / 用户该测什么。

### 超时与升级
- 单写者任务 15 分钟无新文件改动或编译通过 → 自动上报阻塞（一句话：卡点、已尝试、需要谁）。
- 30 分钟未达 Done → Orchestrator 决定：拆小、换人，或降级为 handoff 未完成项。
- 同一文件冲突/同一错误连续 2 次修复失败 → 升级给 Integrator，由单人独占修复，其他人停手。
- 只读 verifier 单批限时 10 分钟、输出 ≤ 10 条；超时先交已有发现。
- 研究任务限时：先交"可编码最小表 + 出处 + 不确定项"，再迭代；禁止等"完美调研"阻塞实现。

## 4. Handoff 与验证闭环

- 统一模板（放 `docs/handoffs/<area>.md` 顶部）：
  ```
  ## 状态: 进行中 | 待验收 | 已验收
  ## 已完成（含精确签名/字段）
  ## 未完成 / 风险（每条：owner + 截止 batch）
  ## 请求其他组（文件/签名/原因）
  ## 验证记录链接: docs/verification/<area>.md
  ```
- 每批结束由 Integrator 做 5 分钟收口：遍历所有 handoff 的"未完成/请求"，转为下一批任务或明确 `WONTFIX(原因)`；**不留无主条目**。
- 当前需立即收口的具体项：
  - `items.md`: left-click hook（Terminator Salvation）、Last Breath / Livid Dagger 命中钩子、`ShortbowRegistry` 星级变体 → 指定 owner 或标 WONTFIX。
  - `dungeon.md`: `DungeonLighting.relight` 是否被 `DungeonInstance` 调用 → 写死最终调用点；`RoomTemplate` 归属归 G2。
  - `stats.md`: 确认 dungeon 进入/离开已调用 `setDungeonPaused`/`refreshForDungeon`，写入 verification。
  - `docs/research/CHECK_REPORT.md` 状态句已过期（"docs/research 尚不存在"），Research Checker 更新。
  - 补 `docs/handoffs/mining.md`（hotm 新类契约：`CommissionType`/`MiningCommissions`/`HotmGameplayListener` 等）。

## 5. 减少 token / 时间浪费

- 中文推理/报告（已生效，保持）；代码块外不贴整文件，只贴 diff/签名。
- 每个写者 System/任务提示里直接给：允许改的 glob、共享契约摘要、验收命令、禁止事项。不要让他们自己从大文档里找。
- 研究先行门禁：数值/文案类任务先读 `docs/research/<area>.md`；文档缺失则先派 1 个 researcher 产最小表（≤ 限时），不派多个 coder 猜。
- 一个 batch 只做 1–2 个领域，避免 6 个组同时写共享文件；batch 内不启动"空闲 agent"。
- 让 agent 输出固定格式的 10 行报告，Orchestrator 只消费报告不要求复述上下文。
- 取消周期性 Informer 轮询；改为 batch 事件触发且只报：变更文件数、编译状态、阻塞项、下一步。
- 定时/轮询类角色（如有）一律降到事件驱动。

## 6. 批次门禁 + CI / 部署加速

### 本地 batch gate（建议新增脚本 `scripts/batch-gate.ps1`，由 Efficiency Manager 实现）
顺序：`.\gradlew.bat :server:shadowJar :core-proxy:shadowJar --console=plain` → `.\scripts\verify.ps1 -SkipBuild` → 输出关键类/定义数 → 失败即停。所有写者完成小批次后由 Integrator 跑一次；**一个 batch 至少一次编译门禁**，不通过不进入部署/不进入下一批。
补充：`verify.ps1` 应加 `:core-proxy:shadowJar`（除非 `-SkipProxy`）和关键新类检查（`DungeonLighting`、新 items、`CommissionsCommand` 等）；编译错误一律先全量单次 `:server:shadowJar` 获取完整报错列表，再修，避免逐条盲修。

### 提交检查点（Orchestrator 执行，非子 agent）
- 目前 39 改 + 30 未跟踪全部未提交，是最大风险。建议每个通过 batch gate 的批次由 Orchestrator 做一次检查点 commit（或至少 `git stash create`/分支），再开下一批；这样编译冲突可定位到批次、CI/nightly 才能产出。
- 不改用户禁止的规则：子 agent 仍不 commit/push。

### CI 加速（`.github/workflows/ci.yml`）
- 现有改进方向正确（Gradle cache、`--parallel`、第三方文件缓存、7z `-mx=5 -mmt=on`、artifact 1 天）；但**必须先触发一次 PR/手动 `workflow_dispatch` 验证**，尤其 `setup-java@v5` + JDK 25 与 `cache: gradle`、`7z` 参数。
- `:server:shadowJar :core-proxy:shadowJar` 替代 `./gradlew build` 已省时间；可进一步：PR 只跑 `java` job 的编译（跳过 7z/release 上传），nightly 才打包。
- 测试 jar 与 runtime 打包可并行（把 stage/7z 放独立 job 或保留同 job 但下载缓存已就绪）；redis/Via 下载已缓存，保持 key 稳定。
- 部署路径：`deploy-phone.ps1` 已有单 SSH 连接、hash 跳过、`full/dungeon/hot` 模式，保留即可；批量迭代用 `-Mode dungeon`，纯 jar 重启用 `-Mode hot -NoBuild`。建议部署前强制跑 batch gate，部署后用 `scripts/check-phone-logs.ps1` 收口错误日志，并把"部署成功 + 关键日志无 ERROR"写入 verification。
- 不要把手机部署放进每个子 agent 的 loop；由 Orchestrator/Integrator 统一执行，避免多人并发重启角色。

## 7. 用户下一轮如何描述需求（最快拿到结果）

给用户的最短公式：**目标 + 范围（哪些功能/不允许动什么）+ 验收（可观察现象/命令）+ 分组提示（可选）+ 是否部署**。

推荐模板（直接复制改写）：

```
【目标】把 <功能> 做到 <可验证结果>。
【范围】只改 <领域/包>；共享根（SkyblockPlayer/ItemCatalog/Main/build/ci）只提请求不直改。
【依据】先读 docs/research/<area>.md 与 docs/handoffs/<area>.md；缺失先补最小表。
【验收】batch gate 编译通过 + docs/verification/<area>.md 记录；用户可测：<步骤/预期>。
【分组】写者：<1-2 组>；验证：1 个只读 verifier；不用开的组别开。
【禁止】不 commit/push/碰手机（除非写"部署：允许"）；不重做已完成项。
【部署】是/否（是则：先 gate，再 deploy-phone -Mode dungeon|full，检查日志）。
```

## 8. 可复制短 Prompt 模板

**Orchestrator 派单（单个写者）**
```
你是 <组> implementer。只改：<glob>。共享根只写请求到 docs/handoffs/<area>.md。
先读：docs/AGENT_COORDINATION.md、handoffs/<area>.md、research/<area>.md（如缺，先报告缺口）。
任务：<一句话目标 + 验收现象>。
完成标准：编译 :server:shadowJar 通过；更新 handoff；写 docs/verification/<area>.md；中文报告 ≤15 行。
超时：15 分钟无进展立即报阻塞（卡点/已试/需要谁）。冲突：停止编辑并记 CONFLICT 行。
禁止：commit/push/碰手机/格式化无关代码。
```

**只读 Verifier（限时）**
```
你是本批只读 verifier，禁止改代码。10 分钟内按验收标准核对 <文件/功能>，输出 ≤10 条：严重度 P0-P2 | 文件:行 | 问题 | 建议。结论：PASS/FAIL + 证据命令或探针。写入 docs/verification/<area>.md 由 Integrator 代写或授权你只写该文件。
```

**Flaw Finder（单次、轮换焦点）**
```
只读，焦点：<正确性|性能|体验>。范围：本批 diff 文件（git status/diff 列表）。只报会改变行为或浪费大量资源的问题，最多 8 条，按严重度排序，每条带文件:行与最小修法。不写代码，不重复已知 handoff 未完成项。
```

**Researcher（最小可编码产出）**
```
只读源码 + 可信来源。产出 docs/research/<area>.md：表格字段（名称/数值/单位/条件/出处/确定性：实测|Wiki|推测）；缺项列"不确定"不要猜。限时先交 v0 最小表供 coder 开工，再迭代。完成后同步更新 docs/research/CHECK_REPORT.md 状态。
```

**Integrator 收口（每批结束）**
```
跑 batch gate（:server:shadowJar + :core-proxy:shadowJar + verify.ps1 -SkipBuild）。汇总 handoffs 未完成/请求 → 下一批任务或 WONTFIX。更新 Active claims 清空。TODO: 若用户允许，做检查点 commit（仅 Orchestrator）。
```

## 9. 立即行动清单（按优先级）

| 优先级 | 动作 | 负责 |
|---|---|---|
| P0 | 通过 batch gate 后做一次检查点提交，结束 70 项改动裸奔状态 | Orchestrator（用户授权） |
| P0 | 协调板加 `Active claims` 表 + 共享根改"仅 Integrator"；冻结 Minions/Bazaar/Fishing | Orchestrator |
| P0 | 收口 items/dungeon/stats 三份 handoff 的无主项，建 `docs/verification/` 并落首条记录 | Integrator + 各 owner |
| P1 | 加 `scripts/batch-gate.ps1`；`verify.ps1` 补 `:core-proxy` 与关键新类检查 | Efficiency Manager |
| P1 | 合并 Flaw Finder 为 1 个、Informer 改事件驱动、Verifier 合并 1 个；R1–R6 未交前数值任务先调研 | Orchestrator |
| P1 | 手动 `workflow_dispatch` 验证 ci.yml 新改动；PR 只跑编译、nightly 再打包 | Efficiency Manager |
| P2 | 补 `docs/handoffs/mining.md`；更新过期 `CHECK_REPORT.md`；部署后统一用 `check-phone-logs.ps1` 记录 verification | Mining owner / Research Checker / Integrator |
