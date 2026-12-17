# Hypixel SkyBlock 属性 / 战斗 / 效果 / HUD 精确规范（R4）

> 调研截止：**2026-12-17**；当前版本 **SkyBlock 0.28**。
> 主要来源：社区 Wiki（`hypixelskyblock.minecraft.wiki`，2026-12 修订）、SkyHanni / Skyblocker 的线上正则与解析源码、2026 官方/社区变更记录。
> 注意 0.26–0.28 有三个会破坏旧实现的变更：
> 1. **Vitality（2026-06/07 重做）**：不再是治疗乘区，而是类似 Mana 的**治疗资源池**；自然回复间隔由 2s 改回 1s，脱战自然回复 ×2。
> 2. **Pet Luck（2026-12-08, 0.28）**：被 **Pet Growth** 取代；God Potion 现给 Pet Growth IV（+10），不再给 Pet Luck。
> 3. **God Potion 2026-07-22**：新增 **Healing IX（+45 HP/s）**；Regeneration IX 数值减半为 **+31.5 Health Regen**（含 5% Brew）。
> 行文中的 `§c` 等为旧版颜色码；0.26 起线上大量属性符号改为私有区字体图标（U+E000 段），下表同时给旧版通用符号，便于无资源包服务端实现。
> 另外：`hypixel.net` 官方 Wiki 已于 2026-07 关闭，`wiki.hypixel.net` 旧页面多为历史快照；本文件以社区 Wiki 当前值为准，并对页面自相矛盾处显式标注。

---

## 1. Stats 基础值、公式与用途

### 1.1 基础表

| Stat | 旧符号/颜色 | 基础值 | 上限/软上限 | 用途与关键规则 |
|---|---|---:|---:|---|
| Health（最大生命） | ❤ 红 | 100 | 无 | 归零死亡；决定心数（10–20 心，见 4.5）；基础每秒自然回复按最大生命计算 |
| Defense | ❈ 绿 | 0 | 无 | 普通伤害减伤 `Def/(Def+100)`；不减免 True Damage |
| True Defense | ❂ 白 | 0 | 无 | 仅对 True Damage 生效：`TD/(TD+100)` |
| Strength | ❁ 红 | 0 | 无 | 近战与弓伤害乘区 `(1+Str/100)` |
| Crit Chance | ☣ 蓝 | 30% | 无硬上限 | 近战/弓暴击概率；≥100% 必暴；>100% 仍参与 Overload 等；Terminator 将总 Crit Chance ÷4 |
| Crit Damage | ☠ 蓝 | 50% | 无 | 暴击时伤害乘区 `(1+CD/100)` |
| Attack Speed / Bonus Attack Speed | ⚔ 黄 | 0 | 100（Thermodynamic Armor 可到 150） | 降低近战无敌帧、缩短 Shortbow 射击间隔；见 1.2.6 |
| Ferocity | ⫽ 红 | 0 | 500 | 近战/箭矢概率额外打击；每 100 保底 +1 次；魔法不触发 |
| Swing Range | Ⓢ 黄 | 3 | 15 | 近战可命中距离（格），不是方块交互距离；见第 5 节 |
| Intelligence | ✎ 青 | 0 | 无 | 每 1 点 +1 最大 Mana；同时放大法术伤害：`1 + Int/100 × AbilityScaling` |
| Ability Damage | ๑ 红 | 0% | 无 | 独立法术乘区 `(1+AbilityDamage/100)` |
| Health Regen | ❣ 红 | 100 | 无 | 仅影响自然回复；公式见 1.2.4 |
| Vitality | ♨ 深红 | 100 | 无 | **当前（2026-07 起）是治疗技能消耗的资源池**，不再是治疗乘数；每秒回 5% 最大 Vitality |
| Mending | ☄ 绿 | 100 | 无 | 你**治疗其他玩家**时乘以 `Mending/100`（自疗不吃） |
| Speed | ✦ 白 | 100 | 400（可被装备提高） | 移动速度百分比；实际移速 = 基础移速 × Speed/100；腾空不生效 |
| Magic Find | ✯ 青 | 0 | 500 | 提高怪物掉落概率/数量；公式见 1.2.9 |
| Pet Luck（历史） | ♣ 淡紫 | 0（Taming 每级 +1，最高 +60） | 无 | 0.28 前：宠物掉落 `BaseChance×(1+(MF+PetLuck)/100)`；**2026-12-08 起已移除，改为 Pet Growth**（提升 Pet XP 获取，God Potion 给 +10） |
| Sea Creature Chance | 海晶符号/深青 | 20% | 100% 后必出海怪 | 每 1 点 = 1% 海怪概率；Private Island/Garden 实际概率降低但不显示在 Stats |
| Absorption | 金心 | 0 | 无 | 临时黄心；先于 Health 扣除，不自然回复；受 Defense 减伤 |
| Overflow Mana | 紫/蓝 | 0 | 由转化方式决定（当前最高 780） | Mana 池空后自动消耗；不自然回复；切换 lobby 重置 |
| Mana | ✎ 青 | 100 | 无 | 最大 Mana = 100 + Intelligence；见 1.2.5 |
| Effective Health (EHP) | — | — | — | `Health × (1 + Defense/100)`，非独立基础值 |
| Pet Growth（0.28 新） | — | 0 | 无 | 提高 Pet XP 获取；旧 God Potion 的 Pet Luck 位置由 Pet Growth IV +10 取代 |

补充：
- 有硬上限的属性：Speed 400、Attack Speed 100（可被特定装备突破至 150）、Ferocity 500、Swing Range 15、Magic Find 500、Fishing Speed 300（区域不同）、Trophy Chance 150、Double Hook Chance 100。Crit Chance 不设硬上限。
- God Potion 的“+20 Pet Luck”是旧值；当前 Wiki God Potion 效果表已改为 **Pet Growth IV → +10 Pet Growth**（总览段落仍残留 “20 Pet Luck”，以效果表与 0.28 更新为准）。

### 1.2 战斗与资源公式

#### 1.2.1 近战/弓（Sword & Bow Damage）

来源：Damage Calculation（2026-11-21 修订）。

1. 基础武器伤害乘区：`WeaponDamageMultiplier = 5 + WeaponDamage`  
   **注意是 `+5`，不是 `+1`**。空手/无 Damage 属性时 WeaponDamage=0，仍有基础 5。
2. `InitialDamage = (5 + WeaponDamage) × (1 + Strength/100) × [暴击 ? (1 + CritDamage/100) : 1]`
3. `Additive Multiplier = 1 + ΣAdditiveBuffs/100`（Sharpness、Smite、Prosecute、Execute、First Strike、Triple-Strike、Giant Killer、Archery 等先求和再一次性乘；One For All = +500 加算）。
4. `Multiplicative Multiplier = Π(1 + 各独立增伤)`（如 Archer 的箭伤、Berserk 近战、Bloodlust、Ragnarok、特定宠物/护甲独立乘区）。
5. 目标防御：`mult_def = 100/(100+Defense)`（即 `1 - Def/(Def+100)`）。
6. `FinalDamage = floor(Initial × Additive × Multiplicative × mult_def × 特殊减伤/伤害上限修正)`。计算伤害**向下取整**；Boss 可能有伤害上限/法术抗性等特殊修正，顺序会影响结果。
7. 暴击判定：`rand(0,100) < CritChance` 或 CritChance ≥ 100 必暴；暴击伤害数字用 `✧数字✧` 标出（非暴击为灰白普通数字）。Ferocity 额外打击继承同级伤害计算并各自判定暴击。

#### 1.2.2 法术/技能伤害（Ability Damage）

```
InitialAbility = BaseAbilityDamage
               × (1 + Intelligence/100 × AbilityScaling)
               × (1 + BonusAbilityDamage/100)
FinalAbility   = floor(InitialAbility × Additive × Multiplicative × 100/(100+TargetDefense) × 特殊修正)
```

- `BaseAbilityDamage` 与 `AbilityScaling` 每个技能固定（见 5.2）。
- 在 Catacombs 内，`BaseAbilityDamage` 先乘地牢加成：`Base × (1 + Catacombs 属性加成%/100)`（Cata 50 约 +475% 量级；精确值随等级表）。
- 例：Hyperion Wither Impact = 10,000 base、0.3 scaling；Spirit Sceptre Guided Bat = 2,000 base、0.2 scaling。
- 常见错误：只算 `Base × (1+AbilityDamage/100)` 而漏掉 `Intelligence × AbilityScaling`；或把 AbilityScaling 当独立乘区。正确形式是 `1 + (Int/100)×scaling`。

#### 1.2.3 防御、真实伤害、EHP

- 普通伤害承受：`DamageTaken = FinalDamage × 100/(100+Defense)`；Defense ≥ 0，不会变负收益。
- 真实伤害（✷ True Damage）：`DamageTaken = TrueDamage × 100/(100+TrueDefense)`；Defense 无效，True Defense 对普通伤害也无效。
- `EHP = Health × (1 + Defense/100) = Health × (Def+100)/100`。真实 EHP 把 Defense 换成 True Defense。
- 例：100 HP、200 Def → 减伤 66.7%，EHP 300；承受 1000 原始伤害 → 333.3→取整规则按伤害事件处理。
- Defense 堆到无限时减伤趋近 100%，但 EHP 线性增长；不存在“700 防御后无用”。

#### 1.2.4 治疗（2026 现行版）

- **Health Regen（自然回复）**：间隔基准 **1 秒**。  
  `HealPerTick = (MaxHealth/100 + 1.5) × (HealthRegen/100)`  
  基础 Health Regen=100 → 每秒回 `1% MaxHealth + 1.5`。脱战时自然回复 **×2**（2026-06 变更；2026-07-22 把间隔从 2s 调回 1s）。
- **Health Regen 不影响技能治疗量**，只影响自然回复。
- **Vitality（资源池）**：最大 Vitality = Vitality 属性；每秒回 `5% × MaxVitality`（100 → +5/s，200 → +10/s）。治疗技能消耗固定 Vitality，**不把 Vitality 当治疗乘数**。
- **Mending**：只对“你给其他玩家提供的治疗”乘 `Mending/100`；自疗不吃 Mending（2026-07 起 Healer 自疗也受 Mending 影响）。
- 技能治疗：`最终治疗 = 技能基础治疗 × [来源是他人 ? Mending/100 : 1]`。
- 参考技能：
  - Wand of Healing/Mending/Restoration/Atonement：60/80/100/120 HP/s，持续 5/5/6/6s，各耗 25 Vitality。
  - Zombie Sword / Ornate / Florid（Instant Heal）：自身 320/420/500，7/7/8 格内队友 64/84/100，耗 25 Vitality。
  - Gloomlock Grimoire Extreme Measures：+1000 HP，耗 45 Vitality。
  - Power Orbs 现给 Health Regen 与固定 HP/s；治疗自身为面板值、队友减半（见 Wiki Healing 表）。
- 旧版（2026-06 前，仅兼容旧代码）：Vitality 曾作为治疗乘数 `× Vitality/100`，与现在完全不同。

#### 1.2.5 Mana 与回蓝

- `MaxMana = 100 + Intelligence`。上限降低时当前 Mana 截断到新上限。
- 自然回蓝：每秒 `2% × MaxMana`（等价 `MaxMana/50`；因 Intelligence 每 50 点提供 1 Mana/s，旧说法“每 50 Int +1/s”与此一致）。
- Mana Potion：I–VIII 额外 +1…+8 Mana/s。
- Mana VIII（God Potion）：+8 Mana/s；Overflux 等 Orb 给 2× 基础回蓝，Plasmaflux 2.25× 等。
- 进入 Catacombs：每次命中敌人（近战、弓命中、Mage Staff）回复 `5 + 1% MaxMana`；物品技能（如 Guided Bat）和职业技能（Explosive Shot 等）不触发。
- 复活：返还 50% 最大 Mana（历史规则）。
- Overflow Mana 不自然回复，只由 Soulflow 转化/装备补充。

