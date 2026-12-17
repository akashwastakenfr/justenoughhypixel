# Hypixel Catacombs UI / 菜单 / 台词 / 素材 / 音效调研（R1）

> 调研日期：2026-12-17。只读调研，结论可直接抄进实现。
> 主要来源：
> - 社区 Wiki 镜像（保留原 Wiki GUI tooltip 的 `data-minetip-*` 原始 `&`/`§` 文本）：<https://hypixelskyblock.minecraft.wiki/w/Mort>、`/w/Ophelia`、`/w/Malik`、`/w/The_Watcher`、`/w/Catacombs`、`/w/Dungeon_Score`、`/w/God_Potion`、`/w/The_Catacombs_-_Entrance`、`/w/Dungeon_Potion`
> - 商店/价格聚合（数据源 NEU）：<https://wiki.scd.wtf/Ophelia>
> - NEU 数据仓库：<https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO>（2026-12 抓取的 `items/*.json`、`constants/essenceshops.json`）
> - 社区模块源码（仅用于核对真实聊天原文/颜色）：SkyHanni `DungeonChatFilter.kt` / `DungeonCopilot.kt`、BloomModule `CustomEndInfo.js` / `floorSplits.js`、MeowAddons `chatcleanerlist.txt`、NoammAddons `DungeonListener.kt`、`AutoReady.java`（RGA）
> - 本仓库现有实现：`DungeonFloorMenu.java`、`OpheliaShopMenu.java`、`MalikMenu.java`、`DungeonReadyMenu.java`、`DungeonInstance.java`、`BossArena.java`、`HypixelRuntime/configuration/resourcepacks/ravengard/.../sounds.json`
>
> 记号：`§` 即旧版颜色码；空行用 `<空>` 表示。Wiki HTML 里偶见 `§7§7` 这类重复码，是旧版颜色残留，已尽量合并；涉及自定义字体的符号（✦ 等）保留现有实现写法并注明。

---

## 0. 先看：与现有实现相比必须修正/补齐的点

| 项 | 研究结论 | 现有实现 |
|---|---|---|
| F7 的 Boss 行 | `§7Boss: §cMaxor, Storm, Goldor and Necron§a ✔`（Master 加 `§c§lMASTER §r`），不是 `The Wither Lords`；`The Wither Lords` 只用于副标题 | `DungeonFloors.bossName` + 现有拼接，需确认输出该 4 人列表 |
| Master 条件 | F1 `Catacombs Level XXV`(25)、F2 XXVI、F3 XXVIII、F4 XXX、F5 XXXII、F6 XXXIV、F7 XXXVI；入口不显示 | 已一致（XXV…XXXVI） |
| Auto Ready Up tooltip | 普通页最后一行 `Currently: §cDisabled!`（带 `!`）；Master 页是 `Currently: §cDisabled`（无 `!`），且文案为 `§a§c§lMM§c/§cCatacombs`（`MM` 为自定义字体/图标占位） | 只有普通文案，Master 未区分 |
| 地牢内 Ready Up 标题 | 社区 AutoReady 源码按 `chestName.contains("Catacombs -")` 匹配，真实标题应是 `Catacombs - Entrance` / `Catacombs - Floor …`，不是 `Ready Up` | 用了 `Ready Up` |
| Ophelia 解锁 | 严格按楼层完成度渐进解锁并整体前移槽位（见 §3.2）；现有代码 `isUnlocked` 永远 true 且槽位固定 | 固定槽位 + 全部解锁，需要改 |
| Cleaver | Wiki Shop 表 + NEU 配方明确有 `Cleaver` 8,000 Coins，也是 `Super Cleaver` 的交换材料；但当前 Wiki 的 6 行 GUI 截图/槽位里没有 Cleaver 槽 | 完全没卖 Cleaver |
| Dungeonbreaker | 成本 `§d500 Wither Essence`，且需 F3 完成 | 注释知道但购买仍扣 500,000 Coins |
| 金色 Boss 头交换 | 7 个 Golden Boss Head，各 1 Gold Essence，按 Boss Collection 等级解锁；不在 Wiki 6 行 GUI 槽位里，但属于 Ophelia 商店交易表 | 未实现 |
| Malik Essence Crafting 父菜单 | 真实箱子标题是 `Upgrade Item`（Wiki `GRID 2`），`Go Back` lore `To Dungeon Blacksmith`；现有代码标题写成 `Essence Crafting` | 标题不同 |
| Malik 子菜单 | 现有代码 `Convert to Dungeon Items` / `Upgrade Items` 点击只发聊天；真实是进入 `Convert to Dungeon Item` / `Upgrade Item` 放物品界面（22 槽 Anvil、31 槽 Barrier）。Undead/Wither Essence Shop 也需要完整条目与升级价格 | 只有摘要两格 |
| 地牢内 God Potion | 地牢内不能喝 God Potion（已有药水效果被暂停并储存）；每局只能喝/泼 1 瓶 Dungeon Potion；`You can no longer consume or splash any potions...` 原文见 §4 | 现有 `DungeonPotionItem` 用自定义文案；GodPotion 在副本内直接拒绝 |
| NPC 坐标 | 2026-12 最新：Catacombs Entrance 的 Mort/Ophelia/Malik 全部迁移（见 §1.7） | 部分还是旧坐标 |
| 真·Boss 击杀聊天 | 结算行 `☠ Defeated <boss> in <time>`；Watcher 之后还有 `You have proven yourself. You may pass.` | 现有 `☠ Defeated <boss>!` 与 Wiki 结算不同，见 §4.6 |

---

## 1. Mort 的「Catacombs Gate」及子菜单（精确槽位/tooltip）

所有菜单底材：`BLACK_STAINED_GLASS_PANE`，名称空格 `" "`。行数按 6 行（54 槽）或 4 行（36 槽）。下面标题/lore 全部可直接转 MiniMessage。

### 1.1 Catacombs Gate —— 普通页（6 行，标题 `Catacombs Gate`）

| 槽 | 物品/图标 | 标题（legacy） | 关键 lore |
|---|---|---|---|
| 11 | 自定义头颅/PNG `The Catacombs - Entrance.png`（fallback `IRON_DOOR`） | `§aThe Catacombs §8- §eEntrance` | 见 §1.2 |
| 12 | 自定义头颅 `The Catacombs - Floor I.png`（fallback `ZOMBIE_HEAD`） | `§aThe Catacombs §8- §eFloor I` | 见 §1.2 |
| 13–15 | 同上 Floor II–IV | `§aThe Catacombs §8- §eFloor II/III/IV` | 见 §1.2 |
| 21–23 | 同上 Floor V–VII | `§aThe Catacombs §8- §eFloor V/VI/VII` | 见 §1.2 |
| 40 | `Redstone Key.png`（fallback `REDSTONE_BLOCK`） | `§cMaster Mode` | `§8§oLike normal Dungeons... but` / `§8§omore hardcore.` / `<空>` / `§eClick to toggle!` |
| 45 | `NETHER_STAR` | `§aDungeon Classes` | `§7View and select a dungeon class.` / `<空>` / `§aCurrently Selected: §b<class>` / `<空>` / `§eClick to open!` |
| 48 | `REDSTONE_BLOCK` | `§aFind a Party` | `§7Use the Party Finder to join a` / `§7party queued for the dungeon.` / `<空>` / `§eClick to browse!` |
| 49 | `BARRIER` | `§cClose` | 无 lore |
| 50 | `RED_STAINED_GLASS`（关闭时；开启时按现有实现用 `LIME_STAINED_GLASS`） | `§aToggle Auto Ready Up` | `§7Auto ready up when joining §aThe` / `§aCatacombs §7if you have the` / `§7requirements, so you don't have` / `§7to!` / `<空>` / `§7Currently: §cDisabled!` / `<空>` / `§eClick to toggle!` |
| 52 | `OAK_SIGN` | `§aCatacombs Profile` | `§7View your statistics, best` / `§7performances, and more for §cThe` / `§cCatacombs§7!` / `<空>` / `§eClick to view!` |
| 53 | `REDSTONE_TORCH` | `§aDungeon Rules and Tips` | `§7SkyBlock Dungeons has special` / `§7rules! Some things inside` / `§7Dungeons work differently than` / `§7they do in regular SkyBlock.` / `§7This menu describes the list of` / `§7changes!` / `<空>` / `§eClick to view!` |

### 1.2 各层 tooltip（普通 Entrance–F7）

统一模板（行间 `\n`）：

```text
§7Dungeon Size: §b<SIZE>
§7Party size: §92-5
<空>
§7<Mini-Boss|Boss>: §c<BOSS>[§a ✔ 或 无 ✔]
§8<TYPE 副标题>
§7<描述 2–3 行>
<空>
§7Requires: §bCombat Level XV | §dCatacombs Level <ROMAN>
<空>
§eClick to queue for dungeon!        ← 满足等级
§cCatacombs level too low!           ← 不满足等级（Wiki 截图态）
```

| 层 | SIZE | Boss 行 | `§8` 副标题与描述 | Requires |
|---|---|---|---|---|
| Entrance | `Tiny` | `§7Mini-Boss: §cThe Watcher` | `§8Stalker` / `§7This strange creature is roaming the` / `§7Catacombs to add powerful adventurers to` / `§7its collection.` | `§bCombat Level XV` |
| F1 | `Tiny` | `§7Boss: §cBonzo` | `§8New Necromancer` / `§7Involved in the dark arts due to his` / `§7parents' insistence. Originally worked as` / `§7a Circus clown.` | `§dCatacombs Level I` |
| F2 | `Small` | `§7Boss: §cScarf` | `§8Apprentice Necromancer` / `§7First of his class. His teacher said he` / `§7will do "great things".` | `§dCatacombs Level III` |
| F3 | `Small` | `§7Boss: §cThe Professor` | `§8Professor` / `§7Despite his great technique, he failed` / `§7the Masters exam three times. Works from 8` / `§7to 5. Cares about his students.` | `§dCatacombs Level V` |
| F4 | `Small` | `§7Boss: §cThorn` | `§8Shaman Necromancer` / `§7Powerful Necromancer that specializes in` / `§7animals. Calls himself a vegetarian, go` / `§7figure.` | `§dCatacombs Level IX` |
| F5 | `Medium` | `§7Boss: §cLivid` | `§8Master Necromancer` / `§7Strongly believes he will become the` / `§7Lord one day. Subject of mockeries, even` / `§7from his disciples.` | `§dCatacombs Level XIV` |
| F6 | `Medium` | `§7Boss: §cSadan` | `§8Necromancer Lord` / `§7Necromancy was always strong in his` / `§7family. Says he once beat a Wither in a` / `§7duel. Likes to brag.` | `§dCatacombs Level XIX` |
| F7 | `Large` | `§7Boss: §cMaxor, Storm, Goldor and Necron` | `§8The Wither Lords` / `§7Disciples of the Wither King. Inherited` / `§7the Catacombs eons ago. Never defeated,` / `§7feared by anything living AND dead.` | `§dCatacombs Level XXIV` |

> Wiki tooltip 显示的 Boss 行末尾实际带 `§a ✔`（如 `§7Boss: §cBonzo§a ✔`）；仅在已击败/可击败时显示？截图里 8 个普通层全部有 `§a ✔`，Master 页也全部有。照抄即可。

### 1.3 Catacombs Gate —— Master Mode 页（6 行）

切到 Master 页后槽位：**12–15、21–23**（槽 11 空）。标题模板：

`§a§lMASTER MODE§r§a Catacombs §8- §eFloor <ROMAN>`

- Boss 行：`§7Boss: §c§lMASTER §r§c<boss>&a ✔`
- 其它（SIZE/Party size/副标题/描述/空行）与普通页完全一致。
- Requires 替换为 Master 表；最后一行同样 `§eClick to queue for dungeon!` / `§cCatacombs level too low!`。

| 层 | 槽 | Requires | Boss 名（`§c§lMASTER §r§c` 后） |
|---|---|---|---|
| M1 | 12 | `§dCatacombs Level XXV` | `Bonzo` |
| M2 | 13 | `§dCatacombs Level XXVI` | `Scarf` |
| M3 | 14 | `§dCatacombs Level XXVIII` | `The Professor` |
| M4 | 15 | `§dCatacombs Level XXX` | `Thorn` |
| M5 | 21 | `§dCatacombs Level XXXII` | `Livid` |
| M6 | 22 | `§dCatacombs Level XXXIV` | `Sadan` |
| M7 | 23 | `§dCatacombs Level XXXVI` | `Maxor, Storm, Goldor and Necron` |

Master 页右下按钮差异（其余槽位/图标相同）：

| 槽 | 改动 |
|---|---|
| 40 | 标题 `§aMaster Mode`（普通页为 `§cMaster Mode`），lore 完全同 |
| 50 | `§7Auto ready up when joining §a§c§lMM§c/§cCatacombs§7 if you have the` / `§7requirements, so you don't have to!` / `<空>` / `§7Currently: §cDisabled` / `<空>` / `§eClick to toggle!`（注意：无 `!`；`MM` 是资源包字形） |
| 52 | `§7View your statistics, best` / `§7performances, and more for` / `§cMaster Mode Catacombs§7!` / `<空>` / `§eClick to view!` |

### 1.4 Dungeon Classes（4 行，标题 `Dungeon Classes`）

槽位：职业 **11–15**；`Go Back` **30**（`ARROW`，`§aGo Back`，lore `§7To Catacombs Gate`）；`Close` **31**（`BARRIER`，`§cClose`）。

| 槽 | 职业 | 图标（Wiki 图片） | 标题 | 额外属性行（在 Class Passives 前） |
|---|---|---|---|---|
| 11 | Healer | `Splash_Potion_of_Healing.png` → `SPLASH_POTION` | `§7[Lvl 0] §aHealer` | 无（直接 `§f§lClass Passives§r`） |
| 12 | Mage | `Blaze_Rod.png` → `BLAZE_ROD` | `§7[Lvl 0] §aMage` | `§7Intelligence: §a+250` + `<空>` |
| 13 | Berserk | `Iron_Sword.png` → `IRON_SWORD` | `§7[Lvl 0] §aBerserk` | `§7Melee Damage: §c+§c30%` + `<空>` + `§7Walk Speed: §a+30` + `<空>` |
| 14 | Archer | `Bow.png` → `BOW` | `§7[Lvl 0] §aArcher` | `§7Arrow Damage: §c+§c120%` / `§7Melee Damage: §c-§c25%` + `<空>` |
| 15 | Tank | `Leather_Tunic.png` → `LEATHER_CHESTPLATE` | `§7[Lvl 0] §aTank` | `§7Health: §a+100` / `§7Defense: §a+50` + `<空>` |

公共结尾（接在 Ghost Abilities 两行之后）：

```text
<空>
§aAll positive bonus stats are doubled if
§aonly 1 player uses this class in a dungeon.
<空>
§eClick to select!
```

各职业 lore（精确，含空行；`§8∙ ` 前缀为圆点）：

