# 调研文档核查报告（Research Check）

> 核查者：Research Checker（只读调研文档 + 只写本文件）
> 最后更新：2026-12-17 22:38（服务器时间）
> 核查基准：Hypixel SkyBlock 0.28（社区 Wiki `hypixelskyblock.minecraft.wiki` 2026-12 快照）
> 说明：调研文档分散在两个仓库目录中，本报告在两处 `docs/research/CHECK_REPORT.md` 写入相同内容：
> - `C:\Users\akash\HypixelRecreation\docs\research\`（`core-systems.md`）
> - `C:\Users\akash\justenoughhypixel\docs\research\`（`stats-ui.md`、`items-dungeon.md`、`dungeon-ui.md`、`assets/`）

## 一、文档状态总览

| 文档 | 位置 / 快照 | 状态 | 核查结论 |
|---|---|---|---|
| `core-systems.md` | HypixelRecreation（约 133 KB / 1155 行，22:34） | 已出现（R3 补写中/近完成） | 发现 **5 处 P1 + 6 处 P2**；此前 22:26 快照后新增 Brewing 节、章节号顺延（Minions 结论仍在 L409/L421–470；§8 注意事项移到 L1133–1141） |
| `stats-ui.md` | justenoughhypixel（74 KB / 881 行，22:19） | 已出现 | 发现 **2 处 P1 + 4 处 P2** |
| `items-dungeon.md` | justenoughhypixel（78 KB / 682 行，22:32） | 已出现（R2 补写中/近完成） | 发现 **1 处 P1 缺失 ID + 3 处 P2/交叉冲突** |
| `dungeon-ui.md` | justenoughhypixel（94 KB / 1098 行，22:33） | 已出现（R1 补写中/近完成） | 发现 **1 处 P1（速度分简化公式）+ 3 处 P2/交叉冲突** |
| `assets/` | justenoughhypixel/docs/research/assets/（28 个 PNG，22:32） | 目录已出现，**`assets.md` 未出现** | 待 R5 产出后核查 |
| R6 文档 | 未找到对应新 md | **缺失** | 等待产出后核查 |

---

## 二、`core-systems.md` 核查结果（快照 22:34，1155 行）

### P1-1 Fly Swatter 解锁等级写错，且 L141 的“两表冲突”附注不成立
- **位置**：L128、L141。
- **问题**：L128 写 `Fly Swatter | 0.25% | Spider Slayer 6 | T3+`；L141 称奖励页 V/VI 与 Boss 表 VI/VI 不一致。
- **事实**：`Tarantula Broodfather#Drops` 的 T3–T5 表：`Fly Swatter` 0.25%，requirement **Spider Slayer 5**；`Tarantula Talisman` 0.25%，requirement **Spider Slayer 6**。`Spider Slayer#Leveling_Rewards` 同样把 Fly Swatter 放在 V、Tarantula Talisman 放在 VI，两表一致。
- **修正**：L128 改 `Spider Slayer 5`；L141 改为“两表一致：5 / 6”。
- **来源**：`/w/Tarantula_Broodfather#Drops`、`/w/Spider_Slayer#Leveling_Rewards`。

### P1-2 Minions 表“每次采集产物”多项少算 2–6 倍，与同表 XI 日产冲突
- **位置**：L421–470 表；通则 L409–410、L1137、L1141。
- **已核实错误**（doc 写 1 → Wiki Infobox `collects` 实际）：
  - L424 Hard Stone：`1` → **2 Hard Stone**
  - L430 Lapis：`1` → **4–8 Lapis Lazuli（均值 6）**
  - L431 Redstone：`1` → **3–6 Redstone Dust（均值 4.5）**
  - L434 Mithril：`1` → **2 Mithril**
  - L438 Glowstone：`1` → **2–4 Glowstone Dust（均值 3）**
  - L444 Potato：`1` → **2–4 Potato（均值 3）**
  - L445 Carrot：`1` → **2–4 Carrot（均值 3）**
  - L446 Melon：`1` → **3–7 Melon Slice（Drops 平均 5）**
  - L449 Cactus：`1` → **3 Cactus**
  - L452 Mushroom：`1 Brown + 1 Red` → **每次 50% 随机 1 Brown 或 50% 1 Red**（长期均值各 0.5；不是每次各 1）