#### 1.2.6 Attack Speed（旧称 Bonus Attack Speed）

- 近战敌人受击后的无敌帧（tick）按 `round(10 / (1 + AttackSpeed/100))` 取整：
  - 0–5.262 → 10 tick（0.50s，2 次/s）
  - 5.263–17.646 → 9 tick（0.45s）
  - 17.647–33.332 → 8 tick（0.40s）
  - 33.333–53.845 → 7 tick（0.35s）
  - 53.846–81.817 → 6 tick（0.30s）
  - 81.818–122.221 → 5 tick（0.25s，4 次/s）
  - 122.222–150 → 4 tick（0.20s，5 次/s）
  - 默认 cap=100 时近战**有效上限为 82 Attack Speed**（5 tick）；Thermodynamic Armor 可把 cap 提到 150，才有 4 tick。
- Shortbow 射击间隔：`ceil(10 / (1 + AttackSpeed/100))` tick，向上取整；cap 100 时需满 100 才到 5 tick（0.25s，4 发/s）。Spirit Shortbow 基础 15 tick 另有专用表（0 → 15 tick / 1.33 发/s；150 → 6 tick / 3.33 发/s）。
- 右键按住使用受原版限制最高 4.00 发/s（除非改键）；Terminator 左键专属射速见 5.2。
- 近战每击固定受无敌帧限制，Ferocity 额外打击不绕过该限制。

#### 1.2.7 Ferocity

- 每次近战/箭矢命中：保底额外打击 `floor(Ferocity/100)` 次，另有 `(Ferocity mod 100)%` 概率再 +1 次。例：250 → 必 3 击（本体+2 额外）+ 50% 概率第 4 击。
- 不作用于魔法/技能伤害；不触发 Life Steal、Drain。
- 近战超过 **6 格**时 Ferocity 不触发（与 Swing Range 独立）。
- Berserk 在副本内禁用 Ferocity。
- 每一段额外打击单独结算伤害、暴击与击杀；受 Ferocity 上限 500 限制（对 Enderman 的特殊突破不纳入简化实现）。

#### 1.2.8 Crit / 暴击相关

- 基础 30% Crit Chance、50% Crit Damage；Combat 技能每级 +0.5% 基础 Crit Chance（最高基础 60%）。
- 超过 100% 的 Crit Chance 不浪费：Overload 按超出 100% 的部分给 Mega Crit 概率（每级 +10%…+50% 额外伤害）；Terminator 把 Crit Chance ÷4（先算总值再除）。
- 暴击只对近战/弓与部分技能（如 Terminator Salvation 必暴）生效；普通法术不暴击（除非技能明确说明）。

#### 1.2.9 掉落类：Magic Find / Pet Luck / SCC

- 基础掉率 <100%：`x = BaseChance × (1 + MagicFind/100)`；整数部分 = 保底数量，小数部分 = 额外 1 个的概率。
- 基础掉率 ≥100%：MF 视作 Mob Fortune，每 1 MF 给额外一份基础掉落的 +1% 概率。
- 宠物掉落（0.28 前 Pet Luck）：`Chance = BaseChance × (1 + (MagicFind + PetLuck)/100)`。
- Sea Creature Chance：每点 1% 概率，20 基础；≥100% 必海怪（受服务器/玩家海怪上限与区域惩罚影响）。
- Magic Find 触发 ≤5% 基础掉率时聊天显示 MF 数值与音效（`/togglerds` 关闭）。

#### 1.2.10 Speed 与地牢修正

- 行走基础 4.317 格/s，冲刺 5.612 格/s，潜行 1.295 格/s；`实际速度 = 基础速度 × Speed/100`。
- 默认 cap 400；Young Dragon/Racing Helmet +100 cap，Black Cat +0–100，Unalloyed Speed +50；Snail 可压到 100。
- Catacombs 内：**超过 100 的部分 ×0.67**（即 `100 + (Speed-100)×0.67`，上限仍另算）；所有高于 100 的速度都被压缩。
- 空中不受 Speed 属性影响；飞行速度固定约 10.889 格/s（冲刺 21.778）。

---

## 2. God Potion、Dungeon Potion、普通药水

### 2.1 God Potion（当前 0.28）

#### 时长、叠加、暂停

- 单个 God Potion 效果时长：`12h + 0.24h × AlchemyLevel`（Alchemy 50 → 24h）；再 ×1.2（LEGENDARY Parrot Pet，+20%）→ 最高 **28h 48m**。
- 多次饮用：**累加剩余时长**，不是刷新；总上限 **192h（8 天）**；超过上限时阻止饮用（"You can't handle that much Godly power at once!"）。
- 只在**在线**时计时；离线不走表。
- 死亡**不会**清除 God Potion 效果。
- 原版 “Legacy God Potion” 为旧固定 24h 物品，当前新获得的是按 Alchemy 动态计算版本。

| 所在地点 | 效果是否生效 | 计时是否走 | 规则 |
|---|---|---|---|
| Private Island（任意玩家岛） | 生效 | **暂停** | 2024-02-06（0.19.11）起暂停；效果保留 |
| The Catacombs（含进入副本） | **暂停/不生效** | **暂停并存储** | 进入时所有外部药水效果被存储暂停；副本内不能喝 God Potion；可另喝副本药水（见 2.1.3） |
| Dungeon Hub | 生效 | **正常计时** | 不属于副本；不暂停（只有 Private Island 与 Catacombs 暂停） |
| Hub / 其他公共岛 | 生效 | 正常计时 | — |

#### 2.1.1 完整效果表（35 项）

| 效果（等级） | 实际给予 | 说明 |
|---|---|---|
| Absorption VIII | +375 Absorption | 300 基础 + Dctr. Paper Brew +75 |
| Adrenaline VIII | +300 Absorption, +40 Speed | Absorption 与 Absorption VIII 不叠加，只取较高者（375）；Speed 保留 |
| Agility IV | +40 Speed, 40% 闪避怪物攻击 | 与 Dodge 分开显示；总闪避以游戏实际为准 |
| Alchemy XP Boost III | +20 Alchemy Wisdom | — |
| Archery IV | 弓伤害 +80% | 加算乘区；75% 基础 + Tutti-Frutti Flavored Poison +5% |
| Burning IV | 火焰持续伤害时长 +20% | 旧文本亦写“fire damage per second +20” |
| Combat XP Boost III | +20 Combat Wisdom | — |
| Critical IV | +25 Crit Chance, +40 Crit Damage | — |
| Dodge IV | 怪物攻击 40% 概率 miss | — |
| Enchanting XP Boost III | +20 Enchanting Wisdom | — |
| Experience IV | 经验球 +40%，+10 Combat Wisdom | 含 Viking's Tear：+20% 经验球、+10 Combat Wisdom（已无回血） |
| Farming XP Boost III | +20 Farming Wisdom | — |
| Fire Resistance I | 火焰/岩浆伤害 −10% | SkyBlock 自定义，不是原版免疫 |
| Fishing XP Boost III | +20 Fishing Wisdom | — |
| Foraging XP Boost III | +20 Foraging Wisdom | — |
| Haste IV | 特定岛 +200 Mining Speed；其余岛 +80% Mining Speed | +200 适用：Mining Islands、The End、Spider's Den、Crimson Isle、Backwater Bayou、Moonglade Marsh、Dungeon Hub、Catacombs；+80% 适用：Hub、Farming Islands、Private Island、Garden、Park |
| Healing IX | +45 Health/s | 2026-07-22 新增 |
| Jerry Candy I | +100 Health, +20 Strength, +2 Ferocity, +100 Intelligence | — |
| Jump Boost IV | 跳跃高度 +2.89 格（总高 4.1 格） | — |
| Magic Find IV | +10 Magic Find | — |
| Mana VIII | +8 Mana/s | — |
| Mining XP Boost III | +20 Mining Wisdom | — |
| Pet Growth IV | +10 Pet Growth | 0.28 新；旧版为 +20 Pet Luck |
| Rabbit VI | 跳跃高度 +2.03 格（Jump Boost III）+60 Speed | — |
| Regeneration IX | +31.5 Health Regen | 30 ×1.05（Pulpous Orange Juice +5%） |
| Resistance VIII | +66 Defense | 60 ×1.10（Tepid Green Tea +10%） |
| Speed VIII | +48 Speed | 40 + Decent Coffee +8 |
| Spelunker V | +25 Mining Fortune | — |
| Spirit IV | +40 Speed, +40% Crit Damage | — |
| Strength VIII | +78.75 Strength | 75 ×1.05（KnockOff™ Cola +5%） |
| Stun IV | 自身命中 40% 概率眩晕敌人 1s；溅射眩晕 1.75s | — |
| True Resistance IV | +20 True Defense | — |
| Water Breathing VI | 100% 不溺水 | 仅 Moonglade Marsh 之外有效 |

#### 2.1.2 合计面板（God Potion）

- 直接属性：`+100 Health, +375 Absorption, +66 Defense, +20 True Defense, +98.75 Strength, +25 Crit Chance, +80 Crit Damage, +2 Ferocity, +100 Intelligence, +31.5 Health Regen, +228 Speed, +10 Magic Find, +25 Mining Fortune, +200 Mining Speed（特定岛）/ +80% Mining Speed（其余岛）, +10 Pet Growth（0.28 前为 +20 Pet Luck）`。
- 智慧：`+30 Combat Wisdom`（20 Combat XP Boost + 10 Experience），`+20 Farming/Fishing/Mining/Foraging/Enchanting/Alchemy Wisdom`。
- 持续/功能：`+45 HP/s（Healing IX）`、`+8 Mana/s（Mana VIII）`、`+80% 弓伤（加算）`、`+40% 经验球`、跳跃总增 `+4.92 格`、`40%+40% 闪避组件`、`40% 眩晕几率`、溺水免疫。
- 注意：**没有**独立 “Healing IX” 之外的其他回血；Regeneration IX 只给 Health Regen 属性，不直接回 45 HP/s。

#### 2.1.3 交互规则

- God Potion 生效期间，喝普通增益药水**不会**刷新/延长 God Potion 对应效果（即使普通药水时长更长）；被 God Potion 覆盖的 Buff 药水等于浪费。
- Milk Bucket / Magical Milk Bucket 清除全部药水效果（包括 God Potion）。
- Booster Cookie：SkyBlock Menu → Booster Cookie → Toggle Potion Effects 可临时关闭 God Potion 效果（需 Cookie 生效）。
- 进入 Catacombs：外部效果被暂停保存；副本内只能另获得副本 Buff。**每次副本只能消耗/溅射 1 瓶药水**；例外：Stamina、Healing、Mana Potion 不受限；同时喝/溅射多瓶可同时生效。God Potion 在副本内不能饮用。
- 副本内离开再进入同一实例，已喝副本药水效果保留（修复后行为）。

### 2.2 Dungeon Potion I–VII（Ophelia）

效果等级由 Wiki `Dungeon Potion` 原表给出；数值按 2.3 普通药水等级值换算。I 级 20 分钟，II–VII 级 40 分钟（受酿造/药水时长修正影响；副本内实际持续到副本结束/离开）。