```text
=== Healer ===
§f§lClass Passives§r
§8∙ §aRenew
§8∙ §aHealing Aura
§8∙ §aRevive
§8∙ §aOrbies
§8∙ §aSoul Tether
§8∙ §aOverheal
<空>
§f§lDungeon Orb Abilities§r
§8∙ §6Healing Circle
§8∙ §6Wish
<空>
§f§lGhost Abilities§r
§8∙ §fHealing Potion
§8∙ §fRevive Self
<公共结尾>

=== Mage ===
§7Intelligence: §a+250
<空>
§f§lClass Passives§r
§8∙ §aMage Staff
§8∙ §aEfficient Spells
<空>
§f§lDungeon Orb Abilities§r
§8∙ §6Guided Sheep
§8∙ §6Thunderstorm
<空>
§f§lGhost Abilities§r
§8∙ §fPop-up Wall
§8∙ §fFireball
<公共结尾>

=== Berserk ===
§7Melee Damage: §c+§c30%
<空>
§7Walk Speed: §a+30
<空>
§f§lClass Passives§r
§8∙ §aBloodlust
§8∙ §aLust for Blood
§8∙ §aIndomitable
§8∙ §aWeapon Master
<空>
§f§lDungeon Orb Abilities§r
§8∙ §6Throwing Axe
§8∙ §6Ragnarok
<空>
§f§lGhost Abilities§r
§8∙ §fStrength Potion
§8∙ §fGhost Axe
<公共结尾>

=== Archer ===
§7Arrow Damage: §c+§c120%
§7Melee Damage: §c-§c25%
<空>
§f§lClass Passives§r
§8∙ §aDoubleshot
§8∙ §aBone Plating
§8∙ §aBouncy Arrows
<空>
§f§lDungeon Orb Abilities§r
§8∙ §6Explosive Shot
§8∙ §6Machine Gun Bow
<空>
§f§lGhost Abilities§r
§8∙ §fStun Bow
§8∙ §fHealing Bow
<公共结尾>

=== Tank ===
§7Health: §a+100
§7Defense: §a+50
<空>
§f§lClass Passives§r
§8∙ §aProtective Barrier
§8∙ §aTaunt
§8∙ §aDiversion
§8∙ §aDefensive Stance
<空>
§f§lDungeon Orb Abilities§r
§8∙ §6Seismic Wave
§8∙ §6Castle of Stone
<空>
§f§lGhost Abilities§r
§8∙ §fStun Potion
§8∙ §fAbsorption Potion
<公共结尾>
```

> 说明：Wiki 只列能力名，不列数值。正式数值见各职业 Wiki 页（如 Healer `Healing Circle` 现为 1%/s，2026-06 削弱；本表是菜单原文）。

### 1.5 Catacombs Profile（6 行，标题 `Catacombs Profile`）

**普通（未游玩锁定态）**：图标 `The_Catacombs_-_Entrance.png` / `The_Catacombs_-_Floor_<ROMAN>.png`；槽位与标题：

| 槽 | 标题 |
|---|---|
| 11 | `§cThe Catacombs §8- §eEntrance` |
| 12–15 | `§cThe Catacombs §8- §eFloor I/II/III/IV` |
| 21–23 | `§cThe Catacombs §8- §eFloor V/VI/VII` |

每格 lore 完全相同：

```text
<空>
§7Play this floor once to unlock
§7stats for it!
<空>
§cLOCKED
```

**Master 页 Profile**：槽位 **12–15、21–23**（无 Entrance），图标未解锁时为 `Gray Dye`（`GRAY_DYE`），标题 `§cMaster Mode Catacombs §8- §eFloor I…VII`，lore 同上。

两个 Profile 子页底部：`Go Back` **48**（lore `§7To Catacombs Gate`）、`Close` **49**。已游玩层的真实 lore 是各层最佳时间/分数/通关次数等动态统计（本调研未找到固定模板，现有实现保留 LOCKED 即可）。

### 1.6 Dungeon Rules and Tips（6 行，标题 `Dungeon Rules and Tips`）

| 槽 | 图标（Wiki） | 标题 | fallback 材质 |
|---|---|---|---|
| 20 | `Command_Block.png` | `§aGeneral Changes` | `COMMAND_BLOCK` |
| 21 | `Diamond_Sword.png` | `§aCombat Changes` | `DIAMOND_SWORD` |
| 22 | `Enchanting_Table.png` | `§aEnchantment Changes` | `ENCHANTING_TABLE` |
| 23 | `Ghost_Minion_Skin.png`（头颅） | `§aDeath Rules` | `SKELETON_SKULL` |
| 24 | `Sign.png` | `§aTips` | `OAK_SIGN` |

底部：`Go Back` **48**（`§7To Catacombs Gate`）、`Close` **49**。

**General Changes**

```text
§8∙ §7Cannot warp to private island while in
§7Dungeons.
§8∙ §7Horses and other mounts cannot be
§7spawned.
§8∙ §7Shops inside Dungeons take directly
§7from your §cbank§7. You do not have a
§7Coin Purse.
§8∙ §7Your §aDrop §7key triggers your §aUltimate
§7Class Ability§7.
§8∙ §7Your §aDrop Stack §7keys trigger your
§7normal §aClass Ability§7.
§8∙ §7You gain §b5 §7+ §b1% §7of your maximum
§7mana back every time you hit an
§7enemy with a sword or bow.
```

**Combat Changes**

```text
§8∙ §7Any §f✦ Speed §7above §a100 §f✦ Speed §7is
§7nerfed by §e33.3%§7.
§8∙ §7Arrows deal reduced knockback.
§8∙ §7Damage against bosses is reduced
§7above certain thresholds.
```

**Enchantment Changes**

```text
§8∙ §7§aDragon Tracer §7Enchantment is
§7disabled.
§8∙ §7§aAuto-pickup perk is disabled.
§8∙ §7Healing from the §aVampirism
§7§aEnchantment is nerfed §e10x§7.
§8∙ §7The Venomous §7Enchantment's
§7slowness effect is heavily nerfed.
```

**Death Rules**

```text
§8∙ §7Dying turns you into a §aGhost§7,
§7granting special abilities. Ghosts can
§7be revived during the course of a
§7Dungeon.
§8∙ §7If you leave during a Dungeon run,
§7you can still return as a Ghost and
§7be revived.
```

**Tips**

```text
§8∙ §7Try to use all §a5 Classes §7in your
§7party to gain §aClass bonuses§7!
§8∙ §7When opening doors, players playing
§7as §aTanks §7should go first. Opening
§7doors is dangerous!
§8∙ §7Monsters with §e⟪ ⟫ §7next to their
§7name should be killed as soon as
§7possible!
§8∙ §7Dungeons are §e§ofilled §7with secrets.
§7Keep your eyes peeled!
§8∙ §7Even if you die and become a Ghost,
§7use your §aGhost Abilities §7to help your
§7team until you are revived!
§8∙ §7Always keep your §6Dungeon Orb §7in
§7your hotbar! It magically adjusts to
§7fit your Dungeon class, allowing you
§7to activate class-specific abilities!
§8∙ §7§9Superboom TNT §7can be used to blow
§7up cracked walls and crypts!
```

> `§e⟪ ⟫` 在 Wiki 原文是私有字形 `§e﴾ ﴿`；`§e§ofilled` 的双码即原文（意思是斜体 filled）。`§f✦ Speed` 原文也为私有字形，现有实现用 `✦` 即可。

### 1.7 Party Finder / Search Settings / Group Builder（Mort 同页，6/4/6 行）

**Party Finder**（6 行，标题 `Party Finder`）

| 槽 | 图标 | 标题 | lore |
|---|---|---|---|
| 10 | 玩家头颅 | `§bPlayer's Party` | `§7Dungeon: §bThe Catacombs` / `§7Floor: §b<floor>` / `<空>` / `§7Members:` / ` §7Player§f: §e<class>§b (§e0§b)` / ` §8Empty` ×4 / `<空>` / `§eClick to join!` |
| 45 | `REDSTONE_BLOCK` | `§aStart a new queue` | `§7Queue up with other players to` / `§7defeat a Dungeon.` / `<空>` / `§eClick to queue!` |
| 46 | `EMERALD_BLOCK` | `§aRefresh` | `§7Refresh the list of active` / `§7groups matching your search.` / `<空>` / `§eClick to refresh!` |
| 48 | `ARROW` | `§aGo Back` | `§7To Catacombs Gate` |
| 49 | `BARRIER` | `§cClose` | — |
| 50 | `NETHER_STAR` | `§aSearch Settings` | `§7Change your search settings to` / `§7find groups suited to you!` / `<空>` / `§aDungeon: §bAny` / `§aFloor: §bAny` / `§aSearch text: §fNone!` / `§aClass Level: §f0-50` / `§aDungeon Level: §f0-50` / `<空>` / `§eClick to open!` |

**Search Settings**（4 行，标题 `Search Settings`；底部 30 `Go Back`→`§7To Party Finder`，31 `Close`）

| 槽 | 图标 | 标题 | lore（`<空>` 前是说明，后是当前值 + `§eClick to change!`） |
|---|---|---|---|
| 10 | `GRASS_BLOCK` | `§aSelect Floor` | `§7Allows you to change your` / `§7selected floor number.` / `<空>` / `§aCurrently Selected: §bAny` / `<空>` / `§eClick to change!` |
| 11 | `ORANGE_STAINED_GLASS_PANE` | `§aSelect Dungeon Type` | `§7Allows you to change your` / `§7selected dungeon type.` / `<空>` / `§aCurrently Selected: §bAny` / `<空>` / `§eClick to change!` |
| 12 | `BLAZE_ROD` | `§aSelect Class Level` | `§7Allows you to search for groups` / `§7between the specified class` / `§7level range.` / `<空>` / `§aCurrently Selected: §b0-50` / `<空>` / `§eClick to change!` |
| 14 | `DIAMOND_SWORD` | `§aSelect Dungeon Level` | `§7Allows you to search for groups` / `§7between the specified dungeon` / `§7level range.` / `<空>` / `§aCurrently Selected: §b0-50` / `<空>` / `§eClick to change!` |
| 15 | `OAK_SIGN` | `§aEnter Search` | `§7Allows you search for groups` / `§7that contain certain keywords.` / `<空>` / `§aCurrent search: §fNone!` / `<空>` / `§eClick to change!` |
| 16 | `PAPER` | `§aSort Groups` | `§7Change the order of groups in` / `§7the menu.` / `<空>` / `§aCurrently Selected: §bRecently Created` / `<空>` / `§eClick to change!` |

**Group Builder**（6 行，标题 `Group Builder`）

| 槽 | 图标 | 标题 | lore |
|---|---|---|---|
| 11 | `The_Catacombs_-_Floor_I.png` | `§aSelect Dungeon Type` | `§7Allows you to change your` / `§7selected dungeon type.` / `<空>` / `§aCurrently Selected: §bThe Catacombs` / `<空>` / `§eClick to change!` |
| 12 | `The_Catacombs_-_Entrance.png` | `§aSelect Floor` | `§7Allows you to change your` / `§7selected floor number.` / `<空>` / `§aCurrently Selected: §bEntrance` / `<空>` / `§eClick to change!` |
| 13 | `PAPER` | `§aSet Group Note` | `§7Set a note to let everyone know` / `§7what your group plans to do!` / `<空>` / `§aCurrent Note:` / `§fNone!` / `<空>` / `§eClick to change!` |
| 14 | `NETHER_STAR` | `§aSet Class Level Required` | `§7Add a class level requirement to` / `§7the group so only players that` / `§7have a class above the desired` / `§7level will be able to join.` / `<空>` / `§aCurrent Level Required:` / `§fNone!` / `<空>` / `§eClick to change!` |
| 15 | `Dungeon Level Requirement.png`（Wiki 用 `The_Catacombs.png`） | `§aSet Dungeon Level Required` | `§7Add a dungeon level requirement` / `§7to the group so only players` / `§7that have the desired dungeon` / `§7level will be able to join.` / `<空>` / `§aCurrent Level Required:` / `§fNone!` / `<空>` / `§eClick to change!` |
| 31 | `ARROW` | `§aGo Back` | `§7To Party Finder` |
| 32 | `EMERALD_BLOCK` | `§aConfirm Group` | `§7Open up your group so other` / `§7players can start joining!` / `<空>` / `§eClick to confirm!` |

### 1.8 Mort / Ophelia / Malik：NPC 台词、全息、坐标

**坐标（2026-12 最新，单位：方块中心；NEU 为取整坐标）**

| NPC | 位置 | 最新坐标（Wiki） | 备注 |
|---|---|---|---|
| Mort | Catacombs Entrance | `-100.5, 31, -124.5`（Infobox 写 `-124`，History 写 `-124.5`） | 2026-12-08 0.28 从 `-88.5, 55, -128.5` 迁来 |
| Ophelia | Catacombs Entrance | `-93.5, 31, -121.5` | 2026-12-08 0.28 从 `-85.5, 55, -139.5` 迁来 |
| Malik | Catacombs Entrance | `-108.5, 32, -122` | 新入口区 |
| Mort | Dungeon Hub | `-61.5, 123, 0.5` | NEU `-62,123,0` |
| Ophelia | Dungeon Hub | `-49.5, 119, -9.5` | NEU `-50,119,-10` |
| Malik | Dungeon Hub | `-49.5, 119, 10.5` | NEU `-50,119,10` |

**全息**：Wiki 未收录全息原文。现有实现（仅作参考，不要当真实原文）：Dungeon Hub 三人均 `<名字>` + `<yellow><bold>CLICK`（Mort `§7Mort`，Ophelia `§dOphelia`，Malik `§6Malik`）；起点房 Mort 为 `§7Mort` + `§e§lCLICK TO READY`。

**NPC 聊天格式**：`§e[NPC] §b<Name>§f: §r<text>`（Mort 名字在 SkyHanni 原文中就是 `§bMort`；Ophelia/Malik 名字颜色 Wiki 表格未给码，照同模板用 `§bOphelia` / `§bMalik`）。

**Mort 台词（Wiki 逐行）**

- 首次交互：
  - `§e[NPC] §bMort§f: §rHey [player], welcome to The Catacombs!`
  - `...: §rWe hope you have a long stay!`
  - `...: §rPreferably, an eternal adventure.`
  - `...: §rOur forces are made of rotting adventurers.`
  - `...: §rA party of 5 players is crucial.`
  - `...: §rTime to make friends.`
- 低于 Combat XV：
  - `...: §rWanderer!`（原文此处缺冒号：`[NPC] Mort Wanderer!`）
  - `...: §rSave your own skin, seek challenge elsewhere first.`
  - `...: §rYou need Combat Level XV before leading a dungeon.`
- 开始副本（地牢内进入起点房）：
  - `§e[NPC] §bMort§f: §rHere, I found this map when I first entered the dungeon.`
  - `§e[NPC] §bMort§f: §rYou should find it useful if you get lost.`
  - `§e[NPC] §bMort§f: §rGood luck.`
  - `§e[NPC] §bMort§f: §rTalk to me to change your class and ready up.`
- 无 Dungeon Orb（Entrance–F2）：
  - `§e[NPC] §bMort§f: §rDon't forget your §6Dungeon Orb§r!`
  - `§e[NPC] §bMort§f: §rYou claimed §6Dungeon Orb§r!`（Wiki 把 `You claimed Dungeon Orb!` 记为系统行）
  - `§e[NPC] §bMort§f: §rIt gives each class §a2 unique abilities §rinside Dungeons!`
  - `§e[NPC] §bMort§f: §rRight click the Orb for spells, and Left click (or Drop) to use your Ultimate!`