- **修正**：逐行按 `collects` 改产物列；需要纯整数实现时写明“每次 4–8 随机”而非 1。注意同表 `XI 日产` 已是多产物结果（如 Lapis 14,400 = 2400 周期 ×6）。
- **来源**：`Hard_Stone_Minion`、`Lapis_Minion`、`Redstone_Minion`、`Mithril_Minion`、`Glowstone_Minion`、`Potato_Minion`、`Carrot_Minion`、`Melon_Minion`、`Cactus_Minion`、`Mushroom_Minion` 各页 Infobox `collects`。

### P1-3 “实际产物间隔 = 2 × BaseTBA”是错误通则（漏已加载 Pumpkin/Melon 免种植例外）
- **位置**：L409–410、L419、L1137、L1141。
- **事实**：`Minions#Time_Between_Actions` 说明多数 Minion 隔一次动作才可收集；但 `Melon_Minion`/`Pumpkin_Minion` 页面明确：Private Island **已加载**且种子种满后，melon/pumpkin 自动再生，Minion 不再执行种植动作，**每 TBA 收获一次**；离线模拟仍假设重种，故离线产量为在线一半（页面 Bugs 段）。Wheat Minion 在 `Wheat Crystal` 布局下也可跳过种植。这解释了同表 Pumpkin XI 5,400（86400/16）、Melon XI 33,231（86400/13×5）为何不满足 2×TBA。
- **修正**：改为“交替放/收型 Minion 为 2×TBA；已加载且免重种的 Pumpkin/Melon（及 Wheat Crystal 的 Wheat）在线为 TBA、离线按 2×TBA 模拟”；L1137/L1141 同步改。
- **来源**：`/w/Melon_Minion`、`/w/Pumpkin_Minion`、`/w/Wheat_Minion`、`/w/Minions#Time_Between_Actions`。

### P1-4 `Bat Barrage` 漏写“每秒”
- **位置**：L116。
- **问题**：仅写每只蝙蝠造成 0.1%（T4）/0.2%（T5）最大 HP 伤害；Wiki 为 **per second for each Bat alive**（0.26.1 从 1%/2% 下调到 0.1%/0.2% per second），且 T4+ 释放时 Boss 免疫魔法伤害。
- **修正**：补“每秒”，并补 Boss 释放期间魔法免疫。
- **来源**：`/w/Tarantula_Broodfather`（Tier IV/V 行为与 0.26.1 History）。

### P1-5 附魔 XP 等级花费表 vs L1052 规律总结自相矛盾
- **位置**：L1035–1052。
- **问题**：表 L1041–1042：Critical I–VI **花费** `10/20/30/40/50/75`；Power I–VII 花费 `10/20/30/40/50/100/200`。L1052 却写“Power/Critical 为 10/20/30/40/50/70”，把 **Critical VI 的效果 +70% CD** 混进花费规律；同段又说“VI 75–100，VII 179–200”。
- **修正**：L1052 删除“Power/Critical …70”或改为“Power 花费 10/20/30/40/50/100/200；Critical 花费 10/20/30/40/50/75（VII 为 Pointy Eye Endcap，不按 200 级书成本）”；效果值另表：Critical 效果 +10/20/30/40/50/**70**/100% CD；Power 效果 +8/16/24/32/40/50/65%。
- **来源**：`Critical`（效果与 Applying 表）、`Power`；另见 `items-dungeon.md` L260/L266（效果值正确）。

### P2 级歧义/风险（core-systems.md）