| 阶 | 时长 | Regen | Strength | Critical（CC / CD） | Speed | Resistance | Archery | 折算属性（Regen / Str / CC / CD / Speed / Def / 弓伤） |
|---|---|---|---:|---|---:|---:|---|---|---|
| I | 20m | I | III | I | I | I | — | +2.5 HR / +20 Str / +10% CC / +10% CD / +5 Speed / +5 Def |
| II | 40m | II | III | I | II | I | — | +5 HR / +20 Str / +10% CC / +10% CD / +10 Speed / +5 Def |
| III | 40m | III | III | II | II | II | — | +7.5 HR / +20 Str / +15% CC / +20% CD / +10 Speed / +10 Def |
| IV | 40m | III | IV | II | II | III | I (+12.5%) | +7.5 HR / +30 Str / +15% CC / +20% CD / +10 Speed / +15 Def |
| V | 40m | III | IV | III | II | IV | II (+25%) | +7.5 HR / +30 Str / +20% CC / +30% CD / +10 Speed / +20 Def |
| VI | 40m | IV | IV | III | III | IV | III (+50%) | +10 HR / +30 Str / +20% CC / +30% CD / +15 Speed / +20 Def |
| VII | 40m | IV | V | III | III | V | III (+50%) | +10 HR / +40 Str / +20% CC / +30% CD / +15 Speed / +30 Def |

- 关键修正（对照现状）：Strength III=20（不是 15）、Strength V=40、Resistance V=30（不是 20）；Archery 等级值为 **12.5% / 25% / 50% / 75%**（不是 12/24/36）。
- 怪物掉落的 Speedy Blood Room Dungeon Potion：阶级同当前楼层，但 Speed 效果等级比 Ophelia 同阶高 1 级。
- Ophelia 按阶出售：Dungeon IV=20k、V=25k、VI=30k、VII=35k Coins（I–III 为较低价档）。`InfiniPot™` 可在开局自动消耗选定 Dungeon Potion。
- 饮用后离开副本：副本药水效果清除；God Potion 的暂停计时恢复。

### 2.3 普通药水等级值与时长

基础时长：多数 **3:00**；**Regeneration 0:45**；**Healing 0:05**（持续 5 秒的即时治疗型）；Mana/Healing 等无“等级越高时长越短”的惩罚（SkyBlock 加等级不减时长）。
时长修正：Redstone Dust → 8:00；Enchanted Redstone Dust → 16:00；Enchanted Redstone Block → **40:00**；Enchanted Redstone Lamp → 16:00 且 +3 等级；Duration 修正先算，再乘 Alchemy 等级、Potion Affinity（Talisman +10% / Ring +25% / Artifact +50%）、Parrot（+40%）。等级修正：Glowstone Dust +1、Enchanted Glowstone Dust +2、Enchanted Glowstone +3（不超该药水最高等级）。Gunpowder 变 Splash 且时长减半；Enchanted Gunpowder 只变 Splash 不减时长。

| 药水 | 基础时长 | 等级数值（I→最高） | 说明 |
|---|---|---|---|
| Speed | 3:00 | 5, 10, 15, 20, 25, 30, 35, 40（I–VIII） | 每级 +5 Speed；Brew Decent Coffee +8、Black Coffee +12、Cheap Coffee +2 |
| Strength | 3:00 | 5, 12.5, 20, 30, 40, 50, 60, 75（I–VIII） | 每级非线性；Brew KnockOff™ Cola +5% |
| Critical | 3:00 | I 10/10, II 15/20, III 20/30, IV 25/40（CC%/CD%） | — |
| Archery | 3:00 | I 12.5%, II 25%, III 50%, IV 75% | 加算弓伤；Tutti-Frutti Flavored Poison +5% |
| Regeneration | **0:45** | 2.5, 5, 7.5, 10, 12.5, 15, 20, 25, 30（I–IX） | 加 Health Regen；Trinity 商店可买 IX |
| Resistance | 3:00 | 5, 10, 15, 20, 30, 40, 50, 60（I–VIII） | 加 Defense；Tepid Green Tea +10% |
| Fire Resistance | 3:00 | I：火焰/岩浆伤害 −10% | 仅 I；非原版免疫 |
| Night Vision | 3:00 | I | 夜视（可被 Glowstone 升 II，但效果无额外数值） |
| Water Breathing | 3:00 | 15%, 30%, 45%, 60%, 80%, 100%（I–VI） | 不溺水概率 |
| Healing | **0:05** | 5, 10, 15, 20, 25, 30, 35, 40, 45（I–IX） | 每秒治疗对应 HP，持续 5s（总治疗 = 值×5） |
| Mana | 3:00 | +1…+8 Mana/s（I–VIII） | 额外回蓝 |
| Rabbit | 3:00 | I (JB I,+10), II (I,+20), III (II,+30), IV (II,+40), V (III,+50), VI (III,+60) | 跳跃等级对应高度 + Speed |
| Agility | 3:00 | 10, 20, 30, 40（I–IV） | 每级 +10 Speed 与 +10% 闪避（God Potion IV = +40 Speed, 40% miss） |
| Adrenaline | 3:00 | 20/5, 40/10, 60/15, 80/20, 100/25, 150/30, 200/35, 300/40（Absorption/Speed） | — |
| Absorption | 3:00 | 20, 40, 60, 80, 100, 150, 200, 300（I–VIII） | 临时黄心；Dctr. Paper +75 |
| Dodge | 3:00 | 10%, 20%, 30%, 40%（I–IV） | 怪物攻击 miss 概率 |
| Experience | 3:00 | +5%, +10%, +15%, +20%（I–IV） | 经验球；Bitter Iced Tea +20%、Viking's Tear 改造 |
| Haste | 3:00 | +50, +100, +150, +200 Mining Speed（I–IV） | Private Island 上等同原版 Haste |
| Jump Boost | 3:00 | 跳跃高度 1.9, 2.5, 3.2, 4.1 格（I–IV） | 注意是总高度还是增量，Potions 表列 1.9/2.5/3.2/4.1 |
| Magic Find | 3:00 | +10, +25, +50, +75（I–IV） | 非酿造（Spooky Festival 绿糖购买） |
| Spirit | 3:00 | +10/+10%, +20/+20%, +30/+30%, +40/+40%（Speed / Crit Damage） | 非酿造（Spooky） |
| Stun | 3:00 | I: 10% 1s; II: 20% 1.25s; III: 30% 1.5s; IV: 40% 1.75s | 自身喝：命中概率眩晕 1s（God 文本）；溅射：直接眩晕 1.75s |
| True Resistance | 3:00 | +5, +10, +15, +20（I–IV） | +True Defense |
| Burning | 3:00 | 5, 10, 15, 20（I–IV） | 火伤 DoT / 持续 +20%（God IV） |
| Pet Growth | 3:00 | +2.5, +5, +7.5, +10（I–IV） | 0.28 新 Stat |
| Spelunker | 3:00 | +5, +10, +15, +20, +25（I–V，V 仅 God Potion） | +Mining Fortune |
| Healing/Stamina（即时） | — | Healing 见上；Stamina：+150/215/315/515 HP 与 +50/100/150/200 Mana | Stamina 为即时型，不受“每副本 1 瓶”限制 |

> 备注：Potion 页面部分等级对应“材料升级路径”（如 Glowstone Dust +1、Enchanted Glowstone Dust +2、Enchanted Glowstone +3）与具体药水表略有出入时，以本表各药水列出的等级数值为准。

---

## 3. Catacombs：Blessings、Classes / Dungeon Orb、Score

### 3.1 Dungeon Blessings（5 类）

#### 类型与每级效果

| Blessing | 影响属性 | 百分比/级 | 固定值/级 | 获取来源 |
|---|---|---|---:|---|
| **Life** | Health、Health Regen | +3% | — | 房间最后一只 ✯ Starred 怪（含 Miniboss 概率）；Secret Chest / Puzzle Chest；Bat |
| **Power** | Strength、Crit Damage | +2% | +4 | 同 Life（房间最终星怪/宝箱/Bat） |
| **Stone** | Defense | +2% | +4 | 同 Life |
| | **Damage（武器 Damage 属性，加算进 `5+WeaponDamage`；不是 Final Damage）** | — | +6 | 同 Life |
| **Wisdom** | Intelligence、Speed | +2% | +4 | 房间最终星怪、宝箱、Bat、把 Wizard's Crystal 还给 Wizard |
| **Time** | Health、Defense、Strength、Intelligence | +2% | +4 | 完成 **Quiz** 谜题（Oruo the Omniscient，Floor IV+，普通/Master 均出） |

- 掉落等级：怪物与谜题固定 **Level V（5）**；Secret 固定 **Level I 或 II（1/2）**；Time 始终生成 Level V（Wiki 注：未拾取会随时间衰减）。Floor 越高单级效果越强；Master Mode 不做 F7→M 的额外超 scaling，而是匹配对应普通楼层（结算公式中仍计入 F3+ 的 ×1.2）。
- 拾取时全队生效、持续整局；不是“只给拾取者”。
- 同类型**等级相加**（Life II + Life V → 面板显示 `Blessing of Life VII`），不同类型分别计算。

#### 叠加与精确计算

设拾取到的各祝福总等级为 `L_type`（已相加）。先算祝福强度因子 `E`：

```
E = (1 + ForbiddenBlessing) × (1 + PaulBenediction) × (1 + FloorBuff) × (1 + Faker)
  ForbiddenBlessing = 0%..10%（Wither Essence 商店，每级 1%）
  PaulBenediction   = 0% 或 25%（Paul 的 Benediction）
  FloorBuff         = F3+ 为 20%，否则 0%
  Faker (Mimic Shard)= 0%..10%
  最大 E = 1.10 × 1.25 × 1.20 × 1.10 = 1.815（+81.5%）
```

1. **固定值先加**：`Flat_stat = Σ_type (L_type × flatPerLevel[type][stat] × E)`（Life 无固定值；Stone 的固定值只加武器 Damage 属性）。
2. **百分比再乘**：`Pct_stat = Π_type (1 + L_type × pctPerLevel[type][stat] × E) − 1`（对同一 stat 有多个来源时分别相乘；只有一种时就是 `1 + L×p×E`）。
3. **最终属性**：`Stat_final = (Stat_base + Flat_stat) × (1 + Pct_stat)`。
- 无任何加成时的简例：Power V → Strength/Crit Damage 各 `+10% 且 +20 固定值`；Life V → Health/Health Regen `+15%`；Time V → HP/Def/Str/Int 各 `+10% 与 +20`；Stone V → Def `+10% / +20`、武器 Damage `+30`；Wisdom V → Int/Speed `+10% / +20`。
- 祝福百分比作用于“当前基础属性”（含装备、药水等），换装后自动重算；Implement 建议：所有加成合并为独立 buff 层，不要直接写死到基础值。
- 旧 Wiki/玩家贴曾指出祝福百分比在线上存在每几秒重算时的“重复乘算”历史 bug（实际约 `1/(1-p)`）；本规范按当前 Wiki 的确定性公式实现即可。

#### 外观、拾取与聊天格式

- 世界实体：祝福是**发光红色球体（glowing red orb）**，从最终星怪/宝箱/谜题/Bat/Wizard 处弹出，带红色粒子/旋涡；靠近后自动拾取（无需占背包槽；超时未拾取会衰减，Time 尤甚）。
- 自定义掉落消息（SkyHanni `DungeonChatFilter` 实测正则）：
  - `§6§lDUNGEON BUFF! §r§fYou found a §r§dBlessing of <Type>§r§f!§r<附注>`
  - `§6§lDUNGEON BUFF! §r§f<Player> found a §r§dBlessing of <Type>§r§f!`
  - `§6§lDUNGEON BUFF! §r§fA §r§dBlessing of <Type>§r§f was found!`
  - `§eA §r§dBlessing of <Type>§r§e was picked up!`
  - 批量/他人：`§e<Player> has obtained §dBlessing of <Type>!`
  - 随后给个人属性明细，如 `Granted you +X ❁ Strength and +Y% ☠ Crit Damage.` / `Granted you +X ❈ Defense and +Y ❁ Damage.` / `Granted you +X% ❤ Health and +Y% ❣ Health Regen.`