- 持有 Saul's Recommendation：
  - `Welcome back. Are you here to enter The Catacombs again?` / `WHAT? You want to go in alone? I simply cannot allow that to happen.` + 选项 `[Have a look at this letter.]`
  - 选后：`Hmm, what's this?` / `I see.. you have a recommendation letter from Saul. Well, I guess its OK then, I suppose.` / `I'll allow you to enter The Catacombs alone from now on.` / `However, let me give you an explicit final warning.` / `The Dungeon you will enter will be exactly the same difficulty as if you joined with a party.` / `After all, The Catacombs won't go easy on you just because you're on your own.` / `You have been warned. I wish you the best of luck.`
- Abiphone（可选）：Mort 要 `Saving Grace` → 失败 → 再要 `Spirit Bone` → 给联系人。关键行：`✆ You do know I am dead, right?` / `✆ Could you give me a Saving Grace? No particular reason.` / `✆ Yeah that didn't work.` / `✆ Could you maybe give me a Spirit Bone?`

**Ophelia 台词（Wiki）**

- 首次交互：
  - `[NPC] Ophelia: These Catacombs hold many riches, powerful items and great experience.`
  - `[NPC] Ophelia: My trick? I make coins from the others' greed.`
  - `[NPC] Ophelia: Are you interested in buying anything?`
- Garden 访客：`Restocking, restocking!`；完成：`Thanks! I'm headed back to my shop, hope to see you there soon!`；拒绝：`I see. Hopefully next time I see you, you won't be needing anything that requires anything from me...`
- Abiphone：要 `Catacombs Expert Ring`（`✆ Hmph. I don't know.` / `✆ I'm really busy.` / `✆ I like collecting rings. There is one I've been wanting for a while now.` / `✆ Have you heard of the Catacombs Expert Ring?` / `✆ For real?` / `✆ Here take my contact, and thank you!`）；不满足：`✆ You don't have what I need, nice try!`

**Malik 台词（Wiki）**

- 首次交互：
  - `[NPC] Malik: Hello.`
  - `[NPC] Malik: The Catacombs are an old maze under the island.`
  - `[NPC] Malik: Tunnels in the caves were created to bury victims of the Calamity.`
  - `[NPC] Malik: An evil force took control of the graves.`
  - `[NPC] Malik: Corpses are raised into a powerful army fueled by pain, misery and anguish.`
  - `[NPC] Malik: Anyway!`
  - `[NPC] Malik: If you find gear inside, I can upgrade it for you!`
- Abiphone：要 `5,000 Undead Essence`；不满足：`You don't have enough Undead Essence.` / `I asked for 5,000 of it.` / `Come back when you've got enough.`；满足：`Thank you.` / `Here's my contact.` / `I wish you the best of luck in The Catacombs.` / `Try to stay alive, for both your sake and mine - I don't feel like expending the minimal effort required to remove you from my contacts.`

---

## 2. 地牢内桥段：Ready Up 菜单与「Start Dungeon?」

> 这一块 Wiki 没有独立 UI 页（`Mort/UI` 只含外面 8 个界面）。以下把**源码/补丁可验证的事实**与**现有实现沿用布局**分开标注，别把后者当 100% 真实原文。

### 2.1 已验证事实

- 右键起点房 Mort 打开箱子菜单；**箱子标题包含 `Catacombs -`**（AutoReady 源码：`chestName.contains("Catacombs -")`），实际形如 `Catacombs - Entrance` / `Catacombs - Floor I`（不是 `Ready Up`）。
- 每个队员有一个 **Player Head**（物品显示名包含玩家名）；**该头颅正下方 +9 槽（下一行同列）** 是对应的准备状态染色玻璃，显示名为 **`Not Ready`** 或 **`Ready`**（AutoReady 源码先找 `slotName.contains(playerName)` 的槽，再 `i += 9` 找 `Not Ready` 并点击）。
- 点击自己对应的状态玻璃切换准备；**点击自己已经选中的职业也可以 ready up**（2023-06-07 补丁：「You can now ready up by clicking your already selected class in Dungeons.」）。
- 菜单里也有 **Auto Ready Up** 开关（0.19.3 补丁：「option in the Mort and Kuudra Gatekeeper menus, as well as the ready-up menus in the instances」）。
- 全员准备/发起开始时，客户端模块会见到一个 **标题包含 `Start Dungeon?` 的箱子**，里面有一个显示名为 **`Start Dungeon?`** 的按钮（AutoReady 源码：`chestName.contains("Start Dungeon?")` 且 `slotName.equals("Start Dungeon?")`，点击它）。
- 地牢内 Mort 会给没有 Orb 的玩家发 Orb，台词同 §1.8。

### 2.2 现有实现的参考布局（待游戏内截图确认）

6 行箱子，标题建议改为 `Catacombs - <displayName>`（现有 `DungeonReadyMenu` 用 `Ready Up`）：

| 槽 | 内容 | 建议文案（沿用 Hypixel 风格） |
|---|---|---|
| 11–15 | Healer / Mage / Berserk / Archer / Tank 图标同 §1.4 | 已选：`§a§l<Class>` + 附魔光效；lore `§aCurrently Selected!` / `§eClick to ready up!`；未选：`§a<Class>` + `§7Click to select!` |
| 29–33 | 队员 Player Head（自己放中间第 3 格，即 31），`PLAYER_HEAD` 用各自 skin | `§f<player>`；lore 可加 `§7Class: §b<class>` / `§7Status: §aReady / §cNot Ready` |
| 38–42 | 对应队员正下方 +9 槽的染色玻璃 | `Ready`（`LIME_STAINED_GLASS_PANE`）或 `Not Ready`（`RED_STAINED_GLASS_PANE`）；自己的可点击，别人的只读 |
| 49 | `BARRIER` | `§cClose` |
| 50 | `RED_STAINED_GLASS`（关）/ `LIME_STAINED_GLASS`（开） | `§aToggle Auto Ready Up` + `§7Auto ready up when joining §aThe` / `§aCatacombs §7if you have the` / `§7requirements, so you don't have to!` / `<空>` / `§7Currently: §aEnabled!` / `§cDisabled!` / `<空>` / `§eClick to toggle!` |

> 颜色：现有实现用红/绿玻璃；Wiki 攻略描述「点击自己头下的红色玻璃，变绿即 ready」，与现有实现一致。`Start Dungeon?` 确认页放在全员 Ready 后/房主启动时即可。

### 2.3 相关真实 MAGIC 对话/提示

- 进入副本后系统先提示：`§e[NPC] §bMort§f: §rTalk to me to change your class and ready up.`（见 §4.1）
- 有人开始 60 秒倒计时：`<player> has started the dungeon countdown. The dungeon will begin in 1 minute.`（无色验证，见 §4.1）
- 准备：`<player>§a is now ready!`（SkyHanni 正则 `(.*)§a is now ready!`）
- 倒计时：`§aDungeon starts in <N> seconds.` / `§aDungeon starts in 1 second.`（`N` 为整数；原文精确带色）
- 开始瞬间：Mort 的地图/Good luck 三连（§1.8），以及药水暂停/禁用提示（§4.1）。

---

## 3. Ophelia 商店（精确槽位、渐进解锁、价格、完整升级链）

6 行箱子，标题 `Ophelia`。槽位按行：`10–16`、`19–25`、`28–34`、`37–40` 为商品区；`49/50/51` 为功能键。

### 3.1 固定功能键（各解锁阶段相同，均存在）

| 槽 | 图标 | 标题 | lore |
|---|---|---|---|
| 49 | `HOPPER` | `§aSell Item` | `§7Click items in your inventory to sell` / `§7them to this shop!` |
| 50 | `Arrow`（Wiki 图 `Quiver` 为自定义头；fallback `ARROW`） | `§aFill your Quiver` | `§7Time is money! Save a few` / `§7clicks by filling up your` / `§7quiver.` / `<空>` / `§aYour quiver is full!` |
| 51 | `LIME_DYE`（开启确认）/ `GRAY_DYE`（关闭） | `§aShop Confirmations` | `§7Confirm when purchasing items worth` / `§7at least a million coins.` / `<空>` / 开启时 `§eClick to disable!`，关闭时 `§eClick to enable!` |

### 3.2 渐进解锁：每个阶段的实际槽位图（Wiki 8 个 tab 逐槽解析）

- 列标题「初始」= 未完成 F1；「F1 后」= 完成 F1 后（解锁 Dungeon II）；…「F6 后」= 完成 F6 后；**F7 完成后与 F6 后完全相同**。
- 每格为 `槽: 物品`。空白槽全部是黑色玻璃板填充。

| 槽 | 初始 | F1 后 | F2 后 | F3 后 | F4 后 | F5 后 | F6 后（=F7 后） |
|---|---|---|---|---|---|---|
| 10 | Dungeon I | Dungeon I | Dungeon I | Dungeon I | Dungeon I | Dungeon I | Dungeon I |
| 11 | Super Cleaver | Dungeon II | Dungeon II | Dungeon II | Dungeon II | Dungeon II | Dungeon II |
| 12 | Undead Bow | Super Cleaver | Dungeon III | Dungeon III | Dungeon III | Dungeon III | Dungeon III |
| 13 | Flint Arrow | Undead Bow | Super Cleaver | Dungeon IV | Dungeon IV | Dungeon IV | Dungeon IV |
| 14 | Dark Goggles | Flint Arrow | Undead Bow | Super Cleaver | Dungeon V | Dungeon V | Dungeon V |
| 15 | Mender Helmet | Dark Goggles | Flint Arrow | Hyper Cleaver | Super Cleaver | Dungeon VI | Dungeon VI |
| 16 | Superboom TNT | Mender Helmet | Dark Goggles | Undead Bow | Hyper Cleaver | Super Cleaver | Dungeon VII |
| 19 | Stone Chestplate | Superboom TNT | Mender Helmet | Super Undead Bow | Undead Bow | Hyper Cleaver | Super Cleaver |
| 20 | — | Stone Chestplate | Superboom TNT | Flint Arrow | Super Undead Bow | Undead Bow | Hyper Cleaver |
| 21 | — | — | Stone Chestplate | Dark Goggles | Flint Arrow | Super Undead Bow | Giant Cleaver |
| 22 | — | — | — | Shadow Goggles | Dark Goggles | Flint Arrow | Undead Bow |
| 23 | — | — | — | Mender Helmet | Shadow Goggles | Dark Goggles | Super Undead Bow |
| 24 | — | — | — | Mender Fedora | Mender Helmet | Shadow Goggles | Death Bow |
| 25 | — | — | — | Superboom TNT | Mender Fedora | Mender Helmet | Flint Arrow |
| 28 | — | — | — | Stone Chestplate | Superboom TNT | Mender Fedora | Dark Goggles |
| 29 | — | — | — | Metal Chestplate | Stone Chestplate | Superboom TNT | Shadow Goggles |
| 30 | — | — | — | Dungeonbreaker | Metal Chestplate | Stone Chestplate | Wither Goggles |
| 31 | — | — | — | — | Dungeonbreaker | Metal Chestplate | Mender Helmet |
| 32 | — | — | — | — | — | Dungeonbreaker | Mender Fedora |
| 33 | — | — | — | — | — | — | Mender Crown |
| 34 | — | — | — | — | — | — | Superboom TNT |
| 37 | — | — | — | — | — | — | Stone Chestplate |
| 38 | — | — | — | — | — | — | Metal Chestplate |
| 39 | — | — | — | — | — | — | Steel Chestplate |
| 40 | — | — | — | — | — | — | Dungeonbreaker |

> 读法示例：初始只有 10–16 + 19；完成 F3 后，货架扩成 10–16、19–25、28–30（Dungeonbreaker 首次出现）；完成 F6 后扩成 10–16、19–25、28–34、37–40。

### 3.3 商品总表（名字颜色、ID、价格、交换材料、需求、fallback 材质）

| 槽（最终态） | 商店显示名（含颜色） | NEU ID | 价格 + 材料 | 解锁需求 | 图标 fallback 材质 |
|---|---|---|---|---|---|
| 10 | `§fDungeon I Potion` | `POTION_DUNGEON;1` | 5,000 Coins | 无 | `POTION` + 水色 |
| 11 | `§fDungeon II Potion` | `POTION_DUNGEON;2` | 10,000 Coins | F1 完成 | `POTION` |
| 12 | `§aDungeon III Potion` | `POTION_DUNGEON;3` | 15,000 Coins | F2 完成 | `POTION` |
| 13 | `§aDungeon IV Potion` | `POTION_DUNGEON;4` | 20,000 Coins | F3 完成 | `POTION` |
| 14 | `§9Dungeon V Potion` | `POTION_DUNGEON;5` | 25,000 Coins | F4 完成 | `POTION` |
| 15 | `§9Dungeon VI Potion` | `POTION_DUNGEON;6` | 30,000 Coins | F5 完成 | `POTION` |
| 16 | `§5Dungeon VII Potion` | `POTION_DUNGEON;7` | 35,000 Coins | F6 完成 | `POTION` |
| 19 | `§9Super Cleaver` | `SUPER_CLEAVER` | 80,000 + `Cleaver`×1 | 无（材料需 Cleaver） | `IRON_SWORD` |
| 20 | `§5Hyper Cleaver` | `HYPER_CLEAVER` | 800,000 + `Super Cleaver`×1 | F3 完成 | `DIAMOND_SWORD` |
| 21 | `§6Giant Cleaver` | `GIANT_CLEAVER` | 5,000,000 + `Hyper Cleaver`×1 | F6 完成 | `NETHERITE_SWORD` |
| 22 | `§9Undead Bow` | `UNDEAD_BOW` | 80,000 | 无 | `BOW` |
| 23 | `§5Super Undead Bow` | `SUPER_UNDEAD_BOW` | 800,000 + `Undead Bow`×1 | F3 完成 | `BOW` |
| 24 | `§5Death Bow` | `DEATH_BOW` | 5,000,000 + `Super Undead Bow`×1 | F6 完成 | `BOW` |
| 25 | `§fFlint Arrow` | 商店结果 `ARROW`（显示 Flint Arrow） | 5 Coins | 无 | `ARROW` |
| 28 | `§9Dark Goggles` | `DARK_GOGGLES` | 80,000 | 无 | `LEATHER_HELMET` |
| 29 | `§5Shadow Goggles` | `SHADOW_GOGGLES` | 800,000 + `Dark Goggles`×1 | F3 完成 | `LEATHER_HELMET` |
| 30 | `§5Wither Goggles` | `WITHER_GOGGLES` | 5,000,000 + `Shadow Goggles`×1 | F6 完成 | `LEATHER_HELMET` |
| 31 | `§9Mender Helmet` | `MENDER_HELMET` | 80,000 | 无 | `GOLDEN_HELMET` |
| 32 | `§5Mender Fedora` | `MENDER_FEDORA` | 800,000 + `Mender Helmet`×1 | F3 完成 | `GOLDEN_HELMET` |
| 33 | `§5Mender Crown` | `MENDER_CROWN` | 5,000,000 + `Mender Fedora`×1 | F6 完成 | `GOLDEN_HELMET` |
| 34 | `§9Superboom TNT` | `SUPERBOOM_TNT` | 3,000 | 无 | `TNT` |
| 37 | `§9Stone Chestplate` | `STONE_CHESTPLATE` | 80,000 | 无 | `CHAINMAIL_CHESTPLATE` |
| 38 | `§5Metal Chestplate` | `METAL_CHESTPLATE` | 800,000 + `Stone Chestplate`×1 | F3 完成 | `IRON_CHESTPLATE` |
| 39 | `§5Steel Chestplate` | `STEEL_CHESTPLATE` | 5,000,000 + `Metal Chestplate`×1 | F6 完成 | `NETHERITE_CHESTPLATE` |
| 40 | `§cDungeonbreaker` | `DUNGEONBREAKER` | **500 Wither Essence** | F3 完成 | `DIAMOND_PICKAXE`（附魔光效） |

