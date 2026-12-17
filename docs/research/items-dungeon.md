# Hypixel SkyBlock 地牢物品 / 装备 / 附魔 / 掉落精确数据

> Research Agent R2 产出；只读调研，仅写本文件。
> 基准快照：**SkyBlock 0.28（2026-12-17）**，官方 Wiki `hypixelskyblock.minecraft.wiki` 当前页 + 本地 Hypixel items API 缓存（`hypixel_items_v3`）+ `HypixelRecreation/configuration/skyblock/items` + 当前仓库代码。
> 标注约定：**[API]** = Hypixel 公共 items dump / 本地 SQLite `justenoughhypixel.db` 精确字段；**[WIKI]** = 官方 Wiki 当前版本；**[旧页]** = 旧版数值，勿直接抄。
> **Stats 口径**：表中为无星级、无 Catacombs 缩放、无重铸、无附魔、无宝石、无 HPB 的干净基础值。地牢内实际值随 Catacombs 等级、星级、职业、地牢化放大；**不要拿 API 的 `stats` 代替随机地牢装备基础值**（API 对大量随机装备返回 `{}`）。

---

## 0. 给 coder 的速查结论（先看）

1. **ID 不等于显示名**：`BAT_WAND`=Spirit Sceptre，`EARTH_SHARD`=Earthen Blade（旧名 Earth Shard），`CONJURING_SWORD`=Conjuring，`CRYPT_DREADLORD_SWORD`=Dreadlord Sword，`CRYPT_BOW`=Soulstealer Bow，`MACHINE_GUN_BOW`=Machine Gun Shortbow，`STONE_BLADE`=Adaptive Blade，`THORNS_BOOTS`=Spirit Boots，`NECRON_BLADE`=Necron's Blade (Unrefined)。
2. **Wither 四套的真实 ID 前缀**：Necron=`POWER_WITHER_*`，Storm=`WISE_WITHER_*`，Goldor=`TANK_WITHER_*`，Maxor=`SPEED_WITHER_*`；不是 `NECRON_HELMET` 等（当前 `ItemRegistry` 已有部分别名）。
3. **Giant's Sword 真实 ID 是 `GIANTS_SWORD`**（带 S），当前 `ItemRegistry.resolveAlias` 已把 `GIANT_SWORD` 映射过去。
4. **Boss 装备几乎都从结算宝箱/Collection 出，不是 Boss 实体直接掉**；小怪装备掉率在 0.27.3 统一为 **2.5%/件**，Essence 掉率 10%（少数 100%/2.5%）。
5. **Precise 不是附魔**，是 Bow 重铸 `Optical Lens` 给的 `Precise` 重铸（爆头 +10% 伤害）；`Power` 才是附魔。
6. **0.27.3 起，Magic Find 作用于所有掉落**（含 >5% 掉落），按 Fortune 方式计算，超过 100% 的部分给额外掉落判定；怪物表概率均为无 MF 基础值。
7. **当前代码冲突点**：`DungeonMob.DISPLAY_NAME_OVERRIDES` 写 `BONZO_MASK → "Bonzo Mask"`，官方名为 **`Bonzo's Mask`**；`ItemRegistry` 目前对 `BAT_WAND`、`THORNS_BOOTS`、`STONE_BLADE` 等未做显示名兜底，需定义类或 override。

---

## 1. 地牢武器精确数据

### 1.1 主表（基础 Stats 全部来自 [API]；技能/来源补 [WIKI]）

| Item ID | 名称 | 稀有度 / 类型 | 基础 Stats | 能力 / 被动（精确数值） | 获取来源 |
|---|---|---|---|---|---|
| `DARK_CLAYMORE` | Dark Claymore | LEGENDARY / LONGSWORD | Damage **500**, Strength **100**, Crit Damage **100%**, Swing Range **+2** | 无主动技能；Longsword 挥击范围 +2（全游戏最高） | M7 Bedrock 宝箱，总价 150,000,000；Weight 10, Quality 360；无加成 0.072%（1/1389.2），S+ 满加成 0.1181%（1/846.6）；Raffle of the Century MEDIUM 奖励。M7 完成解锁。 |
| `TERMINATOR` | Terminator | LEGENDARY / BOW (Shortbow) | Damage **310**, Strength **50**, Crit Damage **250%**, Attack Speed **40%** | Shortbow 瞬发，Shot Cooldown **0.5s**；每次射 **3 箭**（1 主箭 + 2 偏角箭），可击中 Enderman；**Crit Chance ÷ 4**。Ability **Salvation**（LEFT CLICK）：命中 3 次后可用，射穿透最多 5 个敌人的光束，**必定暴击**；Soulflow Cost **1**，Cooldown **0.25s**；有效时 action bar 显示 T1/T2/T3!。攻速射速档：0–11→2.22 发/s，12–40→2.86，41–66→4.00，67–100→5.00。 | 合成（Enderman Slayer VII）：1 Judgement Core + 3 Null Blade + 4 Braided Griffin Feather + 8 Tessellated Ender Pearl + 128 Tarantula Silk；可 Dragon Essence 地牢化，地牢内需 Catacombs 27。 |
| `HYPERION` | Hyperion | LEGENDARY / SWORD | Damage **260**, Strength **150**, Ferocity **30**, Intelligence **350** | 对 **Wither** 类怪 +50% 伤害；每 Catacombs 等级 +1 Damage、+2 Intelligence；右键使用当前职业能力；可打 Wither Scrolls。 | F7 合成：8 L.A.S.R.'s Eye + 任一 Necron's Blade 变体；F7 完成。 |
| `VALKYRIE` | Valkyrie | LEGENDARY / SWORD | Damage **270**, Strength **145**, Ferocity **60**, Intelligence **60** | 同 Wither Blade 通用被动（+50% 对 Wither、每 Cata 级 +1 Dmg/+2 Int、右键职业能力、可打卷轴）。 | F7 合成：8 Diamante's Handle + 任一 Necron's Blade 变体。 |
| `ASTRAEA` | Astraea | LEGENDARY / SWORD | Damage **270**, Strength **150**, Ferocity **30**, Defense **250**, True Defense **20**, Intelligence **50** | 同 Wither Blade 通用被动。 | F7 合成：8 Jolly Pink Rock + 任一 Necron's Blade 变体。 |
| `SCYLLA` | Scylla | LEGENDARY / SWORD | Damage **270**, Strength **150**, Crit Damage **35%**, Crit Chance **12%**, Ferocity **30**, Intelligence **50** | 同 Wither Blade 通用被动。 | F7 合成：8 Bigfoot's Bola + 任一 Necron's Blade 变体。 |
| `NECRON_BLADE` | Necron's Blade (Unrefined) | LEGENDARY / SWORD | Damage **260**, Strength **110**, Ferocity **30**, Intelligence **50** | 未精炼 Wither Blade，可合成四变体；同上被动。 | F7 Bedrock/合成链；地牢要求 Catacombs 24。 |
| `GIANTS_SWORD` | Giant's Sword | LEGENDARY / LONGSWORD | Damage **500**, Swing Range **+1** | Ability **Giant's Slam**（RIGHT CLICK）：向面前 5 格处 8 格半径砸下，造成 **100,000** 基础伤害；Mana **100**，Cooldown **30s**，Intelligence Scaling **0.05**；吃 Int、Ability Damage 与附魔。 | F6 Bedrock：总价 25,000,000，Q340/W5；无加成 **0.1875%**，S+ 满加成 **0.3099%**。M6 Bedrock：Q340/W6；0.2216% → 0.4007%。F6 完成。 |
| `LIVID_DAGGER` | Livid Dagger | LEGENDARY / SWORD | Damage **210**, Strength **60**, Crit Chance **100%**, Crit Damage **50%**, Attack Speed **50%** | 被动：从目标**背后**暴击时暴击伤害 **+100%**。Ability **Throw**（RIGHT CLICK）：向前掷出匕首，路径伤害；Mana **150**，Cooldown **5s**。 | F5 Obsidian（0.2959% 无加成，总价 7,000,000） / Bedrock（1.0526% 无加成，1.7223% S+ 满加成，总价 7,000,000）；Livid Collection III（击杀 Livid 150 次）一次性领取。 |
| `SHADOW_FURY` | Shadow Fury | LEGENDARY / SWORD | Damage **300**, Strength **130**, Crit Damage **30%**, Speed **+30** | Ability **Shadow Fury**（RIGHT CLICK）：快速传送到 12 格内最多 **5** 个敌人背后并定身，可接攻击；Cooldown **15s**，无 Mana。 | F5 Bedrock：总价 15,000,000，Q370/W1；无加成 **0.2632%**，S+ 满加成 **0.2632%**（当前 cap 下相同）。F5 完成。 |
| `STARRED_SHADOW_FURY` | ⚚ Shadow Fury | LEGENDARY / SWORD | Damage **310**, Strength **160**, Crit Damage **60%**, Speed **+40** | 同 Shadow Fury；额外 1 个 Combat 宝石槽。 | 原版 Shadow Fury + 8 Livid Fragment。 |
| `BAT_WAND` | Spirit Sceptre | LEGENDARY / SWORD | Damage **180**, Intelligence **300**, (Ability Dmg **2000**) | Ability **Guided Bat**（RIGHT CLICK）：发射制导灵蝠，碰撞爆炸，半径 **6**，基础伤害 **2,000**；Mana **200**，Intelligence Scaling **0.2**，无冷却；受 Bat Person 系列加成。 | 合成：3 Spirit Wing + 6 Enchanted Lapis Lazuli Block；F4 完成。 |
| `STARRED_BAT_WAND` | ⚚ Spirit Sceptre | LEGENDARY / SWORD | Damage **190**, Intelligence **330**, (Ability Dmg **2250**) | Guided Bat 伤害 → **2,250**，其余同原版；额外 Sapphire 槽。 | 原版 Spirit Sceptre + 8 Thorn Fragment。 |
| `LAST_BREATH` | Last Breath | LEGENDARY / BOW | Damage **200**, Strength **180**, Crit Damage **50%** | 被动：命中使目标 **Defense 降低其最大 Defense 的 10%**，最多叠 **5** 层（至 -50%）。 | F5 Bedrock：总价 7,000,000，Q350/W1；0.2632% 无加成 → 0.4004% S+ 满加成；Livid Collection V（500 杀）一次性。 |
| `STARRED_LAST_BREATH` | ⚚ Last Breath | LEGENDARY / BOW | Damage **210**, Strength **190**, Crit Damage **50%** | 同被动。 | 原版 + 8 Livid Fragment。 |
| `FEL_SWORD` | Fel Sword | EPIC / SWORD | Damage **190**, Strength **135**（API `stats={}`，取 Wiki 当前值） | 每用此剑 **100** 击杀 +1 Weapon Damage，最多 +100（10,000 杀）；Healer 地牢加成：Healing Circle 治疗 +10%，Wish 冷却 **-10s**。 | 合成：32 Fel Pearl + 1 Stick；Catacombs 20。 |
| `FLOWER_OF_TRUTH` | Flower of Truth | LEGENDARY / SWORD | Damage **160**, Strength **300** | Ability **Heat-Seeking Rose**（RIGHT CLICK）：射玫瑰，最多飞 20 格，5 格后自动追踪 10 格内敌人；可弹射至多 **3** 个目标（首弹 2×、末弹 3×）；消耗 **100 Health**，Cooldown **1s**；无 Int/Ability Damage 缩放，走近战公式（吃 Str/CD，不吃 Sharpness/Ferocity 等）。 | 合成：9 Ancient Rose；F6 完成。 |
| `BONZO_STAFF` | Bonzo's Staff | RARE / SWORD | Damage **160**, Intelligence **250**, (Ability Dmg **1000**) | Ability **Showtime**（RIGHT CLICK）：每秒 4 个气球，撞击爆炸半径 **2**，基础伤害 **1,000**；Mana **90**，Intelligence Scaling **0.2**，无冷却；自身被炸飞约 1.7 格高/8 格后。 | F1 Emerald（总价 2,100,000，Q240/W1：0.6993% 无→0.7042% S+ 满）或 Obsidian（总价 2,250,000：0.9524%→1.8525%）；Bonzo IV（150 杀）一次性。 |
| `STARRED_BONZO_STAFF` | ⚚ Bonzo's Staff | RARE / SWORD | Damage **160**, Intelligence **300**, (Ability Dmg **1100**) | Showtime 伤害 → **1,100**；额外 Sapphire 槽。 | 原版 + 8 Bonzo Fragment。 |
| `STONE_BLADE` | Adaptive Blade | EPIC / SWORD | Damage **170** | 地牢内按职业自适应：Berserk +10 Dmg/+75 Str/+10 Spd；Healer +10 Mending 且 10 格内/tether 玩家获得你 Life Steal/Drain/Vampirism 治疗的 33%；Mage +100 Int/+10 Dmg 且近战回蓝 +25%；Tank +100 Def/+5 Vitality/+5 True Def；Archer 近战命中使目标 5s 内受你箭伤 +10%；右键职业能力。 | F2 Emerald（总价 1,200,000，Q250/W1：0.8929%→0.9009%）/ Obsidian（总价 1,500,000，Q250/W2：3.2258%→5.8321%）；Scarf IV（150 杀）一次性。 |
| `STARRED_STONE_BLADE` | ⚚ Adaptive Blade | EPIC / SWORD | Damage **190** | 同 Adaptive Blade 职业效果；Defensive 宝石槽变 Combat。 | 原版 + 8 Scarf Fragment。 |
| `SPIRIT_SWORD` | Spirit Sword | EPIC / SWORD | Damage **210**, Strength **50** | 被动：每缺失 1% Health，对 **Undead** 怪伤害 +2%。地牢内 spirit 状态技能 **Spirit Bomb**：发射灵体，命中 **8,000** 伤害，Cooldown **10s**。 | F4 Obsidian：总价 3,000,000，Q260/W1；1.2195% 无加成 → 2.2066% S+ 满。F4 完成。 |
| `NECROMANCER_SWORD` | Necromancer Sword | LEGENDARY / SWORD | Damage **250**, Strength **125**, Defense **125** | Ability **Raise Souls**（RIGHT CLICK）：击杀怪掉魂，点击吸收并召唤；Mana 消耗按召唤怪强度；Cooldown **1s**；**Max Souls 2**；Shift+右键查看/移除灵魂；召唤物死亡则灵魂消失。 | F6 Obsidian（总价 10,000,000，Q285/W2：0.4474%→0.8282%）/ Bedrock（总价 10,000,000，Q285/W20：1.2471%→1.4134%）；Sadan VI（750 杀）一次性。 |
| `CRYPT_DREADLORD_SWORD` | Dreadlord Sword | RARE / SWORD | 随机地牢缩放。F1：Damage **52**, Strength **23**, Intelligence **85**（WIKI 概览区间 F1–F10：Dmg 52→100, Str 23→45 [F6/7 概览另记 50→75], Int 85→180；50% 魔法抗性无关） | Ability **Dreadlord**（RIGHT CLICK）：射 Wither Skull，碰撞 3 格范围爆炸，基础 **500** 伤害；Mana **40**，Intelligence Scaling **0.3**，无冷却。 | 小怪 **Crypt Dreadlord** 2.5% + Undead Essence 10%；Catacombs 3。 |
| `CONJURING_SWORD` | Conjuring | RARE / SWORD | 随机地牢缩放。F1：Damage **68**, Strength **36**, Intelligence **85**；F10：130/70/180（WIKI 统计表） | 被动（Mage）：手持时 **Guided Sheep** 冷却 **-5s**，且不会随机生成 Guided Sheep；右键职业能力。非 Mage 不触发。 | 小怪 **Withermancer** 2.5% + Wither Essence 10%；Catacombs 13。 |
| `SILENT_DEATH` | Silent Death | EPIC / SWORD | 随机地牢缩放。F3：Damage **100**, Strength **37**, Crit Chance **1%**, Crit Damage **11%**；F10：180/67/2%/20%（概览写 85→180 Dmg, 31→67 Str, 9→20% CD, 1→2% CC） | Ability **Shadowstep**（RIGHT CLICK）：传送至准星敌人背后，最远 **20** 格，获得 **+25 Strength 10s**；Cooldown **60s**，无 Mana；**任意武器击杀重置冷却**。 | 小怪 **Shadow Assassin** 2.5%；**Wither Essence 1× 100%**（见 §4 冲突注）；Catacombs 20。 |
| `CRYPT_BOW` | Soulstealer Bow | RARE / BOW | 随机地牢缩放，**0 Damage**。F1：Strength **50**, Intelligence **157**；F10：Str 仍 50, Int **333**（概览写 50-75 Str / 157-389 Int） | 被动：箭替换为直线飞行、无重力的 Wither Skull；Piercing/Punch/Flame 无效。 | 小怪 **Crypt Souleater** 2.5% + Undead Essence 10%；Catacombs 5。 |
| `MACHINE_GUN_BOW` | Machine Gun Shortbow | RARE / BOW (Shortbow) | 随机地牢缩放。F1：Damage **75**, Strength **21**, Crit Damage **12%**；F10：159/44/26% | Shortbow 瞬发。Ability **Rapid Fire**（LEFT CLICK）：持续 **8s**、每秒 **5 箭**，每箭造成正常 **70%** 伤害；Cooldown **100s**；地牢外也可用。 | 小怪 **Scared Skeleton** 2.5% + Undead Essence 10%；Catacombs 2。 |
| `SNIPER_BOW` | Sniper Bow | EPIC / BOW | 随机地牢缩放。F1：Damage **94**, Crit Damage **1%**；F10：200/10% | 被动：箭初速更快、射程更远、重力影响更小。 | 小怪 **Sniper** 2.5%；Catacombs 10。 |
| `EARTH_SHARD` | Earthen Blade（旧称 Earth Shard） | RARE / SWORD | 随机地牢缩放。WIKI 缩放表 F4：Damage **115**, Defense **80** → F10：137/96（同页 Usage 又写 105 Dmg/73 Def，版本数据不一致，优先取 F4–F10 表） | 地牢内自动适应，可右键使用职业能力；**Seismic Wave 冷却 -2s**。 | 小怪 **Super Tank Zombie** 2.5% + Undead Essence 10%；Catacombs 19。 |
| `ZOMBIE_COMMANDER_WHIP` | Zombie Commander Whip | LEGENDARY / SWORD（材质 FISHING_ROD） | Damage **65**, Strength **5**（WIKI 缩放写 Str 6，API 为 5；取 5） | Ability **Commander Whip** 被动：地牢内用此武器每击杀 **1 个 Zombie** 获得 **+1 Strength**。可像鱼竿抛竿，对命中所有敌人造成标准近战伤害。 | 小怪 **Zombie Commander** 2.5% + Undead Essence 10%；Catacombs 18。 |