- 目前没有祝福时 Tab 页脚显示：`No Buffs active. Find them by exploring the Dungeon!`
- 有祝福时 Tab 页脚 `Dungeon Buffs` 区块逐行 `Blessing of <Type> <Roman>`（例 `Blessing of Power V`）。

### 3.2 Dungeon Classes 与 Dungeon Orb

#### 选择与通用规则

- 5 个职业：**Archer（A）、Berserk（B）、Mage（M）、Healer（H）、Tank（T）**。组队 2–5 人（Bingo 可单人）；同一队伍可重复选同职业。
- 某职业**全场仅你 1 人选择**时，该职业的职业加成翻倍（Wiki Classes；部分被动另注明 solo 规则）。
- 每职业 = 3 个被动 + 2 个 Dungeon Orb 技能 + 2 个 Ghost 技能。
- **Dungeon Orb**：LEGENDARY 物品，Mort 在 F3 及以下开局时若你没有则发放；也可在选职业界面右下角点击领取。进副本后自动变对应职业纹理与 Lore。**0.19.4 起发动职业技能不要求 Orb 在背包内**。
- 操作：右键 / Ctrl+丢弃（Ctrl+Q） = 普通技能（第一个）；左键 / 丢弃（Q） = 终极技能（第二个）。冷却按游戏内秒数。

#### 各职业（基础值 + 简化可实现公式）

下表“L”为职业等级（1–50）；未写等级缩放的按 Lv0/固定值实现。

**Archer**

| 项 | 基础（Lv0/说明） | 等级缩放（Lv50 汇总） |
|---|---|---|
| 被动 Doubleshot | 50% 概率多射 1 箭 | +1%/级 → 101%（箭矢额外概率，即必多 1 箭 + 1% 概率再多 1 箭） |
| 被动 Bone Plating | 下一次受击减伤，数值随 Archer 等级与 Crit Damage 缩放；CD 250s | 简化：`减伤数值 = (50 + 10×L) × (1 + CritDamage/100)`；或直接按等级线性提高 |
| 被动 Bouncy Arrows | 箭矢弹射到额外目标的概率（CD 15s） | +2%/级 → 100% |
| Orb：Explosive Shot | 3 支爆炸箭，4 格半径；每支伤害 = 过去 60 秒最高弓命中伤害；可炸 Superboom 墙 | 基础 CD 40s，每 5 级 −2s → 50 级 **20s** |
| Orb：Rapid Fire | 4 秒内每秒 5 箭，每箭 = 过去 60 秒最高弓命中 × **75%** | 基础 CD 100s；每 10 级 +1s 持续 → 50 级 **8s** |
| Ghost：Healing Bow | 射队友：治疗其 10% 最大 HP，+50 Strength 10s，CD 10s | 固定（0.26.1 由 20% 砍到 10%） |
| Ghost：Stun Bow | 命中非 Boss 地牢怪短暂眩晕；CD 5s | 固定 |

**Berserk**

| 项 | 基础/规则 | 等级缩放（Lv50） |
|---|---|---|
| 被动 Bloodlust | 击杀怪物后下一次命中有增伤，5s 内有效；触发时 Throwing Axe CD −1s；**每次命中回复 3% 已损失 HP** | 增伤基础 +20%，每级 +0.4% → 50 级 **+40%**（0.26.1 重做；旧值每级更低） |
| 被动 Lust For Blood | 连续命中的增伤层数，有上限；单人时历史规则效果减半 | 每级 +3% 每击 → 50 级 **+150%/击**；每 5 级 +100% 上限 → 50 级 **+1100%** 上限 |
| 被动 Indomitable | 将一部分 Strength 转为 Defense | 随等级提高；简化 `Def += 0.001×L×Str` 或 0.1%/级 |
| 被动 Weapon Master | 近战在 Swing Range 内正面扇形最多命中 **5** 个敌人；**Berserk 的 Swing Range 上限提高** | Sword Range +0.1/级，至多 +5（50 级）；单人翻倍至 +10；另副本内 **Ferocity 对 Berserk 禁用** |
| Orb：Throwing Axe | 投斧，伤害 = 过去 60 秒最高单次命中伤害；CD 10s | Throwing Axe 伤害 +1%/级 → 50 级 +50% |
| Orb：Ragnarok | 15 秒：+100 Attack Speed、+400 Speed、+50% 近战伤害（独立 ×1.5），并召唤 3 只 Zombie 协助；CD 60s | Zombie 生命随等级成长（800→16000 量级），简化固定或按级线性 |
| Ghost：Buff Potion | 10 格内队友 +50 Strength（基础 +30，每 5 级 +2） | Lv50 总 +50 |
| Ghost：Ghost Axe | 投斧，伤害按 Berserk 等级；CD/数值低级简化 | — |

**Mage**

| 项 | 基础/规则 | 等级缩放（Lv50） |
|---|---|---|
| 被动 Mage Staff | 所有近战攻击变为远程，10 格内造成 `(30% + 0.9×Intelligence/1000)×近战伤害`；超过 10 格递减；不触发近战命中类效果仍按法术处理 | 公式即 `0.30 + 0.0009×Int`（Int 1000 → 120%） |
| 被动 Efficient Spells | 所有技能冷却 **−25%** | 与等级 CDR 相加：每级 +1% → 50 级再 +25%，总 **−50%**（作用于物品技能与 Orb 技能，乘法/加法按简化直接相减） |
| 职业属性奖励 | 基础/汇总含 +250 Int、+5 Ability Damage | 每级 +5 Int（50 级共 +250，含额外 +250 总计 **+500 Int**）；每 5 级 +1 Ability Damage（总计 **+15**，含基础 +5）；CDR 见上 |
| Orb：Guided Sheep | 追踪绵羊，撞击爆炸；可破弱墙/ crypts；CD 30s（Efficient Spells 后 22.5s） | 伤害按 Mage 等级成长（每级 +100 量级）；简化 `100×L` 或按等级表 `100→2000` 基础段 |
| Orb：Thunderstorm | 10 格半径雷暴，持续 **15s** 周期落雷；CD **500s**（受 CDR 后 250s） | 每级伤害成长；简化每 1s 打击一次，每次按 `Mage 等级` 缩放 |
| Ghost：Instant Wall | 在视线方块处生成 5×3 墙，持续 10s | 固定 |
| Ghost：Fireball | 火球，按 Mage 等级造成伤害 | 每级 +80 量级；简化 `80×L` |

**Healer**

| 项 | 基础/规则 | 等级缩放（Lv50） |
|---|---|---|
| 被动 Renew | 你的治疗技能对目标额外 +50% 治疗 | +1%/级 → 50 级 **+100%** |
| 被动 Healing Aura | 8 格内每秒治疗存活队友 **0.5% 最大 HP** | 每 5 级 +0.1%（线性到 50 级约 1.5%/s；Wiki 50 级汇总写“总计 2%”，两处冲突，建议实现取 0.5%+0.02%×L 或直接 2% 上限） |
| 被动 Revive | 召唤跟随你的 Fairy；队友死亡时自动复活（消耗 Fairy），之后 100s 消失 | 每级 −1s CD → 50 级 **50s** |
| 被动 Orbies | 你协助击杀的敌人 15% 概率掉球；任何人拾取回复 **30% 最大 HP** 并给短时随机 Buff（Ability Damage / Damage / Defense 三类） | 固定 |
| 被动 Overheal | 对满血目标的溢出治疗转为 Absorption 盾 | 上限 +0.4%/级 → 50 级 **40%**（基础 20%） |
| 被动 Soul Tether | 点击队友建立 30 格内连线；被连队友每秒回复相当于你 **0.5% 最大 HP**；你每 5 次近战命中为双方回复各自 **1% 最大 HP** | 固定 |
| Orb：Healing Circle | 发射治疗球，落地形成治疗圈，圈内友方每秒回复其 **2% 最大 HP**（0.26.1 历史记“基础砍到 1%”，但页面正文/Dungeon Orb 仍写 2%；简化取 2%）；CD **2s** | 每 5 级 +0.5% 治疗、+0.5 半径、+1s 持续（50 级汇总写 +5% → 7%/s） |
| Orb：Wish | 全队回满血，并给 **20% 最大 HP** 的 Absorption 盾；CD **120s** | 每级 +1% 盾（50 级汇总 +50% → 70% 盾；Dungeon Orb 页写 20%–40%） |
| Ghost：Healing Potion | 10 格内队友治疗 10% 最大 HP 并 +100 HP；每级 +1% 治疗（更精确：+2 点基础、+0.5% 量级） | Lv50 约 +35% 最大 HP 与 +200 HP |
| Ghost：Revive | 死亡后 50s 自动复活（Ghost 技能） | 简化固定 50s |

**Tank**

| 项 | 基础/规则 | 等级缩放（Lv50） |
|---|---|---|
| 基础属性 | +100 Health、+50 Defense、+10 Vitality（0.26.1 新增） | 每级 +1 Def（50 级 +2 替代 → +51，总计 +101）；每级 +0.1 Vit（50 级 +0.2 → +5.1，总计 +15.1） |
| 被动 Protective Barrier | 常驻 **+25% 乘法 Defense**；HP <50% 时获得 **10% 最大 HP** 的 Absorption 盾；CD 90s。单人：+50% Defense，触发阈值变 100%，盾 20%，CD 45s（wiki 标注可能非预期） | 每级 +0.2% 乘法 Defense → 50 级总计 +10%，常驻共 +35%（单人 +60% 或基础 50%+10%） |
| 被动 Taunt | HP >25% 时提高怪物选你为目标的概率 | 固定 |
| 被动 Diversion | 30 格内队友受到的伤害 **80% 转移给你** | 固定 |
| 被动 Defensive Stance | 免疫怪物击退 | 固定 |
| Orb：Seismic Wave | 前方直线地波，命中路径全部敌人；基础 20,000 伤害，Wiki 描述含“+10% 每 50 Defense”额外缩放（旧面板上限约 1,420,000；简化 `20,000 + 等级×20,000 + 0.10×Defense` 或按 `20,000 + 0.1×Def/50` 的参数化公式）；CD **15s** | 每级 +20,000–50,000 基础伤害（简化 +25,000/级） |
| Orb：Castle of Stone | 20 秒内减伤 **70%**，并嘲讽 10 格内所有敌人；CD **150s** | 固定 |
| Ghost：Stun Potion | 10 格内怪物眩晕 | 固定 |
| Ghost：Absorption Potion | 10 格内队友 +200 Absorption 3s；每级 +10 → 50 级 +700 | — |

> 实现建议：先实现“基础值 + 线性等级缩放 + CD”即可；Wiki 部分 50 级汇总数字来自旧版重做叠加，若与公式冲突，以本表“基础/等级缩放”列为准并在代码中集中配置倍率。

### 3.3 Dungeon Score、Rating 与结算格式

#### 总分

`TotalScore = Skill + Explore + Speed + Bonus`（通常 3 个 100 分项 + 0–10+ 奖励分）。分数为团队共享。

**Skill（0–100，最低 20）** — 当前 Wiki（2026-11 修订）：

```
Skill = max(20, 20 + floor( (CompletedRooms / TotalRooms) × 80 ) − 10 × FailedPuzzles − DeathPenalty)
DeathPenalty = 2 × Deaths；若全局第一个死亡者携带 LEGENDARY Spirit Pet，其首次死亡只扣 1（其余死亡仍扣 2）
```