**Cleaver 说明**：Wiki `Shop` 表与 NEU `OPHELIA_NPC.json` 的 `npc_shop` 配方都有：

- `Cleaver`：8,000 Coins（NEU 配方无解锁条件）。
- `Super Cleaver` 的 cost 明确为 `80,000 Coins + Cleaver×1`。
- 但当前 Wiki 8 个 GUI tab 均未画出 Cleaver 槽位（初始 10 槽是 Dungeon I，19 槽是 Stone Chestplate）。最稳妥实现：在商店里补一个可购买 `Cleaver` 的入口（例如 19 槽改为 Cleaver，或做成 `Super Cleaver` 的二级/交易选项），否则玩家无法获得 Super Cleaver。

**额外交易（不在 6 行 GUI 槽位图内，NEU `OPHELIA_NPC.json` + Wiki Shop 表）**：7 个 Golden Boss Head，价格均为 `1 Gold Essence`：

| 商品 | 解锁要求（Boss Collection 等级） |
|---|---|
| Golden Bonzo Head | Bonzo III (3) |
| Golden Scarf Head | Scarf III (3) |
| Golden Professor Head | The Professor III (3) |
| Golden Thorn Head | Thorn II (2) |
| Golden Livid Head | Livid II (2) |
| Golden Sadan Head | Sadan II (2) |
| Golden Necron Head | Necron II (2) |

### 3.4 商品 tooltip 补全（现有 `OpheliaShopMenu.java` 已逐字覆盖，下面只列易错项）

- 武器/护甲/箭的 tooltip 结构：`§7Gear Score...` → 属性 → 能力说明 → 空行 → `§8This item can be reforged!` →（F3/F6 装备）`§4❣ §cRequires The Catacombs Floor III/VI Completion.` → 稀有度+类型行 → `<空>` → `§7Cost` / `§6<价格> Coins`（需要换购时再接一行上一阶名字颜色如 `§aCleaver`、`§9Super Cleaver`、`§5Shadow Goggles`）→ `<空>` → `§eClick to trade!`。
- 从低到高：`§9§lRARE` → `§5§lEPIC` → `§6§lLEGENDARY`；类型后缀：`DUNGEON SWORD` / `DUNGEON BOW` / `DUNGEON HELMET` / `DUNGEON CHESTPLATE`。
- `Flint Arrow`：`§7Damage: §c+1` / `<空>` / `§8Stats added when shot!` / `§f§lCOMMON ARROW` / `<空>` / `§7Cost` / `§65 Coins` / `<空>` / `§eClick to trade!` / `§eRight-click for more trading` / `§eoptions!`
- `Superboom TNT`：`§7Blows up cracked brick walls and` / `§7crypts, which are typically found in ` / `§cDungeons §7and the §5Crystal Hollows§7.` / `<空>` / `§9§lRARE` / `<空>` / `§7Cost` / `§63,000 Coins` / `<空>` / `§eClick to trade!`
- `Dungeonbreaker` 完整 lore（NEU `items/DUNGEONBREAKER.json`，与 Wiki 一致）：

```text
§7Speed: §f+20
<空>
§6Ability: Dungeon Breaker §e§lDIG
§7While in §cThe Catacombs§7, consume §e1§c⸕
§7charge to break a block. §320§7 blocks can
§7be broken at a time, and re-appear after
§a10s§7. §e2§c⸕§7 charges are regenerated each
§7second.
<空>
§7Charges: §e20§7/§e20§c⸕
<空>
§c§lSPECIAL DUNGEON PICKAXE
<空>
§7Cost
§d500 Wither Essence
<空>
§eClick to trade!
```

### 3.5 Dungeon Potion I–VII：精确效果、时长、稀有度、价格、tooltip

**数值表**

| 阶 | 名字颜色 | 价格 | 时长 | Regen | Strength | Crit（Chance / Damage） | Speed | Resistance(Defense) | Archery | 稀有度 |
|---|---|---|---|---|---|---|---|---|---|
| I | `§f` | 5,000 | 20:00 | I `+2.5` | III `+20` | I `+10% / +10%` | I `+5` | I `+5` | — | `§f§lCOMMON` |
| II | `§f` | 10,000 | 40:00 | II `+5` | III `+20` | I `+10% / +10%` | II `+10` | I `+5` | — | `§f§lCOMMON` |
| III | `§a` | 15,000 | 40:00 | III `+7.5` | III `+20` | II `+15% / +20%` | II `+10` | II `+10` | — | `§a§lUNCOMMON` |
| IV | `§a` | 20,000 | 40:00 | III `+7.5` | IV `+30` | II `+15% / +20%` | II `+10` | III `+15` | I `12.5%` | `§a§lUNCOMMON` |
| V | `§9` | 25,000 | 40:00 | III `+7.5` | IV `+30` | III `+20% / +30%` | II `+10` | IV `+20` | II `25%` | `§9§lRARE` |
| VI | `§9` | 30,000 | 40:00 | IV `+10` | IV `+30` | III `+20% / +30%` | III `+15` | IV `+20` | III `50%` | `§9§lRARE` |
| VII | `§5` | 35,000 | 40:00 | IV `+10` | V `+40` | III `+20% / +30%` | III `+15` | V `+30` | III `50%` | `§5§lEPIC` |

> NEU 的 `POTION_DUNGEON;n.json` 也用 `effects[{duration_ticks:24000/48000, effect, level}]` 验证了上表（I 为 24000 ticks=20 分钟，其余 48000=40 分钟）。Speedy 词缀掉落的 Dungeon Potion 速度等级额外 +1（不是 Ophelia 卖的版本）。

**lore 模板**（每段之间都有 `<空>`；槽位颜色：Regeneration/Strength `§4`，Critical `§4`，Speed `§9`，Resistance `§a`，Archery `§b`；数值/说明 `§7`，增益值 `§a`）：

```text
<空>
§7§4Regeneration <ROMAN> §r§f(<时长>)
§r§7Grants §c+<值>❤ Health Regen§7.
<空>
§r§4Strength <ROMAN> §r§f(<时长>)
§r§7Increases §c❁ Strength §7by
§a<值>§7.
<空>
§r§4Critical <ROMAN> §r§f(<时长>)
§r§7Increases §9☣ Crit Chance §7by
§a<几率>% §7and §9☠ Crit Damage §7by
§a<暴伤>%§7.
<空>
§r§9Speed <ROMAN> §r§f(<时长>)
§r§7Grants §a+<值> §f✦ Speed§7.
<空>
§r§aResistance <ROMAN> §r§f(<时长>)
§r§7Increases §a❈ Defense §7by
§a+<值>§7.
<空>
§r§bArchery <ROMAN> §r§f(<时长>)          ← 仅 IV–VII 有
§r§7Increases bow damage by
§a<值>%§7.
<空>
§r<稀有度>
<空>
§7Cost
§6<带逗号价格> Coins
<空>
§eClick to trade!
```

> Wiki tooltip 是上述逐行折行（`Grants +2.5 Health Regen.` 一行、`Increases Strength by` 下一行 `20.`；Archery 为 `Increases bow damage by` / `12.5%.`）。照 `OpheliaShopMenu.potionLore()` 现有字符串即可，七阶全部核对正确。
> 药水颜色：NEU 仅记录 `potion:"regeneration"`，没有固定 RGB；现有实现给的近似色（I `#C8D8FF`、II `#7CD9E6`、III `#5FD35F`、IV `#2E9E4F`、V `#4D7CFF`、VI `#2A3FB8`、VII `#A64DFF`）可保留。

---

## 4. Malik「Dungeon Blacksmith」完整菜单 / 子菜单（精确槽位与文本）

### 4.1 主菜单（6 行，标题 `Dungeon Blacksmith`）

| 槽 | 图标 | 标题 | lore |
|---|---|---|---|
| 20 | `BEACON` | `§aSalvage Items` | `§7Salvage weapons and armor for` / `§7materials.` / `<空>` / `§eClick to view!` |
| 22 | `Zombie's Heart.png`（自定义头，fallback `ZOMBIE_HEAD`） | `§aEssence Crafting` | `§7Upgrade items or convert regular` / `§7items into Dungeon items using` / `§dEssence§7!` / `<空>` / `§eClick to view!` |
| 24 | `Wither Essence.png`（自定义头，fallback `WITHER_SKELETON_SKULL`） | `§aEssence Shop` | `§7Exchange §dUndead Essence §7and` / `§dWither Essence §7for items and` / `§7perks!` / `<空>` / `§eClick to view!` |
| 49 | `BARRIER` | `§cClose` | — |

> Wiki 注：Dungeon Hub 的 Malik 不开放 Salvaging 菜单；Catacombs Entrance 的 Malik 可 Salvage。若要严格还原，按 NPC 位置区分是否显示 20 槽。

### 4.2 Salvage Items（6 行，标题 `Salvage Items`）

| 槽 | 图标 | 标题 | lore |
|---|---|---|---|
| 11–17, 20–26, 29–35 | `GRAY_STAINED_GLASS_PANE`（3×7 回收输入格） | `§aEmpty slot` | 无 |
| 40 | `BEACON` | `§cSalvage Items` | `§7Select items to salvage for materials!` / `<空>` / `§7§cCAREFUL: Salvaging an item will delete` / `§cit forever!`（首行前缀 `§7§c` 旧残留，实际就是 `§cCAREFUL...`） |
| 47 | `REDSTONE_TORCH`（Wiki 图 `Essence Guide/UI`） | `§aEssence Guide` | 见 §4.7 的 `ESSENCE_GUIDE_LORE` |
| 48 | `ARROW` | `§aGo Back` | `§7To Dungeon Blacksmith` |
| 49 | `BARRIER` | `§cClose` | — |
| 50 | `LIME_WOOL` | `§aAdd Uncommon Items` | `§7Insert all salvageable §aUncommon §7items` / `§7dropped from mobs in your` / `§7inventory that have not been` / `§7modified or upgraded.` |
| 51 | `BLUE_WOOL` | `§aAdd Rare Items` | `§7Insert all salvageable §9Rare §7items` / `§7dropped from mobs in your` / `§7inventory that have not been` / `§7modified or upgraded.` |
| 52 | `PURPLE_WOOL` | `§aAdd Epic Items` | `§7Insert all salvageable §5Epic §7items` / `§7dropped from mobs in your` / `§7inventory that have not been` / `§7modified or upgraded.` |

### 4.3 Essence Crafting 父菜单（4 个格；箱子标题 `Upgrade Item`）

| 槽 | 图标 | 标题 | lore |
|---|---|---|---|
| 20 | `Undead Essence.png`（自定义头，fallback `GHAST_TEAR`） | `§aConvert to Dungeon Items` | `§7Upgrade regular items to §bDungeon` / `§bItems §7using §dEssence§7!` / `<空>` / `§eClick to view!` |
| 24 | `DIAMOND_SWORD` | `§aUpgrade Items` | `§7Upgrade items using materials and` / `§dEssence §7to improve their stats!`（无 Click to view） |
| 48 | `ARROW` | `§aGo Back` | `§7To Dungeon Blacksmith` |
| 49 | `BARRIER` | `§cClose` | — |
| 50 | `REDSTONE_TORCH` | `§aEssence Guide` | 同 §4.7 |

**Convert to Dungeon Item**（点击 20 进入；6 行，标题 `Convert to Dungeon Item`）：22 槽 `ANVIL`，标题 `§cConvert to Dungeon Item`，lore `§7Converts an item to a §bDungeon item§7`；31 槽 `BARRIER` 同名同 lore（清除/占位）；48 `Go Back` lore `§7To Essence Crafting`；49 `Close`；50 `Essence Guide`。
**Upgrade Item**（点击 24 进入；6 行，标题 `Upgrade Item`）：22 槽 `ANVIL`，标题 `§cUpgrade Item`，lore `§7Upgrades the level of items using` / `§7materials and §dEssence§7`；31 槽 `BARRIER` 同名同 lore；48/49/50 同上（`To Essence Crafting`）。

### 4.4 Essence Shop 父菜单（6 行，标题 `Essence Shop`）

| 槽 | 图标 | 标题 | lore |
|---|---|---|---|
| 20 | `Undead Essence.png` | `§aUndead Essence Shop` | `§7Exchange §dUndead Essence§7 for perks` / `§7and items useful in §cThe Catacombs§7!` / `<空>` / `§7Your Undead Essence: §d<数量>` / `<空>` / `§eClick to view!` |
| 24 | `Wither Essence.png` | `§aWither Essence Shop` | `§7Exchange §dWither Essence§7 for perks` / `§7and items!` / `<空>` / `§7Your Wither Essence: §d<数量>` / `<空>` / `§eClick to view!` |
| 48 | `ARROW` | `§aGo Back` | `§7To Dungeon Blacksmith` |
| 49 | `BARRIER` | `§cClose` | — |
| 50 | `REDSTONE_TORCH` | `§aEssence Guide` | 同 §4.7 |

### 4.5 Undead Essence Shop（6 行，标题 `Undead Essence Shop`）

顶部 **4 槽** 为说明头：`§aUndead Essence Shop`（图标 `Undead Essence.png`），lore `§7Exchange §dUndead Essence §7for perks` / `§7and items useful in §cThe Catacombs§7!` / `<空>` / `§7Your Undead Essence: §d<数量>`。底部 48 `Go Back`（`§7To Essence Shop`）、49 `Close`、50 `Essence Guide`。

| 槽 | 标题（I 级原文） | 图标 | 描述原文（I 级） | 解锁花费（I→最高） | 最高等级 |
|---|---|---|---|---|---|
| 20 | `§5InfiniBoom™ TNT` | 自定义头（fallback `TNT`） | `§7Blows up cracked brick walls and` / `§7crypts, which are typically found in ` / `§cDungeons §7and the §5Crystal Hollows§7.` / `<空>` / `§8Cooldown: §a2s` / `<空>` / `§5§lEPIC` | `§d50,000 Undead Essence` 直购 | — |
| 21 | `§aBoss Luck I` | `CHEST` | `§7Increases the quality of boss` / `§7rewards in §cThe Catacombs §7by §a1%§7.` | 100, 1,000, 10,000, 100,000 | V |
| 23 | `§aLooting I` | `RABBIT_FOOT` | `§7Increases the quality of mob loot` / `§7drops in §cThe Catacombs §7by §a2%§7.` | 1,000 / 2,000 / 3,000 / 4,000 / 5,000 | V |
| 24 | `§aHelp of the Fairies I` | 自定义头 `Revive Stone.png`（fallback `NETHER_STAR`） | `§7Start every run in §cThe Catacombs§7` / `§7with an invisible §6Revive Stone§7.` | Wiki tooltip 写 `§d200,000 Undead Essence`；NEU `essenceshops.json` 为 `100000`（**存在版本差异，按 200,000 或自行选一个**） | I |
| 29 | `§aHealth Essence I` | `GOLDEN_APPLE` | `§7Increases your base §c❤ Health §7while` / `§7in §cThe Catacombs §7by §a+25§7.` | 1,000 / 2,500 / 5,000 / 10,000 / 25,000 | V |
| 30 | `§aDefense Essence I` | `IRON_CHESTPLATE` | `§7Increases your base §a❈ Defense` / `§7while in §cThe Catacombs §7by §a+10§7.` | 1,000 / 4,000 / 6,000 / 8,000 / 10,000 | V |
| 31 | `§aStrength Essence I` | `BLAZE_POWDER` | `§7Increases your base §c❁ Strength` / `§7while in §cThe Catacombs §7by §a+10§7.` | 1,000 / 4,000 / 6,000 / 8,000 / 10,000 | V |
| 32 | `§aIntelligence Essence I` | `ENCHANTED_BOOK` | `§7Increases your base §b✎ Intelligence` / `§7while in §cThe Catacombs §7by §a+15§7.` | 1,000 / 4,000 / 6,000 / 8,000 / 10,000 | V |
| 33 | `§aCritical Essence I` | 自定义头 `Crit Damage.png`（fallback `REDSTONE_TORCH` 或 `FERMENTED_SPIDER_EYE`） | `§7Increases your base §9☠ Crit Damage` / `§7while in §cThe Catacombs §7by §a+10§7.` | 1,000 / 3,000 / 10,000 / 20,000 / 50,000 | V |