### 1.2 Wither Scrolls（贴在 Necron's Blade 四变体上）

| 卷轴 Item ID | 名称 / 稀有度 | 效果（[WIKI]） |
|---|---|---|
| `IMPLOSION_SCROLL` | Implosion / EPIC | 对半径 **6** 格内所有怪造成 **10,000** 基础伤害；Mana **300**，Cooldown **10s**，Int Scaling **0.3**。 |
| `WITHER_SHIELD_SCROLL` | Wither Shield / EPIC | 5s 内减伤 **10%**，并获得吸收盾；Vitality Cost **50**，Mana **150**，Cooldown **10s**。吸收 = `(12 + CatacombsLevel × 0.32) × 50`（Cata 24→984，Cata 50→1,400；每级 +16）；5s 后按未消耗部分返还 Vitality；Vitality<50 时不触发护盾。 |
| `SHADOW_WARP_SCROLL` | Shadow Warp / EPIC | 在身前 **10** 格生成空间扭曲并吸附周围敌人；**5s 内再次使用**引爆，对范围内所有怪造成 **10,000** 基础伤害；Mana **300**，Cooldown **10s**，Int Scaling **0.3**。 |
| 三者全贴 | **Wither Impact** | 传送到前方 10 格并对半径 6 格造成 **10,000** 伤害；减伤 10% + 5s 吸收盾；Mana **300**，Vitality Cost **50**，Cooldown **0.15s**（3 tick），Int Scaling **0.3**。F7 Boss 战中传送禁用。 |

卷轴来源：仅 **F7 Bedrock 宝箱**（详见 §5）：  
- 普通 F7 Bedrock：Helmet 等低阶外，三卷轴各 Weight 20/Q350，总价 50,000,000；**0.1423%（无加成）→ 0.2041%（S+ 满加成）**。  
- M7 Bedrock：三卷轴各 Weight 25/Q380，总价 50,000,000；**0.18%（无加成）→ 0.2781%（S+ 满加成）**。

---

## 2. 地牢盔甲套装

> 每套先列“全套总计 + 套装效果”，再列逐件 Stats（顺序：`HP / Def / Str / CD / CC / Int / Spd`）。套装效果均来自 [WIKI]，单件基础值来自 [API]（API 为空者取 Wiki 并标 [WIKI]）。

### 2.1 Shadow Assassin Armor（F5）

- ID：`SHADOW_ASSASSIN_HELMET/CHESTPLATE/LEGGINGS/BOOTS`；普通 **EPIC**，用 **8 Livid Fragment** 逐件升级为 `STARRED_SHADOW_ASSASSIN_*`，变 **LEGENDARY**。
- 全套总计：**+735 HP, +330 Def, +100 Str, +100% CD, +28 Spd**；Fragged：**+775 HP, +330 Def, +120 Str, +100% CD, +32 Spd**。
- 全套效果 **Shadow Assassin**：地牢内每击杀 1 个怪 +1 Strength，持续整次 run，每次 run 重置（脱下/换掉胸甲会失去 4 件套效果，但仍保留已积累加成——WIKI 说明）。
- 单件传送效果（各 3s 冷却；多个传送来源：Ender Pearl、Silent Pearl、AOTE/AOTV、Etherwarp、Sinseeker、Silent Death、Shadow Fury、Shadow Warp）：
  - 头盔 **Pursuit**：隐身并获得 **+20 Speed 10s**。
  - 胸甲 **Sinew**：获得 **+10 Strength 10s**。
  - 护腿 **Salubrious**：恢复 **15 HP**（2026-06 改版；旧版为 1% 最大生命，勿抄旧值）。
  - 靴子 **Fluxation**：恢复 **+10 Mana**。

| 部位 / ID | EPIC 基础 Stats | Fragged（LEGENDARY）Stats |
|---|---|---|
| Helmet `SHADOW_ASSASSIN_HELMET` | 160 HP, 70 Def, 25 Str, 25 CD, 7 Spd | +10 HP, +5 Str, +1 Spd |
| Chestplate `SHADOW_ASSASSIN_CHESTPLATE` | 240 HP, 110 Def, 25 Str, 25 CD, 7 Spd | +10 HP, +5 Str, +1 Spd |
| Leggings `SHADOW_ASSASSIN_LEGGINGS` | 210 HP, 95 Def, 25 Str, 25 CD, 7 Spd | +10 HP, +5 Str, +1 Spd |
| Boots `SHADOW_ASSASSIN_BOOTS` | 125 HP, 55 Def, 25 Str, 25 CD, 7 Spd | +10 HP, +5 Str, +1 Spd |

- 来源：F5 宝箱（§5）；Chestplate 另可由 **Livid VI（击杀 750 次）** 一次性领取；对应装备页/宝箱另有 8 Livid Fragment 升级。

### 2.2 Adaptive Armor（F3）

- ID：`ADAPTIVE_HELMET/CHESTPLATE/LEGGINGS/BOOTS`，**EPIC**；Fragged：`STARRED_ADAPTIVE_*`（仍 EPIC）。
- 全套总计：**+515 HP, +245 Def, +60 Str, +60 Int**；Fragged：**+555 HP, +285 Def, +60 Str, +60 Int**。
- 套装 **Efficient training**：每 **5 级 Catacombs**，此盔甲件获得 **+2% Stats**（逐件按自身计）。
- 地牢内逐件职业加成：Berserk **+20 Str**；Healer **+5 Mending, +40 HP**；Mage **+50 Int**；Tank **+30 Def**，且 10s 内被同一怪连续命中时每穿一件 Adaptive 减免 **5%** 伤害；Archer **+5% CC, +15% CD**。
- 来源：F3 宝箱；Professor II（50 杀）→ Adaptive Leggings，Professor IV（150 杀）→ Adaptive Chestplate；8 Scarf Fragment 升级。

| 部位 / ID | 基础 Stats（HP/Def/Str/Int） | Fragged 增量 |
|---|---|---|
| Helmet `ADAPTIVE_HELMET` | 110 / 50 / 15 / 15 | +10 HP, +10 Def |
| Chestplate `ADAPTIVE_CHESTPLATE` | 170 / 85 / 15 / 15 | +10 HP, +10 Def |
| Leggings `ADAPTIVE_LEGGINGS` | 145 / 65 / 15 / 15 | +10 HP, +10 Def |
| Boots `ADAPTIVE_BOOTS` | 90 / 45 / 15 / 15 | +10 HP, +10 Def |

### 2.3 Wither 系四套 + Wither Armor（F7）

**通用全套效果 Witherborn（四套 + Wither Armor 均 4 件套）**：每 **30s** 生成 1 只 Wither 仆从（上限 1），自动飞向附近敌人并爆炸。  
**通用单件减伤**：穿戴的每件 Wither 系盔甲使受到 Wither 伤害 **-10%**（4 件 = -40%；WIKI 四套页一致，Dungeon_Sets 同为每件 10%）。  
**额外**：Maxor 每件使箭伤 **+5%**（4 件 +20%）。  
**来源**：F7 宝箱出 `WITHER_*` 底材或对应 Boss 素材；用 8 个 Boss 素材 + 任一 Wither 底材（或任一已转换变体）合成；F7 完成解锁。M7 产出的 Wither 盔甲/Handle 小概率带 **Shiny** 前缀（仅外观 + 附魔光效）。

#### A. Necron's Armor（输出）

ID：`POWER_WITHER_HELMET/CHESTPLATE/LEGGINGS/BOOTS`，**LEGENDARY**。全套：**+815 HP, +450 Def, +160 Str, +120% CD, +60 Int**。合成素材：**Diamante's Handle ×8/件**。

| 部位 | HP | Def | Str | CD | Int |
|---|---|---|---|---|---|
| `POWER_WITHER_HELMET` | 180 | 100 | 40 | 30% | 30 |
| `POWER_WITHER_CHESTPLATE` | 260 | 140 | 40 | 30% | 10 |
| `POWER_WITHER_LEGGINGS` | 230 | 125 | 40 | 30% | 10 |
| `POWER_WITHER_BOOTS` | 145 | 85 | 40 | 30% | 10 |

#### B. Storm's Armor（法师）

ID：`WISE_WITHER_HELMET/CHESTPLATE/LEGGINGS/BOOTS`，**LEGENDARY**。全套：**+815 HP, +370 Def, +1150 Int**。合成素材：**L.A.S.R.'s Eye ×8/件**。

| 部位 | HP | Def | Int |
|---|---|---|---|
| `WISE_WITHER_HELMET` | 180 | 80 | 400 |
| `WISE_WITHER_CHESTPLATE` | 260 | 120 | 250 |
| `WISE_WITHER_LEGGINGS` | 230 | 105 | 250 |
| `WISE_WITHER_BOOTS` | 145 | 65 | 250 |

#### C. Goldor's Armor（坦克/治疗）

