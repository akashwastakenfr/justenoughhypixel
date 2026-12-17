# Mining / HOTM / Commissions handoff

## 已实现（core-skyblock，hotm/** + commands）
- **HOTM 数据与升级核心** (`hotm/HotmData.java`, `HotmTree.java`, `HotmUpgrade.java`, `PickaxeAbility.java`, `PeakOfTheMountain.java`, `MiningMaster.java`)
  - HOTM 从 Tier 1 开始（0 XP + 1 Token of the Mountain）；旧存档 `level=0` 在 `postLoad()` 幂等迁移为 Tier 1 + 1 Token。
  - XP 阈值对齐 Hypixel：3,000 / 9,000 / 25,000 / 60,000 / 100,000 / 150,000 / 210,000 / 290,000 / 400,000（Tier 1→2 … 9→10）。修复旧实现 `level=9` 越界 `ArrayIndexOutOfBoundsException` 与 Tier 10 溢出的问题。
  - Token 奖励对齐 Hypixel：Tier 1 给 1；Tier 2-6/8-10 各 2；Tier 7 给 3（合计 20）。
  - `unlockWithData` / `upgradeWithData` / `toggleEnabledWithData` / `selectAbilityWithData` 为纯逻辑（探针可直接测）；GUI/实例方法调用它们并发送消息。
  - 解锁扣 1 Token；升级按 `powder(level)` + `cost(level)` 扣 Powder，Shift 点击最多买 10 级，Powder 不足时只买得起几级买几级且不会扣成负数；已满级/未解锁重复点击拦截。
  - Core/Peak of the Mountain 对齐 wiki：Level 1 **免费解锁并 +1 Token**；Lv2 50k Mithril、Lv3 100k Mithril、Lv4 200k Gemstone、Lv5 300k Gemstone、Lv6 400k Gemstone、Lv7 500k Gemstone、Lv8 750k Glacite、Lv9 1m Glacite、Lv10 1.25m Glacite；Lv1/5/7/10 分别 +1/+1/+1/+2 Token；Lv3 起 Commissions 槽位 +1（4→5）。
  - 新增 `MiningMaster`（HOTM 10，+0.1 Pristine/级，最高 +1.0）并放入 HOTM 10 行第 8 列。
  - 节点启用状态（右键 disable/enable）对所有加成生效。
- **HOTM 属性接入** (`HotmTree.applyStats(ProfilePlayer, HotmData)`)
  - 通过 `ProfilePlayer.addToStat` 写入 `ProfilePlayer.stats`（`player.maxStat` / `player.playerStat` / `/stat show` 可见）：Mining Speed（Mining Speed, Mining Speed II, Eager Adventurer, Strong Arm, Mining Madness）、Mining Fortune（Mining Fortune, Fortune of the Cave, Subzero Mining, Rags to Riches, Mining Madness）、Mining Wisdom（Seasoned Mineman 5+0.1/级）、Cold Resistance（Warm Hearted 0.2/级）、Pristine（Mining Master 0.1/级）、Gemstone Fortune（Fortunate 5/级）。
  - `HotmData` 记录 `appliedMiningSpeed/appliedMiningFortune/appliedMiningWisdom/appliedColdResistance/appliedPristine/appliedGemstoneFortune`，`applyStats` 只应用差值，多次调用幂等；玩家 spawn 与打开 `/hotm` 时自动同步。
  - Powder Buff 作用于佣金 Mithril Powder 奖励与 `addMiningPowder`（Mithril/Gemstone +1%/级，Glacite 不受影响）。
  - Titanium Insanium：`HotmTree.titaniumChancePercent(data)` = 2% + 0.1%/级（需已解锁且启用）；在 Commissions 矿工监听中，挖非矿石类 Mithril 映射方块时有概率触发转化，+1 Titanium 进度。
- **HOTM GUI** (`HotmTree.openMenu`)
  - 两页 Tier 10-6 / Tier 5-1；头骨信息物品显示 Level/XP/Tokens/当前加成汇总（Mining Speed/Fortune/Pristine/Gemstone Fortune/Mining Wisdom/Cold Resistance）；Powder 物品显示三种 Powder、Powder Buff%、Titanium Insanium%。
  - 每个节点显示 Locked/当前 Level/下一级效果/下一级消耗/右键 toggle 提示；已解锁显示当前效果与 Next Level 差异；Pickaxe Ability 显示选中状态与前置/Token 提示。
  - 点击逻辑：左键升级/解锁、Shift+左键批量升级、右键开关；底部 49 槽可跳转 Commissions；上下页箭头与关闭按钮。