- 当前 Wiki 写失败谜题 **−10**；旧版 Wiki/Fandom/部分谜题页仍写 −14。建议实现用 −10，并保留配置项。
- 防踩坑：旧版公式 `100 − 2×Deaths − 14×FailedPuzzles` 已不是当前页面值；最低 20 才是现行钳制。

**Explore（0–100）**：

```
Explore = floor(60 × ClearedRooms / TotalRooms)
        + min(40, floor(40 × SecretsFound / (SecretRequirement × TotalSecrets)))
```

| 楼层 | SecretRequirement（拿满 40 分所需 Secrets 比例） |
|---|---:|
| Entrance | 30% |
| F1 | 30% |
| F2 | 40% |
| F3 | 50% |
| F4 | 60% |
| F5 | 70% |
| F6 | 85% |
| F7 | 100% |
| 所有 Master Mode | 100% |

- 房间完成定义：普通战斗房 = 所有带 ✯ 的星怪死亡；Trap 房 = 找到最后一个 Secret；谜题房 = 解谜成功；Blood/Boss 房在完成后计入。失败谜题/未开陷阱房会少房间完成数并扣 Skill。
- 注意 Wiki 公式把 `SecretRequirement` 放分母，等价于“所需 Secrets = req × 总 Secrets，最多 40 分”；不要误写成 `40 × Secrets/TotalSecrets`。

**Speed（0–100）**：

先算提前量 `T = TotalSeconds − Grace`（TotalSeconds 为整局计时，含 Boss）：

| 楼层 | Grace 提前秒数 | 100 分时限（T<480） | 对应总时限 |
|---|---:|---:|---:|
| F1 / F2 / F3 / F5 | 120s | 8:00 | 10:00 |
| F4 / F6 | 240s | 8:00 | 12:00 |
| F7 | 360s | 8:00 | 14:00 |
| M1–M5 | 0s | 8:00 | 8:00 |
| M6 | 120s | 8:00 | 10:00 |
| M7 | 360s | 8:00 | 14:00 |

```
Speed(T):
  T < 480       → 100
  480 ≤ T < 600 → ceil(140 − T/12)
  600 ≤ T < 840 → ceil(115 − T/24)
  840 ≤ T < 1140→ ceil(108 − T/30)
  1140 ≤ T < 3940→ ceil(98.5 − T/40)
  T ≥ 3940      → 0
```

- 未击败最终 Boss / 未通关时：Speed 分 = 已清理房间比例对应分（不是 100）；Fandom 另记“未杀 Boss 总分 −30%”（旧版防刷分规则；简化可用 Speed=100×clearedRatio 且不额外乘总分）。
- Speed 只统计“已获胜的完整计时”；超时后按 12s / 24s / 30s / 40s 一档扣 1 分的直观说法与上式一致。

**Bonus**：

| 来源 | 分值 | 条件 |
|---|---:|---|
| Crypt Undead（炸开的 Crypts） | 每只 +1，最高 **+5** | Wiki 公式写 `CryptsCleared>5 → 5, else CryptsCleared`（第 6 只起不再加但结果封顶 5） |
| Mimic | **+2** | F6 / F7（含 M6/M7） |
| Paul 的 EZPZ perk | **+10** | Paul 任市长且该 perk 激活，普通/Master 均生效 |
| Reborn 属性击杀 Prince | +1（10%–100% 概率，每局最多 1 次） | 0.28 属性系统 |
| Rekindle 属性击杀 Bat | +1（10%–100% 概率，实际每玩家每次 1 次，最多 +5） | 0.28 属性系统 |

- 常见理论上限：普通楼层 305（100+100+100+5；F6/F7 +2 Mimic → 307）；Paul +10 → 315（F6/F7 317）。

#### Rating 与宝箱

| 分数 | 评级 | 额外解锁宝箱 |
|---|---|---:|
| 0–99 | D | 基础宝箱（Wood/Gold/Diamond 按楼层/评分规则） |
| 100–159 | C | — |
| 160–229 | B | — |
| 230–269.4 | A | Emerald |
| 269.5–299 | S | Obsidian（实际整数阈值 ≥270） |
| ≥300 | S+ | Bedrock（仅 Floor V 及以上） |

> 阈值在 Wiki 不同页有 `269.5` 与 `270` 两种写法：整数分数下等价（≥270 为 S，否则 A）。实现直接用 `score >= 300 → S+; >= 270 → S; >= 230 → A; >= 160 → B; >= 100 → C; else D`。

#### 结算与展示格式

- 击杀最终 Boss 后聊天出现队伍结算行：`Team Score: <score> (<rank>)`（如 `Team Score: 305 (S+)`）；随后是通关/经验/宝箱等聊天摘要（含 `Dungeon Cleared`、完成时间、Class XP、Catacombs XP、Bits 等；不同版本文案会变）。
- 结算 HUD 借用 BossBar/Title（`Dungeon Cleared!` / `Team Score: ...`）与聊天。
- **Magical Map 结算页**：Boss 死后地图变为本局战绩页，列：
  - 标题区：`<score> (<rank>)`（如 `305 (S+)`）与日期时间、4 位队友名；小骷髅表示该分数在该楼层取得。
  - `Completion Time: <X>m <Y>s`
  - `Damage Dealt: <数字>`
  - `Mobs Killed: <数字>`
  - `Secrets Found: <数字>`
  - `Deaths: <数字>`
  - `Your Class: <Class>`
  - `Damage Mitigated: <数字>`
  - `Ally Healing: <数字>`（仅治疗/有治疗贡献时显示）
- 结算后开 Dungeon Reward Chest：A/S/S+ 解锁更高档宝箱；F7 每个完成的 Boss 阶段还额外给对应宝箱机会（按阶段记录）。
- 聊天/页面结束摘要行还可参考：`Team Score: [0-9]+ \(S\+\).*`。

---

## 4. Hypixel SkyBlock HUD 精确规范

### 4.1 Action Bar

#### 常驻主行

- 顺序：**Health → Defense → Mana →（Vitality）**；组件间约 **5 个空格**。
- 旧版实际文本（符号为 0.26 前通用字形；0.26+ 用私有区属性图标，颜色/位置不变）：

```
§c{curHP}/{maxHP}     §a{Defense} Defense     §b{curMana}/{maxMana} Mana
```

对应旧符号近似：`§c100/100❤     §a0❈ Defense     §b100/100✎ Mana`。

- **Defense = 0 时整段省略**（不显示 `0 Defense`）。
- **Overflow Mana 激活时**显示在 Mana 旁边（如 `§b100/100 Mana §7(+200)` 或 `100/100✎ (+200)`；具体括号样式随版本，数值必须紧随 Mana 段）。
- **Vitality**：
  - 首次使用任何消耗 Vitality 的治疗技能后，Action Bar 常驻出现 Vitality 段（`§4{cur}/{max}♨ Vitality`）。
  - 手持“会消耗 Vitality 的物品”时，**Mana 段替换为 Vitality 段**（2026-06 变更原文：Vitality replaces Mana in your action bar when holding an item that consumes Vitality）；内力不足无法放盾/治疗时仍显示数字并可小于消耗值。
- Health 实际显示四舍五入到整数（Action Bar 中为整数）；满血时仍显示 `max/max`。

#### 临时替换与优先级

1. **技能消耗消息**：释放物品技能后，**Defense 段临时被替换**为  
   `§b-{manaCost} Mana (§6{AbilityName}§b)`（示例：`-200 Mana (Guided Bat)`；颜色为蓝字 + 金色技能名）。  
   持续约 1–2 秒后恢复 Defense；期间多次释放取最新/堆叠显示。
2. **进入新区域（zone）**：Defense 段临时替换为 `§7⏣ §b{ZoneName}`（如 `⏣ Village`）；短暂显示后恢复 Defense。
3. **同类临时消息优先级**：技能消耗 / 区域进入（即时事件）> 默认 Defense；两者同时发生时后发生者覆盖；没有技能/区域消息时回到 Defense（若 Defense=0 则留空）。
4. **地下城秘密计数**：当前房间有 ≥1 个 Secret 时，Action Bar 追加 `Secrets {found}/{total}`（如 `Secrets 5/9`）；离开有秘密的房间则不显示。
5. **Terminator 专属指示**：手持 Terminator 且 Salvation 不在冷却时，在 Action Bar 显示连击状态：命中 1 次 `T1`（红）、2 次 `T2`（金）、3 次且可放 `T3!`（绿）；释放后清空。
6. **技能 XP / 额外消息**：获得技能经验时显示如 `+{xp} {Skill} ({cur}/{need})`（旧版动态文本）；可用 `/combatinfo` 切换旧式血蓝防 Action Bar 显示（旧版本存留开关，现代默认常驻）。
- 优先级实现建议：`absoluteOverride`（技能消耗/区域/特殊）> `Section` 替换（Health/Defense/Mana/Vitality 各自默认值 + 临时替换）> 拼接默认；Dungeon Secrets 作为末尾附加 Section，不与 Defense 替换互斥。

### 4.2 Sidebar（普通地点 vs Dungeon）

#### 通用标题/日期/空行

- **标题**：`§e§lSKYBLOCK`。2021 经典动画：多数帧黄色 `SKYBLOCK`，每隔若干帧白色高亮字母从左到右扫过（`S`→`K`→`Y`→`B`→`L`→`O`→`C`→`K`，高亮字白色、其余金色/黄色），再回全黄；简化可静态 `§e§lSKYBLOCK`。
- **第 1 行（IRL 日期 + Lobby Code）**：`§7MM/dd/yy §8<lobbyCode>`，例 `§712/17/26 §8m123AB`。日期 2 位月/日/年，灰色；代码深灰（Hypixel 服务器 ID：mini→`m`、mega→`M` 开头，如 `m123AB`；私人/特殊服可能是其他短码）。**不是** `hub-1` 之类后端名。
- **SkyBlock 日期**：`<Season> <ordinal>`，如 `Early Winter 12th`、`Late Spring 14th`。默认白色（部分客户端可按季节着色：春夏绿、夏黄、秋橙、冬青；Hypixel 原版常规为白字/按季节着色，建议白色安全）。三阶段季节名：Early / 无前缀 / Late + Spring/Summer/Autumn/Winter。
- **SkyBlock 时间**：`h:mmam/pm` 灰色 `§7`，例 `§74:20pm`（12 小时制，无前导 0 小时，分钟 2 位）；后缀天气/昼夜符号：白天 `§e☀`、夜晚 `§b☽`、雷暴 `⚡`、下雨 `☔`（颜色通常随符号：黄/蓝等）。日期与时间可各占一行。
- **地点行**：`⏣` 或自定义区域图标 + 区域名，例 ` §7⏣ §aVillage`（图标灰，区域名随区域颜色，常见绿/青/红/金/紫）。Dungeon 中为 ` The Catacombs (F5)`。
- **空行**：用单个空格 `" "` 的记分行充当空行，位于标题/头部块之后、经济块之后、Objective 之前、Footer 之前。Sidebar 最多 **15 行**；行分数从上到下递减，分数越高越靠上（常见实现 `score = lineCount; score--` 并确保负分不显示/用行号占位）。
- **Footer**：`§ewww.hypixel.net`（Hypixel 正式黄色域名；本仓库自有域名是 `mc.hypixel.fun`，属于品牌差异项，想要“Hypixel 精确”应改回 `www.hypixel.net` 或做配置）。
- 普通地点动态块顺序（自上而下）：
  1. 标题 `SKYBLOCK`
  2. `MM/dd/yy <lobbyCode>`
  3. 空行
  4. SkyBlock 日期
  5. SkyBlock 时间 + 符号
  6. 地点 `⏣ <Zone>`
  7. 经济前空行（部分地点紧接，无强制空行）
  8. `Purse: <金币>`（白字标签 + 金色值；Piggy Bank 时改 `Piggy:`；0 金币时通常不显示）。格式：<1,000 不显示小数；1,000–9,999.9 显示 1 位小数（四舍六入五成双，≥0.1 才显示）；≥10,000 显示千分位整数。
  9. `Bits: <bits>`（白字标签 + 青色值；仅 bits>0 且不在 Catacombs/Kuudra 内显示）
  10. 地点/事件动态行（Mayor、Jacob's Contest、Spooky Festival 等，按事件插入；默认无）
  11. 空行 + Objective 块（有激活任务时）：首行 `§fObjective §a§l⬇` 或 `Quest`，后续任务行（带方向箭头/进度 `(1/100)`，最多 2 行 + 折叠行）
  12. 空行 + Footer
  - 早期旧版固定顺序略有差异：line1 日期+服务器号，line3 SkyBlock 日期，line4 时间，line5 地点，line7 Purse，line9 Objective，line12 `www.hypixel.net`；上表是 2024+ 现行通用稳定集合。