ID：`TANK_WITHER_HELMET/CHESTPLATE/LEGGINGS/BOOTS`，**LEGENDARY**。全套：**+970 HP, +860 Def, +90 Int**（API 逐件求和；`Armor/Dungeon_Sets` 旧汇总写 935/895，**以逐件 API 为准**）。合成素材：**Jolly Pink Rock ×8/件**。

| 部位 | HP | Def | Int |
|---|---|---|---|
| `TANK_WITHER_HELMET` | 210 | 180 | 30 |
| `TANK_WITHER_CHESTPLATE` | 310 | 275 | 20 |
| `TANK_WITHER_LEGGINGS` | 260 | 240 | 20 |
| `TANK_WITHER_BOOTS` | 190 | 165 | 20 |

#### D. Maxor's Armor（速度/弓）

ID：`SPEED_WITHER_HELMET/CHESTPLATE/LEGGINGS/BOOTS`，**LEGENDARY**。全套：**+815 HP, +370 Def, +120% Spd, +180% CD, +45 Int**；每件箭伤 +5%。合成素材：**Bigfoot's Bola ×8/件**。

| 部位 | HP | Def | Spd | CD | Int |
|---|---|---|---|---|---|
| `SPEED_WITHER_HELMET` | 180 | 80 | 30% | 45% | 15 |
| `SPEED_WITHER_CHESTPLATE` | 260 | 120 | 30% | 45% | 10 |
| `SPEED_WITHER_LEGGINGS` | 230 | 105 | 30% | 45% | 10 |
| `SPEED_WITHER_BOOTS` | 145 | 65 | 30% | 45% | 10 |

#### E. Wither Armor 底材（合成四套的中间件）

ID：`WITHER_HELMET/CHESTPLATE/LEGGINGS/BOOTS`，**LEGENDARY**。全套：**+930 HP, +720 Def, +60 Int**；Witherborn；每件 Wither 减伤 10%。来源：F7 宝箱。

| 部位 | HP | Def | Int |
|---|---|---|---|
| `WITHER_HELMET` | 200 | 100 | 30 |
| `WITHER_CHESTPLATE` | 300 | 250 | 10 |
| `WITHER_LEGGINGS` | 250 | 220 | 10 |
| `WITHER_BOOTS` | 180 | 150 | 10 |

### 2.4 Necromancer Lord Armor（F6，补充）

ID：`NECROMANCER_LORD_HELMET/CHESTPLATE/LEGGINGS/BOOTS`，**LEGENDARY**。全套：**+930 HP, +780 Def, +45 Int**。全套 **Soul Whisper**：Necromancer 召唤物伤害 **+20%**，且 Necromancer 武器可额外储存/召唤 **+1** 灵魂。来源：F6 宝箱；Sadan V（500 杀）一次性给 Chestplate。

| 部位 | HP | Def | Int |
|---|---|---|---|
| `NECROMANCER_LORD_HELMET` | 200 | 160 | 15 |
| `NECROMANCER_LORD_CHESTPLATE` | 300 | 250 | 10 |
| `NECROMANCER_LORD_LEGGINGS` | 250 | 220 | 10 |
| `NECROMANCER_LORD_BOOTS` | 180 | 150 | 10 |

### 2.5 独立地牢头盔 / 靴子

| 物品 / Item ID | 稀有度 / 部位 | 基础 Stats | 能力 / 被动 | 获取 |
|---|---|---|---|---|
| Bonzo's Mask `BONZO_MASK` | RARE / HELMET | 100 HP, 100 Def, 100 Int | **Clownin' Around**：在 Catacombs 内受到致命伤时免死，改为伤害免疫 + **+20 Str 3s** + 回满血；只在地牢生效。Cooldown **360s**（Cata 0），每 Catacombs 级 **-3.6s**，Cata 50 时 **180s**；Strength 加成随 Cata 等级提高（Wiki 未列公式）。 | F1 宝箱（Diamond 0.5714%→0.5747%；Emerald 1.4085%→2.4051%；Obsidian 4.3757%→6.4354%）；Bonzo II（50 杀）一次性。F1 完成。 |
| ⚚ Bonzo's Mask `STARRED_BONZO_MASK` | RARE / HELMET | 125 HP, 100 Def, 150 Int | 同上。 | 原版 + 8 Bonzo Fragment。 |
| Spirit Boots `THORNS_BOOTS` | EPIC / BOOTS | 150 HP, 50 Def, 25 Str, 50 Int, 25 Spd | **Spirit Glide**：按住 Sneak 化为幽灵飞行约 **5s**，期间无敌；Mana **250**，Cooldown **60s**（地牢 Trap 房无效）。 | F4 Emerald（总价 3,500,000：0.9009% 无加成→0.9091% S+ 满）/ Obsidian（总价 4,000,000：1.2195%→2.2066%）；Thorn V（400 杀）一次性。F4 完成。 |
| ⚚ Spirit Boots `STARRED_THORNS_BOOTS` | LEGENDARY / BOOTS | 150 HP, 50 Def, 35 Str, 50 Int, 35 Spd | 同上。 | 原版 + 8 Thorn Fragment。 |
| Mender Helmet `MENDER_HELMET` | RARE / HELMET | 80 HP | 地牢内 **+50 Mending**。 | Ophelia 商店 80,000。 |
| Mender Fedora `MENDER_FEDORA` | EPIC / HELMET | 220 HP | 地牢内 **+65 Mending, +65 Vitality**。 | Ophelia 800,000；Catacombs 16。 |
| Mender Crown `MENDER_CROWN` | EPIC / HELMET | 270 HP | 地牢内 **+80 Mending, +80 Vitality**。 | Ophelia 5,000,000；F6 完成。 |
| Dark Goggles `DARK_GOGGLES` | RARE / HELMET | 150 Int, **+25% Ability Damage** | 常驻 Ability Damage。 | Ophelia 80,000。 |
| Shadow Goggles `SHADOW_GOGGLES` | EPIC / HELMET | 200 Int, **+35% Ability Damage** | 常驻。 | Ophelia 800,000；F3 完成。 |
| Wither Goggles `WITHER_GOGGLES` | EPIC / HELMET | 300 Int, **+45% Ability Damage** | 常驻。 | Ophelia 5,000,000；F6 完成。 |
| Sniper Helmet `SNIPER_HELMET` | EPIC / HELMET | 175–225 HP, 25–30 Def（WIKI 随机范围；API 空） | 箭矢每飞行超过 20 格后，每多 2 格伤害 **+1%**。 | 小怪 **Sniper** 2.5%；Catacombs 8。 |

> Mender 三件在 0.26.1 由 100 下调为 50/65/80（旧值勿抄）。

### 2.6 Skeleton 系套装

> 头盔/胸甲/护腿/靴子 ID 规则：`SKELETON_<TIER>_HELMET|CHESTPLATE|LEGGINGS|BOOTS`。所有套装均受 Zombie Pet 的 Living Dead 影响（Undead 套装）。

| 套装（ID 前缀） | 稀有度 / 需求 | 单件基础 Stats（F 首层；括号为满缩放） | 单件 / 全套效果 | 获取 |
|---|---|---|---|---|
| Skeleton Grunt（`SKELETON_GRUNT_*`） | RARE / Cata 1 | [WIKI] F1：头 14 HP/33 Def/15 CD；胸 33/38/15；腿 22/44/15；靴 23/20/15。全套 F1 **92 HP, 135 Def, 60 CD** → F6 129 HP/195 Def/92 CD。注：Wiki 各表数值/总和有小矛盾，优先按该表。 | 每件箭伤 **+5%**；无额外 4 件套效果。 | 小怪 Skeleton Grunt 各件 2.5% + Undead Essence 10%；Entrance–F3。 |
| Skeleton Soldier（`SKELETON_SOLDIER_*`） | EPIC / Cata 9 | [WIKI] F1：头 16 HP/26 Def/2 CC/16 CD；胸 26/42/2/17；腿 24/38/2/17；靴 14/22/2/17 → 全套 F1 **80 HP, 128 Def, 8 CC, 67 CD**；F10 **170 HP, 272 Def, 16 CC, 139 CD**。 | 每件箭伤 +5%；4 件套 **Skeleton Soldier**：箭伤额外 **+25%**。 | 小怪 Skeleton Soldier 各件 2.5% + Undead Essence 10%；F1–F7。 |
| Skeleton Master（`SKELETON_MASTER_*`） | LEGENDARY / Cata 12 | [WIKI] F2：头 17 HP/28 Def/2 CC/23 CD；胸 29/45/2/23；腿 26/42/2/23；靴 15/25/2/23 → 全套 F2 **87 HP, 140 Def, 8 CC, 92 CD**；F10 **170 HP, 272 Def, 16 CC, 180 CD**。 | 每件箭伤 +5%；胸甲：**弓不消耗箭**（含 Shortbow）；4 件套 **Skeleton Master**：箭伤 +25%。 | 小怪 Skeleton Master 各件 2.5% + Undead Essence 10%；F2–F7。 |
| Skeleton Lord（`SKELETON_LORD_*`） | EPIC / Cata 25 | [WIKI] F7：头 26 HP/53 Def/2 CC/36 CD；胸 44/86/2/36；腿 40/79/2/36；靴 23/47/2/36 → 全套 F7 **133 HP, 265 Def, 8 CC, 144 CD**；F10 **170 HP, 340 Def, 8 CC, 200 CD**。 | 4 件套 **Dungeon Lord**：地牢每过 1 分钟 **+5 Str, +10 CD**。 | 小怪 Skeleton Lord 各件 2.5% + Undead Essence 10%；F7。 |

### 2.7 Zombie 系 + 早期套装

| 套装（ID 前缀） | 稀有度 / 需求 | 单件基础 Stats（首层 → 满缩放） | 套装 / 单件效果 | 获取 |
|---|---|---|---|---|
| Rotten（`ROTTEN_HELMET/CHESTPLATE/LEGGINGS/BOOTS`） | RARE / Cata 1 | [WIKI] Usage 表：头 70 HP/10 Str，胸 125/20，腿 110/15，靴 60/10；每件 Def 15（概览范围 15–22.5），Str 范围 15–25。**Wiki 总 HP/Def 与逐件表矛盾，勿整表硬抄；进游戏核对后再写死。** F1→F5 可见缩放。 | 每件箭击退抗性 **+15%**；4 件套 **Sieve Body**：额外 **+20%** 箭击退抗性（加算）。 | 小怪 Zombie Grunt 各件 2.5% + Undead Essence 10%；Entrance–F2。 |
| Heavy（`HEAVY_HELMET/CHESTPLATE/LEGGINGS/BOOTS`） | RARE / Cata 2 | [WIKI] F1：头 62 Def/-5 Spd；胸 112/-5；腿 92/-5；靴 57/-5 → 全套 **323 Def, -20 Spd**；F10 **487 Def, -20 Spd**。 | 4 件套 **Vindicate**：每有 50 Def 获得 **+1 walk speed**。 | 小怪 Tank Zombie 各件 2.5% + Undead Essence 10%；Entrance–F3。 |
| Super Heavy（`SUPER_HEAVY_*`） | EPIC / Cata 15 | [WIKI] F4：头 96 Def/-10 Spd；胸 154/-10；腿 134/-10；靴 85/-10 → 全套 **469 Def, -40 Spd**；F10 **880 Def, -40 Spd**。 | 每件减少 Seismic Wave 冷却（**Wiki 冲突**：页首 special_effect 与 `Armor/Dungeon_Sets` 写每件 **-5s**，正文写 Tank 每件 -1s；实测前按 -5s/件并留配置开关）；4 件套 **Vindicate** 同 Heavy。 | 小怪 Super Tank Zombie 各件 2.5% + Undead Essence 10%；F4–F7。 |
| Zombie Soldier（`ZOMBIE_SOLDIER_*`） | EPIC / Cata 9（地牢内随层提高） | [WIKI] F3：头 26 HP/52 Def；胸 52/98；腿 41/85；靴 21/44 → 全套 **140 HP, 279 Def**；F10 **270 HP, 440 Def**。 | 4 件套 **Shoal**：30 格内每有 1 套 Zombie Soldier 套装，获得 **+30 Def**。 | 小怪 Zombie Soldier 各件 2.5% + Undead Essence 10%；F3–F7。掉落物另有 `ZOMBIE_SOLDIER_CUTLASS`（2.5%）。 |
| Zombie Knight（`ZOMBIE_KNIGHT_*`） | EPIC / Cata 14 | [WIKI] F3：头 64 Def/12 Str/5 Spd；胸 115/23/5；腿 101/18/5；靴 55/12/5 → 全套 **335 Def, 65 Str, 20 Spd**；F10 表求和 **610 Def, 120 Str, 32 Spd**。 | 4 件套 **Zombie Knight**：使用 `ZOMBIE_KNIGHT_SWORD` 时 **+50 Def**。 | 小怪 Zombie Knight 各件 2.5% + Undead Essence 10%；F3–F7。掉落物另有 `ZOMBIE_KNIGHT_SWORD`（2.5%）。 |
| Zombie Commander（`ZOMBIE_COMMANDER_*`） | EPIC / Cata 18 | [WIKI] F6：头 66 HP/38 Def/14 Str/7 Int；胸 101/59/14/7；腿 87/50/14/7；靴 52/30/14/7 → 全套 **304 HP, 177 Def, 56 Str, 28 Int**；F10 **470 HP, 270 Def, 88 Str, 44 Int**。 | 4 件套 **Training**：每击杀 50 个 Zombie 获得 **+5 HP**（穿套时生效，上限 **+500 HP**）。 | 小怪 Zombie Commander 各件 2.5% + Undead Essence 10%；F6–F7。 |
| Zombie Lord（`ZOMBIE_LORD_*`） | EPIC / Cata 25 | [WIKI] F7：头 106 HP/47 Def/13 Str/13 Int；胸 160/73/13/13；腿 138/62/13/13；靴 84/36/13/13 → 全套 **488 HP, 218 Def, 52 Str, 52 Int**；F10 **670 HP, 300 Def, 72 Str, 72 Int**。 | 4 件套 **Dungeon Lord**：地牢每过 1 分钟 **+10 Str, +10 Def**。 | 小怪 Zombie Lord 各件 2.5% + Undead Essence 10%；F7。 |
| Skeletor（`SKELETOR_HELMET/CHESTPLATE/LEGGINGS/BOOTS`） | LEGENDARY / Cata 15 | [WIKI] F3：头 17 HP/28 Def/2 CC/23 CD；胸 29/45/2/24；腿 26/42/2/24；靴 15/25/2/23 → 全套 **87 HP, 140 Def, 8 CC, 94 CD**；F10 **156 HP, 249 Def, 16 CC, 168 CD**。 | 每件 Bone Plating 冷却 **-1s**（Archer）；4 件套 **Skeletor**：每 10 个 Skeletor 击杀 **+1 Str, +1 CD**，上限 500 杀 → **+50 Str, +50 CD**（Wiki 正文一处误写 CC，按 CD）。 | 小怪 Skeletor 各件 2.5%；Skeletor Prime 各件 5% + Undead Essence 10%；F3–F7。 |
| Bouncy（`BOUNCY_HELMET/CHESTPLATE/LEGGINGS/BOOTS`） | RARE / Cata 9 | [WIKI] F4：头 91 HP/6 CC；胸 168/6；腿 147/6；靴 77/6 → 全套 **483 HP, 24 CC**；F10 **957 HP, 40 CC**。 | 4 件套 **Bouncing Arrow**：箭命中后 **25%** 概率弹射到另一目标。 | 小怪 Super Archer 各件 2.5% + Undead Essence 10%；F4–F7。 |