- **Mining Commissions** (`CommissionType.java`, `MiningCommission.java`, `MiningCommissions.java`, `HotmGameplayListener.java`)
  - 每日 4 个委托（Core/Peak Lv3 起 5 个）；按 UTC 00:00 自动刷新，按日期确定性洗牌且不重复类型；同一存档重登同一天保持一致。
  - 类型（用户要求的 5 种，简化为本服可完成目标）：
    - Mithril Miner：40；任意 mining block 计数（Stone/Cobblestone/Deepslate/各类 Ore/Obsidian）。
    - Titanium Miner：8；Ore 方块计数，或 Titanium Insanium 从非矿 Mithril 方块转化。
    - Goblin Slayer：12；任意 hostile mob（`PlayerKillMobEvent`）计数。
    - Redstone Miner：20；Ore 方块计数。
    - Powder Ghast：4；任意 hostile mob 计数。
  - 奖励按当前 HOTM Tier 计算（Hypixel Dwarven Mines 规则）：HOTM XP 100 (T1) / 200 (T2) / 400 (T3+)；Mithril Powder 500（T10 1000）；Mining XP 5,000 + 500×Tier；Coins 1,000 + 250×Tier（本服任务要求 coins）。每日前 4 次领取 +900 HOTM XP；Tier 10 转为 +1,600 Mithril Powder；`Daily Bonus` 计入 `commissionBonusClaims` 每日重置。
  - 进度：矿工事件仅对非创造、非 `player_placed` 方块、且未被取消的 `PlayerBlockBreakEvent` 计数；`advance` 只对未领取且未完成的委托生效并封顶；完成时聊天提示。领取时先 `claimState` 校验/标记 `claimed`，再发奖励，重复领取/未完成领取直接拦截。
  - 结算奖励：`tree.addMiningPowder(MITHRIL, totalPowder)`（含 Powder Buff）、`tree.addXp(totalHotmXp)`、`SkillRegistry.grantXp(MINING, miningXp)`、`player.addCoins(coins)`；`HotmData.commissionsCompleted` 累计。
  - 持久化：全部存放在 `HotmData`（`commissionDay`, `commissionBonusClaims`, `commissionsCompleted`, `commissions` 列表、applied stat 字段）经现有 `SkyblockDataHandler.Data.HOTM` JSON/Gson + `SkyblockPlayer` save/load 自动持久化；无需新增 PlayerRepository 字段。
  - GUI：`/hotm commissions` 或 `/commissions`；显示头部 HOTM 信息、每日奖励计数、重置时间、槽位数；委托物品显示目标、简化说明、进度/百分比、奖励、状态；点击已完成领取；底部返回 HOTM、Claim All、关闭。
- **命令注册**
  - `cmds/impl/HotmCommand.java`：`/hotm` / `/heartofthemountain` 打开 HOTM 树；`/hotm commissions` 打开佣金板。
  - 新增 `cmds/impl/CommissionsCommand.java`：`/commissions` / `/commission` / `/miningcommissions`；已在 `cmds/CommandCatalog.java` 添加 `commands.add(new CommissionsCommand());`（小 diff）。
  - `HotmGameplayListener.register()` 在命令构造时幂等注册（`PlayerSpawnEvent`, `PlayerBlockBreakEvent`, `PlayerKillMobEvent`）。
- **探针证据**
  - 临时探针 `C:\Users\akash\AppData\Local\Temp\opencode\hotm_probe\HotmProbe.java` 覆盖 86 项断言：XP 阈值/9→10 不再崩溃、Token 数、解锁扣 Token、Powder 不足/部分 Shift 购买不超扣、Peak 免费+Token/消耗/槽位、统计写入与幂等/开关、Powder Buff/Titanium 概率、每日 4/5 委托、确定性、进度封顶、完成/未完成/重复领取拦截、每日奖励 4 次上限、HOTM10 转 Powder、跨日重置、方块分类。
  - 结果：`HOTM_PROBE_OK checks=86`（用 `javac` 编译当前 hotm 源 + 旧 server shadow jar 运行；命令文件 `COMMANDS_COMPILE_OK`）。

## Dwarven Mines 地图 / 新 Mining Server 可行性评估（未伪造 exact）
- **现有仓库资源**：`maps/` 仅有 `dungeon_hub.polar`、`hypixel_lobby.polar`、`privisland.polar`、`sbhub/`（Hypixel Hub Anvil region 数据）。仓库内无 Dwarven Mines 的 `.polar/.schem/.schematic/.litematic/.mca/.nbt` 地图/结构文件；`HypixelRecreation/type.dwarvenmines` 只有 Java 源码（`Commissions.java`, `HOTMTier.java`, NPC/GUI/events 等）与 `build.gradle.kts`，没有世界资源。
- **获取/重建可能性**：
  - Hypixel 官方地图是私有无版权下载；本仓库/本机未发现可用的 Dwarven Mines 世界文件。不能通过代码/调研在本次会话内得到 100% 原版 Dwarven Mines（含 Upper Mines/Royal Mines/Rampart's Quarry/Cliffside Veins/Lava Springs、Forge、King/Emissaries/NPC、Mithril/Titanium/Glacite 矿脉、Goblin/Glacite Walker 等实体、事件区域、launch pad/传送点、原版音效粒子）的精确地图；手工搭建只能做近似，**不应标为 exact**。
  - 若未来提供/获得合法可用的 `maps/dwarven_mines.polar`（或 Anvil 世界），才可谈 100% 地图复刻；否则建议先做“核心 HOTM/Commissions 精确系统”，地图/新 server 保持 blocked。