每格 lore 尾部：`<空>` / `§7Cost` / `§d<N> Undead Essence` / `<空>` / `§eClick to unlock!`（满级后按项目现有风格显示 MAXED）。图标符号（❤/❈/❁/✎/☠）以现有资源字体映射为准。

### 4.6 Wither Essence Shop（6 行，标题 `Wither Essence Shop`）

顶部 **4 槽**：`§aWither Essence Shop`，lore `§7Exchange §dWither Essence §7for perks` / `§7and items!` / `<空>` / `§7Your Wither Essence: §d<数量>`。底部 48 `Go Back`（`§7To Essence Shop`）、49 `Close`、50 `Essence Guide`。

| 槽 | 标题（I 级原文） | 图标 | 描述原文 | 解锁花费（I→最高） | 最高等级 |
|---|---|---|---|---|---|
| 19 | `§5InfiniLeap™` | 自定义头（fallback `ENDER_PEARL`） | `§6Ability: Spirit Leap §e§lRIGHT CLICK` / `§7Allows you to teleport to any teammate! Grants` / `§a1 §7second of immunity after teleporting,` / `§7immunity is cancelled upon dealing damage.` / `§8Cooldown: §a2s` / `<空>` / `§cDungeons only!` / `<空>` / `§5§lEPIC DUNGEON ITEM` | `§d25,000 Wither Essence` 直购 | — |
| 20 | `§aForbidden Health I` | `GOLDEN_APPLE` | `§7Increases your §c❤ Health§7 by §a+2§7.` | 100 / 250 / 500 / 1,000 / 1,500 | V |
| 21 | `§aForbidden Defense I` | `IRON_CHESTPLATE` | `§7Increases your §a❈ Defense§7 by §a+1§7.` | 100 / 250 / 500 / 1,000 / 1,500 | V |
| 22 | `§aForbidden Speed I` | `SUGAR` | `§7Increases your §f✦ Speed§7 by §a+1§7.` | 100 / 250 | II |
| 23 | `§aForbidden Intelligence I` | `ENCHANTED_BOOK` | `§7Increases your §b✎ Intelligence §7by §a+2§7.` | 100 / 250 / 500 / 1,000 / 1,500 | V |
| 24 | `§aForbidden Strength I` | `BLAZE_POWDER` | `§7Increases your §c❁ Strength§7 by §a+1§7.` | 100 / 250 / 500 / 1,000 / 1,500 | V |
| 25 | `§aForbidden Blessing I` | 自定义头 `Blessing.png`（fallback `NETHER_STAR`） | Wiki tooltip 仅截到 `§7Blessings are §a1%§7 more effective`；NEU 费用 200 起 | 200 / 400 / 600 / 800 / 1,000 / 1,200 / 1,400 / 1,600 / 1,800 / 2,000 | X |
| 30 | `§aEchos of the Lost I` | `GOLDEN_PICKAXE` | `§7Restore §e1§c⸕§7 charge§7 on your` / `§cDungeonbreaker§7 after collecting a` / `§7secret.` | 250 / 500 / 1,000 / 2,000 / 5,000 | V |
| 32 | `§aSecret Tracker 3000` | 自定义头（fallback `COMPASS`） | `§7Always points towards the closest` / `§7secret while in dungeons.` / `<空>` / `§6Ability: Echolocation §e§lRIGHT CLICK` / `§7Shows you where the nearest dungeon secret` / `§7is.` / `§8Mana Cost: §b10` / `§8Cooldown: §a5s` / `<空>` / `§cDungeons only!` / `<空>` / `§a§lUNCOMMON DUNGEON ITEM` | `§d100 Wither Essence` 直购 | — |

每格尾部：`<空>` / `§7Cost` / `§d<N> Wither Essence` / `<空>` / `§eClick to unlock!`（或 `§eClick to trade!`）。名称中 `Echos` 为原文拼写（不是 Echoes）。

### 4.7 Essence Guide 公共 lore（`ESSENCE_GUIDE_LORE`，现有实现已一致）

```text
§7You can use §dEssence §7to upgrade
§7items or convert them into §bDungeon
§bitems§7.
<空>
§7Each item level upgrade §6✪ §7grants a
§7§a+2% §7stat bonus and a §a+10% §7bonus
§7while in Dungeons.
<空>
§7Dungeon items grant stat boosts
§7while you are in Dungeons based on
§7your §aDungeoneering Skill §7level.
<空>
§7This guide shows the different
§7Essences you can obtain and which
§7items can be upgraded using each
§7one.
<空>
§eClick to view!
```

**Essence Guide 主菜单**（6 行，标题 `Essence Guide`；48 `Go Back`→`§7To Essence Shop`，49 `Close`）：

| 槽 | 标题 | 图标 | 副标题/描述节选 |
|---|---|---|---|
| 19 | `§aWither Essence` | 自定义头（fallback `WITHER_SKELETON_SKULL`） | `§7View a list of items that can be` / `§7converted and upgraded using` / `§8Wither Essence§7.` / `§7§oWhy are we still here? Just to` / `§7§osuffer...` |
| 20 | `§aSpider Essence` | 自定义头（fallback `SPIDER_EYE`） | `§5Spider Essence` / `§7§oSpinning a web of lies...` |
| 21 | `§aUndead Essence` | 自定义头（fallback `GHAST_TEAR`） | `§4Undead Essence` / `§7§oIs this thing rotten? And §othe smell,` / `§7§oyikes...` |
| 22 | `§aDragon Essence` | 自定义头（fallback `DRAGON_BREATH`） | `§5Dragon Essence` / `§7§oIs it glowing? And pulsating?!` |
| 23 | `§aGold Essence` | 自定义头（fallback `GOLD_INGOT`） | `§6Gold Essence` / `§7§oThere's something dirty about this` / `§7§ogold...` |
| 24 | `§aDiamond Essence` | 自定义头（fallback `DIAMOND`） | `§bDiamond Essence` / `§7§oSo pristine...so magnificent!` |
| 25 | `§aIce Essence` | 自定义头（fallback `PACKED_ICE`） | `§bIce Essence` / `§7§oIce cold, yet warm to the touch.` |
| 29 | `§aCrimson Essence` | 自定义头 | `§cCrimson Essence` / `§7§oSmoke is rising from the houses.` |
| 30 | `§aForest Essence` | 自定义头 | `§2Forest Essence` / `§7§oNature's hidden treasure, radiant` / `§7§oand precious.` |
| 32 | `§aFossil Essence` | 自定义头 | `§6Fossil Essence` / `§7§oThe oldest essence of all.` |
| 33 | `§aSafari Essence` | 自定义头 | `§2Safari Essence` / `§7§oThe sweet smell of the safari.` |

每格末尾：`<空>` / `§7Your <Type> Essence: §d<数量>` / `<空>` / `§eClick to view!`（Safari 见 `§5§o` 分隔行，照抄现有/ Wiki 即可）。点进去是各 Essence 对应可升级物品列表（每页 28 格 + 45/53 上一页/下一页 + 48 返回 `§7To Essence Guide` + 49 Close + 4 顶部说明头）；与本次 UI 还原关系较低，物品清单可直接查 Wiki `Malik/UI` 页 9–31 号 GRID。

---

## 5. 真实聊天消息（原文 + 颜色）

> 标注说明：
> - **【带色原文】** = 社区模块正则/测试字符串里逐字符保留 `§` 的原文，可直接照抄。
> - **【无色原文】** = 只有去掉颜色的精确句子或正则；颜色需按上下文风格重建（不伪造）。
> - 所有 `[NPC]`、`[BOSS]` 都是聊天栏前缀，不是实体名牌。

### 5.1 准备 / 倒计时 / 开始 / 药水暂停

| 场景 | 原文 | 来源/状态 |
|---|---|---|
| Mort 提示改职业与准备 | `§e[NPC] §bMort§f: §rTalk to me to change your class and ready up.` | 【带色原文】SkyHanni |
| 有人开始 60s 倒计时 | `<player> has started the dungeon countdown. The dungeon will begin in 1 minute.` | 【无色原文】SkyHanni/DungeonCopilot；名字前缀颜色未保留 |
| 某玩家已准备 | `<player>§a is now ready!`（正则 `(.*)§a is now ready!`；`<player>` 可能自带颜色/公会/等级前缀） | 【半带色原文】SkyHanni |
| 倒计时（>1 秒） | `§aDungeon starts in <N> seconds.` | 【带色原文】SkyHanni |
| 倒计时 1 秒 | `§aDungeon starts in 1 second.` | 【带色原文】SkyHanni |
| 进副本药水被暂停储存 | `§aYour active Potion Effects have been paused and stored. They will be restored when you leave Dungeons! You are not allowed to use existing Potion Effects while in Dungeons.` | 【带色原文】SkyHanni |
| 本局禁止再喝/泼药水 | `§aYou can no longer consume or splash any potions during the remainder of this Dungeon run!` | 【带色原文】SkyHanni |
| Mort 发地图 | `§e[NPC] §bMort§f: §rHere, I found this map when I first entered the dungeon.` | 【带色原文】SkyHanni |
| Mort 续 | `§e[NPC] §bMort§f: §rYou should find it useful if you get lost.` | 【带色原文】 |
| Mort 续 | `§e[NPC] §bMort§f: §rGood luck.` | 【带色原文】 |
| Mort 发 Orb | `Don't forget your Dungeon Orb!` / 系统行 `You claimed Dungeon Orb!` / `It gives each class 2 unique abilities inside Dungeons!` / `Right click the Orb for spells, and Left click (or Drop) to use your Ultimate!` | 【无色原文】Wiki；NPC 前缀同 `§e[NPC] §bMort§f: §r` |

> 2023-06 补丁：点击已经选中的职业也能 ready；2023-08 0.19.3 起只有全员 ready 才会立即开，否则等 60s 倒计时结束。准备聊天与倒计时会在开怪前被提示「You can no longer consume or splash...」。

### 5.2 Key / 门（逐字符带色）

| 场景 | 原文（带色） |
|---|---|
| 玩家拾取 Wither Key（别人/系统广播） | `(.*) §r§ehas obtained §r§a§r§6§r§8Wither Key§r§e!`（SkyHanni 正则；实测如 `<player> §r§ehas obtained §r§a§r§6§r§8Wither Key§r§e!`） |
| 自动拾取 Wither Key | `§eA §r§a§r§6§r§8Wither Key§r§e was picked up!` |
| 玩家拾取 Blood Key | `(.*) §r§ehas obtained §r§a§r§c§r§cBlood Key§r§e!`（SkyHanni 将两处颜色泛化为 `§r§a§r§[6c]§r§[8c]`；c 版即 `§c`×2） |
| 自动拾取 Blood Key | `§eA §r§a§r§c§r§cBlood Key§r§e was picked up!` |
| Key 提醒（Wither） | `§e§lRIGHT CLICK §r§7on §r§7a §r§8WITHER §r§7door§r§7 to open it. This key can only be used to open §r§a1§r§7 door!` |
| Key 提醒（Blood） | `§e§lRIGHT CLICK §r§7on §r§7the §r§cBLOOD DOOR§r§7 to open it. This key can only be used to open §r§a1§r§7 door!` |
| 打开 Wither 门 | 测试原文：`§a§r§bCalMWolfs§r§a opened a §r§8§lWITHER §r§adoor!`（正则 `(.*) opened a §r§8§lWITHER §r§adoor!`；`CalMWolfs` 处是玩家名/前缀） |
| 打开 Blood 门 | `§cThe §r§c§lBLOOD DOOR§r§c has been opened!` |
| 地上一把 Key 的 Hologram/名牌（可作实体名） | Wither Key：`§6§8Wither Key`；Blood Key：`§c§cBlood Key`（SkyHanni `DungeonCopilot` 原文，重复颜色码是真实游戏里的） |
| 没钥匙点门（SkyHanni 错误库） | `§cYou do not have the key for this door!` |
| 没钥匙点 Wither 门旁骷髅（论坛日志） | `§r§c[SKULL] §r§7Wither Skull§r§7:§r§r§r You need a Wither Key to open this door!§r`（去掉残留 reset 即 `§c[SKULL] §7Wither Skull§7: You need a Wither Key to open this door!`） |

### 5.3 The Watcher（`[BOSS]` 前缀带色原文）

**格式**：Wiki 对话表均为 `[BOSS] The Watcher: <line>`；带色原文确认前缀为 **`§c[BOSS] The Watcher§r§f: `**（Skytils/SkyHanni 精确字符串 `§r§c[BOSS] The Watcher§r§f: That will be enough for now.§r`）。其它 Boss 同格式 `§c[BOSS] <Name>§r§f: <line>`。

**各层出场白（Wiki 逐行，接在 `§c[BOSS] The Watcher§r§f: ` 后）**

| 层 | 台词顺序 |
|---|---|
| Entrance | `Congratulations, you made it through the Entrance.` / `I have been watching you closely...` / `Unfortunately, for now, this is the end of the road.` / `I sense many dead spirits eager to return to the living..`（原文两个点）/ `I will bring some of them back. Watch this.` |
| F1 | `Ah, you've finally arrived.` / `I have been watching you closely since we last met.` / `I don't know if you are ready for what's behind this door.` / `So I will decide if you are strong enough.` |
| F2 | `Ah, we meet again...` / `I have done some experiments to develop new abilities for my Skulls.` / `Let's see how you handle this!` |
| F3 | `So you made it this far... interesting.` / `You are much stronger than I was expecting.` / `Not to worry, I recently added a very fine piece to my collection!` |
| F4 | `You've managed to scratch and claw your way here, eh?` / `Don't even think about trying to outwit me this time!` / `My Watchful Eyes are keeping their...eyes...on you!` |
| F5 | `I'm starting to get tired of seeing you around here...` / `This time I've imbued my minions with special properties!` / `<modifier line>`（见下表） |
| F6 | `Oh.. hello?` / `You've arrived too early, I haven't even set up..` / `Anyway, let's fight.. I guess.` |
| F7 | `Things feel a little more roomy now, eh?` / `I've knocked down those pillars to go for a more...open concept.` / `Plus I needed to give my new friends some space to roam...` |

**F5 词缀预告行**（替换 `<modifier line>`）：