1. **Overflux / Grizzly 注记不清（L175、L177）**：Overflux 写 `Wolf Slayer 6–7（Wiki 两表不一致，见下）` 但无对应“见下”；`Sven_Packmaster#Drops` 的 T4/T5 明确 requirement **Wolf Slayer 7**，`Wolf_Slayer#Leveling_Rewards` 列在 Slayer VI 解锁。Grizzly Salmon 的注记“掉落表写 T5/WS7”不实：Sven T4 与 T5 表都列 Grizzly（0.1%，req Wolf Slayer 7）。应写清两表并固定实现选择。
2. **Pet Item 数据仍留“请核对”（L368）**：Iron Claws/Gold Claws 被标“旧数值，新数据请游戏内核对”，但 `Pet_Items` 当前仍列 Iron Claws Common `+40% CD / +40% CC`、Gold Claws Uncommon `+50%/+50%`；要么采用并标来源，要么给实测值，不能把核对留给 coder。
3. **Tier Boost 漏 Bingo 例外（L312、L387）**：`Tier_Boost` 明确一般最高 Legendary，但 **Bingo Pet 可由 Legendary→Mythic**；Griffin/Wisp 无效。补例外。
4. **Spirit Pet `Half Life` 条件缺 Legendary + Pets Menu 限定（L353）**：Wiki 条件为“本局第一个死亡者在 **pets menu** 中持有 **LEGENDARY** Spirit Pet”（不要求召唤）。补全，避免实现成“携带/召唤任意 Spirit Pet 即可”。
5. **Gamma “Breaking Power”/钓竿等部分只给概要不影响；但 HUD 与其余项目无问题**。
6. **旧 `<!-- APPEND -->` 已去掉，若 R3 继续更新需复核新行号**；§8 现位于 L1133–1141（引用时勿再用旧 L1107）。

---

## 三、`stats-ui.md` 核查结果（74 KB / 881 行）

### P1-1 Catacombs 50 的 BaseAbilityDamage 加成写旧值 +475%
- **位置**：L73。
- **事实**：Wiki `Catacombs#Stat_Bonuses` / `Dungeoneering` 当前为 `+10%–485%`，Cata 50 = **+485%**；`Wither_Scrolls` 护盾表也按 Cata 24→50 给 984→1,400。写 `+475%` 会低估法术伤害约 10 个百分点。
- **修正**：改为 Cata 50 精确 `+485%`，并引用 level table 或标注“精确表待从 0.28 数据导出”。
- **来源**：`/w/Catacombs`、`/w/Dungeoneering`、`/w/Wither_Scrolls`。

### P1-2 职业技能表大量“简化/约/或/Wiki 冲突”，不是可直接编码的精确规范
- **位置**：L357–419，重点：
  - L358 Bone Plating `简化 (50+10×L)×(1+CD/100)`；
  - L371 Indomitable `简化 Def += 0.001×L×Str 或 0.1%/级`；
  - L385–386 Guided Sheep/Thunderstorm、L388 Fireball 的“简化 100×L / 80×L / 每 1s”；
  - L395 Healing Aura “0.5%+0.02%×L 或直接 2% 上限”；
  - L400 Healing Circle “2% vs 历史 1%”；
  - L401 Wish “20% 基础 +1%/级→70%” vs Dungeon Orb 页写 `20%–40%`；
  - L402 Healing Potion `约 +35% / +200` 与 `+2 点基础、+0.5% 量级` 不闭合；
  - L409/L414/L419 Tank “简化 +25,000/级 / 0.10×Defense / 以本表为准”，而表内自承 Wiki 50 级汇总冲突。
- **风险**：按“简化”实现会发明非 Hypixel 数值。需逐技能给唯一 `Lv0..50` 曲线/CD/耗蓝/半径/持续，或明确标为“过渡占位（非 Hypixel 精确）并给配置键”。
- **交叉冲突**：Healer `Healing Circle`：本文件 L400 采用 **2%/s**，`dungeon-ui.md` L231 却写“现为 1%/s（2026-06 削弱）”；`Healer` 页正文写 2%/s、History 写 0.26.1 nerfed 2%→1%。两份调研必须统一（建议标待实测并给出唯一默认值）。
- **来源**：`Classes`、`Archer`、`Berserk`、`Mage`、`Healer`、`Tank`、`Dungeon_Orb`。

### P2 级歧义/风险（stats-ui.md）