- 现代普通地点**不再**把技能/Slayer/属性逐行列在 Sidebar（这些在 Tablist Widgets 中）；仅有 Purse/Bits + Objective + 事件/特殊货币（Motes、Copper、Powder、North Stars、Soulflow 等按地点追加）。

普通地点示例（`§` 为颜色）：

```
§e§lSKYBLOCK
§712/17/26 §8m123AB
 
§fEarly Winter 12th
§74:20pm §b☽
 §7⏣ §aVillage
 
§fPurse: §612,482
§fBits: §b3,120
 
§fObjective §a§l⬇
§eComplete Campfire Trials §7(§a0§7/§a3§7)
 
§ewww.hypixel.net
```

#### Dungeon Sidebar（Catacombs 内）

行序与关键字段（SkyHanni `ScoreboardPattern` 实测 + 旧版排版；`DungeonSidebarInfo` 反射字段应服务这些行）：

1. 标题：仍是动画 `SKYBLOCK`。
2. `§7MM/dd/yy §8<lobbyCode>`；地下城内服务器代码后常追加当前房间坐标/房间 ID，如 `§711/15/24 §8m4F 830,-420`（`MM/dd/yy <serverCode> [roomId]`，roomId 可省）。
3. 空行。
4. 楼层地点：`§7⏣ §cThe Catacombs §7(F5)` 或 `The Catacombs (F7)`；括号内 `E`、`F1`–`F7`、`M1`–`M7`（入口/普通/大师）。颜色通常红/金，保持 `The Catacombs (F5)` 文本以便正则 `The Catacombs \((?<floor>...)\)` 解析。
5. 空行（旧版布局在 Keys 前有分隔空行）。
6. `Keys:` 行：`§fKeys: §c■ §c✗ §8■ §a1x`  
   - 第 1 组 = **Blood Key**（血门钥匙），图标 + `✗`（未持）/`✓`（已持，绿色或红色对勾）。
   - 第 2 组 = **Wither Key**（枯萎钥匙），图标 + `<N>x`（数量，绿色，如 `1x`、`0x`/`✗` 视版本；SkyHanni 正则 `Keys: §.■ §.[✗✓] §.■ §a.x` 表示首组 `■ [✗✓]`，次组 `■ Nx`）。
7. `Time Elapsed: §a{MM}m {SS}s`，例 `Time Elapsed: §a01m 17s`；不足 1 分钟写 `§a14s`，超过 1 小时带 `h`（如 `1h 02m 03s`）。计时从 Mort 给地图/进图开始（不是排队倒计时）。
8. `Cleared: §a{pct}% §7({score})`：括号内是**实时 Dungeon Score 指示**（不是房间数），例 `Cleared: 45% (123)`；`Cleared` 百分比为整数，达 100% 后括号内显示最终分（如 `305`）。SkyHanni 正则：`Cleared: (?<percent>[\w,.]+)% \((?<score>[\w,.]+)\)`。若实现暂不显示括号，至少保留 `Cleared: <pct>%`。
9. 空行 + 队伍成员：
   - `§b[A] §f<Name> §c{hp}❤`、`§a[H] ...`、`§e[M] ...` 等（类字母 `[A]/[B]/[M]/[H]/[T]` 带职业色，后跟玩家名与当前生命值 `<hp>❤`；部分场景显示 `§7[Lv{classLevel}]` 替代血量，例如队友不在同实例/旧格式）。
   - 实测样例：`§a[H] §6Eisengolem §7[Lv48]`、`§e[M] §b04032006 §a7,361§c❤`。
   - 单人时显示 `§3§lSolo` 标记（或自身 `[M] Name ❤HP`）。
10. 楼层特定 Boss 行（条件出现）：`§8- §c§4Power Dragon§a 497.3M§c❤`（M7 存活龙血条）或 `§cNo Alive Dragons`；F3 守护者 `§. - §.(Healthy|Reinforced|Laser|Chaos)§a <hp>`。
11. 无额外行时空行 + Footer `§ewww.hypixel.net`。
- 空行与行数同样计入 15 行上限；Dungeon 内不显示 Purse/Bits；技能/祝福/秘密/死亡数不在 Sidebar，而在 Legacy Tab List 与 Tab Footer（见 4.3）。
- 地牢结束/结算时，Sidebar 由 Boss 进度/结算覆盖（如 Boss 血条、结算标题），不再显示常规 Keys/Cleared；Boss 房阶段可显示阶段特定信息（由 BossArena 负责）。

Dungeon 示例（全程用 `§` 着色）：

```
§e§lSKYBLOCK
§712/17/26 §8m123AB 830,-420
 
§7⏣ §cThe Catacombs §7(F5)
 
§fKeys: §c■ §c✗ §8■ §a1x
§fTime Elapsed: §a01m 17s
§fCleared: §a45% §7(123)
 
§b[A] §fPlayer1 §c12,340❤
§a[H] §fPlayer2 §c9,876❤
§e[M] §fPlayer3 §c8,001❤
 
§3§lSolo
 
§ewww.hypixel.net
```

### 4.3 Tab List（Widgets 与 Dungeon Legacy 布局）

#### 普通岛屿（2024-03-12 0.19.12+ 的 Tablist Widgets 新系统）

- 可用 `/widgets` 或 `/tablist` 打开（SkyBlock Menu → Settings → Tablist Widgets）；**按岛屿类型分别配置**：每个 Widget 可开关、设优先级排序、Spacing（Widget 间/标题前空行）、Wrapping（多列换行）、最小化只显示标题或详情。**General Info 永远启用且不可移动**。
- Widget 菜单图标（原版物品，用于配置界面/标题语义）：General Info = Sign；Profile = Name Tag；Stats = Book；Skills = Diamond Sword；Slayer = Maddox Batphone；Catacombs = Mort Skull；Party = Party 图标；Bestiary = Bestiary 图标；Collections = Painting；Commissions = Royal Pigeon；Composter = Compost；Crop Milestone = Wheat；Minions = 对应；Election = Jukebox；Effects = Water Bottle。
- 典型 Widget 标题与精确行（无颜色文本；每项标题黄色/金色，子行灰色标签 + 彩色值；空行由 Spacing 选项控制）：

| Widget | 标题文本 | 子行/文本（真实标签格式，来自 SkyHanni `TabWidget` 正则测试） |
|---|---|---|
| General Info | `Info` | `Area: <Island>`（Dungeon Hub 也可 `Dungeon: ...`）；`Server: <lobbyCode>`（如 `Server: m123AB`）；可选岛特定行：`Fairy Souls: <got>/<max>`、`Crystals: <n>`、`Unclaimed chests: <n>`（Dungeon Hub）、`Rain: <time>`/`Thunder: <time>`、`Broodmother: <stage>`、`Garden Level: <lvl>`、`Volcano: <status>` |
| Profile | `Profile` | `Profile: <name>`（Ironman 后带 ♲、Stranded ☀、Bingo Ⓑ）；`SB Level: [<level>] <xp>`（如 `SB Level: [123] 456.7`）；`Bank: <coins>[/<personal>]`；`Interest: <time> (<amount>)`；`Soulflow: <amount>` |
| Stats | `Stats:`（旧显示 `Stats`） | 最多选 10 项，逐行 `<Name>: <彩色符号><value>`，无颜色归一后形如 `Health: 100`、`Defense: 0`、`Strength: 0`、`Crit Chance: 30`、`Crit Damage: 50`、`Speed: 100`、`Intelligence: 0`、`Attack Speed: 0`、`Ferocity: 0`、`Swing Range: 3`、`Health Regen: 100`、`Vitality: 100`、`Mending: 100`、`True Defense: 0`、`Ability Damage: 0`、`Magic Find: 0`、`Pet Growth: 0`（0.28 前 Pet Luck）等。旧源码正则样例 `Health: 100`、`Defense: 0`、`Strength: 0`、`Crit Chance: 30`、`Crit Damage: 50`、`Speed: 100`、`Intelligence: 0` |
| Skills | `Skills: <avg>` | 每项技能一行，如 `Combat: 60`、`Farming: 60`… 后可附进度/百分比；Avg 为技能平均；Skill Numerals 开启时等级显示罗马数字 |
| Slayer | `Slayer:` | 当前 Slayer 任务/等级进度（按岛可用性显示） |
| Pet | `Pet:` | 当前宠物图标/名称/等级（可展开 Pet Item/XP/Training） |
| Bestiary | `Bestiary:` | 当前区域 Bestiary 等级/进度 |
| Collections | `Collection:` | 选定收藏进度 |
| Catacombs（仅 Dungeon Hub） | `Dungeons:` | 各职业等级/进度（`Shown Classes` 可选），通常另含 `Catacombs` 等级行 |
| Party（Dungeon Hub） | `Party (<n>)` | 队伍成员 |
| Active Effects | `Active Effects: (<n>)` | Tab Footer 中列出效果（`You have <n> active/non-god effects`、`You have a God Potion active! <timer>`） |
| Election / Event / Timers / Forge / Essence / Trophy Fish 等 | `Election: <time>`、`Event: <event>`、`Timers:`、`Forges:`、`Essence:` 等 | 仅对应岛屿/解锁后出现，按优先级排列 |

- 玩家列表本体列：`Players (<n>)`（Hub 等）、`Island`、`Coop (<n>)`；玩家条目 `[<SB Level>] [<Rank>] <Name>`（如 `[123] [MVP+] Player`）。Tab 头部/尾部显示日期 `MM/dd/yy`、服务器、`SKYBLOCK` 标题（或 Widget 替代后由页头保留简版）。
- Tablist Widget 的列排布由客户端 Tab 宽度自动分栏（最多 3 列：左 Player list、中/右 Widgets）；行数超 80 行会按优先级裁剪，因此实现需做 15 行/列宽 30–32 字符截断。

普通 Tab 示例（无自定义最小化默认状态）：

```
Info
 Area: Hub
 Server: m123AB

Profile
 Profile: Mango
 SB Level: [123] 456.7
 Bank: 12,345,678
 Interest: 23h (123,456)

Stats:
 Health: 100
 Defense: 0
 Strength: 0
 Crit Chance: 30
 Crit Damage: 50
 Speed: 100
 Intelligence: 0
 Attack Speed: 0
 Ferocity: 0
 Swing Range: 3

Skills: 12.3
 Combat 12
 Farming 10
 ...
```

#### Dungeon 内 Tab List（仍为 Legacy 固定网格，不是 Widgets 系统）