---

## 3. 地牢附魔与终极附魔

> 全部数值取自 Wiki 当前页（0.28，含 0.27.3 Legion 重做）。终极附魔互斥：**同一物品只能有 1 个 Ultimate Enchant**，新书会覆盖旧 Ultimate。铁砧合并等级 I–V；VI+ 仅实验/宝箱/活动出书。

### 3.1 终极附魔（Dungeon 相关重点，完整 ULT 表）

| 附魔 | 等级数值（I→V，除标注外） | 适用物品 | 获取 / 稀有度来源 | 附魔等级要求 |
|---|---|---|---|---|
| **Ultimate Wise** | 技能 Mana 消耗 **-10% / -20% / -30% / -40% / -50%** | 带 Ability 的武器（持有时对所有物品技能生效，含 Necromancy 及非手持物品技能如 Precursor Eye/Tarantula Boots） | Dungeon Post-Boss Chest（I 普通；II Bedrock 高层，可合成到 V） | 20 |
| **Wisdom** | 每 **5 级经验** +**1/2/3/4/5 Intelligence**，上限 **20/40/60/80/100 Int** | Armor | Dungeon Post-Boss Chest | 27 |
| **Last Stand** | HP <40% 时：**+5/10/15/20/25% Defense**，**+2/4/6/8/10% Vitality**；Cooldown **30s** | Armor | F3+ Dungeon Post-Boss Chest | 30 |
| **Legion** | 30 格内每个玩家使所有 **Combat Stats +0.07/0.14/0.21/0.28/0.35%**，最多 20 人（最多 +1.4/2.8/4.2/5.6/7.0%） | Armor | F5 Dungeon Post-Boss Chest（0.27.3 重做后数值） | 34 |
| **Soul Eater** | 下一次暴击时，把最近击杀怪的 Mob Damage 的 **2/4/6/8/10 倍**作为 Strength 加入伤害；地牢外上限 **5,000** | Weapons & Bows | F7 Dungeon Post-Boss Chest | 36 |
| **Swarm** | 10 格内每有 1 个敌人伤害 **+2/4/6/8/10%**，最多 10 个敌人（→ +20/40/60/80/100%）；近战与魔法技能均吃 | Weapons | F6 Dungeon Post-Boss Chest | 35 |
| **Combo** | 每次击杀伤害 **+1/2/3/4/5%**，最多叠 **2/4/6/8/10 层**，每层持续 **2/4/6/8/10s** | Weapons | Dungeon Post-Boss Chest（I 起） | 24 |
| **Ultimate Jerry** | Aspect of the Jerry 基础伤害 **+1000/2000/3000/4000/5000%** | 仅 Aspect of the Jerry | Dungeon Post-Boss Chest | 18 |
| **Bank** | 死亡保留 **10/20/30/40/50%** 金币；击杀怪掉 **+0.5/1/1.5/2/2.5 Coins**。多件加算（2 件 Bank V=100% 保币） | Armor | Dungeon Post-Boss Chest | 16 |
| **No Pain No Gain** | 被怪命中时 **20/40/60/80/100%** 概率获得 **10 个经验球**（每级只加概率，不加经验量） | Armor | Dungeon Post-Boss Chest | 29 |
| **Rend** | LEFT CLICK 拔除附近敌人身上的箭：每支箭造成最近一次对该目标暴击伤害的 **5/10/15/20/25%**，最多 5 支；Cooldown **2s**；真伤结算 | Bows | F4 Dungeon Post-Boss Chest | 32 |
| **One For All (I)** | 移除其他所有附魔，但伤害 **+500%**（加算） | Weapons | F7 Dungeon Post-Boss Chest（Obsidian/Bedrock 高价行） | 38 |
| 其他终极（摘要） | **Chimera** 20/40/60/80/100% 复制当前宠物 stats（Weapons，Minos Inquisitor）；**Fatal Tempo** 每次攻击 +10/20/30/40/50% Ferocity，上限 200%，持续 3s（多类武器）；**Inferno** 每第 10 次命中陷阱 5s，造成该次伤害 1.25/1.5/1.75/2/2.25×；**Duplex** 第二箭 4/8/12/16/20%，目标受到 1.1/1.2/1.3/1.4/1.5× 火伤 60s；**Refrigerate** 将 3/3.75/4.5/5.25/6% 已用 Mana 转 Def 10s，每件上限 150；**First Impression/Missile/Crop Fever/Flowstate/Sunset/The One** 非地牢向，略 | 见括号 | 见 Wiki `Ultimate Enchantments` | 见 Wiki |

### 3.2 普通附魔（地牢高频 + 用户点名）

| 附魔 ID / 名称 | 等级效果（I→最高） | 适用物品 | 获取来源（Dungeon 相关加粗） | 冲突 / 备注 |
|---|---|---|---|---|
| `ENCHANTMENT_SHARPNESS` **Sharpness** | I–VII：近战武器伤害 **+5/10/15/20/30/40/50%**（加算） | Swords, Longswords, Gemstone Gauntlet | 附魔台 I–V；VI 实验/商店；VII 实验/Blaze Slayer/商店（2026-12 变动） | 加算，不与 Smite/Cleave 等乘算；地牢主要近战附魔。 |
| `ENCHANTMENT_SMITE` **Smite** | I–VII：对 **Undead + Wither + Skeletal** 伤害 **+5/10/15/20/30/40/50%**（加算） | Swords, Longswords, Gemstone Gauntlet | 附魔台 I–V；VI Revenant Horror 等；VII Severed Hand/实验/legacytrades | 0.23.3 起扩到全部 Undead + Wither + Skeletal；与 Sharpness 不互斥。 |
| `ENCHANTMENT_CRITICAL` **Critical** | I–VII：Crit Damage **+10/20/30/40/50/70/100%** | Swords, Longswords, Gemstone Gauntlet | 附魔台 I–V；VI Sven 掉落；VII 实验/Pointy Eye | 地牢武器常见。 |
| `ENCHANTMENT_GROWTH` **Growth** | I–VII：Health **+15/30/45/60/75/90/105** | Armor | 附魔台 I–V；VI 实验/DA；VII 实验/Archie | 每件单独加算。 |
| `ENCHANTMENT_PROTECTION` **Protection** | I–VII：Defense **+4/8/12/16/20/25/30** | Armor | 附魔台 I–V；VI 实验/商店；VII 实验/End Stone Protector | 互斥 Blast/Fire/Projectile Protection。 |
| `ENCHANTMENT_FEATHER_FALLING` **Feather Falling** | I–X：可安全下落高度 **+5/10/…/50** 格；摔伤 **-5/10/…/50%** | Boots | 附魔台 I–V；**VI：F1–F7 宝箱；VII：F7 宝箱**；VI–IX 可铁砧合到 X | 每级 +5 格、-5%。 |
| `ENCHANTMENT_REJUVENATE` **Rejuvenate** | I–V：Health Regen **+1/+2/+3/+4/+5** | Armor | **I：F1+ 宝箱；II：F3+ 宝箱；III：F5+ 宝箱**（可合到 V） | 2026-07 重做：现给 Health Regen，不再是旧版回血%；互斥 Respite。 |
| `ENCHANTMENT_INFINITE_QUIVER` **Infinite Quiver** | I–X：射箭不消耗箭概率 **+3% / 级**（I 3%，V 15%，X 30%） | Bows | 附魔台 I–V；**VI：F1–F7 宝箱；VII：F7 宝箱**；可合到 X | 每级 3%。 |
| `ENCHANTMENT_POWER` **Power** | I–VII：Bow 伤害 **+8/16/24/32/40/50/65%** | Bows, Shortbows | 附魔台 I–V；VI 实验/DA；VII 实验/Superior Dragon 1%/Raffle 书 | 地牢弓基础附魔。 |
| `ENCHANTMENT_OVERLOAD` **Overload** | I–V：**+1/2/3/4/5% Crit Chance**，**+1/2/3/4/5% Crit Damage**；Crit Chance >100% 时触发 **Mega Critical Hit**，伤害 **+10/20/30/40/50%** | Bows, Shortbows | **F5 宝箱出 Overload I**；I 书可铁砧合到 V；Enchanting 33 | 地牢高阶弓核心附魔；Mega Crit 吃溢出 CC 触发。 |
| `ENCHANTMENT_CHAMPION` **Champion**（Stacking，不是 Ultimate） | I–X：Combat XP **+3/3.78/4.56/5.33/6.11/6.89/7.67/8.44/9.22/10%**；第 2 次命中起额外掉 **+1.4/1.8/2.2/2.6/3/3.4/3.8/4.2/4.6/5 Coins** 与 **+7/9/11/13/15/17/19/21/23/25 XP**；升级需累计 Combat XP 0/50k/100k/250k/500k/1M/1.5M/2M/2.5M/3M | Swords, Longswords, Gemstone Gauntlet | Champion I 商店书；**不可铁砧合并**，随击杀自身升级 | 仅击杀累计升级。 |
| `ENCHANTMENT_TOXOPHILITE` **Toxophilite**（Stacking） | I–X：Combat XP +3%→10%（同上阶梯）；**Crit Chance +3.7/4.4/5.1/5.8/6.5/6.8/7.9/8.6/9.3/10**（实际为 3.7 + 0.7×等级）；升级 Combat XP 阈值同 Champion | Bows | Toxophilite I 商店书；不可合并 | 注意 6 级表写 6.8（按 +0.7 递增应为 6.8；抄表用 6.8）。 |
| `ENCHANTMENT_EXPERTISE` **Expertise**（Stacking） | I–X：Fishing Wisdom **+2→+20**（实际为最高 1.2× Fishing XP）；Sea Creature Chance **+0.6→+6%**（0.6/级）；升级需击杀 Sea Creatures 0/50/100/250/500/1k/2.5k/5.5k/10k/15k | Fishing Rods（非地牢主项） | Expertise I 商店书；不可合并 | 击杀用该竿钓上的海怪即计数。 |
| **Precise（不是附魔）** | 重铸 `Precise`：与 `Unreal` 同级属性（Str/CD/CC 按稀有度缩放），额外 **爆头伤害 +10%** | Bows | 重铸石 `OPTICAL_LENS`（Optical Lens）：**The Watcher 击杀 1.23%**；Mining XXII；所有稀有度应用费 100k | `Precise` 页面重定向到 `Optical Lens`；不要做成附魔书。 |

**其他地牢宝箱开出的原版/专属书（代码至少需识别物品 ID）**：`ENCHANTMENT_*` 系列名，地牢专属常见有 `Lethality VI`（F5 Gold+，I–VI 普通，VI 仅地牢箱）、`Thunderlord VII`（M7 Bedrock）、`Giant Killer VII`（M6 Bedrock，2026-12 添加）、`Growth VI`/`Protection VI`（宝箱装备 1% 自带升级）、`Smite VI`、`Critical VI`、`Feather Falling VI/VII`、`Infinite Quiver VI/VII`、`Rejuvenate I–III`、`Overload I`、`Rend I/II`、`Power` 等。地牢箱史诗书可带 `Recombobulated`（1%）。

---

## 4. Catacombs 小怪掉落表（0.27.3 当前，2026-11-17 重做）

> 数据来源：官方 `Changelog/2026/November_17` 0.27.3 Catacombs 总表 + 各怪页当前掉落表。所有概率为 **基础值（无 Magic Find）**：0.27.3 起 MF 作用于所有掉落并像 Fortune 一样在 >100% 时给额外判定。装备掉率全部被统一为 **2.5%/件**（Skeletor Prime 5%）；Essence 除特别注明为 10%。
> 楼层代号：E=Entrance，F1–F7=普通 1–7 层，M=Master Mode；表中给常见/确定范围，特殊房不锁楼层。

### 4.1 基础小怪（普通房）