1. **“Floor 越高单级祝福越强”与本文公式无对应项（L302 vs L308–322）**：公式只有 `FloorBuff = F3+ 20%`，F3–F7 无逐层系数；`Dungeon_Blessing` 计算节同样只给 F3+ ×1.2。应改写为“F3+ ×1.2（Master 匹配对应普通楼层）”，或补逐层表，否则 coder 无法实现“越高越强”。
2. **单人进本漏 `Saul's Recommendation`（L343）**：仅写 Bingo 可单人；`Catacombs` 还允许把 Adventurer Saul 的 `Saul's Recommendation` 给 Mort 解锁单人入口。组队门禁实现需包含。
3. **Heart 边界 `≥1,250` vs Wiki 字面 `More than 1,250`（L788）**：`Health#Trivia` 前文全用 `Less than`，最后一行 `More than 1,250 → 20`，恰为 1,250 时字面未定义，建议标待确认（当前 `>=1250` 可能与线上差 1 HP 边界）。
4. **结算文案（L512–525）缺逐字带色来源**：Team Score/Magical Map 结算行只有语义与部分正则；与 `dungeon-ui.md` §5.5 对照，完整颜色/顺序仍需实测。

---

## 四、`items-dungeon.md` 核查结果（78 KB / 682 行）

### P1-1 关键物品 ID 仍有“待核/待验证”，coder 无法直接注册或掉落
- **位置**：§6.3 L636 `Precursor Gear`（`PRECURSOR_GEAR` 标注“待核 ... API dump 无此 ID”）；L639 `Spirit Stone`（“待核，API dump 无 Spirit Stone”）；L644 `Sadan's Brooch`（`SADAN_BROOCH?` 待验证）；L645 `Beating Heart`（待验证）；L650 Essence 系列（API dump 无 Native ID，依赖 `DungeonMob` 本地常量）。
- **风险**：掉落表/商店/配方均引用这些 ID；若注册错键，`ItemRegistry` 会走 Material fallback（COMMON/自动格式化名字），与真实物品不符。
- **修正**：按当前 API/本地数据库确认每个 ID 与显示名，或明确“规范 ID + Material/自定义模型 fallback”；对 Essence 写出固定的内部 ID 列表与展示名映射。
- **来源/依据**：文档自身 §6.3；核查未在公共 items API 找到这些 ID 的确定条目（需 R2 用 0.28 转储补全）。

### P2-1 宝箱概率表标题存在“自问自答”的编辑残留
- **位置**：L391。
- **问题**：`“无加成”= S+ 但无 Treasure/Boss Luck 的最大化状态？**更正**：…` 这段自问自答留在交付文档，且把 `No Bonuses` 定义为“对应 S+ 基础 Q”（如 F7 Bedrock 388）——与字面“无加成（无 S+）”相反，极易误用。
- **修正**：改成一句明确定义：`No Bonuses = 按 S+ 1.05 乘数后的 base quality（无 Treasure/Boss Luck/attribute）；S+ Max Bonuses = 叠满后 Q`，并删除编辑痕迹。
- **来源**：`Dungeon_Reward_Chest#Quality_Formula`（Q 两轮公式）。

### P2-2 部分重点/全量宝箱表缺项，不能单靠本文实现完整宝箱
- **位置**：L430（F3 Adaptive Chestplate/Leggings「以 Wiki 子页为准」）、L500–508（F6 Necromancer Lord Helmet/Leggings/Ancient Rose 只有 `~` 或 `—`，Necro Lord Chestplate Obsidian 的 Q/W 写 `—`）；L563、L681 自承 F2/F3/F6 低阶附魔与 M1–M7 差异未逐条抄完。
- **风险**：若 coder 只读文档，F3/F6/M 系宝箱的完整权重池/Q 成本缺失（尤其 Necro Lord Helmet/Leggings/Ancient Rose），无法还原完整奖励。
- **修正**：把 `The_Catacombs_-_Floor_N/Loot` 与 `.../Master_Mode_Loot` 的 Q/W/AddedCost 直接导入为 JSON（文档附 schema/下载说明）；至少补齐 F6 缺失行的精确 Q/W/概率。
- **来源**：`/w/The_Catacombs_-_Floor_VI/Loot`、各 Floor `/Loot` 与 `/Master_Mode_Loot`。