| 词缀 | 台词 |
|---|---|
| Healthy | `These will be healthier than any summon I've ever created!` |
| Golden | `These will be adorned in the finest gold!` |
| Stormy | `These will strike thunder from the sky!` |
| Boomer | `These will be stubborn and unwilling to change!` |
| Speedy | `These will be quick and agile!` |
| Stealthy | `These will be kinda hard to see ngl.` |

**战斗中的随机台词（全部 `§c[BOSS] The Watcher§r§f: ` 前缀）**

- 召唤小怪：`This guy looks like a fighter.` / `Go and live again!` / `Not bad.` / `You'll do.` / `Go, fight!` / `Hmmm... this one!` / `Let's see how you can handle this.`
- 小怪被杀：`I'm impressed.` / `That one was weak anyway.` / `Aw, I liked that one.` / `Very nice.` / `Not bad.`
- 玩家攻击 Watcher：`That tickles.` / `I am not your enemy.` / `Stop attacking me.` / `Don't make me shoot you.` / `Ouch.. just kidding.`
- 被 Watchful Eye 打（F4+）：`My Watchful Eyes see you up there! Come down and fight!` / `We are always watching. Come down from there!` / `My Watchful Eyes see all!` / `Don't try to sneak anything past my Watchful Eyes. They see you up there!`
- 生成 Wandering Soul：`A Wandering Soul? Poor Guy.` / `A Wandering Soul? Don't you guys have a Healer?` / `Oof.` / `Wow, a Wandering Soul. Neat.` / `Oops. Wasn't meant to revive that one.`
- 玩家被 Watcher 复活：`Welcome back to the realm of the living, <player>.`
- 全部召完：`That will be enough for now.`（带色原文：`§c[BOSS] The Watcher§r§f: That will be enough for now.`）
- 团灭失败：`You have failed to prove yourselves, and have paid with your lives.`
- 清完小怪：`You have proven yourself. You may pass.`（带色原文：`§c[BOSS] The Watcher§r§f: You have proven yourself. You may pass.`）

### 5.4 各层主 Boss 出场/击杀台词（无色原文，前缀统一 `§c[BOSS] <Name>§r§f: `）

BloomModule `floorSplits.js` 用这些句子切阶段，可当精确开场/转阶段/击杀标志：

| 层 | Boss | 关键台词（无色，按出现顺序） |
|---|---|---|
| F1 | Bonzo | 开场：`Gratz for making it this far, but I'm basically unbeatable.`；一阶段死：`Oh noes, you got me.. what ever will I do?!`；二阶段死：`Alright, maybe I'm just weak after all..` |
| F2 | Scarf | 开场：`This is where the journey ends for you, Adventurers.`；阶段：`Those toys are not strong enough I see.` |
| F3 | The Professor | 开场：`I was burdened with terrible news recently...`；阶段：`Oh? You found my Guardians' one weakness?`；转阶段：`I see. You have forced me to use my ultimate technique.` |
| F4 | Thorn | 开场：`Welcome Adventurers! I am Thorn, the Spirit! And host of the Vegan Trials!`；开打：`Dance! Dance with my Spirit animals! And may you perish in a delightful way!` |
| F5 | Livid | 开场：`Welcome, you've arrived right on time. I am Livid, the Master of Shadows.`；开打：`I respect you for making it to here, but I'll be your undoing.`；击杀：`Impossible! How did you figure out which one I was?!`（说话者可能是分身名，正则 `\[BOSS\] \w+ Livid:`） |
| F6 | Sadan | 开场：`So you made it all the way here... Now you wish to defy me? Sadan?!`；阶段：`ENOUGH!`；巨像后：`You did it. I understand now, you have earned my respect.` |
| F7 / M7 | Maxor→Storm→Goldor→Necron | Maxor：`WELL! WELL! WELL! LOOK WHO'S HERE!`；Storm：`Pathetic Maxor, just like expected.`；Goldor：`Who dares trespass into my domain?`；Core 门：`The Core entrance is opening!`（此句无 `[BOSS]` 前缀）；Necron：`You went further than any human before, congratulations.`；M7 额外 Necron：`All this, for nothing...` |

Boss 战中击杀提示：Skytils 用 `message.contains("§r§c☠ §r§eDefeated §r")` 判定 Boss 死亡，即带色形如 **`§r§c☠ §r§eDefeated §r§c<Boss>`**（后面可能带 `!` 或多余内容；精确整句未在公开正则里找到）。

### 5.5 结算：Defeated / Team Score / Rank / Secrets

结算块（BloomModule `CustomEndInfo.js` 与 SkyHanni `DungeonCleanEnd.kt` / `DungeonApi.kt` 的无色正则还原；**原文句式为精确的，颜色是基于社区模块的合理重建**）：

```text
§f                §r§cThe Catacombs §r§8- §r§eFloor <ROMAN>          ← Master: §r§cMaster Mode The Catacombs §r§8- §r§eFloor <ROMAN>
§r§c☠ §r§eDefeated §r§c<Boss> §r§ein §r§e<time>                     ← 例: 5m 23s；破纪录追加 §r§d§l(NEW RECORD!)
§r§fTeam Score: §r§f<score> §r§f(§r§b<rank>§r§f)                   ← 破纪录追加 (NEW RECORD!)；rank 为 D/C/B/A/S/S+
§r§fSecrets Found: §r§b<secrets>
```

其后逐行还有（可能顺序略变，均为结算块内）：

- `+<n> Bits`（可选；SkyHanni 去色正则）
- `+<n> Catacombs Experience`、`+<n> <Class> Experience`（可带 `(Team Bonus)` 后缀或 `(No Class Milestone Reached)` 等括号说明）
- `The Catacombs - Floor <Roman> Stats` / `Master Mode The Catacombs - Floor <Roman> Stats`（`/showextrastats` 或自动展开的统计块，含 `Deaths: <n>`、`Enemies Killed: <n>`、`Total Damage as <Class>: <n>`、`Ally Healing: <n>` 等）
- 最终 `Secrets Found: <n>` 行在 BloomModule 里被用作「结算最后一行」触发自定义输出，所以整段在 `Secrets Found` 后基本结束。

**Dungeon Rank 阈值（精确）**

| Rank | 分数 | 解锁宝箱（至少） |
|---|---|---|
| D | 0–99 | Wood / Gold / Diamond（通关即有） |
| C | 100–159 | 同上 |
| B | 160–229 | 同上 |
| A | 230–269.4 | + Emerald |
| S | 269.5–299 | + Obsidian |
| S+ | ≥300 | + Bedrock（仅 F5 及以上） |

**计分公式（Wiki；用于算分/展示）**

- Skill = `20 + floor((已完成房间/总房间)*80) - 10*失败谜题 - 2*死亡`；最低 20。首个死亡若带传奇 Spirit Pet 只扣 1。
- Explore = `floor(60*已清房间/总房间) + floor(40*已找秘密/(秘密要求*总秘密))`（上限 40）；秘密要求：F1 30%、F2 40%、F3 50%、F4 60%、F5 70%、F6 85%、F7 与所有 Master 100%。
- Speed：100 分基础时间：普通 F1/F2/F3/F5 10 分钟、F4/F6 12 分钟、F7 14 分钟；Master F1–F5 8 分钟、M6 10 分钟、M7 14 分钟。超时后先每 12s 扣 1 至 90，再每 24s 扣 1 至 80，再每 30s 扣 1 至 70，之后每 40s 扣 1（Wiki 标注部分待确认；项目可先简化成 100−超时秒/12）。
- Bonus：每炸一个 Crypt +1（上限 5）；F6+ 杀 Mimic +2；Paul EZPZ +10；另有属性彩蛋。最高通常 305（F1–F5）/307（F6–F7），无 Paul。

### 5.6 God Potion / Dungeon Potion 消耗

| 场景 | 原文 | 来源 |
|---|---|---|
| 喝 God Potion（随机 4 选 1） | `SIP! The God Potion grants you powers for <H>h <M>m!` / `GULP! The God Potion grants you powers for <H>h <M>m!` / `SLURP! The God Potion grants you powers for <H>h <M>m!` / `CHUGALUG! The God Potion grants you powers for <H>h <M>m!` | Wiki `God_Potion`；SkyHanni 正则 `.*God Potion grants you powers for (?<time>[dhms0-9 ]*)!.*`，例 `GULP! The God Potion grants you powers for 28h 48m!` |
| 超过 192h 上限 | `You can't handle that much Godly power at once!` | Wiki |
| 生效期间 Tab 列表 | `You have a God Potion active! <timer>`（如 `You have a God Potion active! 12 Hours`） | SkyHanni `TabListReader.kt` |
| 地牢内 | 不允许喝；进副本时已有药水效果暂停并存仓（§5.1）。离开地牢后恢复 | Wiki `God_Potion` / `Dungeon_Potion` |
| 喝/泼 Dungeon Potion | **未找到带色官方原文**；机制为：每局仅允许 1 瓶（同时泼/喝可多人共享），效果只在当地牢实例生效，离本清除（0.19.3 后离开重进不会丢已喝的）；地面掉落的 Speedy 版速度再高 1 级 | Wiki `Dungeon_Potion` / `Potions` |
| 本局已用过后的系统提示 | `§aYou can no longer consume or splash any potions during the remainder of this Dungeon run!`（在倒计时开始/首瓶后出现，也是客户端借此判定本局已锁药水） | SkyHanni 带色原文 |
| 项目现有 Dungeon Potion 消耗文案 | `§f/§a/§9/§5Dungeon <Roman> Potion §7effects applied for §a<20|40> minutes§7!`（非 Hypixel 原文，仅提醒别当官方文案） | `DungeonPotionItem.java` |

### 5.7 其他错误/提醒原文（带色，来自 SkyHanni `DungeonChatFilter.kt` / MeowAddons）

```text
§cYou do not have the key for this door!
§cYou have already opened this dungeon chest!
§cThis chest has already been searched!
§cThis lever has already been used.
§cYou cannot use abilities in this room!
§cA mystical force in this room prevents you from using that ability!
§cYou cannot do that in this room!
§cThere are blocks in the way!
§cThis ability is on cooldown for <N>s.
§cYou need at least <N> mana to activate this!
§6§lDUNGEON BUFF! §r§fYou found a §r§dBlessing of <Type>§r§f!
§6§lDUNGEON BUFF! §r§fA §r§dBlessing of <Type>§r§f was found!
§eA §r§a§r§dBlessing of <Type>§r§e was picked up!
§5A shiver runs down your spine...
```

- 玩家解锁 Essence：`<player> §r§eunlocked §r§d<Type> Essence §r§8x<n>§r§e!`；下一行缩进 `§r§d<Type> Essence §r§8x<n>`。
- 发现额外 Wither Essence：`<player> §r§ffound a §r§dWither Essence§r§f! Everyone gains an extra essence!`
- 过关结算 XP 末尾可能带 ` Experience §r§b(Team Bonus)`（SkyHanni 用后缀识别结算结束）。
- Mort 菜单错误：`§cCatacombs level too low!`。
- 未找到可靠原文的报错（不要伪造带色原文）：排队时服务未开、金币不足（Ophelia 购买失败）、God Potion 在地牢内右键的具体拒绝句、Dungeon Potion 消耗句、副本已开始再点 Mort。现有实现可继续用自制句但别标注为「Hypixel 原文」。

---

## 6. 贴图 / 头颅 / 材质 / Custom Model / 音效 Key

### 6.1 可直接给 `ItemStackCreator.getStackHead` / `PLAYER_HEAD` 的 Skull Texture（Value base64）

以下均来自 NEU 物品 JSON，`minecraft:skull` / `damage:3`，直接用 `SkullOwner.Properties.textures[0].Value`。

| 用途 | NEU 文件 | Skull Owner UUID (`Id`) | `Value`（完整 base64） |
|---|---|---|---|
| Ophelia NPC 头 / 商店图标 | `items/OPHELIA_NPC.json` | `87504555-b798-2b5d-beb8-ab7dbe133e76` | `eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvZmM1N2UzMzk4ZGFlYjMyZDhkODJhMzM5NGY5MzgxZGUyYTU3ZjY0Mzg5NmVkZTBkYjlhNjU2YTcwNjhjNzg5IiwibWV0YWRhdGEiOnt9fX0sInByb2ZpbGVJZCI6Ijg3NTA0NTU1Yjc5ODJiNWRiZWI4YWI3ZGJlMTMzZTc2IiwicHJvZmlsZU5hbWUiOiJuZWE4OSIsImlzUHVibGljIjp0cnVlLCJ0aW1lc3RhbXAiOjE3OTY5NTkyNDA1ODV9` |
| Malik NPC 头 / 图标 | `items/MALIK_NPC.json` | `39d4aa8a-8a97-2be0-a533-64f467e3e155` | `eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvYWQyNjViMDA0YjQxMDA1MmZmMTViYzA5YWM4YzQ4ZThlZjBjYTlhYTY2ZjM3YjQ0NjQ0MTc1NjY3ZjE0ZjYwNiIsIm1ldGFkYXRhIjp7fX19LCJwcm9maWxlSWQiOiIzOWQ0YWE4YThhOTcyYmUwYTUzMzY0ZjQ2N2UzZTE1NSIsInByb2ZpbGVOYW1lIjoibmVhODkiLCJpc1B1YmxpYyI6dHJ1ZSwidGltZXN0YW1wIjoxNzk2OTU3OTYxOTk3fQ==` |
| Mort NPC 头 / 图标 | `items/MORT_NPC.json` | `63f0e28e-388b-20a2-b04c-51395a0965f3` | `eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvOWI1Njg5NWI5NjU5ODk2YWQ2NDdmNTg1OTkyMzhhZjUzMmQ0NmRiOWMxYjAzODliOGJiZWI3MDk5OWRhYjMzZCIsIm1ldGFkYXRhIjp7fX19LCJwcm9maWxlSWQiOiI2M2YwZTI4ZTM4OGIyMGEyYjA0YzUxMzk1YTA5NjVmMyIsInByb2ZpbGVOYW1lIjoibmVhODkiLCJpc1B1YmxpYyI6dHJ1ZSwidGltZXN0YW1wIjoxNzgyMDcxMTMzNzU3fQ==` |
| God Potion（Legacy 头；NEU `model: slim`） | `items/GOD_POTION.json` | `43f24ccd-62c2-33a0-bb9a-1bf7f30b6eee` | `ewogICJ0aW1lc3RhbXAiIDogMTYxODg1NzI1NzU4NywKICAicHJvZmlsZUlkIiA6ICI0ZjU2ZTg2ODk2OGU0ZWEwYmNjM2M2NzRlNzQ3ODdjOCIsCiAgInByb2ZpbGVOYW1lIiA6ICJDVUNGTDE1IiwKICAic2lnbmF0dXJlUmVxdWlyZWQiIDogdHJ1ZSwKICAidGV4dHVyZXMiIDogewogICAgIlNLSU4iIDogewogICAgICAidXJsIiA6ICJodHRwOi8vdGV4dHVyZXMubWluZWNyYWZ0Lm5ldC90ZXh0dXJlLzYwMjI2ZDRjMWQzMGZiZWJlY2FlOTM5ZGE5MDA2MDNlNGNkMGZlZDg1OTJhMWJiM2UxMWY5YWM5MjM5MWE0NWEiLAogICAgICAibWV0YWRhdGEiIDogewogICAgICAgICJtb2RlbCIgOiAic2xpbSIKICAgICAgfQogICAgfQogIH0KfQ==` |