| 怪物（Wiki ID 前缀） | 出现楼层 | 装备 / 稀有掉落 | Essence（数量） | 备注 |
|---|---|---|---|---|
| Crypt Lurker (`CRYPT_LURKER`) | E–F7 | Premium Flesh **0.1%** | Undead 1× 10% | 远程骨矛后转近战。 |
| Crypt Undead (`CRYPT_UNDEAD`) | E–F7 | — | Undead 1× 10% | 炸墓穴（Superboom）出；基础 Def 150，弓+剑。 |
| **Crypt Dreadlord** (`CRYPT_DREADLORD`) | E–F7 | **Dreadlord Sword 2.5%** | Undead 1× 10% | 掉 `CRYPT_DREADLORD_SWORD`；会射 Wither Skull。 |
| **Crypt Souleater** (`CRYPT_SOULEATER`) | E–F7 | **Soulstealer Bow 2.5%** | Undead 1× 10% | 掉 `CRYPT_BOW`。 |
| **Withermancer** (`CRYPT_WITHERSKELETON`) | F4–F7 | **Conjuring 2.5%**；Bone Dye 1/3,000,000 | Wither 1× 10% | 魔法减伤 80%（M4 例外）；掉 `CONJURING_SWORD`。 |
| Tank Zombie (`TANK_ZOMBIE`) | E–F3 | **Heavy Helmet/Chestplate/Leggings/Boots 各 2.5%** | Undead 1× 10% | 高 Def 2000–2300。 |
| **Super Tank Zombie** (`SUPER_TANK_ZOMBIE`) | F4–F7 | **Earthen Blade 2.5%**；Super Heavy Helmet/Chestplate/Leggings/Boots **各 2.5%** | Undead 1× 10% | 掉 `EARTH_SHARD` 旧 ID。 |
| Zombie Grunt (`ZOMBIE_GRUNT`) | E–F2 | Rotten Helmet/Chestplate/Leggings/Boots **各 2.5%** | Undead 1× 10% | 快速近战。 |
| **Zombie Soldier** (`ZOMBIE_SOLDIER`) | F3–F7 | **Zombie Soldier Cutlass 2.5%**；Zombie Soldier Helmet/Chestplate/Leggings/Boots **各 2.5%** | Undead 1× 10% | 受击概率狂暴加速。 |
| **Zombie Knight** (`ZOMBIE_KNIGHT`) | F3–F7 | **Zombie Knight Sword 2.5%**；Zombie Knight Helmet/Chestplate/Leggings/Boots **各 2.5%** | Undead 1× 10% | 命中回血。 |
| **Zombie Commander** (`ZOMBIE_COMMANDER`) | F6–F7 | **Zombie Commander Whip 2.5%**；Zombie Commander Helmet/Chestplate/Leggings/Boots **各 2.5%** | Undead 1× 10% | 用 Whip 攻击。 |
| **Zombie Lord** (`ZOMBIE_LORD`) | F7 | Zombie Lord Helmet/Chestplate/Leggings/Boots **各 2.5%** | Undead 1× 10% | F7 专属；高血高攻。 |
| Undead Skeleton (`UNDEAD_SKELETON`) | E–F7 | Bone Dye 1/3,000,000 | Undead 1× 10% | 骷髅头堆生成；F0–F2 三只 Skeleton 还会合体。 |
| **Scared Skeleton** (`SCARED_SKELETON`) | E–F2 | **Machine Gun Shortbow 2.5%**；Bone Dye 1/3,000,000 | Undead 1× 10% | 残血逃跑；掉 `MACHINE_GUN_BOW`。 |
| Skeleton Grunt (`SKELETON_GRUNT`) | E–F3 | Skeleton Grunt Helmet/Chestplate/Leggings/Boots **各 2.5%**；Bone Dye 1/3,000,000 | Undead 1× 10% | — |
| Skeleton Soldier (`SKELETON_SOLDIER`) | F1–F7 | Skeleton Soldier Helmet/Chestplate/Leggings/Boots **各 2.5%**；Bone Dye 1/3,000,000 | Undead 1× 10% | — |
| **Skeleton Master** (`SKELETON_MASTER`) | F2–F7 | Skeleton Master Helmet/Chestplate/Leggings/Boots **各 2.5%**；Bone Dye 1/3,000,000 | Undead 1× 10% | 会射高真伤反弹 Wither Skull；**不再掉 Enchanted Bone / Machine Gun Bow**（0.27.3 已移除）。 |
| Skeleton Lord (`SKELETON_LORD`) | F7 | Skeleton Lord Helmet/Chestplate/Leggings/Boots **各 2.5%**；Bone Dye 1/3,000,000 | Undead 1× 10% | F7 专属；API 另有 `SKELETON_LORD_BOW` 但当前掉落表未列，勿当现版本掉落。 |
| **Skeletor** (`SKELETOR`) | F3–F7 | Skeletor Helmet/Chestplate/Leggings/Boots **各 2.5%** | Undead 1× 10% | 3 只骷髅合体：F3/F6 50%，F4/F5 100%；F7 被 Skeletor Prime 100% 替代。 |
| **Skeletor Prime** (`SKELETOR_PRIME`) | F6–F7 | Skeletor Helmet/Chestplate/Leggings/Boots **各 5%** | Undead 1× 10% | F6 50% 替代 Skeletor；F7 100%。 |
| **Sniper** (`SNIPER`) | E–F7 | **Sniper Helmet 2.5%**；**Sniper Bow 2.5%**；Bone Dye 1/3,000,000 | Undead 1× 10% | Entrance 不掉 Sniper Bow（0.27.3 修正）；掉 `SNIPER_HELMET`/`SNIPER_BOW`。 |
| **Super Archer** (`SUPER_ARCHER`) | F4–F7 | Bouncy Helmet/Chestplate/Leggings/Boots **各 2.5%**；Bone Dye 1/3,000,000 | Undead 1× 10% | 跳射弓箭。 |
| **Fels** (`FELS`) | F5–F7 | **Fel Pearl 5%** | Wither 1× 10% | 踩 Enderman Head 附近生成；掉 `FEL_PEARL`。 |
| **Lonely Spider** (`LONELY_SPIDER`) | E–F7 | — | Spider **10%**（基础值 1×） | 跳脸蜘蛛；高概率带词缀。 |
| **Cellar Spider** (`CELLAR_SPIDER`) | E–F7 | — | Spider 1× 10% | 更强小蜘蛛。 |
| **Bat（Secret Bat）** | E–F7（秘密房） | **Beating Heart 1%** | — | 秘密房蝙蝠；Wiki 备注 Beating Heart 掉落曾列为 bug 项，保留 1%。 |
| **Deathmite** | E–F7（陷阱） | 无 | 无 | 机制秒杀怪，无掉落。 |
| **Terracotta / Puzzle Blaze** | F6 Boss / 谜题房 | 无 | 无 | 无掉落。 |
| **Golem** (`GOLEM`) | 特殊房 | **Ancient Rose 5%** | — | 特殊房/守护者；掉 `ANCIENT_ROSE`。 |
| **King Midas** (`KING_MIDAS`) | 特殊房 | **Midas Jewel 1%** | Gold 100% | 特殊房 Boss；掉 `MIDAS_JEWEL`。 |
| **Lost Adventurer** | F1–F7 特殊房 | 对应属性 Dragon Fragment ×4 100%（Old/Protector/Strong/Young/Unstable/Holy/Superior/Wise 对应关系） | **Draconic Essence 100%**（掉落表如此写；代码用 `DRACONIC_ESSENCE`） | 具体 Dragon Fragment 按该 Adventurer 类型。 |
| **Angry Archaeologist** | 特殊房（F3+） | **Diamond Atom 0.1%** | Diamond 100% | 稿子/炸弹攻击。 |
| **Frozen Adventurer** | F4–F7 特殊房 | **Ice Spray Wand 0.5%** | Ice 100% | `ICE_SPRAY_WAND`。 |
| **Shadow Assassin**（Miniboss，`SHADOW_ASSASSIN_*`） | F3–F7 | **Silent Death 2.5%** | **Wither Essence 1× 100%**（见冲突注） | 会隐身、传送背刺；F3+ 小 Boss；Storm Boss 战也刷 4 只。 |
| **Mimic**（Miniboss，`MIMIC`） | F6–F7 秘密箱 | **Mimic Fragment ×1 100%** | Undead 1× 100% | 开秘密箱概率刷；杀后 +2 分数。 |

**冲突注（Shadow Assassin）**：0.27.3 更新日志汇总表写“8× Wither Essence (10%)”，但 `Shadow Assassin` 当前页掉落表与 `Wither Essence` 页均写“**1× 100%**”。本文件采信 **1× 100%**；若做 0.27.3 精确复刻，两行都保留可配开关。

### 4.2 Watcher 房 / Boss 房 / 特殊怪

| 怪物 | 出现位置 | 掉落 | 备注 |
|---|---|---|---|
| Undead（Watcher 普通） | Watcher 房 | Undead Essence 1× 10% | 其余 Watcher 变体（Undead Warrior/Priest/Mage/Archer）各 1× 10% Undead Essence。 |
| Bonzo（Watcher 版） | Watcher 房 F3+ | Bonzo Fragment；Undead Essence 1× 10% | **不是 F1 Boss 本体**。 |
| Scarf（Watcher 版） | Watcher 房 F4+ | Scarf Fragment；Undead Essence 1× 10% | — |
| Spirit Bear（Watcher 版） | Watcher 房 F5+ | Thorn Fragment；Undead Essence 1× 10% | — |
| Livid（Watcher 版） | Watcher 房 F6+ | Livid Fragment **实际掉落率 25%**（`Livid (Watcher)` 页；更新日志表写 10%） | 两者冲突：单页 25% 更具体，建议 25% 并留开关。 |
| Bigfoot / Jolly Pink Giant / L.A.S.R. / The Diamond Giant（Watcher 版） | Watcher 房 F7 | 各自素材 **Bigfoot's Bola / Jolly Pink Rock / L.A.S.R.'s Eye / Diamante's Handle**；Undead Essence 1× 10% | 合成 Maxor/Goldor/Storm/Necron 盔甲。 |
| Wither Miner | F7 | **Wither Essence 1× 2.5%** | — |
| Wither Guard | F7 | **Wither Essence 1× 2.5%** | — |
| Wither Husk | F7 | **Wither Essence 1× 10%** | — |
| Apostle | F7 / M7 Wither King 阶段 | **Wither Essence 1× 10%** | M7 第 5 阶段小怪。 |

**未在 0.27.3 总表列出的稀有 Dye**：`Bone Dye`（1/3,000,000，来自 Undead Skeleton / Scared Skeleton / Skeleton Grunt / Skeleton Soldier / Skeleton Master / Skeleton Lord / Skeletor / Super Archer / Withermancer 等）、`Necron Dye`（M7 相关稀有）、`Livid Dye`（F5/M5 相关稀有）；做百分比掉落表时把 Dye 单列、不受常规装备 2.5% 混淆。

---

## 5. Boss 奖励箱 / 关键掉落 / 机制（F1–F7、M1–M7）

### 5.1 宝箱生成与价格（[WIKI] `Dungeon Reward Chest`，当前）

- Entrance 不生成宝箱；必须击败 Boss 且达到 **Class Milestone 2**。
- 每次 run 只能开 **1** 个宝箱；`Dungeon Chest Key` 可多开 1 个；`Kismet Feather` 可重 roll 1 次。Croesus 可暂存未领宝箱 72h，上限 60 runs。
- 基础 Chest 价格（总价 = 底价 + 该行 `Added Cost`；下表的“总价”均已按此相加）：

| 宝箱 | 解锁条件（除击败 Boss+Milestone 2） | F1 | F2 | F3–F4 | F5–F7 | Bedrock 额外条件 |
|---|---|---|---|---|---|---|
| Wood | 无 | 0 | 0 | 0 | 0 | — |
| Gold | 无 | 25k | 50k | 100k | 100k | — |
| Diamond | 无 | 50k | 100k | 250k | 250k | — |
| Emerald | Score 230+（A）或 F7 完成 | 100k | 250k | 500k | 500k | — |
| Obsidian | Score 270+（S）或 F7 完成 | 250k | 500k | 1,000k | 1,000k | — |
| Bedrock | Score 300+（S+） | — | — | — | 2,000k | 仅 F5/F6/F7；M7 击败 Wither King 必出全部宝箱 |

- **F7 特殊**：进 Boss 房开 Wood；杀 Maxor 开 Gold；杀 Storm 开 Diamond；杀 Goldor 开 Emerald；杀 Necron 开 Obsidian；M7 杀 Wither King 开 Bedrock。
- **宝箱基础 Quality**：

| Floor | Wood | Gold | Diamond | Emerald | Obsidian | Bedrock |
|---|---|---|---|---|---|---|
| F1 | 110 | 160 | 200 | 240 | 300 | — |
| F2 | 120 | 170 | 210 | 250 | 320 | — |
| F3 | 125 | 180 | 220 | 260 | 330 | — |
| F4 | 125 | 180 | 220 | 260 | 330 | — |
| F5 | 125 | 180 | 220 | 260 | 330 | 370 |
| F6 | 125 | 180 | 220 | 260 | 330 | 370 |
| F7 | 125 | 180 | 220 | 260 | 330 | 370 |
| M1 | 120 | 170 | 215 | 255 | 320 | — |
| M2 | 130 | 180 | 225 | 265 | 340 | — |
| M3 | 135 | 195 | 235 | 280 | 350 | — |
| M4 | 135 | 195 | 240 | 280 | 355 | — |
| M5 | 140 | 195 | 240 | 280 | 355 | 405 |
| M6 | 140 | 200 | 245 | 290 | 365 | 410 |
| M7 | 140 | 200 | 245 | 290 | 370 | 420 |

- **Quality 升级**：S+ ×1.05；Treasure Artifact ×1.03 / Ring ×1.02 / Talisman ×1.01；Undead Essence Shop Boss Luck +1/3/5/10；Hideongeon Shard Catacombs Box Attribute +1–10（被 Cuboa/Tiamat 增幅）；上述 T、B、C（配饰/Boss Luck/属性）因 bug 实际生效 **两次**。
- **Quality 公式**：  
  `Initial = floor(Base × SPlusMultiplier)`  
  `Intended = round_half_up(Initial × T + B + C)`  
  `Actual = round_half_up(Intended × T + B + C)`