Skyblocker 源码注释明确：“Dungeons don't use the new system”——地下城内使用旧 80 行玩家列表布局，客户端按固定索引读取：

| 区块/标签 | 精确文本格式 | 备注/索引 |
|---|---|---|
| 顶部标题 | 楼层名（`The Catacombs - Floor VII` / `Master Mode The Catacombs - Floor V`） | 由 Tab 区块提供 |
| 队伍条目 | `[<sbLevel>] [<rank>] <playerName> <symbols> (Mage XXXIV)` 或 `(... (DEAD))` | SkyHanni 正则 `^(?<sbLevel>\[\d+]) (?<rank>\[[^]]+])? ?(?<playerName>\S+)\s?(?<symbols>[^(]*) \((?:(?<className>\S+) (?<classLevel>[CLXVI0]+)|(?<playerDead>DEAD))\)$`；例 `[319] Empa_ α (Mage XXXIV)`、`[273] Ovi_1 Ӄ (DEAD)` |
| 地下城统计标题 | `Dungeon Stats` | 旧行组；`Opened Rooms: <n>` 是识别该 Widget 的正则 |
| 房间 | `Opened Rooms: <n>`、`Completed Rooms: <n>` | Completed Rooms 在固定索引 43（全部 80 行 0-based 排序后）；正则 ` *Completed Rooms: (\d+)` |
| 秘密 | `Secrets Found: <pct>%` | 索引 44；百分比保留 1 位小数；所在房间有秘密时 Tab 同时读 found/total 秘密数（如 `Secrets 5/9`） |
| Crypts | `Crypts: <n>` | 索引 33，fallback 32 |
| 团队死亡 | `Team Deaths: <n>` | 文本搜索，不一定固定索引 |
| 谜题 | `Puzzles: (<n>)`；下方逐行 `<PuzzleName>: [<state>]`，失败可附 `(<player>)` | `Puzzles` 索引 47；状态行从 48 起；状态符号：`✔` 完成、`✖` 失败、`✦`/空白 未完成；正则 `Puzzles: \((\d+)\)` 与 `.+?(?=:): \[(?<state>.)](?: \(\w*\))?` |
| 地下城 Buffs（Tab Footer） | `Dungeon Buffs`；有祝福逐行 `Blessing of <Type> <Roman>`（`Blessing of Power V`）；无则 `No Buffs active. Find them by exploring the Dungeon!` | 在 Tab Footer，不在玩家列表网格；SkyHanni `blessingPattern` |
| Active Effects（Footer） | `Active Effects: (<n>)`；`You have <n> active/non-god effects`；God Potion 显示 `You have a God Potion active! <timer>`（Catacombs 内暂停但通常仍显示） | 与普通地点 Tab Footer 共用 |
| 其他 Footer 区 | `Party (<n>)`；`Player Stats`；`Account Info`；`Skills: <Skill> <level>: <pct>%`；`Dungeons:`（Dungeon Hub 系统） | 全部为旧固定 Widget 标签 |

Dungeon Tab 视觉样例（文本结构，颜色略）：

```
The Catacombs - Floor VII
[319] Empa_ α (Mage XXXIV)
[280] Teammate (DEAD)

Dungeon Stats
 Opened Rooms: 25
 Completed Rooms: 25
 Secrets Found: 85.7%
 Crypts: 5
 Team Deaths: 0
 Puzzles: (3)
   Tic Tac Toe: [✔]
   Three Weirdos: [✔]
   Blaze: [✦]

...
Dungeon Buffs
 Blessing of Life XII
 Blessing of Power IX
 Blessing of Stone IV
 Blessing of Wisdom VI
 Blessing of Time V

Active Effects: (36)
 You have a God Potion active! 11h 42m
```

### 4.4 Scoreboard 标题 / 日期格式（汇总）

| 项 | 格式 | 颜色/说明 |
|---|---|---|
| 标题 | `SKYBLOCK`（动效高亮扫字） | `§e§l` 金色粗体；可静态化 |
| IRL 日期 | `MM/dd/yy`（`DateTimeFormatter.ofPattern("MM/dd/yy")`） | 灰色 `§7`，2 位月/日/年 |
| Lobby/Server Code | 如 `m123AB`（mini=`m…`，mega=`M…`；Dungeon 可 `m4F 830,-420`） | 深灰 `§8`，跟在日期后一格 |
| 行格式 | `§7{date} §8{serverCode}` + 可选房间坐标 | 不显示后端 `hub-1`/`dg-1` 名 |
| SkyBlock 日期 | `[Early |Late ]<Spring|Summer|Autumn|Winter> <day><st|nd|rd|th>` | 默认白色；可季节着色 |
| SkyBlock 时间 | `h:mmam/pm` + `☀/☽/⚡/☔` | 时间灰 `§7`；12h 制；符号带颜色（黄/蓝等） |
| 空行 | 单空格 `" "` 行 | 不发送纯空字符串（Minecraft 记分行需非空内容） |
| 排序 | 分数自上而下递减；最多 15 行 | 超出裁剪底部（保留 Footer 优先级最高） |

### 4.5 Minecraft Hearts 与 Health 同步规则（10–20 心阈值）

- 原版心数由 **最大 Health（MaxHP）** 决定，默认 10 心（1 行），随 MaxHP 增长最多到 **20 心（2 行 × 10）**；每颗心 = 2 原版生命点，每半颗心 = 1 点。
- 精确阈值（Wiki `Health#Trivia`；按最大 Health 判断，边界为 `<`）：

| 最大 Health 区间 | 显示心数 | 原版最大生命（点） |
|---|---:|---:|
| `< 125`（含 100 基础） | 10 | 20 |
| `125 ≤ HP < 165` | 11 | 22 |
| `165 ≤ HP < 230` | 12 | 24 |
| `230 ≤ HP < 300` | 13 | 26 |
| `300 ≤ HP < 400` | 14 | 28 |
| `400 ≤ HP < 500` | 15 | 30 |
| `500 ≤ HP < 650` | 16 | 32 |
| `650 ≤ HP < 800` | 17 | 34 |
| `800 ≤ HP < 1,000` | 18 | 36 |
| `1,000 ≤ HP < 1,250` | 19 | 38 |
| `≥ 1,250` | 20 | 40 |

- 换算：`vanillaMaxHealth = hearts × 2`；`vanillaHealth = (currentSkyBlockHP / maxSkyBlockHP) × vanillaMaxHealth`（限制在 `[0, vanillaMaxHealth]`，以原版半心/整心显示；实测按比例映射，客户端自动吸附到半心）。Action Bar 显示真实 SkyBlock 数字（四舍五入整数），而非原版点数。
- 吸收（Absorption）：单独显示为原版 **黄色 Absorption 心**，位于红色心之后/第二行；按比例映射 `min(maxAbsorptionHearts?, absorption / maxHP × vanillaMaxHealth)` 或每个黄心代表同比例生命；吸收先扣、不回复。**Absorption 不参与 MaxHP→心数阈值**（不增加红心数）。
- 受伤同步：所有 SkyBlock 伤害（含防御减伤后的最终伤害、True Damage 穿透 Defense、环境伤害）先改 SkyBlock currentHP，再按上式重算 vanilla health；不要反过来让原版伤害自行改血。
- 死亡：currentHP ≤ 0 → 原版血 0 → 死亡/幽灵流程；复活重置。
- Health 上限变化（换装/祝福/药水）：先 clamp 当前 HP 到新 MaxHP，再更新心数与比例血条（降上限时若只按比例，会把多余血一起缩掉；Hypixel 实际是 Max 上限变化时当前值 clamp 并保持比例显示，本仓库现有 `syncVanillaHealth(max)` 即先 `min(current, max)` 再映射，方向正确）。

---

## 5. 攻击距离 / Swing Range 与物品技能缩放公式

### 5.1 近战距离 / Swing Range

- 基础 **3 格**，硬上限 **15 格**；Swing Range 的数值就是可命中近战敌人的**距离（blocks）**。只作用于 Swords / Longswords 的近战命中；**不影响方块交互/挖掘距离**（不能隔 5 格挖方块/开箱）。
- 常见来源（Longswords 的 Swing Range 不被 Stars 放大）：

| 来源 | Swing Range 加成 |
|---|---:|
| Bone Reaver | +0.5 |
| Felthorn Reaper（普通 / Fragged） | +1 / +1.5 |
| Giant's Sword（Longsword） | +1 |
| Dark Claymore（Longsword） | +2（在 Catacombs 内配合 General's Medallion 约 +2.1） |
| Crimson Chestplate | 随 Dominus 层数与护甲阶级 +0.05–+1 |
| Berserk 职业（副本内） | 每级 +0.1，至多 +5；单人 Berserk 翻倍至 +10 |
| Giraffe Pet | +0.01–+1（Chimera V 可复制 +1.5；Hephaestus Relic 再 ×1.5） |
| Blaze Pet（Crimson Isle） | +0.1–+10%（乘区） |
| Manticore Claw | 复制当前宠物 Swing Range 的 10% |

- 理论堆叠（普通 9.15 / 副本 14.25 / 单人 Berserk 19.25）最终仍被 **15 上限**截断。
- 与 Ferocity 的区别：Ferocity 近战额外打击在 **>6 格**时完全不触发，即使 Swing Range 更高；Swing Range 放大你能够发起近战命中的距离，不放大 Ferocity 的 6 格触发窗口。
- 远程：弓/Shortbow 射程无限（按箭矢物理）；Mage Staff 远程固定 **10 格**内按公式、10 格外递减；物品技能射程见 5.2。

### 5.2 物品能力缩放精确表

通用公式（重复强调）：

```
AbilityFinal = floor( BaseAbilityDamage × CataBoost
                    × (1 + Intelligence/100 × AbilityScaling)
                    × (1 + BonusAbilityDamage/100)
                    × (1 + Additive/100) × ΠMultiplicative
                    × 100/(100 + TargetDefense) )
CataBoost = 1 + Catacombs 提供的 BaseAbilityDamage 加成%（副本内）
```