> 真实 NPC（非物品栏）的 Mort 皮肤是 **slim 模型**：现有 `DungeonHubMortNPC` 的 Value（解 base64 后 `"metadata":{"model":"slim"}`）+ Signature 可以继续用于 NPC；上面的 NEU Value 适合 `getStackHead` 物品头。Ophelia/Malik NEU 未带签名，直接做 NPC 皮肤若不需要签名也可用同 Value（classic 模型）。
> 商店里 `Superboom TNT`、`Dungeonbreaker`、`God Potion` 等若走自定义模型而非原版材质，优先读 `HypixelRuntime/configuration/resourcepacks/skyblockpack`：已有 `cleaver.png`、`super_cleaver.png`、`hyper_cleaver.png`、`giant_cleaver.png`、`flint_arrow.png`、`superboom_tnt.png`、`dungeon_chest_key.png` 等 PNG；其它按 §6.2 的 fallback 材质。

**可选：Boss 展示头（Watcher 展示柜 / 奖励房 / 楼层图标装饰）** — NEU `GOLD_*_HEAD.json` 的 `Value`：

| 文件 | Value |
|---|---|
| `GOLD_BONZO_HEAD.json` | `ewogICJ0aW1lc3RhbXAiIDogMTY0MTcxMjkyOTEwOSwKICAicHJvZmlsZUlkIiA6ICJlZDUzZGQ4MTRmOWQ0YTNjYjRlYjY1MWRjYmE3N2U2NiIsCiAgInByb2ZpbGVOYW1lIiA6ICI0MTQxNDE0MWgiLAogICJzaWduYXR1cmVSZXF1aXJlZCIgOiB0cnVlLAogICJ0ZXh0dXJlcyIgOiB7CiAgICAiU0tJTiIgOiB7CiAgICAgICJ1cmwiIDogImh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvMTVlNzVlYWU4NjliZjBjMjk4ZWU0ODc5MGE2MmMyZDYxNDA3OTBiZDQ4MWIxZGU4OWI3NjhkNTJmMjhjNzRhOSIKICAgIH0KICB9Cn0=` |
| `GOLD_SCARF_HEAD.json` | `ewogICJ0aW1lc3RhbXAiIDogMTcyMDA0MzIxODg3MCwKICAicHJvZmlsZUlkIiA6ICJkM2Y5MjEyMjY3YzM0YzEwYWNjOWZkNGI5MDFkYjI0ZiIsCiAgInByb2ZpbGVOYW1lIiA6ICJkYXl3ZSIsCiAgInNpZ25hdHVyZVJlcXVpcmVkIiA6IHRydWUsCiAgInRleHR1cmVzIiA6IHsKICAgICJTS0lOIiA6IHsKICAgICAgInVybCIgOiAiaHR0cDovL3RleHR1cmVzLm1pbmVjcmFmdC5uZXQvdGV4dHVyZS82MTJmOTBhMmE2NmQ3ZjkzN2NmOWZiMTVjN2Q4YWVmOTdkMzhmNTYyYmQ5Njc4YjI0ZjRjOTA0YjY1YmNjNjBjIgogICAgfQogIH0KfQ==` |
| `GOLD_PROFESSOR_HEAD.json` | `ewogICJ0aW1lc3RhbXAiIDogMTcyMDA0NDE3MzE2NSwKICAicHJvZmlsZUlkIiA6ICI3MThiZmYxOTQxN2U0MjNiYjFjMDY0OGMzN2UxYmMwMCIsCiAgInByb2ZpbGVOYW1lIiA6ICJCbGFja0VuZXJneVBUIiwKICAic2lnbmF0dXJlUmVxdWlyZWQiIDogdHJ1ZSwKICAidGV4dHVyZXMiIDogewogICAgIlNLSU4iIDogewogICAgICAidXJsIiA6ICJodHRwOi8vdGV4dHVyZXMubWluZWNyYWZ0Lm5ldC90ZXh0dXJlLzY4Y2EwM2Q3OGQxNTdkZjM0ZThjNDI4ODFmZjU3ZWE4OTgxODM2N2U0MGUyODhkYTdmOGI0MWNjYTVjMWQ0MDYiCiAgICB9CiAgfQp9` |
| `GOLD_THORN_HEAD.json` | `ewogICJ0aW1lc3RhbXAiIDogMTcyMDA0MzU1Mzc0OSwKICAicHJvZmlsZUlkIiA6ICJjYzU2NjAzYmZiZjg0OGJmOTM3MzY1N2VjYzUyNGI4NyIsCiAgInByb2ZpbGVOYW1lIiA6ICJpc2FhYWFhYV8iLAogICJzaWduYXR1cmVSZXF1aXJlZCIgOiB0cnVlLAogICJ0ZXh0dXJlcyIgOiB7CiAgICAiU0tJTiIgOiB7CiAgICAgICJ1cmwiIDogImh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvYTQwMTY4ZTdmN2JjY2QxOWI1YTFlZGU5YTE5NmI0MWM1N2M5MTk4NWVjNzIzYmNmNDIyMDk2NzUyNTU4MjE1OCIsCiAgICAgICJtZXRhZGF0YSIgOiB7CiAgICAgICAgIm1vZGVsIiA6ICJzbGltIgogICAgICB9CiAgICB9CiAgfQp9` |
| `GOLD_LIVID_HEAD.json` | `ewogICJ0aW1lc3RhbXAiIDogMTYyNTA1NDYzNjc3MSwKICAicHJvZmlsZUlkIiA6ICI4MmM2MDZjNWM2NTI0Yjc5OGI5MWExMmQzYTYxNjk3NyIsCiAgInByb2ZpbGVOYW1lIiA6ICJOb3ROb3RvcmlvdXNOZW1vIiwKICAic2lnbmF0dXJlUmVxdWlyZWQiIDogdHJ1ZSwKICAidGV4dHVyZXMiIDogewogICAgIlNLSU4iIDogewogICAgICAidXJsIiA6ICJodHRwOi8vdGV4dHVyZXMubWluZWNyYWZ0Lm5ldC90ZXh0dXJlLzYyNTEyYWM2Y2M1ZDhjN2FlM2RkZGVlZTJjNDI5ZDRhMmQ2YTgzNDFiZGUwNTZlMThlNWFlMjEwMTFiYmU2NDMiCiAgICB9CiAgfQp9` |
| `GOLD_SADAN_HEAD.json` | `ewogICJ0aW1lc3RhbXAiIDogMTYyNDEyNDIxMTUxNiwKICAicHJvZmlsZUlkIiA6ICJiNTM5NTkyMjMwY2I0MmE0OWY5YTRlYmYxNmRlOTYwYiIsCiAgInByb2ZpbGVOYW1lIiA6ICJtYXJpYW5hZmFnIiwKICAic2lnbmF0dXJlUmVxdWlyZWQiIDogdHJ1ZSwKICAidGV4dHVyZXMiIDogewogICAgIlNLSU4iIDogewogICAgICAidXJsIiA6ICJodHRwOi8vdGV4dHVyZXMubWluZWNyYWZ0Lm5ldC90ZXh0dXJlLzU3NjZhMGQyMWQyNjFjODc4NzYzY2E4MjY0Y2QyZGQwYjE3ZWNmYWMzNDI0MTFkYjA3ODg2YjA3OGU2Y2IwMTMiCiAgICB9CiAgfQp9` |
| `GOLD_NECRON_HEAD.json` | `ewogICJ0aW1lc3RhbXAiIDogMTcyMDA0MzIwNDAxMSwKICAicHJvZmlsZUlkIiA6ICJmMjc0YzRkNjI1MDQ0ZTQxOGVmYmYwNmM3NWIyMDIxMyIsCiAgInByb2ZpbGVOYW1lIiA6ICJIeXBpZ3NlbCIsCiAgInNpZ25hdHVyZVJlcXVpcmVkIiA6IHRydWUsCiAgInRleHR1cmVzIiA6IHsKICAgICJTS0lOIiA6IHsKICAgICAgInVybCIgOiAiaHR0cDovL3RleHR1cmVzLm1pbmVjcmFmdC5uZXQvdGV4dHVyZS8xNjY5ZTBiNDFkYTRmZDU4ZjYyNWJmZDE0MGJiNWIyNGY4NGQ1NmVkZTY2NThiNjhmMTI0NDc4MDQyY2RhZmU2IiwKICAgICAgIm1ldGFkYXRhIiA6IHsKICAgICAgICAibW9kZWwiIDogInNsaW0iCiAgICAgIH0KICAgIH0KICB9Cn0=` |

### 6.2 菜单/物品图标映射（材质、颜色、PNG 来源）

| 菜单/用途 | Wiki PNG / 真实图标 | 无贴图时 fallback | 备注 |
|---|---|---|---|
| 楼层选择图标（Entrance / F1–F7 / Master） | `The_Catacombs_-_Entrance.png`、`The_Catacombs_-_Floor_I.png` … `_Floor_VII.png`、Master 用 `Lower_Master_Floors.png`（M1–M3 共用）与 `Higher_Master_Floors.png`（M4–M7 共用） | Entrance `IRON_DOOR`；普通 `ZOMBIE_HEAD`；Master `WITHER_SKELETON_SKULL` | Wiki 图片直链：`https://hypixelskyblock.minecraft.wiki/images/The_Catacombs_-_Entrance.png` 等；未查到这些图标的公开 skull base64，可用 PNG 做资源包贴图或按现有 fallback |
| Master Mode 开关 | `Redstone_Key.png`（玩家头） | `REDSTONE_BLOCK` | 同上 |
| 职业图标 | Healer `Splash_Potion_of_Healing.png`、Mage `Blaze_Rod.png`、Berserk `Iron_Sword.png`、Archer `Bow.png`、Tank `Leather_Tunic.png` | `SPLASH_POTION` / `BLAZE_ROD` / `IRON_SWORD` / `BOW` / `LEATHER_CHESTPLATE` | 均为原版物品图标，无需自定义头 |
| Death Rules 图标 | `Ghost_Minion_Skin.png`（自定义头） | `SKELETON_SKULL` | PNG 来源 Wiki |
| Malik `Essence Crafting` / `Essence Shop` / 子菜单的 Essence 图标 | `Zombie's_Heart.png`、`Undead_Essence.png`、`Wither_Essence.png`、`Spider_Essence.png`、`Gold_Essence.png`、`Diamond_Essence.png`、`Dragon_Essence.png`、`Ice_Essence.png`、`Crimson_Essence.png`、`Forest_Essence.png`、`Fossil_Essence.png`、`Safari_Essence.png`、`Essence_Guide` 图标 | 分别用 `ZOMBIE_HEAD`、`GHAST_TEAR`、`WITHER_SKELETON_SKULL`、`SPIDER_EYE`、`GOLD_INGOT`、`DIAMOND`、`DRAGON_BREATH`、`PACKED_ICE`、`BLAZE_POWDER`、`OAK_SAPLING`、`BONE`、`LEATHER`、`REDSTONE_TORCH` | 图片均在 Wiki `/images/<File>.png`；NEU 里没有这些菜单图标物品的单独 json |
| Ophelia 功能键 Quiver | `Quiver.png` | `ARROW` | 同 |
| Malik 商店条目图标 | `InfiniBoom™ TNT`（`Enchanted_TNT.png`）、`Chest.png`、`Rabbit's_Foot.png`、`Revive_Stone.png`、`Golden_Apple.png`、`Iron_Chestplate.png`、`Blaze_Powder.png`、`Enchanted_Book.png`、`Crit_Damage.png`、`InfiniLeap™`、`Sugar.png`、`Blessing.png`、`Golden_Pickaxe.png`、`Compass.png`（Secret Tracker 3000） | `TNT`、`CHEST`、`RABBIT_FOOT`、`NETHER_STAR`、`GOLDEN_APPLE`、`IRON_CHESTPLATE`、`BLAZE_POWDER`、`ENCHANTED_BOOK`、`FERMENTED_SPIDER_EYE`、`ENDER_PEARL`、`SUGAR`、`NETHER_STAR`、`GOLDEN_PICKAXE`、`COMPASS` | 真实图标多数是自定义头颅，PNG 名即 Wiki 文件名 |
| Ophelia 装备/武器 | 见 §3.3 fallback | `IRON_SWORD`/`DIAMOND_SWORD`/`NETHERITE_SWORD`、`BOW`、`ARROW`、`LEATHER_HELMET`、`GOLDEN_HELMET`、`CHAINMAIL/IRON/NETHERITE_CHESTPLATE`、`TNT`、`DIAMOND_PICKAXE`、`POTION` | 真实 Hypixel 用资源包自定义模型；`DUNGEON_CHEST_KEY` 的 NEU `ItemModel` 为 `hypixel_skyblock:item/uncategorized/dungeon_chest_key`，`DUNGEONBREAKER` 为 `minecraft:diamond_pickaxe` + `Unbreakable:1B` + `ench:[]`；未发现 numeric CustomModelData 字段（NEU 已迁移到 1.21.4+ `ItemModel` 组件） |
| 玩家头颅（Ready Up / Party Finder） | 各玩家 skin | `PLAYER_HEAD` | 用 `getStackHead(name, skin, ...)` |

### 6.3 菜单/交互音效 Key（优先自定义 key；括号为原版 fallback）

来自资源包 `HypixelRuntime/configuration/resourcepacks/ravengard/assets/hypixel_ravengard/sounds.json`（`sounds.json` 已注册这些 key）：

| 场景 | 推荐 key | 原版 fallback（现有代码常用） |
|---|---|---|
| 打开箱子 GUI | `ui.open` | `block.chest.open` / `ui.button.click` |
| 普通按钮/翻页/切换 | `ui.clicks.click` | `ui.button.click` |
| 重要确认（选层、购买、准备） | `ui.clicks.important_click` | `ui.button.click`（pitch 1.2）或 `entity.experience_orb.pickup` |
| 成功（购买到账、准备完成） | `ui.clicks.good_click` | `entity.experience_orb.pickup` / `entity.player.levelup` |
| 拒绝/材料不足/金币不足/未满足等级 | `ui.clicks.bad_click` | `entity.villager.no` |
| 金币扣除/购买 | `ui.coins.medium_coins`（大额 `ui.coins.large_coins`） | `entity.experience_orb.pickup` |
| 职业/等级提示、Boss 完成 | `ui.level_up` | `ui.toast.challenge_complete` |
| 地牢环境音乐 | `music.game.dungeon_ambience` | 静音或 `music.game.dungeon_ambience`（无原版同名） |
| 地牢环境音 | `ambience.dungeon.dripping_water`、`ambience.dungeon.hum`、`ambience.dungeon.spooky.deep_thumps_1..6`、`ambience.dungeon.spooky.roar`、`ambience.dungeon.spooky.ghost.whispers` / `.breath` / `.singing_1..3` | `ambience.cave` 类 |
| 门开启 | `feature.door.open`（Wither Door / 普通门）；`feature.door.close` 关门 | `block.iron_door.open` + `block.stone.break`（现有）、`block.wooden_door.open` |
| Portal 生成/进入 | `feature.portal.exit.spawn` / `feature.portal.exit.ambience` / `feature.portal.exit.close` | `block.end_portal.spawn`、`block.portal.ambient`、`block.portal.travel` |
| 紧急/倒计时紧张氛围 | `action.tense`、`action.riser`、`action.impact`、`action.alert.dramatic` / `.timpani` / `.strings` / `.rattle` | `block.note_block.pling` / `entity.experience_orb.pickup` |
| 复活/Revive Stone/治疗 | `action.revive`、`action.regen` | `entity.player.levelup`、`block.beacon.activate` |
| 拾取 Key | — | `entity.item.pickup`（Wither pitch 1.2，Blood pitch 0.9；现有）、Blessing `entity.experience_orb.pickup` |
| Watcher 出场/阶段 | — | `entity.wither.spawn`、`entity.wither.shoot`、`entity.wither.death`、`entity.enderman.teleport`、`entity.enderman.ambient` |
| 主 Boss 出场/技能 | — | `entity.wither.spawn`、`entity.ghast.warn`、`entity.blaze.shoot`、`entity.lightning_bolt.thunder`、`entity.iron_golem.attack`、`entity.firework_rocket.launch`、`entity.generic.explode`、`entity.polar_bear.growl`（Sadan 巨像）、`entity.tnt.primed` |