### P2-3 与 `core-systems.md` 的 Critical/Power 数值口径冲突（见 §二 P1-5）
- `items-dungeon.md` L260 正确列 **Critical 效果** `+10/20/30/40/50/70/100% CD`；L266 正确列 **Power 效果** `+8/16/24/32/40/50/65%`。`core-systems.md` L1052 把 70 混入 XP 花费规律且 L1041 表 Critical VI 花费=75。两文应统一：效果用 items-dungeon 表，花费用 core-systems L1035–1050 表并修 L1052。
- 另 `items-dungeon.md` L269 Toxophilite 写作“6 级 6.8（按 +0.7 递增应为 6.8）”自洽但建议直接给全表 3.7/4.4/5.1/5.8/6.5/7.2/7.9/8.6/9.3/10（若 Wiki 6 级确为 6.8 则保留并标来源；避免心算疑问）。
- 修正：同一数据只保留一份定义或交叉引用；两文档统一。
- 来源：`Critical`、`Power`、`Toxophilite` 页面。

---

## 五、`dungeon-ui.md` 核查结果（94 KB / 1098 行）

### P1-1 Speed 分“可简化成 100 − 超时秒/12”是错误的
- **位置**：L926。
- **问题**：原文建议“项目可先简化成 `100 − 超时秒/12`”。这与同段及 Wiki 的分段公式矛盾：仅 480≤T<600 为每 12s 扣 1，600 后每 24s，840 后每 30s，1140 后每 40s；且 T<480 应 100，T≥3940 为 0（线性简化还会产生负分/大幅低估超时后分数）。
- **修正**：删除该简化建议，引用 `stats-ui.md` §3.3 / Wiki `Dungeon_Score#Speed` 的分段式（可封装一个共享 `DungeonScore.speed(T)`；注意 `T` 已减 Grace，Grace 表：F1/2/3/5=120s、F4/6=240s、F7=360s、M1–5=0、M6=120s、M7=360s）。
- **来源**：`/w/Dungeon_Score#Speed`（本次核查已复核分段式与 Grace 表）。

### P2 级歧义/风险（dungeon-ui.md）

1. **Healer `Healing Circle` 与 `stats-ui.md` 冲突（L231 vs stats-ui L400）**：本文写“现为 1%/s，2026-06 削弱”，stats-ui 用 2%/s。`Healer` 页正文仍写 2%/s，History 写 0.26.1 降到 1%；需二选一并标实测/版本，不要两文各写一套。
2. **Mort 发 Orb 说明（L419）**：写“无 Dungeon Orb（Entrance–F2）”；`Dungeon_Orb` 页面写 F3 及以下、`Mort` 对话页写 From Entrance to Floor II，Wiki 自相矛盾。建议标注冲突并选当前游戏行为（留配置），不要只写一个范围。
3. **结算块与部分消息为重建而非逐字（L891、L895–909、L1096）**：`Defeated` 整句、`Team Score` 行的颜色/顺序为 BloomModule/SkyHanni 正则重建；`dungeon-ui.md` 已诚实标注，但对 coder 的逐字 UI 仍缺关键颜色与可选行顺序。需要时以游戏抓包/截图补全。
4. **Ready Up / Start Dungeon 布局（L465–477、L1095）**：除标题与 `Not Ready/Ready` 下移 9 槽等源码事实外，职业槽/玩家槽/按钮槽沿用现有实现，未获 Wiki 截图确认；文档已标风险，实现前需截图验证。
5. **Assets 交叉**：`dungeon-ui.md` §6 指定了 PNG 文件名、fallback 材质、Skull Value 与音效 key；R5 的 `assets` 目录目前仅有 28 张 PNG（见下），需等 `assets.md` 核对文件是否齐全、路径/授权/哈希一致。

---

## 六、缺失/在写文档检查清单

### `assets.md`（未出现；`docs/research/assets/` 目前只有 PNG：`head_*.png`、`fandom_*.png`、`quiver.png` 等 28 个文件）
- [ ] 资源包结构：`pack.mcmeta`、命名空间/路径、`pack_format`、加载顺序；与 `dungeon-ui.md` §6 的 PNG 文件名逐一对应（是否存在/尺寸/哈希/来源）。
- [ ] Skull Texture base64 是否与 NEU/实际游戏一致；NPC 皮肤 slim/classic 模型、签名要求。
- [ ] 材质 fallback 表是否覆盖所有物品（尤其 `Precursor Gear`、`Spirit Stone`、`Beating Heart`、Essence 等未定 ID 项）。
- [ ] 字体/图标：`stats-ui.md` 中 U+E000 私有区字符 vs 旧符号的字体 provider/缺字 fallback。
- [ ] 音效/粒子/模型：`dungeon-ui.md` §6.3 的 `ravengard` 自定义 key 与 `HypixelRuntime` 实际文件核对；无资源包时 fallback 不静音。
- [ ] 来源与授权：每项标 Wiki/NEU/Hypixel 资源包来源与版本。