- **Roll 流程**：按 Q 作为“货币”，每项有 quality 成本与 weight；在剩余 Q 足够且未 roll 过的条目中按 weight 权重抽取，抽中扣 Q、不可重复（Essence 条目可重复）；抽到无条目可抽后，用 `Q=1,W=0` 的 Essence 条目耗尽剩余 Q；最后加 guaranteed 条目（如固定 Undead/Wither Essence）；Dye/Music Disc 最后另 roll。
- **装备/附魔升级（购买宝箱内装备时）**：Recombobulator 3000 **1%**；Growth VI **1%**；Protection VI **1%**；+1 星 Normal 10% / Master 20%；+2 星 5%/10%；+3 星 3%/6%；+4 星 2%/4%；+5 星 1%/2%。M7 的 Wither Armor 与 Handle 小概率 **Shiny**（纯外观）。
- **Music Discs**：Obsidian/Bedrock 内 Essence 条目有 **2%** 概率替换为 Disc（Dungeon/Clown/Necron/Watcher；Old 仅 Master）。

### 5.2 重点奖励条目精确概率表（当前 Wiki loot 表抽取）

> “无加成”= S+ 但无 Treasure/Boss Luck 的最大化状态？**更正**：表中两列严格按 Wiki 列名 —— `No Bonuses` 为对应 S+ 基础 Q（F7 Bedrock 388、F6 Bedrock 388、F5 Bedrock 388、F1 Emerald 240 等），`S+ Max Bonuses` 为满配饰/Boss Luck/属性后的 Q（F7 Bedrock 459、M7 514 等）。普通非 Bedrock 箱的 No Bonuses 列含基础非 S+ Q。**所有概率为无 Magic Find 的宝箱基础概率。**
> 总价已按 “底价 + Added Cost” 相加。带“—”者为该箱/模式未核对到当前值，不编造。

#### F1（Bonzo）

| 物品 | 宝箱 | 总价 | Q / W | No Bonuses | S+ Max Bonuses |
|---|---|---|---|---|---|
| Bonzo's Mask | Diamond | 1,050,000 | 200 / 1 | 0.5714% | 0.5747% |
| Bonzo's Mask | Emerald | 1,100,000 | 200 / 2 | 1.4085% | 2.4051% |
| Bonzo's Mask | Obsidian | 1,250,000 | 200 / 3 | 4.3757% | 6.4354% |
| Bonzo's Staff | Emerald | 2,100,000 | 240 / 1 | 0.6993% | 0.7042% |
| Bonzo's Staff | Obsidian | 2,250,000 | 240 / 1 | 0.9524% | 1.8525% |

- M1 Obsidian：Bonzo's Staff 1.6401%→2.3103%（M1 页）；Bonzo's Mask 6.699%→8.8006%；其余 M1 细微差异见 `/w/The_Catacombs_-_Floor_I/Master_Mode_Loot`。
- 其他 F1 常见：Red Nose（Diamond/Emerald/Obsidian），Balloon Snake，Necromancer's Brooch，Recombobulator 3000，Hot/Fuming Potato Book，Ultimate Wise I，Ultimate Jerry I，Combo I，No Pain No Gain I，Bank I，Feather Falling VI，Infinite Quiver VI，Rejuvenate I。

#### F2（Scarf）

| 物品 | 宝箱 | 总价 | Q / W | No Bonuses | S+ Max Bonuses |
|---|---|---|---|---|---|
| Adaptive Blade | Emerald | 1,200,000 | 250 / 1 | 0.8929% | 0.9009% |
| Adaptive Blade | Obsidian | 1,500,000 | 250 / 2 | 3.2258% | 5.8321% |
| Scarf's Studies | Emerald | 200,000 | 170 / 4 | 5.2174% | 7.3121% |
| Scarf's Studies | Obsidian | 500,000 | 170 / 4 | 12.4796% | 17.6072% |
| Red Scarf | Obsidian | 500,000 | 210 / 1 | 2.7624% | 3.7087% |
| Recombobulator 3000 | Obsidian | 1,500,000 | 250 / 2 | 3.2258% | 5.8321% |

- M2：Adaptive Blade Emerald 0.9433%→1.3077%；Obsidian 3.921%→6.0688%。Scarf's Studies Emerald 5.2982%→8.1943%；Obsidian 12.619%→18.1082%。
- F2 其他：Adaptive 相关、Ultimate Wise I、Scarf's Studies 可升 Scarf's Thesis（Epic）/Grimoire（Legendary，Rift Time +10/11/12s 是 API 当前 stats）；F2 宝箱无 Bedrock。

#### F3（The Professor）

| 物品 | 宝箱 | 总价 | Q / W | No Bonuses | S+ Max Bonuses |
|---|---|---|---|---|---|
| Adaptive Helmet | Diamond | —（当前 loot 行 Added 0） | 185 / 2 | 1.4707% | 2.9311% |
| Adaptive Helmet | Emerald | — | 185 / 2 | 1.8777% | 3.0987% |
| Adaptive Helmet | Obsidian | — | 185 / 2 | 4.5252% | 6.325% |
| Adaptive Boots | Diamond / Emerald / Obsidian | — | 170 / 2 | 1.8848% / 2.5453% / 4.6912% | 3.0844% / 3.4636% / 6.4024% |
| Adaptive Chestplate / Leggings | Obsidian | — | — | F3 专属；M3 Obsidian 亦有 | 以 Wiki `/Loot` 子页逐条为准 |

> F3 当前 loot 表 `Added Cost` 显示为 0（很多装备行只列底价）；上表不硬填总价以免与 0.28 动态价格冲突。旧 Fandom 写 Adaptive Helmet 1.75m / Emerald 2m / Obsidian 2.5m，仅作参考。F3 重点还有 Necromancer's Brooch、Suspicious Vial、Combo/NPNG/Ultimate Wise/Bank/Wisdom/Last Stand 等附魔书与 Recombobulator。

#### F4（Thorn）

| 物品 | 宝箱 | 总价 | Q / W | No Bonuses | S+ Max Bonuses |
|---|---|---|---|---|---|
| Spirit Boots | Emerald | 3,500,000 | 260 / 1 | 0.9009% | 0.9091% |
| Spirit Boots | Obsidian | 4,000,000 | 260 / 1 | 1.2195% | 2.2066% |
| Spirit Shortbow (`ITEM_SPIRIT_BOW`) | Obsidian | 4,000,000 | 260 / 1 | 1.2195% | 2.2066% |
| Spirit Sword | Obsidian | 3,000,000 | 260 / 1 | 1.2195% | 2.2066% |
| Spirit Wing | Obsidian | 2,000,000 | 250 / 2 | 2.439% | 4.5738% |
| Spirit Bone | Emerald | 500,000 | 240 / 1 | 0.9092% | 1.0355% |
| Spirit Bone | Obsidian | 2,000,000 | 240 / 2 | 2.439% | 4.6442% |
| Spirit Stone | Diamond | 750,000 | 185 / 2 | 1.0363% | 1.8778% |
| Spirit Stone | Emerald | 1,000,000 | 185 / 2 | 1.8183% | 3.6154% |
| Spirit Stone | Obsidian | 1,500,000 | 185 / 2 | 4.7449% | 6.6786% |
| EPIC Spirit Pet | Diamond | 1,000,000 | 170 / 2 | 1.0363% | 2.1505% |
| LEGENDARY Spirit Pet | Emerald | 5,000,000 | 210 / 1 | 0.9092% | 1.688% |
| LEGENDARY Spirit Pet | Obsidian | 5,000,000 | 210 / 1 | 2.3672% | 2.9844% |
| Rend I | Gold | 100,000 | 170 / 2 | 1.0582% | 1.0582% |
| Rend I | Diamond / Emerald / Obsidian | 250k / 500k / 1,000k | 170 / 2 | 1.0363% / 2.0844% / 4.9393% | 2.1505% / 3.7595% / 6.8098% |
| Recombobulator 3000 | Obsidian | 1,500,000 | 250 / 3 | 3.6585% | 6.8607% |
| Ultimate Wise I | Gold–Obsidian | 100k–1,000k | 100 / 20→8 | ~19.07% / 21.61% / 19.03% / 28.39% | 21.25% / 27.87% / 27.19% / 32.21% |
| Last Stand I | Emerald / Obsidian | 500k / 1,000k | 100 / 10→12 | 19.0307% / 38.9971% | 27.1891% / 43.0687% |

- M4：Spirit Boots/Spirit Shortbow/Spirit Sword 等 Obsidian 行与普通不同（Spirit Wing M4 Obsidian 4.3297%→4.984%）；以 `/w/The_Catacombs_-_Floor_IV/Master_Mode_Loot` 为准。

#### F5（Livid）

| 物品 | 宝箱 | 总价 | Q / W | No Bonuses | S+ Max Bonuses |
|---|---|---|---|---|---|
| Shadow Fury | Bedrock | 15,000,000 | 370 / 1 | 0.2632% | 0.2632% |
| Last Breath | Bedrock | 7,000,000 | 350 / 1 | 0.2632% | 0.4004% |
| Shadow Assassin Chestplate | Bedrock | 6,000,000 | 330 / 2 | 0.5263% | 0.8608% |
| Livid Dagger | Obsidian | 7,000,000 | 320 / 1 | 0.2959% | 0.2959% |
| Livid Dagger | Bedrock | 7,000,000 | 320 / 4 | 1.0526% | 1.7223% |
| Shadow Assassin Cloak | Obsidian | 2,500,000 | 275 / 4 | 1.1834% | 2.0091% |
| Shadow Assassin Cloak | Bedrock | 2,500,000 | 275 / 5 | 2.0203% | 2.5669% |
| Shadow Assassin Leggings | Obsidian | 4,000,000 | 275 / 4 | 1.1834% | 2.0091% |
| Shadow Assassin Leggings | Bedrock | 4,000,000 | 275 / 5 | 2.0203% | 2.5669% |
| Shadow Assassin Helmet | Emerald | 2,000,000 | 230 / 15 | 0.8631% | 1.3861% |
| Shadow Assassin Helmet | Obsidian | 2,000,000 | 230 / 8 | 3.781% | 4.6307% |
| Shadow Assassin Helmet | Bedrock | 2,000,000 | 230 / 10 | 4.3502% | 6.2945% |
| Shadow Assassin Boots | Diamond | 1,500,000 | 210 / 1 | 0.5376% | 0.8297% |
| Shadow Assassin Boots | Emerald | 1,500,000 | 210 / 23 | 1.3234% | 2.3806% |
| Shadow Assassin Boots | Obsidian | 1,500,000 | 210 / 12 | 6.1806% | 8.1219% |
| Shadow Assassin Boots | Bedrock | 2,000,000 | 210 / 15 | 7.873% | 9.4157% |
| Warped Stone | Emerald / Obsidian / Bedrock | 5,000,000 | 260/1, 260/1, 270/2 | 0.0575% / 0.2959% / 0.8081% | 0.0575% / 0.5023% / 1.0269% |
| Overload I | Diamond | 250,000（底价） | 170 / 2 | 1.0753% | 2.1937% |
| Overload I | Emerald | 500,000 | 170 / 30 | 1.9585% | 3.5405% |
| Overload I | Obsidian | 1,000,000 | 170 / 16 | 9.0623% | 12.0009% |
| Overload I | Bedrock | 2,000,000 | 170 / 20 | 11.9797% | 14.8231% |
| Legion I | Diamond | 1,000,000 | 170 / 2 | 1.0753% | 2.1937% |
| Legion I | Emerald | 1,000,000 | 170 / 30 | 1.9585% | 3.5405% |
| Legion I | Obsidian | 1,000,000 | 170 / 16 | 9.0623% | 12.0009% |
| Legion I | Bedrock | 2,000,000 | 170 / 20 | 11.9797% | 14.8231% |
| Recombobulator 3000 | Obsidian / Bedrock | 6,000,000 | 250/6, 250/6 | 1.7751% / 2.6101% | 3.2857% / 3.4865% |
| Fuming Potato Book | Emerald / Obsidian / Bedrock | 1m / 1m / 2m | 220/14, 220/9, 175/20 | 0.8055% / 4.2641% / 11.9797% | 1.2942% / 5.2095% / 14.8221% |
| Dark Orb | Gold / Diamond / Emerald / Obsidian / Bedrock | 250k…2m | 160 | 1.6393% / 1.6129% / 1.896% / 7.0818% / 19.2786% | 2.5595% / 3.294% / 2.3892% / 9.1329% / 21.8756% |

> F5 Wood 保底 10 Undead + 10 Wither；Gold 保底 15 Undead + 12 Wither；Diamond 20 Undead + 14 Wither；Emerald 25 Undead + 18 Wither；Obsidian 35 Undead + 24 Wither；Bedrock 45 Undead + 34 Wither。

#### F6（Sadan）