| 物品 | 技能 | Base Ability Damage | Ability Scaling | 法力 / 冷却 | 其他精确参数 |
|---|---|---:|---:|---|---|
| **Hyperion**（三卷轴合并 Wither Impact） | **Wither Impact** | **10,000** | **0.3** | 300 Mana；**0.15s**；另耗 **50 Vitality**（不足 50 时不激活护盾，但仍传送+爆炸） | 向前传送 10 格；落点 6 格半径 AOE；5s 内受伤 −10%，并获得 Absorption 盾 `(12 + 0.32×CatacombsLevel)×50`（Cata 24 最低 984，Cata 50 最高 1400）；F7 Boss 战禁止传送。Hyperion 本体：+260 Dmg、+150 Str、+350 Int、+30 Ferocity，对 Wither 怪 +50% 伤害，每 Catacombs 等级 +1 Damage/+2 Int |
| 同上：Implosion（单卷轴） | Implosion | 10,000 | 0.3 | 300 Mana；10s；无 Vitality | 6 格半径 AOE |
| 同上：Wither Shield（单卷轴） | Wither Shield | —（纯护盾） | — | 150 Mana；10s；50 Vitality | 5s 内受伤 −10%；Absorption 同公式；5s 后按未消耗盾量返还部分 Vitality |
| 同上：Shadow Warp（单卷轴） | Shadow Warp | 10,000（引爆） | 0.3 | 300 Mana；10s | 在前方 10 格生成空间扭曲吸引敌人，5s 内再次使用引爆 |
| **Giant's Sword**（Longsword） | **Giant's Slam** | **100,000** | **0.05** | 100 Mana；**30s** | 前方 5 格处、半径 8 格 AOE；受 Intelligence、Ability Damage 与附魔增伤影响（是法术伤害，非近战）；本体 +500 Damage、+1 Swing Range |
| **Spirit Sceptre**（普通 / Fragged） | **Guided Bat** | **2,000 / 2,250** | **0.2** | 200 Mana；无自定义冷却（受原版右键节奏/法力限制） | 追踪准星方向；命中实体/方块爆炸，**6 格半径**；普通 +180 Dmg +300 Int，Fragged +190 Dmg +330 Int；受 Bat Person Talisman 强化 |
| **Terminator**（Shortbow） | 普通射击 + **Salvation**（左键） | 无 Ability Damage；弓伤害走 Weapon Damage 公式 | — | Salvation：1 **Soulflow**；**0.25s** | +310 Dmg、+50 Str、+250% CD、+40 Attack Speed、Shot Cooldown 0.5s；每次射 **3 箭**（中间 1 支直射，两侧各偏转，水平瞄准时扩散最大，俯仰越接近竖直扩散越小）；可伤 Enderman；**总 Crit Chance ÷4**；每命中 3 次后左键放 Salvation：**32 格**光束、穿透最多 **5** 个敌人、**必定暴击**，可命中 Decoy/Thorn 但不伤害；Action Bar 指示 `T1`/`T2`/`T3!`；Archer Doubleshot 只作用于中间箭。左键最佳射速：AS 0–11 → 9 tick（2.22/s），12–40 → 7 tick（2.86/s），41–66 → 5 tick（4.0/s），67–100 → 4 tick（5.0/s）；右键短弓标准 0.5s（受 AS 表） |
| Bonzo's Staff（普通 / Fragged） | Showtime | 1,000 / 1,100 | 0.2 | 90 Mana；无自定义冷却 | 气球 4 个/s，命中方块/怪物爆炸，2 格半径；在爆炸内会被弹开（上约 1.7、后约 8 格）；Fragged +50 Int |
| Aspect of the Dragons | Dragon Rage | 12,000 | 0.1 | 100 Mana；**0 冷却** | 前方长 7.5 格、60° 扇形；强击退；对 Slayer、Mythological、Aquatic、Magmatic 无效；本体 +225 Dmg、+100 Str（满级 Ender Dragon Pet +50 Dmg/+30 Str） |
| Frozen Scythe | Ice Bolt | 1,000 | 0.3 | 50 Mana；无自定义冷却 | 直线冰弹；命中减速 5s；+80 Dmg |
| Yeti Sword（普通 / Fragged） | Terrain Toss | 15,000 / 17,000 | 0.3 | 250 Mana；**1s** | 抛地形块，最大射程 32 格；爆炸伤害随敌人与爆炸中心距离衰减（中心最高）；Fragged +10 Dmg、+15 Str、技能 +2,000 |
| Midas Staff（普通 / Fragged） | Molten Wave | **6,000–32,000**（普通，总 Base；最高价 100M：基础 6,000 + Greed 奖励 26,000）/ **6,000–40,000**（Fragged，500M：6,000 + 34,000） | 0.3 | 500 Mana；**1s** | 前方 14 格金块浪潮，被墙/地毯阻挡，命中的全部敌人吃满伤害，离玩家约 1 格内无法命中；Greed 的 bonus ability damage 随 Dark Auction 成交价线性增长；Golden Dragon Pet 可再 +10% |

补充：
- Hyperion 的 Wither Impact 是“3 个卷轴全打在同一把 Necron 剑”后的组合终极技能；若只打 1–2 个卷轴，分别使用各自技能，冷却 10s。三卷轴合一时冷却统一降为 0.15s。
- 技能基础伤害吃 Catacombs 的 BaseAbilityDamage 加成、Int、Bonus Ability Damage、加算/乘算增伤与目标 Defense；不要把它和武器面板 `+Damage` 直接相加（除非技能明确写“造成武器伤害”）。
- 所有技能消耗 Mana 时 Action Bar 临时显示 `-<cost> Mana (<技能名>)`（见 4.1）；法力不足则技能不释放、不进入冷却、不扣资源。

---

## 6. 对当前仓库实现的高优先级校对清单（只读发现，供实现 Agent 参考）

1. **战斗公式漏 `+5`**：`CombatCalculator.computeMeleeDamage` 用 `baseDamage` 当 `(5+WeaponDamage)`，需要把 `5 + Stats.DAMAGE` 作为武器乘区入口（或把基础 Damage 设为 5 + 武器值，注意空手为 5 而非 1）。
2. **法术公式缺 Intelligence × Scaling 与 Catacombs Base 加成**：`applyAbilityDamage` 仅 `base*(1+AD/100)`；应为 `base × (1 + Int/100 × scaling) × (1+AD/100)`，并接收技能 `scaling` 与 `BaseAbilityDamage` 参数。
3. **缺少攻击频率/额外打击**：Attack Speed 目前只是展示属性，实际近战未按无敌帧 tick 限速；Ferocity 未实现保底/概率多段；Swing Range 需要用于近战命中射线距离。
4. **治疗/资源逻辑仍是旧版**：`ActionBarManager.healthLoop` 每 30 tick（1.5s）回血且用 `Vitality/100` 乘算，是 2026-06 前旧机制；现行应 1s 基础间隔、脱战 ×2，Vitality 改为消耗池（每秒 +5% 最大、治疗物品扣固定值）、`heal` 不吃 Vitality；Healer 自疗/他人治疗再分 Mending。
5. **God Potion**：`GodPotion.BONUSES` 缺 Healing IX +45 HP/s、Mana VIII +8/s 的持续回血回蓝独立处理（当前在 `ActionBarManager` 硬编码了 +45*1.5 与 +8）、弓伤 +80%、经验 +40%、Pet Growth +10、Dodge/Agility 的闪避、Stun/Burning 等；God Potion 描述仍写死 “24 hours”，应为动态 `12 + 0.24×Alchemy`（含 Parrot ×1.2，上限 192h）；Private Island 暂停、Catacombs 暂停+禁用需与 `isGodPotionSuspended` 对齐。
6. **Dungeon Potion 数值**：`DungeonPotionItem` 的 Defense 需改为 I/II=5、III=10、IV/V=15、VI=20、VII=30（现 V=15、VI=15、VII=20 偏低）；Archery 现按 `level×12` 计算，应改为 I=12.5%、II=25%、III=50%（现 VII 仅 36%）；Strength/Crit/Speed/Regen 的现有映射与 2.2 表一致，可保留。
7. **祝福**：`DungeonInstance.Blessing` 只有 Life/Power/Stone/Wisdom 四类且每房随机 1 个、用 `applyEffect` 写死数值；需新增 Time（F4+ Quiz）、区分 Starred 怪/Secret/Puzzle/Bat/Wizard 来源与 Lv1–2/5 掉落、按 % 与固定值 + F3+ ×1.2 的公式重算、Tab Footer 输出 `Blessing of <Type> <Roman>`、无祝福文案；世界外观统一红色发光球，拾取聊天用 3.1 的 `DUNGEON BUFF!` 格式。
8. **Sidebar**：当前普通 Sidebar 把 IRL 日期后接后端名（`hub-1`）且无 SkyBlock 日期/时间/Objective 顺序、Footer 用 `mc.hypixel.fun`；精确形态应为 4.2（日期 `MM/dd/yy` + lobby code、SkyBlock 日期/时间+天气、地点、Purse/Bits、Objective、空行 `" "`、`www.hypixel.net`）。Dungeon Sidebar 当前 `Keys: ● n ● n`、`Cleared: 50% (2)` 把括号写成房间数且缺少 `(score)` 实时分；应为 `Keys: ■ ✗ ■ 1x` 与 `Cleared: <pct>% (<score>)`，补空行/队伍 `/Solo` 行/顺序。
9. **Tablist**：当前 `buildWidgetHeader/Footer` 是自造的 Info/Profile/Stats/Dungeon Stats 拼装，非 Hypixel 新 Widgets 系统，也非 Dungeon Legacy 80 行网格；普通地点至少对齐 4.3 的 Widget 标题/行标签（Info/Profile/Stats:/Skills:/Slayer:/Pet:/Bestiary:/Dungeon 等），Dungeon 内按 4.3 的 legacy 行（Dungeon Stats、Opened/Completed Rooms、Secrets Found %、Crypts、Team Deaths、Puzzles 列表、Tab Footer 的 Dungeon Buffs + God Potion 行）输出并固定索引。
10. **Hearts 已对齐**：`SkyblockPlayer.heartsForMaxHealth` 的 10–20 心阈值与 Wiki 一致，无需改数值；确保吸收按比例映射且不参与红心阈值。
11. **Swing Range / 技能**：`Stats.SWING_RANGE` 基础 3、cap 15 正确；物品类中 Giant's Sword 需 +1 Swing Range 与 100k/0.05/100 Mana/30s 的 Giant's Slam，Hyperion Wither Impact 需 10k/0.3/6 半径/10 格传送/300 Mana/50 Vitality/0.15s 与吸收盾公式，Terminator 需 CritChance÷4 + 3 箭 + Salvation，Spirit Sceptre 为 2000/0.2/200 Mana/6 半径（Fragged 2250）。

---

## 7. 参考来源（均为只读调研）

- 社区 Wiki（`hypixelskyblock.minecraft.wiki`，2026-12 快照）：`Stats`、`Combat_Stats`、`Damage_Calculation`、`Defense`、`True_Defense`、`Health`、`Health_Regen`、`Healing`、`Vitality`、`Mending`、`Mana`、`Intelligence`、`Crit_Chance`、`Crit_Damage`、`Strength`、`Ferocity`、`Attack_Speed`、`Swing_Range`、`Speed`、`Magic_Find`、`Pet_Luck`、`Pet_Growth`、`Sea_Creature_Chance`、`Dungeon_Blessing`、`Dungeon_Score`、`Catacombs`、`Dungeon_Potion`、`Potions`、`God_Potion_Effect`、`God_Potion`、`Classes`、`Archer`、`Berserk`、`Mage`、`Healer`、`Tank`、`Dungeon_Orb`、`Player`、`Mana`、`Dungeon_Secrets`、`Wither_Scrolls`、`Hyperion`、`Giant%27s_Sword`、`Spirit_Sceptre`、`Terminator`、`Bonzo%27s_Staff`、`Aspect_of_the_Dragons`、`Frozen_Scythe`、`Yeti_Sword`、`Midas_Staff`。
- 旧官方 Wiki（`wiki.hypixel.net`，存档/历史参考）：`Tablist_Widgets`、`Dungeon_Chests`、`Blessings`、`Player`。
- 变更记录：`Changelog/2026/June_10`、`Changelog/2026/July_22/Main`、`Changelog/2026/July_8`、`Changelog/2026/December_8`；2024-03-12 `Tablist Widgets` 补丁说明；2024-02-06 `0.19.11` God Potion 补丁。
- 开源客户端解析器（对照线上原始格式）：
  - SkyHanni：`ScoreboardPattern.kt`、`DungeonApi.kt`、`DungeonChatFilter.kt`、`TabWidget.kt`、`SkyHanni-REPO/constants/regexesModern.json`。
  - Skyblocker：`DungeonScore.java`、`DungeonServerWidget.java`、`PlayerListManager.java`。
  - CustomScoreboard：`LobbyElement.kt`、`DateElement.kt`、`IslandElement.kt`、`PurseElement.kt`、`BitsElement.kt`、`ObjectiveElement.kt`。
- 说明：线上 UI 文案偶有小版本改动（尤其事件/结算聊天行），本文件对可正则验证的稳定部分给出精确文本，对仅存于截图/版本差异的纯装饰（标题扫光帧、Widget 分栏顺序）给出可复现简版。