### R6 文档 / 其他新文档（待出现后按类别检查）
- [ ] 名称/数值/公式/槽位/消息逐项可追溯来源；
- [ ] 与 `stats-ui.md` / `items-dungeon.md` / `dungeon-ui.md` / `core-systems.md` 交叉一致；
- [ ] 标注版本（0.28）、确定性与未核实项。

---

## 七、跨文档矛盾汇总（需 R 系列统一）

| 项 | 文档 A | 文档 B | 建议统一 |
|---|---|---|---|
| Catacombs 50 物品/法术基础加成 | `stats-ui.md` L73 `+475%` | Wiki 当前 `+485%`；`items-dungeon.md` Wither Shield/Ability 公式未写具体总加成 | 统一 `+485%`（或按等级表） |
| Critical VI / Power 效果与花费 | `items-dungeon.md` L260/266 效果正确（Crit VI +70% CD；Power VI +50% 弓伤） | `core-systems.md` L1035–1052：花费 Critical VI=75、Power VI=100，但 L1052 误写规律 50→70 | 效果与花费分列；修 `core-systems.md` L1052 |
| Healer Healing Circle | `stats-ui.md` L400 取 2%/s（自承与历史 1% 冲突） | `dungeon-ui.md` L231 称现为 1%/s（2026-06 削弱） | 以 `Healer` 页正文 2%/s 或实测 1%/s 定一个，两文同步 |
| 进入 Catacombs 单人路径 | `stats-ui.md` L343 仅 Bingo | `Catacombs` 页另有 `Saul's Recommendation`；`dungeon-ui.md` L424–426 完整记录 | `stats-ui.md` 补 Saul's Recommendation |
| Mort 发 Dungeon Orb 楼层 | `dungeon-ui.md` L419 Entrance–F2（引 Mort 页） | `Dungeon_Orb` 页写 F3 及以下（Entrance–F3） | 标注 Wiki 两页冲突并定实现范围/配置 |
| 祝福“楼层越高越强” | `stats-ui.md` L302 | 同文公式 L308–322 及 `Dungeon_Blessing` 计算节只有 F3+ ×1.2 | 改为 F3+ ×1.2 或补逐层数值表 |

---

## 八、参考来源（核查用）

- 核心：`/w/Dungeon_Score`、`/w/Dungeon_Blessing`、`/w/Catacombs`、`/w/Dungeoneering`、`/w/Wither_Scrolls`、`/w/Health`、`/w/Stats`、`/w/Damage_Calculation`
- Slayer：`/w/Slayer`、`/w/Spider_Slayer`、`/w/Tarantula_Broodfather`、`/w/Sven_Packmaster`、`/w/Voidgloom_Seraph`、`/w/RNG_Meter`
- Pets/Items：`/w/Pets`、`/w/Pet_Items`、`/w/Tier_Boost`
- Minions：`/w/Minions`、`/w/Minion_Fuel`、各 Minion 页（`Lapis_Minion`、`Redstone_Minion`、`Mithril_Minion`、`Glowstone_Minion`、`Potato_Minion`、`Carrot_Minion`、`Cactus_Minion`、`Melon_Minion`、`Pumpkin_Minion`、`Mushroom_Minion`、`Hard_Stone_Minion`、`Wheat_Minion`）
- Fishing/Potions/Enchant：`/w/Fishing_Speed`、`/w/Fishing`、`/w/Critical`、`/w/Power`、`/w/Sharpness`、`/w/Growth`、`/w/Protection`
- UI/Class：`/w/Mort`、`/w/Healer`、`/w/Dungeon_Orb`、`/w/Classes`、`/w/Terminator`