| 物品 | 宝箱 | 总价 | Q / W | No Bonuses | S+ Max Bonuses |
|---|---|---|---|---|---|
| Giant's Sword | Bedrock | 25,000,000 | 340 / 5 | 0.1875% | 0.3099% |
| Precursor Eye | Bedrock | 30,000,000 | 370 / 3 | 0.1125% | 0.1125% |
| Necromancer Lord Chestplate | Obsidian | 4,000,000（旧 Q260/W3；见注） | — | 0.6711% | 1.2429% |
| Necromancer Lord Chestplate | Bedrock | 10,000,000 | 325 / 8 | 0.3001% | 0.5414% |
| Necromancer Sword | Obsidian | 10,000,000 | 285 / 2 | 0.4474% | 0.8282% |
| Necromancer Sword | Bedrock | 10,000,000 | 285 / 20 | 1.2471% | 1.4134% |
| Summoning Ring | Obsidian | 12,000,000 | 310 / 1 | 0.2237% | 0.3695% |
| Fel Skull | Bedrock | 6,000,000 | 300 / 15 | 0.5626% | 1.015% |
| Necromancer Lord Helmet | Bedrock | 2,000,000 | — | ~2.59% | ~2.57% |
| Necromancer Lord Leggings | Bedrock | 4,000,000 | — | ~1.77% | ~1.93% |
| Ancient Rose | Bedrock | 2,000,000 | — | ~9.82% | ~10.55% |
| Recombobulator 3000 | 各种 F6 箱 | — | — | 1% 自带升级率之外，Bedrock 可直出 | — |

- **M6 Bedrock**：Giant's Sword Q340/W6，0.2216%→0.4007%；Necromancer Lord Chestplate Q325/W8，0.2943%（首抽）→0.4827%→0.5721%；Necromancer Sword Q285/W20，1.318%→1.7256%；Fourth Master Star 约 0.58%→0.63%；2026-12 起 M6 Bedrock 另出 `Giant Killer VII`。
- F6 重点非装备：Ancient Rose（合成 FoT/Bouquet of Lies）、Fel Rose（Felthorn Reaper）、Fel Skull、Sadan's Brooch、Summoning Ring、Soulweaver Gloves、Swarm I（F6 书）、Precursor Eye（Giant's Sword 外的终极头盔）。
- 旧 Fandom 的 Necromancer Lord Chestplate Obsidian 值（总价 5m）已被当前 Wiki 改为 4m/0.67–1.24%，代码以当前为准。

#### F7（The Wither Lords）与 M7

| 物品 | 宝箱（F7 普通） | 总价 | Q / W | No Bonuses（S+ Q388） | S+ Max Bonuses（Q459） |
|---|---|---|---|---|---|
| Necron's Handle | Bedrock | 100,000,000 | 360 / 15 | 0.1067% | 0.1176% |
| Implosion | Bedrock | 50,000,000 | 350 / 20 | 0.1423% | 0.2041% |
| Shadow Warp | Bedrock | 50,000,000 | 350 / 20 | 0.1423% | 0.2041% |
| Wither Shield | Bedrock | 50,000,000 | 350 / 20 | 0.1423% | 0.2041% |
| Auto Recombobulator 3000 | Bedrock | 10,000,000 | 330 / 80 | 0.5692% | 0.877% |
| Wither Chestplate | Bedrock | 10,000,000 | 310 / 80 | 0.5704% | 0.9311% |
| Wither Helmet | Diamond | 4,000,000 | 210 / 1 | 0.5235% | 0.7992% |
| Wither Helmet | Emerald | 4,000,000 | 210 / 2 | 1.0811% | 2.0336% |
| Wither Helmet | Obsidian | 4,000,000 | 210 / 6 | 3.4168% | 4.5296% |
| Wither Helmet | Bedrock | 4,000,000 | 210 / 480 | 6.2826% | 8.114% |
| Wither Leggings | Emerald | 6,000,000 | 250 / 1 | 0.5405% | 0.7193% |
| Wither Leggings | Obsidian | 6,000,000 | 250 / 4 | 1.2987% | 2.4239% |
| Wither Leggings | Bedrock | 6,000,000 | 250 / 320 | 3.5343% | 4.6798% |
| Wither Boots | Gold | 2,500,000 | 170 / 2 | 1.0695% | 1.0695% |
| Wither Boots | Diamond | 2,500,000 | 170 / 2 | 1.0471% | 2.1056% |
| Wither Boots | Emerald | 2,500,000 | 170 / 4 | 2.9133% | 4.5337% |
| Wither Boots | Obsidian | 2,500,000 | 170 / 14 | 8.6993% | 12.1013% |
| Wither Boots | Bedrock | 2,500,000 | 170 / 480 | 7.5777% | 9.3812% |
| Wither Cloak Sword | Emerald | 4,500,000 | 230 / 1 | 0.5405% | 0.9122% |
| Wither Cloak Sword | Obsidian | 4,500,000 | 230 / 6 | 3.1041% | 3.9218% |
| Wither Cloak Sword | Bedrock | 4,500,000 | 230 / 480 | 5.6499% | 7.6391% |
| Wither Blood | Emerald | 2,500,000 | 210 / 2 | 1.0811% | 2.0336% |
| Wither Blood | Obsidian | 2,500,000 | 210 / 6 | 3.4168% | 4.5296% |
| Wither Blood | Bedrock | 3,000,000 | 210 / 480 | 6.2826% | 8.114% |
| One For All I | Obsidian | 2,000,000 | 290 / 1 | 0.3247% | 0.5614% |
| One For All I | Bedrock | 2,000,000 | 290 / 80 | 0.6283% | 0.986% |
| Soul Eater I | Diamond | 1,000,000 | 180 / 2 | 1.0471% | 1.9129% |
| Soul Eater I | Emerald | 1,000,000 | 180 / 6 | 4.3565% | 6.2398% |
| Soul Eater I | Obsidian | 1,000,000 | 180 / 14 | 8.2512% | 11.6524% |
| Soul Eater I | Bedrock | 2,000,000 | 180 / 800 | 11.9023% | 14.854% |
| Recombobulator 3000 | Obsidian / Bedrock | 6,000,000 | 250 / 2, 250 / 400 | 0.6494% / 4.4179% | 1.212% / 5.8498% |
| Fuming Potato Book | Emerald / Obsidian / Bedrock | 1m / 1m / 2m | 220 / 14, 175 / 14, 175 / 400 | 0.8055% / 4.5307% / 6.3349% | 1.2942% / 8.2512% / 7.8563% |
| Wither Catalyst | Gold / Diamond / Emerald / Obsidian / Bedrock | 1m…2m | 160 | 2.6738% / 2.6178% / 4.6885% / 8.7008% / 6.7765% | 4.1359% / 5.2694% / 5.6572% / 12.2243% / 7.9833% |
| Precursor Gear | Gold / Diamond / Emerald / Obsidian / Bedrock | 500k…2m | 140 | 3.7433% / 6.6211% / 7.4498% / 10.6103% / 20.6952% | 7.0087% / 8.4312% / 9.3084% / 14.6989% / 24.7179% |
| Enchanted Book (Thunderlord VII) | M7 Bedrock | 2,000,000 | 200 / 20 | 0.334% | 0.4247% |
| Fifth Master Star | M7 Obsidian / M7 Bedrock | 9,000,000 | 320 / 1, 320 / 30 | 0.1508% / 0.3118% | 0.1987% / 0.4185% |
| Master Skull - Tier 5 | M7 Bedrock | 32,000,000 | 250 / 24 | 0.3086% | 0.4416% |
| Master Skull - Tier 4 | M7 Obsidian | 8,000,000 | 250 / 4 | 0.7958% | 1.584% |
| Dark Claymore | M7 Bedrock | 150,000,000 | 360 / 10 | 0.072% | 0.1181% |
| Necron's Handle（M7 Bedrock） | M7 Bedrock | 100,000,000 | 380 / 18 | 0.1296% | 0.2003% |
| Implosion / Shadow Warp / Wither Shield（M7 Bedrock，各） | M7 Bedrock | 50,000,000 | 380 / 25 | 0.18% | 0.2781% |

- F7 普通保底：Wood 10 Undead + 15 Wither；Gold 20 Undead + 18 Wither；Diamond 30 Undead + 21 Wither；Emerald 40 Undead + 28 Wither；Obsidian 55 Undead + 35 Wither；Bedrock 70 Undead + 50 Wither。
- F7 普通 Bedrock 其他书（[WIKI] 原文）：Combo II 20.0554%→22.5585%；No Pain No Gain II 8.4197%→9.6841%；Last Stand II 22.2352%→25.2554%；Rejuvenate III 22.2352%→25.2554%；Ultimate Wise II 18.2524%→20.7762%；Ultimate Jerry III 14.0289%→16.0061%；Bank III 11.8289%→13.5129%；Wisdom II 11.8289%→13.5129%；Infinite Quiver VII 28.776%→33.9082%；Feather Falling VII 12.7309%→13.4839%；Goldor/Maxor/Storm the Fish 各 6.4313%→6.0113%。
- **F5/F6/F7/M 全量所有条目**（含每一种低阶附魔、每档 Q/W/Added Cost）官方 Wiki 有完整表，用于生成代码时请直接抓 `https://hypixelskyblock.minecraft.wiki/w/The_Catacombs_-_Floor_N/Loot?action=raw` 与 `.../Master_Mode_Loot?action=raw`（N=1..7）；本文件已覆盖全部重点装备、卷轴、核心材料与地牢高阶附魔，但未逐行抄写全部木/金/钻箱的普通书与 Essence 细目。

---

## 6. Dungeon Item ID 映射（给 `ItemRegistry.getItem`）

### 6.1 武器 / 工具

| 显示名 | 规范 Item ID | 别名 / 备注 |
|---|---|---|
| Dark Claymore | `DARK_CLAYMORE` | — |
| Terminator | `TERMINATOR` | 旧 YAML 也列 TERMINATOR；地牢化用 Dragon Essence，Cata 27 |
| Hyperion | `HYPERION` | — |
| Valkyrie | `VALKYRIE` | — |
| Astraea | `ASTRAEA` | — |
| Scylla | `SCYLLA` | — |
| Necron's Blade (Unrefined) | `NECRON_BLADE` | — |
| Giant's Sword | `GIANTS_SWORD` | 别写 `GIANT_SWORD`（已有 alias） |
| Livid Dagger | `LIVID_DAGGER` | — |
| Shadow Fury | `SHADOW_FURY` | 升级版 `STARRED_SHADOW_FURY` |
| Spirit Sceptre | `BAT_WAND` | 升级版 `STARRED_BAT_WAND`；**无 `SPIRIT_SCEPTRE` ID** |
| Last Breath | `LAST_BREATH` | 升级版 `STARRED_LAST_BREATH` |
| Fel Sword | `FEL_SWORD` | — |
| Flower of Truth | `FLOWER_OF_TRUTH` | — |
| Bonzo's Staff | `BONZO_STAFF` | 升级版 `STARRED_BONZO_STAFF` |
| Adaptive Blade | `STONE_BLADE` | 升级版 `STARRED_STONE_BLADE`；**不要与 `STONE_CHESTPLATE` 混淆** |
| Spirit Sword | `SPIRIT_SWORD` | — |
| Necromancer Sword | `NECROMANCER_SWORD` | — |
| Dreadlord Sword | `CRYPT_DREADLORD_SWORD` | 不是 `DREADLORD_SWORD` |
| Conjuring | `CONJURING_SWORD` | — |
| Silent Death | `SILENT_DEATH` | — |
| Soulstealer Bow | `CRYPT_BOW` | — |
| Machine Gun Shortbow | `MACHINE_GUN_BOW` | 旧名 Machine Gun Bow，ID 仍 BOW |
| Sniper Bow | `SNIPER_BOW` | — |
| Earthen Blade（Earth Shard） | `EARTH_SHARD` | 0.24.3 改名，API 名 Earthen Blade |
| Zombie Commander Whip | `ZOMBIE_COMMANDER_WHIP` | — |
| Wither Cloak Sword | `WITHER_CLOAK` | LEGENDARY? 当前 API 为 EPIC（见注） |
| Ice Spray Wand | `ICE_SPRAY_WAND` | 升级版 `STARRED_ICE_SPRAY_WAND` |
| Soulweaver Gloves | `SOULWEAVER_GLOVES` | — |
| Spirit Shortbow | `ITEM_SPIRIT_BOW` | 升级版 `STARRED_ITEM_SPIRIT_BOW`（LEGENDARY BOW, 210 Dmg, 100 Str; 升级 +220/+110） |
| Bonemerang | `BONE_BOOMERANG` | 升级版 `STARRED_BONE_BOOMERANG` |

### 6.2 盔甲 / 饰品 / 头盔