> 说明：ravengard 源文件里另有 `ui.ability_unlocked`、`ui.coins.small_coins`、`ui.coins.coin_bag_shake`、`feature.door.interact`、`action.braam`、`action.drums`、`action.accent`、`action.alert.strings`、`action.alert.timpani` 等可复用。若服务器不加载 ravengard 资源包，统一走 fallback 列，不会产生静音。

---

## 7. 地牢起始房 / Blood Room / Boss Arena 视觉素材建议

Wiki 地图/房间配色约定（做方块主题色时可直接对应）：起点房 Green、普通房 Brown、谜题房 Purple、小 Boss 房 Yellow、Fairy 房 Pink、Blood/Boss 房 Red、Trap 房 Orange（F3+）。E–F7 尺寸：Entrance/F1 Tiny(4×4 / 4×5)，F2–F4 Small(5×5 / 6×5)，F5 Medium(6×5)，F6 Medium(6×6)，F7 Large(6×6)；M 同普通。起点房是 1×1 方形入口房，无秘密（Wiki `Entrance_Room`）。

### 7.1 起始房（Entrance / Green Room）

| 项 | 建议 |
|---|---|
| 结构 | 约 15×15、高 9–11 的方形石砖厅；四角/墙裙用 `CHISELED_STONE_BRICKS` / `CRACKED_STONE_BRICKS` / `MOSSY_STONE_BRICKS` 混铺；天花板拱肋用 `STONE_BRICK_STAIRS` + `STONE_BRICK_SLAB`；门口做 3×4 石砖拱门，Mort 站门前偏侧，门后是锁住的起始门 |
| 配色 | 主色 `STONE_BRICKS`/`GRAY_CONCRETE`；绿色强调 `DARK_OAK_LEAVES`? 更贴合地牢：`OXIDIZED_COPPER`/`PRISMARINE_BRICKS`/`EMERALD_BLOCK`（少量）+ `SEA_LANTERN`；地面中央铺绿色陶瓦/海晶灯十字纹，暗示 Green Room |
| 灯光 | 整体亮度 7–9：天花板嵌入 `SEA_LANTERN`（每 6–7 格 1 个）或 `OCHRE_FROGLIGHT` 作暖光；墙挂 `SOUL_LANTERN`/`SOUL_TORCH`（青蓝冷光）制造地牢幽暗感；门口两侧 `REDSTONE_LAMP`（不亮）或 `CANDLE` 阵列；别忘了 invisible `Block.LIGHT` 补光（现有 `placeRoomLights`） |
| 道具 | 铁栅栏、锁链（`IRON_BARS` 做吊灯）、讲台/书架、旧旗帜（`GRAY_BANNER`/`BLACK_BANNER`）、起点门上方 `REDSTONE_LAMP` 做「未开启」指示灯，开始时切换为 `EMERALD_BLOCK`/亮灯 |
| 粒子 | 低频 `SMOKE`/`ASH` 从天花板落下，`PORTAL` 在门缝处极少量；不要过密影响找 Mort |
| 音效 | 进本循环 `music.game.dungeon_ambience`（音量 0.4）+ 稀疏 `ambience.dungeon.dripping_water`/`ambience.dungeon.hum`；玩家靠近 Mort 可 `feature.door.interact` 轻量提示；准备完成 `ui.clicks.good_click` + `ui.level_up` |

### 7.2 Blood Room（The Watcher 竞技场）

| 项 | 建议 |
|---|---|
| 结构（对齐 Wiki 描述） | 对称矩形/方形大厅（约 25×25、高 13），红色主题；入口侧是 Blood Door（3×4，`RED_TERRACOTTA` + `CRIMSON_PLANKS`/`NETHER_WART_BLOCK` 门框，硫磺/红石灯点缀）；中央留 9×9 开阔战斗区，四周高台/柱廊。Wiki：馆内有 4 条锁链（`IRON_BARS`/`CHAIN`），墙上/展示柜放 Undead 与 Player 头颅（装饰头颅可用 §6.1 的 Golden 头或普通 `SKELETON_SKULL`/`ZOMBIE_HEAD`）；F4+ 可在 Watcher 两侧加 2 个 Watchful Eye（`DRAGON_HEAD`/`ENDER_EYE` 悬浮装饰），F7 去掉四根柱给巨人空间 |
| 配色 | 主色 `STONE_BRICKS` + `DEEPSLATE_TILES`；红色强调 `RED_TERRACOTTA`、`NETHER_WART_BLOCK`、`CRIMSON_HYPHAE` 作墙带/地毯；黑曜石/`POLISHED_BLACKSTONE` 做祭坛；地面中央红石灯/`REDSTONE_BLOCK` 环 + `RED_CARPET` 纹 |
| Watcher 视觉核心 | 房间正前方悬空 5–6 格的巨型独眼：可用 `PLAYER_HEAD` 自绘眼球或 `ENDER_EYE` + 屏障/盔甲架/展示实体组合（现有 `Watcher` 实体），周围 `END_ROD` 竖向光束 + 每 10 tick `PORTAL`/`DUST`（暗红/紫）粒子；出场 `entity.wither.spawn` + `entity.enderman.teleport`，召唤小怪 `entity.enderman.teleport`/`entity.wither.shoot`，清完 `entity.wither.death` + `block.end_portal.spawn` |
| 灯光 | 亮度 6–8 的压迫感：`SHROOMLIGHT`/`REDSTONE_LAMP`（亮）沿柱和檐口做暗红环境光，中央战斗区用隐形 `Block.LIGHT` 保证可见；4 条锁链顶端挂 `SOUL_LANTERN` 或 `END_ROD`；血池/地面凹槽 `RED_STAINED_GLASS` + `REDSTONE_BLOCK` 下打光 |
| 粒子 | 常驻：中央祭坛 `SMOKE`（少量）、Watcher 周围 `PORTAL` 稀疏；召唤：`FLAME`/`SOUL_FIRE_FLAME` 环 + `ENCHANT`；阶段结束/传送门开启：`REVERSE_PORTAL`/`WITCH`；地面可加 `CRIMSON_SPORE` 或红色 `DUST` 飘落 |
| 音效 | 进入/开门：`feature.door.open` + `ambience.dungeon.spooky.ghost.whispers`/`deep_thumps_*`（低频循环）；Watcher 出场：`entity.wither.spawn`（pitch 0.8）+ `ambience.dungeon.spooky.roar` + `action.tense`；战斗中重启 `action.alert.timpani` 作召唤提示；清完：`action.revive`/`ui.level_up`，传送门生成 `feature.portal.exit.spawn` + `block.end_portal.spawn` |

**Boss 传送门（Blood Room 清完后）**：2×3 内空 `NETHER_PORTAL`（axis 沿玩家进入方向）+ `OBSIDIAN` 2 格厚门框，顶部两角 `BEDROCK` 或按层放对应颜色强调块（F1 红、F2 冰蓝、F3 白、F4 绿、F5 灰、F6 橙、F7 紫/黑）；门楣用 `CHISELED_STONE_BRICKS`/`GOLD_BLOCK`，门上悬浮对应 Boss 的 Golden Head（§6.1）。粒子：`PORTAL`/`REVERSE_PORTAL`/`ENCHANT`/`END_ROD`；声音用 `feature.portal.exit.ambience` 循环（低音量）+ 生成时 `feature.portal.exit.spawn`，进入时 `feature.portal.exit.close` + `block.portal.travel`。

### 7.3 Boss Arena（独立 Boss 大厅）

现有 `BossArena.java` 已是 45×45 室内大 Hall（中心 `4096, 66, 4096`、内半宽 22、墙高 11、顶 y=78、四柱在 ±15、中央菱形灯台 + 海晶灯），结构与配色可直接沿用并加以下强化：

| 层 | 地面/墙主块 | 强调块（terracotta/concrete 色带/柱/地毯） | 灯光/氛围建议 |
|---|---|---|---|
| Entrance | `STONE_BRICKS` | `COBBLESTONE` | 冷灰、海晶灯为主；作为无主 Boss 的 Watcher 收尾场 |
| F1 Bonzo | `STONE_BRICKS` | `RED_TERRACOTTA`（ Circus 红） | 红金点缀 `GOLD_BLOCK` 放柱顶；`REDSTONE_LAMP` 打暖光；可用 `FIREWORK_ROCKET` 装饰/气球粒子（`ENTITY_EFFECT`/`FIREWORK`） |
| F2 Scarf | `STONE_BRICKS` | `LIGHT_BLUE_TERRACOTTA` + `QUARTZ_BLOCK` | 蓝白冷光 `SEA_LANTERN`/`BLUE_ICE`；`SNOW` 粒子或 `CLOUD` 雾 |
| F3 Professor | `STONE_BRICKS` | `QUARTZ_BLOCK` | 白瓷砖讲堂感，`SEA_LANTERN` + `END_ROD`；可用 `BOOKSHELF`/`CHISELED_BOOKSHELF` 做墙饰 |
| F4 Thorn | `MOSSY_STONE_BRICKS` | `LIME_TERRACOTTA` + `MOSSY_STONE_BRICKS` | 绿色 `SHROOMLIGHT`/海晶灯；`SPORE_BLOSSOM` 或 `AZALEA` 点缀；粒子 `HAPPY_VILLAGER`/绿色 `DUST` |
| F5 Livid | `DEEPSLATE_TILES` | `GRAY_CONCRETE` + `POLISHED_BLACKSTONE` | 暗场 + 少量 `SOUL_LANTERN` 冷蓝；`SMOKE` 粒子多，`IRON_BARS` 吊灯；地面做一圈 `GRAY_CARPET` 分身站位点 |
| F6 Sadan | `STONE_BRICKS` | `ORANGE_TERRACOTTA` + `CHISELED_STONE_BRICKS` | 橙红暖光 `SHROOMLIGHT`/`REDSTONE_LAMP`；中央巨像落点做 7×7 圆形 `ORANGE_CONCRETE` + `REDSTONE_BLOCK` 边；`LAVA` 暗槽可放柱后（安全、不伤玩家） |
| F7 / M7 Wither Lords | `POLISHED_BLACKSTONE` | `PURPLE_CONCRETE` / `PURPLE_TERRACOTTA` + `DEEPSLATE_BRICKS` | 黑紫配色 + `AMETHYST_BLOCK`/`PURPLE_STAINED_GLASS` 窗带；`END_ROD` + 隐形灯照明；粒子 `PORTAL`/`SMOKE`/`WITCH`；Boss 技能：Maxor 用 `entity.wither.shoot` + `SOUL_FIRE_FLAME`，Storm 用 `entity.lightning_bolt.thunder` + `ELECTRIC_SPARK`，Goldor 用 `entity.iron_golem.attack` + 地面 `DUST` 冲击环，Necron 用 `entity.wither.spawn`/`entity.wither.shoot` + `FLAME` |

**通用竞技场素材清单**：

- 地面：主块 + 中央 9×9 菱形/十字强调环（现有 `dist == 4` 环 + 中心海晶灯），四向 `i=8..18 step 5` 灯带；墙带 `y=Y0+3..4` 用强调块；四根柱顶海晶灯，柱基 `CHISELED_STONE_BRICKS`；屋顶每 7 格嵌灯。
- 灯光：`SEA_LANTERN` 作主光 + 按层替换 `SHROOMLIGHT`/`GLOWSTONE`/`OCHRE_FROGLIGHT`；角落/墙槽加 `SOUL_LANTERN` 或 `SOUL_TORCH` 做冷暖对比；所有玩家可见战斗面用隐形 `Block.LIGHT`（等级 12–15）托底，避免 Minestom 光照断层。
- 粒子：`PORTAL`（传送门/黑紫 Boss）、`SMOKE`/`LARGE_SMOKE`（残败）、`FLAME`/`SOUL_FIRE_FLAME`（F1/F6/Necron）、`ELECTRIC_SPARK`/`END_ROD`（F2/F3/Storm）、`HAPPY_VILLAGER`/`DUST` 绿（F4）、`SPELL_MOB`/`WITCH`（F5 分身与药水）、`EXPLOSION`/`EXPLOSION_EMITTER`（Bonzo 气球、Goldor 重击）。
- 音效：见 §6.3；Boss 出场统一 `entity.wither.spawn`（按 Boss 换 pitch）+ 层主题环境音；击杀 `entity.wither.death` + `ui.level_up`；宝箱生成 `ui.clicks.important_click` + `block.chest.open`。

---

## 8. 数据来源与可信度备注

1. **菜单槽位/lore/颜色**：来自 `hypixelskyblock.minecraft.wiki` 的 `Mort`、`Ophelia`、`Malik` 页面内嵌 `mcui` HTML 的 `data-minetip-title` / `data-minetip-text`（逐槽解析），属当前最高可信度；`§7§7` 等重复码为 Wiki 保存旧格式残留。
2. **Ophelia 渐进解锁**：解析其 8 个 `tabbertab`（Default、Floor I…VII）真实槽位得到；`Floor I` 标签对应「完成 F1 后」的商店状态。
3. **Cleaver 矛盾**：GUI 槽位图无 Cleaver，但 Wiki `Shop` 表 + NEU 配方都有且 Super Cleaver 交换需要它；实现时建议补一个可购买入口，别直接忽略。
4. **Dungeonbreaker 成本**：Wiki tooltip/NEU 物品 lore 都是 `500 Wither Essence`，不是金币；现有代码注释已意识到但未改。
5. **Ready Up 界面**：Wiki 无独立页面；标题 `Catacombs - ...`、头颅下方 +9 槽 `Not Ready/Ready` 玻璃、点已选职业 ready、`Start Dungeon?` 按钮均来自公开客户端模块源码；具体职业槽 11–15、头颅 29–33、玻璃 38–42、Auto 50/Close 49 是沿用项目现有布局，未找到 Wiki 截图/转储逐槽确认。
6. **聊天原文**：带色原文均逐字符来自 SkyHanni / Skytils / MeowAddons / NoammAddons / AutoReady 源码正则或测试字符串；无色原文来自 Wiki 对话表或 BloomModule 正则。结算块的得分/排名行句式确定，但完整逐行颜色在公开源码中只有正则/重建版本，文中已明确标注。
7. **Skull Texture**：全部从 NEU `items/*.json` 的 `SkullOwner.Properties.textures[0].Value` 原样粘贴；菜单图标若没有 NEU 物品文件，则给出 Wiki PNG 文件名与 fallback 材质，不虚构 base64。
8. **音效**：自定义 key 均来自本机 `HypixelRuntime/.../ravengard/.../sounds.json` 已注册项；fallback 是原版 1.21 资源键，已在现有 `DungeonInstance.java` 中大量使用。