- **新 Mining Server 接入方案（阻塞于地图）**：
  1. 新模块 `skyblock.mining`（仿 `skyblock.dungeon_hub`）：`MiningServer.main`，调用 `Main.initCore()` + `MiningManager.init()`，以 `maps/dwarven_mines.polar` 走 `PolarWorlds.setupMemoryPolarWorld`（大世界需注意手机内存/分块加载，或改用 Anvil 模板）。
  2. 路由：`server/.../Bootstrap` 加 `mining` case；`ServerNames` 加 `mining()`（建议前缀 `mn-`）；`ServerTeleport.Destination` 加 `MINING`；`LaunchPads` 在 Hub 的 Mining District 增加矿车/传送点 pad；`termux/start.sh`、`run-game-inside.sh`、`scripts/start-all.ps1`、CI/runtime bundle 增加 role/port/heap；Velocity 动态注册（`ServerRegistryManager`）。
  3. 玩法：`BlockManager` 注册 Mithril/Titanium/Glacite 方块及掉落；`RegionManager`/`RegionType` 注册 Dwarven 子区域；`Commissions` 按区域限定真实目标（350 Mithril/250 area Mithril/15 Titanium/10 area Titanium/100 Goblin/50 Glacite Walker 等）；HOTM 数据/Commissions 协议沿用本 handoff 的 `HotmData` 字段；新增矿石/粉末掉落监听与 `Daily Powder/Daily Grind/Efficient Miner/Mole` 等效果。
  4. 验收：需同时有地图、NPC 坐标/对话、区块加载性能、手机 heap 预算、传送/回 Hub、原版事件与掉落测试；地图缺失时不要合并“exact mining server”声明。
- **其它遗留（非阻塞）**：Pickaxe Ability 主动释放（右键工具触发/冷却/Geo 粒子）、Crystal Hollows/Glacite Tunnels 子区域与专属粉末/掉落、部分 HOTM 条件节点（Lonesome Miner/Efficient Miner/Mole/Orbiter/Precision Mining/Front Loaded/Daily Powder/Daily Grind/Sky Mall 等）尚未做完整世界交互；当前 HOTM 树保留旧 46 节点布局并修正核心数值/效果，若要 100% 当前 2026 HOTM 树（Core of the Mountain、Mining Master、Gem Lover 等改名/重排）需一次性重写整套树数据与 GUI 布局。

## 用户测试步骤
1. 编译：`.\gradlew.bat :core-skyblock:compileJava`（或 `:server:shadowJar`），启动 hub（或任意 core-skyblock role）。
2. `/hotm`：打开树 GUI；确认初始为 HOTM 1 / 1 Token、Mining Speed 等节点显示 Locked/Requires HOTM X 与下一级效果。
3. `/hotm commissions`（或 `/commissions`）：看到 4 个不同委托和奖励；`/hotm` 底部 49 槽也可打开。
4. 在 Hub Coal Mine 或私人岛：
   - 挖 Cobblestone/Stone（或 Coal Ore）推进 Mithril Miner 40 次；Ore 方块同时推进 Titanium/Redstone。
   - `/spawnmob` 生成 Graveyard Zombie 并击杀 12 只推进 Goblin Slayer；击杀 4 只推进 Powder Ghast。
   - 注意：玩家放置方块带 `player_placed` 标签、创造模式不计数（防刷）。
5. 回到 `/commissions`：完成的委托显示 `Click to claim!`，点击领取（或 Claim All）获得 Mithril Powder / HOTM XP / Mining XP / Coins；重复点击或未完成点击无奖励；完成前 4 个可见每日奖励 +900 HOTM XP 被消耗，第 5 个无每日奖励；`/hotm` 显示 HOTM 等级/Token 变化（4 个 Daily 完成约 4000 HOTM XP → HOTM 2、3 Tokens、2000 Powder）。
6. `/hotm`：用 Token 解锁 Mining Speed 等（点击锁定节点），左键升级扣 Powder，Shift+左键批量升级，右键 disable/enable；观察底部粒/图标 Powder 数与信息物品加成变化；`/stat show` 验证 Mining Speed/Fortune/Pristine/Gemstone Fortune/Mining Wisdom/Cold Resistance 生效；toggle 后数值回落。
7. 重登/切服后：确认 HOTM 等级、Token、Powder、节点等级、Commissions 进度/领取状态、当日每日奖励计数保持；跨 UTC 00:00 后打开 Commissions 确认自动刷新且可再次领取。