| 显示名 | 规范 Item ID |
|---|---|
| Shadow Assassin Helmet / Chestplate / Leggings / Boots / Cloak | `SHADOW_ASSASSIN_HELMET` / `SHADOW_ASSASSIN_CHESTPLATE` / `SHADOW_ASSASSIN_LEGGINGS` / `SHADOW_ASSASSIN_BOOTS` / `SHADOW_ASSASSIN_CLOAK`（Fragged 均加 `STARRED_` 前缀） |
| Adaptive Helmet / Chestplate / Leggings / Boots / Belt | `ADAPTIVE_HELMET` / `ADAPTIVE_CHESTPLATE` / `ADAPTIVE_LEGGINGS` / `ADAPTIVE_BOOTS` / `ADAPTIVE_BELT`（Fragged `STARRED_ADAPTIVE_*`） |
| Necron's Helmet / Chestplate / Leggings / Boots | `POWER_WITHER_HELMET` / `POWER_WITHER_CHESTPLATE` / `POWER_WITHER_LEGGINGS` / `POWER_WITHER_BOOTS` |
| Storm's Helmet / Chestplate / Leggings / Boots | `WISE_WITHER_HELMET` / `WISE_WITHER_CHESTPLATE` / `WISE_WITHER_LEGGINGS` / `WISE_WITHER_BOOTS` |
| Goldor's Helmet / Chestplate / Leggings / Boots | `TANK_WITHER_HELMET` / `TANK_WITHER_CHESTPLATE` / `TANK_WITHER_LEGGINGS` / `TANK_WITHER_BOOTS` |
| Maxor's Helmet / Chestplate / Leggings / Boots | `SPEED_WITHER_HELMET` / `SPEED_WITHER_CHESTPLATE` / `SPEED_WITHER_LEGGINGS` / `SPEED_WITHER_BOOTS` |
| Wither Helmet / Chestplate / Leggings / Boots | `WITHER_HELMET` / `WITHER_CHESTPLATE` / `WITHER_LEGGINGS` / `WITHER_BOOTS` |
| Necromancer Lord Helmet / Chestplate / Leggings / Boots | `NECROMANCER_LORD_HELMET` / `NECROMANCER_LORD_CHESTPLATE` / `NECROMANCER_LORD_LEGGINGS` / `NECROMANCER_LORD_BOOTS` |
| Bonzo's Mask / ⚚ | `BONZO_MASK` / `STARRED_BONZO_MASK`（显示名带 apostrophe） |
| Spirit Boots / ⚚ | `THORNS_BOOTS` / `STARRED_THORNS_BOOTS` |
| Spirit Mask / ⚚ | `SPIRIT_MASK` / `STARRED_SPIRIT_MASK`（EPIC/LEGENDARY HELMET：20/50 HP, 50/75 Def, 20/25 Int, 15/25 Spd） |
| Mender Helmet / Fedora / Crown | `MENDER_HELMET` / `MENDER_FEDORA` / `MENDER_CROWN` |
| Dark / Shadow / Wither Goggles | `DARK_GOGGLES` / `SHADOW_GOGGLES` / `WITHER_GOGGLES` |
| Sniper Helmet | `SNIPER_HELMET` |
| Skeleton Grunt / Soldier / Master / Lord 各件 | `SKELETON_<GRUNT|SOLDIER|MASTER|LORD>_<HELMET|CHESTPLATE|LEGGINGS|BOOTS>` |
| Zombie Soldier / Knight / Commander / Lord 各件 | `ZOMBIE_<SOLDIER|KNIGHT|COMMANDER|LORD>_<HELMET|CHESTPLATE|LEGGINGS|BOOTS>` |
| Rotten / Heavy / Super Heavy / Skeletor / Bouncy 各件 | `<ROTTEN|HEAVY|SUPER_HEAVY|SKELETOR|BOUNCY>_<HELMET|CHESTPLATE|LEGGINGS|BOOTS>` |
| Precursor Eye | `PRECURSOR_EYE`（LEGENDARY HELMET：222 HP, 222 Def, 222 Int，API stats） |
| Treasure Talisman / Ring / Artifact | `TREASURE_TALISMAN` / `TREASURE_RING` / `TREASURE_ARTIFACT` |
| Master Skull - Tier 1..10 | `MASTER_SKULL_TIER_1` … `MASTER_SKULL_TIER_10` |
| Catacombs Expert Ring / Wither Relic | `CATACOMBS_EXPERT_RING` / `WITHER_RELIC` |

### 6.3 卷轴 / 材料 / Essence / 杂项

| 显示名 | 规范 Item ID | 备注 |
|---|---|---|
| Necron's Handle | `NECRON_HANDLE` | LEGENDARY |
| Implosion / Wither Shield / Shadow Warp | `IMPLOSION_SCROLL` / `WITHER_SHIELD_SCROLL` / `SHADOW_WARP_SCROLL` | 三者全贴 = Wither Impact（无独立可交易 ID；`ULTIMATE_WITHER_SCROLL` 仅管理员/YouTube 物品） |
| Wither Catalyst | `WITHER_CATALYST` | RARE |
| Wither Blood | `WITHER_BLOOD` | EPIC REFORGE_STONE（Withered 重铸石） |
| Precursor Gear | 待核（API dump 无此 ID，Wiki 用 `PRECURSOR_GEAR` / 本地 `DungeonMob.DISPLAY_NAME_OVERRIDES` 未列） | 若注册请用 `PRECURSOR_GEAR` 并核对 API 名称 |
| Optical Lens | `OPTICAL_LENS` | RARE 重铸石；给 Precise；The Watcher 1.23% |
| Bonzo / Scarf / Thorn / Livid / Mimic Fragment | `BONZO_FRAGMENT` / `SCARF_FRAGMENT` / `THORN_FRAGMENT` / `LIVID_FRAGMENT` / `MIMIC_FRAGMENT` | 各 RARE |
| Spirit Bone / Spirit Wing / Spirit Stone | `SPIRIT_BONE` / `SPIRIT_WING` / 待核（API dump 无 Spirit Stone，按 `SPIRIT_STONE`） | Spirit Bone/Wing EPIC |
| Diamante's Handle / L.A.S.R.'s Eye / Jolly Pink Rock / Bigfoot's Bola | `GIANT_FRAGMENT_DIAMOND` / `GIANT_FRAGMENT_LASER` / `GIANT_FRAGMENT_BOULDER` / `GIANT_FRAGMENT_BIGFOOT` | API 名分别为 Diamante's Handle / L.A.S.R.'s Eye / Jolly Pink Rock / Bigfoot's Bola；合成四套 Wither 盔甲 |
| First…Fifth Master Star | `FIRST_MASTER_STAR` … `FIFTH_MASTER_STAR` | EPIC |
| Ancient Rose | `GOLEM_POPPY` | API 显示名 Ancient Rose，RARE；别用 `ANCIENT_ROSE` |
| Fel Pearl / Fel Skull / Fel Rose | `FEL_PEARL` / `FEL_SKULL` / `FEL_ROSE` | Fel Sword 合成用 Fel Pearl |
| Sadan's Brooch | `SADAN_BROOCH`? | 本地 `DungeonMob` override 名字用 `SADAN_BROOCH`；当前 API dump 无该 ID，落库前先验证 |
| Premium Flesh / Diamond Atom / Midas Jewel / Beating Heart / Ice Spray Wand | `PREMIUM_FLESH` / `DIAMOND_ATOM` / `MIDAS_JEWEL` / `BEATING_HEART` / `ICE_SPRAY_WAND` | 其中 Beating Heart 待验证 |
| Recombobulator 3000 / Auto Recombobulator 3000 | `RECOMBOBULATOR_3000` / `AUTO_RECOMBOBULATOR` | 后者 API 名 Auto Recombobulator 3000 |
| Hot / Fuming Potato Book | `HOT_POTATO_BOOK` / `FUMING_POTATO_BOOK` | — |
| Dungeon Orb / Revive Stone / Spirit Leap | `DUNGEON_STONE` / `REVIVE_STONE` / `SPIRIT_LEAP` | — |
| Goldor the Fish / Storm the Fish / Maxor the Fish | `GOLDOR_THE_FISH` / `STORM_THE_FISH` / `MAXOR_THE_FISH` | SPECIAL 彩蛋 |
| Undead Essence / Wither Essence / Spider Essence | `UNDEAD_ESSENCE` / `WITHER_ESSENCE` / `SPIDER_ESSENCE` | **API dump 无 Native ID**；当前仓库 `DungeonMob.java` 约定。保留这两个常量，确保 ItemRegistry 能建出 fallback。 |
| Ice / Diamond / Gold / Draconic Essence | `ICE_ESSENCE` / `DIAMOND_ESSENCE` / `GOLD_ESSENCE` / `DRACONIC_ESSENCE` | 现有 `DungeonMob` 用 `DRACONIC_ESSENCE`（显示 Draconic Essence）；Wiki 部分页写 Draconic Essence。 |

### 6.4 `ItemRegistry` 接入注意（结合当前代码）

- `loadYamlItems` 只注册 YAML 内物品；API 缓存项由 `loadItemsFromDatabase()` 读入，`putItem` 同时塞入原 ID/大写/小写。**新键必须用 API 规范 ID**，否则 `getItem` 找不到会走 Material fallback（COMMON、显示名由 ID 自动格式化，例如 `GIANTS_SWORD → Giants Sword` 还丢 apostrophe）。
- 现有 `resolveAlias` 已覆盖：`GIANT_SWORD→GIANTS_SWORD`，`NECRON_HELMET/CHESTPLATE/LEGGINGS/BOOTS→POWER_WITHER_*`。建议补：`SPIRIT_SCEPTRE→BAT_WAND`、`CONJURING→CONJURING_SWORD`、`DREADLORD_SWORD→CRYPT_DREADLORD_SWORD`、`SOULSTEALER_BOW→CRYPT_BOW`、`ADAPTIVE_BLADE→STONE_BLADE`、`SPIRIT_BOOTS→THORNS_BOOTS`、`STORM_HELMET/…→WISE_WITHER_*`、`GOLDOR_*→TANK_WITHER_*`、`MAXOR_*→SPEED_WITHER_*`。
- 带 `STARRED_` 前缀的 fragged 物品不要只靠 `ItemDefinition` 硬编码显示名；API 有独立行（如 `STARRED_SHADOW_FURY`），但 API `name` 仍无 `⚚` 前缀，需在 lore/显示名层加星标。
- `DungeonMob.DISPLAY_NAME_OVERRIDES` 当前写 `BONZO_MASK → "Bonzo Mask"`、`SADAN_BROOCH` 等，建议修正为 `"Bonzo's Mask"` 并确认 `SADAN_BROOCH` 的规范 ID。
- 现有 `WitherArmor.java` 里有 `WitherArmor` 四件定义（`WITHER_HELMET` 等）；`NecronArmor.java` 已有 `POWER_WITHER_*`，但缺少 Storm/Goldor/Maxor 的定义类，可直接复用同样模式。
- `ItemType` 中 `LONGSWORD`、`BOW`、`SWORD` 等应与 API `itemType` 对齐；Dark Claymore/Giant's Sword 的 `itemType=LONGSWORD`（不是 SWORD），在判断剑类附魔（Sharpness/Smite/Champion 等）时要单独包含 LONGSWORD。

---

## 7. 关键坑 / 已知冲突（核查用）

1. **Rarity 变动（0.27.3）**：Silent Death RARE→EPIC；Sniper Bow RARE→EPIC；Earthen Blade EPIC→RARE；Zombie Commander Whip EPIC→LEGENDARY；Skeleton Grunt EPIC→RARE；Skeleton Master EPIC→LEGENDARY；Skeletor EPIC→LEGENDARY；Skeleton Lord LEGENDARY→EPIC；Sniper Helmet RARE→EPIC。旧 `HypixelRecreation/configuration/skyblock/items/weapons.yml` 仍是旧稀有度和旧 stats，**不要拿该 YAML 覆盖 API 当前值**。
2. **API `stats={}` 不代表白板**：Conjuring、Dreadlord Sword、Silent Death、Soulstealer Bow、Machine Gun Shortbow、Sniper Bow、Earthen Blade、Zombie Commander Whip 及所有随机 dungeon armor 的干净基础值必须走 §1/§2 的 Wiki 缩放表。
3. **`Goldor's Armor` 总计**：当前逐件 API = **970 HP / 860 Def / 90 Int**（210/180/30, 310/275/20, 260/240/20, 190/165/20）；`Armor/Dungeon_Sets` 汇总表旧写 935/895，数值不一致，以逐件 API 为准。
4. **`Shadow Assassin Leggings` 单件传送回血**：当前为 **15 HP**（2026-06 改动）；旧资料“1% 最大生命”过时。
5. **`Super Heavy` Seismic Wave 减 CD**：Wiki 同页页首写每件 -5s、正文写 Tank 每件 -1s；`Armor/Dungeon_Sets` 写每件 -5s。实现前留配置项，默认取 -5s/件并标 TODO 实测。
6. **`Rotten Armor`**：Wiki 当前 InfoBox 的总 HP/Def/Str 范围与 Usage 逐件表相加不一致（如逐件 365 HP 对 InfoBox 252–378）；需实装前核对真实基础值，勿直接抄 InfoBox 总计。
7. **`Zombie Commander Whip` Strength**：API=5、页面 usage=5、Dungeon Stats 缩放表=6；当前按 5，等级缩放另算。
8. **`Shadow Assassin` Wither Essence**：0.27.3 汇总表 8×10% vs 单页 1×100%；本文件取 1×100%，若严格复刻更新日志可加开关。
9. **`Livid (Watcher)` Livid Fragment**：0.27.3 更新日志表写 10%，单页 `Livid (Watcher)` 写 **25%**；本文件取 25%，留开关。
10. **`Skeleton Grunt` / `Skeleton Soldier`**：Wiki InfoBox 总计与逐件 F1→F10 缩放表求和有数点出入（例如 Skeleton Soldier 的 F10 合计 170 HP vs InfoBox 上限 201）；本文件按 F1→F10 缩放表求和值写，并把区间标注给 UI/掉落生成器核验。
11. **`Wither Cloak Sword`**：当前 API rarity 为 **EPIC**，但显示名/掉落表常被放在 F7 史诗宝箱中；`HypixelRecreation` 也可能写 LEGENDARY，按 API EPIC。
12. **`Wither Armor` 来源**：不是 Boss 直接实体掉落，而是 F7 宝箱（Wither Helmet/Leggings/Boots/Cloak 等在列；Wither Chestplate 仅 Bedrock/Obsidian 高价行）+ 用 Boss 素材合成变体；不要在小怪掉落里塞 Wither 四套。
13. **Scalable 随机装备星级**：F5/F6/F7 宝箱出的装备可额外带 1–5 星；Normal 概率 10/5/3/2/1%，Master 翻倍 20/10/6/4/2%；另有 1% Recombobulator、1% Growth VI、1% Protection VI 预附。实现宝箱奖励时必须在结算瞬间 roll 这些，而不是固定白板。
14. **Full loot 表未逐条抄完部分**：F1/F4/F5/F7 关键行已完整覆盖装备/核心材料/高阶附魔；F2/F3/F6 的完整低阶附魔表与 M1–M7 所有小差异未逐行展开，wiki 子页 `/Loot`、`/Master_Mode_Loot` 原始 raw URL 可直接导入。`Precise` 是重铸不是附魔，`Earth Shard` 现名 `Earthen Blade`，`Bonzo's Mask` 带 apostrophe，这三个名称最容易写错。
```
