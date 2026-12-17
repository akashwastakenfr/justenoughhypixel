# Dungeon Gear handoff

## 所有权 / 目录
- Armor 定义（新文件）：`core-skyblock/src/main/java/fun/ascent/skyblock/item/items/armor/dungeon/**`
  - package: `fun.ascent.skyblock.item.items.armor.dungeon`
- Weapon 定义（新文件）：`core-skyblock/src/main/java/fun/ascent/skyblock/item/items/swords/dungeon/**`
  - package: `fun.ascent.skyblock.item.items.swords.dungeon`
- 未修改 `ItemCatalog` / `ItemRegistry` / `SkyblockItem` / 任何已有 items 文件。需要主 agent 把下面类注册到 `ItemCatalog.all()`。

## 数据来源
- 基础 stats / 名称 / 稀有度 / 材质 / 地下城标记：Hypixel 官方 items API (`https://api.hypixel.net/v2/resources/skyblock/item`) 当前数据（2026-12）。
- 技能、套装效果、lore：Hypixel SkyBlock Community Wiki (`hypixelskyblock.minecraft.wiki`)。
- 每个定义类在 `apply(builder)` 里显式设置 `displayName`、`itemType`、`dungeon(true)`、全部基础 `stat(...)`、`description(...)`、染色/宝石槽/能力。**rarity 和 material 仍由 `ItemRegistry` 的 API 缓存决定**（`SkyblockItem.Builder` 不允许定义类改 rarity/material）；这些 id 全部存在于官方 API 缓存，注册 `ItemDefinition` 后 `convert()` 会用 API 的 rarity/material + 本类的 apply 覆盖，显示正确。
- `Necron's Blade (Unrefined)` 也顺带加入（未要求但同族）。

## 注意事项（给主 agent）
1. **旧定义覆盖**：已有 `armor/NecronArmor.java`（`POWER_WITHER_*`）和 `armor/WitherArmor.java`（`WITHER_*`）只写了 description、没有 stats。本批 `WitherArmorSets` 用相同 item id 提供完整 stats/染色/宝石槽/套装。请把 `WitherArmorSets.*` 注册在旧 `NecronArmor`/`WitherArmor` **之后**（`ItemCatalog` 顺序靠后的覆盖靠前的；`ItemDefinitions.init()` 会打 duplicate warning 属预期），或删除旧注册行。注意 `POWER_WITHER_HELMET` 等还承担旧 `NECRON_HELMET` alias 的解析（`ItemRegistry.resolveAlias`），id 不变。
2. **已存在、本批跳过（items agent 已有文件）**：
   - `swords/Hyperion.java` (HYPERION)
   - `swords/LividDagger.java` (LIVID_DAGGER)
   - `swords/ShadowFury.java` (SHADOW_FURY)
   - `swords/SpiritSceptre.java` (BAT_WAND)
   - `swords/DreadlordSword.java` (CRYPT_DREADLORD_SWORD)
   - `swords/Conjuring.java` (CONJURING_SWORD)
   - `swords/SilentDeath.java`, `swords/DarkClaymore.java`
   - `bows/LastBreath.java` (LAST_BREATH)
   - “Fabled” 不是独立物品（是 reforge），未创建。
3. **武器能力**：
   - `WitherBlades.Valkyrie/Astraea/Scylla`：Wither Impact（RIGHT_CLICK，300 Mana，10 格传送 + 6 格范围 10,000 魔法伤害 + Wither Shield 音效），实现复用现有 Hyperion 流程；Mana cost 按当前 wiki 用 300（现有 `Hyperion.java` 仍写 25，未改动）。
   - `FlowerOfTruth`：Heat-Seeking Rose 弹射最多 3 个目标，伤害 1x/2x/3x，Health Cost 100（ability metadata `healthCost=100`，`onRightClick` 里 `removeHealth(100)`），Cooldown 1s。
   - `BonzoStaff`：Showtime，90 Mana，1000 base dmg (0.2 Int scaling)。
   - `SpiritSword`：Spirit Bomb，8000 dmg，10s cd；被动描述 +2% 对 Undead per 1% missing HP。
   - `NecromancerSword`：Raise Souls lore/ability；`onRightClick` 目前只发 actionbar “No souls stored! (0/2)”——缺 Necromancy 存储系统（遗留）。
   - `MachineGunShortbow`：Rapid Fire 是 `AbilityType.LEFT_CLICK`，`onLeftClick` 自己管理 100s 冷却并调度 8 秒每 tick? 实际每 20 tick 一轮 5 箭 ×70% 伤害。注意 `PlayerItemUseEvent` 目前只路由 RIGHT_CLICK/SNEAK，**LEFT_CLICK 还没有全局调用点**（`Terminator.onLeftClick` 也一样），需要在战斗监听器里接入。
   - `FelSword`、`AdaptiveBlade`、`EarthenBlade`、`ZombieCommanderWhip`、`SoulstealerBow`、`SniperBow`：只写被动/职业 lore 与 stats（右键职业能力属通用系统，未单独实现）。
   - `SpiritGear.SpiritBoots`：`AbilityType.SNEAK`，Spirit Glide，250 Mana/60s cd，右键触发给 `spirit_glide` +100 Speed 5s（轻量实现，无真正飞行）。
4. **套装效果都是 lore/数值，不含事件驱动套装逻辑**（如 Witherborn 召唤、SA 击杀叠力量、Bonzo Mask 免死、Spirit Mask 免死、Mender 治疗加成等；仅 stats 与能力音效/伤害可运作）。`BonzoMask` 只有 lore。
5. **数值口径**：dungeon 掉落类物品有多档 `tiered_stats`（0 星/各层基础）；本批取 API 第一档（0★）作为基础 stats，即不包含 Catacombs 加成或星级缩放。装备的防御/生命/职业加成等均为 API 基础值（wiki 页有时显示更高档位，以 API 为准）。
   - `ZOMBIE_COMMANDER_WHIP` API `tier=LEGENDARY`（wiki 旧页写 EPIC），按 API 用 LEGENDARY。
   - `EARTH_SHARD` 现显示名 `Earthen Blade`（2026-03 改名）。
   - `BAT_WAND` 显示名 `Spirit Sceptre`（已由 items agent 处理）。
   - `THORNS_BOOTS` 显示名 `Spirit Boots`。
   - `CRYPT_BOW` 显示名 `Soulstealer Bow`。
   - `STONE_BLADE` 显示名 `Adaptive Blade`。
   - `MACHINE_GUN_BOW` 显示名 `Machine Gun Shortbow`。
   - `CONJURING_SWORD` 显示名 `Conjuring`。
6. **探针**：`fun.ascent.skyblock.item.items.swords.dungeon.DungeonGearProbe`（非 ItemDefinition，不注册！）。`main`/`validate()` 不依赖运行中服务器，对全部 101 个定义做 builder apply、build、buildItemStack、lore `DUNGEON` 标记、唯一 id 与关键 stat 断言。运行：
   `.\gradlew.bat :core-skyblock:compileJava` 后可直接用 java 运行该类（classpath 含 core-skyblock/commons 依赖），或写 JUnit 调 `DungeonGearProbe.validate()`。
7. 文件均未 commit/push；未碰手机。

## 定义类清单（package.ClassName）

### armor.dungeon（86 个）
package `fun.ascent.skyblock.item.items.armor.dungeon`：

- `ShadowAssassinArmor` (all() = 4): `ShadowAssassinArmor.ShadowAssassinHelmet` (SHADOW_ASSASSIN_HELMET), `ShadowAssassinArmor.ShadowAssassinChestplate` (SHADOW_ASSASSIN_CHESTPLATE), `ShadowAssassinArmor.ShadowAssassinLeggings` (SHADOW_ASSASSIN_LEGGINGS), `ShadowAssassinArmor.ShadowAssassinBoots` (SHADOW_ASSASSIN_BOOTS)
- `WitherArmorSets` (all() = 20):
  - `WitherHelmet` (WITHER_HELMET), `WitherChestplate` (WITHER_CHESTPLATE), `WitherLeggings` (WITHER_LEGGINGS), `WitherBoots` (WITHER_BOOTS)
  - `NecronHelmet` (POWER_WITHER_HELMET), `NecronChestplate` (POWER_WITHER_CHESTPLATE), `NecronLeggings` (POWER_WITHER_LEGGINGS), `NecronBoots` (POWER_WITHER_BOOTS)
  - `StormHelmet` (WISE_WITHER_HELMET), `StormChestplate` (WISE_WITHER_CHESTPLATE), `StormLeggings` (WISE_WITHER_LEGGINGS), `StormBoots` (WISE_WITHER_BOOTS)
  - `GoldorHelmet` (TANK_WITHER_HELMET), `GoldorChestplate` (TANK_WITHER_CHESTPLATE), `GoldorLeggings` (TANK_WITHER_LEGGINGS), `GoldorBoots` (TANK_WITHER_BOOTS)
  - `MaxorHelmet` (SPEED_WITHER_HELMET), `MaxorChestplate` (SPEED_WITHER_CHESTPLATE), `MaxorLeggings` (SPEED_WITHER_LEGGINGS), `MaxorBoots` (SPEED_WITHER_BOOTS)
  - fully qualified 前缀均为 `fun.ascent.skyblock.item.items.armor.dungeon.WitherArmorSets.` + 上面嵌套类名。
- `AdaptiveArmor` (all() = 4): `AdaptiveArmor.AdaptiveHelmet` (ADAPTIVE_HELMET), `AdaptiveArmor.AdaptiveChestplate` (ADAPTIVE_CHESTPLATE), `AdaptiveArmor.AdaptiveLeggings` (ADAPTIVE_LEGGINGS), `AdaptiveArmor.AdaptiveBoots` (ADAPTIVE_BOOTS)
- `BonzoMask` (BONZO_MASK)
- `SpiritGear` (all() = 2): `SpiritGear.SpiritBoots` (THORNS_BOOTS), `SpiritGear.SpiritMask` (SPIRIT_MASK)
- `SkeletonArmor` (all() = 16): 嵌套类 `GruntHelmet` (SKELETON_GRUNT_HELMET), `GruntChestplate` (SKELETON_GRUNT_CHESTPLATE), `GruntLeggings` (SKELETON_GRUNT_LEGGINGS), `GruntBoots` (SKELETON_GRUNT_BOOTS), `SoldierHelmet` (SKELETON_SOLDIER_HELMET), `SoldierChestplate` (SKELETON_SOLDIER_CHESTPLATE), `SoldierLeggings` (SKELETON_SOLDIER_LEGGINGS), `SoldierBoots` (SKELETON_SOLDIER_BOOTS), `MasterHelmet` (SKELETON_MASTER_HELMET), `MasterChestplate` (SKELETON_MASTER_CHESTPLATE), `MasterLeggings` (SKELETON_MASTER_LEGGINGS), `MasterBoots` (SKELETON_MASTER_BOOTS), `LordHelmet` (SKELETON_LORD_HELMET), `LordChestplate` (SKELETON_LORD_CHESTPLATE), `LordLeggings` (SKELETON_LORD_LEGGINGS), `LordBoots` (SKELETON_LORD_BOOTS) — 全限定名 `fun.ascent.skyblock.item.items.armor.dungeon.SkeletonArmor.<嵌套类>`
- `ZombieArmor` (all() = 16): `SoldierHelmet` (ZOMBIE_SOLDIER_HELMET), `SoldierChestplate` (ZOMBIE_SOLDIER_CHESTPLATE), `SoldierLeggings` (ZOMBIE_SOLDIER_LEGGINGS), `SoldierBoots` (ZOMBIE_SOLDIER_BOOTS), `KnightHelmet` (ZOMBIE_KNIGHT_HELMET), `KnightChestplate` (ZOMBIE_KNIGHT_CHESTPLATE), `KnightLeggings` (ZOMBIE_KNIGHT_LEGGINGS), `KnightBoots` (ZOMBIE_KNIGHT_BOOTS), `CommanderHelmet` (ZOMBIE_COMMANDER_HELMET), `CommanderChestplate` (ZOMBIE_COMMANDER_CHESTPLATE), `CommanderLeggings` (ZOMBIE_COMMANDER_LEGGINGS), `CommanderBoots` (ZOMBIE_COMMANDER_BOOTS), `LordHelmet` (ZOMBIE_LORD_HELMET), `LordChestplate` (ZOMBIE_LORD_CHESTPLATE), `LordLeggings` (ZOMBIE_LORD_LEGGINGS), `LordBoots` (ZOMBIE_LORD_BOOTS) — 全限定名 `fun.ascent.skyblock.item.items.armor.dungeon.ZombieArmor.<嵌套类>`
- `HeavyArmor` (all() = 8): `HeavyHelmet` (HEAVY_HELMET), `HeavyChestplate` (HEAVY_CHESTPLATE), `HeavyLeggings` (HEAVY_LEGGINGS), `HeavyBoots` (HEAVY_BOOTS), `SuperHeavyHelmet` (SUPER_HEAVY_HELMET), `SuperHeavyChestplate` (SUPER_HEAVY_CHESTPLATE), `SuperHeavyLeggings` (SUPER_HEAVY_LEGGINGS), `SuperHeavyBoots` (SUPER_HEAVY_BOOTS) — 全限定名 `...armor.dungeon.HeavyArmor.<嵌套类>`
- `BouncyArmor` (all() = 4): `BouncyHelmet` (BOUNCY_HELMET), `BouncyChestplate` (BOUNCY_CHESTPLATE), `BouncyLeggings` (BOUNCY_LEGGINGS), `BouncyBoots` (BOUNCY_BOOTS) — `...armor.dungeon.BouncyArmor.<嵌套类>`
- `SkeletorArmor` (all() = 4): `SkeletorHelmet` (SKELETOR_HELMET), `SkeletorChestplate` (SKELETOR_CHESTPLATE), `SkeletorLeggings` (SKELETOR_LEGGINGS), `SkeletorBoots` (SKELETOR_BOOTS) — `...armor.dungeon.SkeletorArmor.<嵌套类>`
- `MenderHelmets` (all() = 3): `MenderHelmets.MenderHelmet` (MENDER_HELMET), `MenderHelmets.MenderFedora` (MENDER_FEDORA), `MenderHelmets.MenderCrown` (MENDER_CROWN)
- `DungeonGoggles` (all() = 3): `DungeonGoggles.DarkGoggles` (DARK_GOGGLES), `DungeonGoggles.ShadowGoggles` (SHADOW_GOGGLES), `DungeonGoggles.WitherGoggles` (WITHER_GOGGLES)
- `SniperHelmet` (SNIPER_HELMET)

### swords.dungeon（15 个）
package `fun.ascent.skyblock.item.items.swords.dungeon`：

- `WitherBlades.Valkyrie` (VALKYRIE)
- `WitherBlades.Astraea` (ASTRAEA)
- `WitherBlades.Scylla` (SCYLLA)
- `WitherBlades.NecronBladeUnrefined` (NECRON_BLADE)
- `FlowerOfTruth` (FLOWER_OF_TRUTH)
- `FelSword` (FEL_SWORD)
- `AdaptiveBlade` (STONE_BLADE)
- `BonzoStaff` (BONZO_STAFF)
- `SpiritSword` (SPIRIT_SWORD)
- `NecromancerSword` (NECROMANCER_SWORD)
- `ZombieCommanderWhip` (ZOMBIE_COMMANDER_WHIP)
- `SoulstealerBow` (CRYPT_BOW)
- `MachineGunShortbow` (MACHINE_GUN_BOW)
- `SniperBow` (SNIPER_BOW)
- `EarthenBlade` (EARTH_SHARD)
- 全限定名：`fun.ascent.skyblock.item.items.swords.dungeon.WitherBlades.<嵌套类>` / `fun.ascent.skyblock.item.items.swords.dungeon.<类名>`。
- `DungeonWeaponSupport`：包内工具类，不注册。
- `DungeonGearProbe`：探针，不注册。

## 建议注册片段（ItemCatalog.all()）
```java
// Dungeon armor (放在旧 NecronArmor / WitherArmor 之后以覆盖旧定义)
items.addAll(fun.ascent.skyblock.item.items.armor.dungeon.ShadowAssassinArmor.all());
items.addAll(fun.ascent.skyblock.item.items.armor.dungeon.WitherArmorSets.all());
items.addAll(fun.ascent.skyblock.item.items.armor.dungeon.AdaptiveArmor.all());
items.add(new fun.ascent.skyblock.item.items.armor.dungeon.BonzoMask());
items.addAll(fun.ascent.skyblock.item.items.armor.dungeon.SpiritGear.all());
items.addAll(fun.ascent.skyblock.item.items.armor.dungeon.SkeletonArmor.all());
items.addAll(fun.ascent.skyblock.item.items.armor.dungeon.ZombieArmor.all());
items.addAll(fun.ascent.skyblock.item.items.armor.dungeon.HeavyArmor.all());
items.addAll(fun.ascent.skyblock.item.items.armor.dungeon.BouncyArmor.all());
items.addAll(fun.ascent.skyblock.item.items.armor.dungeon.SkeletorArmor.all());
items.addAll(fun.ascent.skyblock.item.items.armor.dungeon.MenderHelmets.all());
items.addAll(fun.ascent.skyblock.item.items.armor.dungeon.DungeonGoggles.all());
items.add(new fun.ascent.skyblock.item.items.armor.dungeon.SniperHelmet());
// Dungeon weapons
items.addAll(fun.ascent.skyblock.item.items.swords.dungeon.WitherBlades.all());
items.add(new fun.ascent.skyblock.item.items.swords.dungeon.FlowerOfTruth());
items.add(new fun.ascent.skyblock.item.items.swords.dungeon.FelSword());
items.add(new fun.ascent.skyblock.item.items.swords.dungeon.AdaptiveBlade());
items.add(new fun.ascent.skyblock.item.items.swords.dungeon.BonzoStaff());
items.add(new fun.ascent.skyblock.item.items.swords.dungeon.SpiritSword());
items.add(new fun.ascent.skyblock.item.items.swords.dungeon.NecromancerSword());
items.add(new fun.ascent.skyblock.item.items.swords.dungeon.ZombieCommanderWhip());
items.add(new fun.ascent.skyblock.item.items.swords.dungeon.SoulstealerBow());
items.add(new fun.ascent.skyblock.item.items.swords.dungeon.MachineGunShortbow());
items.add(new fun.ascent.skyblock.item.items.swords.dungeon.SniperBow());
items.add(new fun.ascent.skyblock.item.items.swords.dungeon.EarthenBlade());
```

## 遗留 / TODO
- `Necromancy` 灵魂存储（Necromancer Sword 目前占位提示）。
- 通用 LEFT_CLICK 事件路由（Machine Gun Shortbow Rapid Fire、Terminator Salvation）。
- 套装真实事件逻辑（Witherborn 召唤、SA 击杀叠 Strength、Bonzo/Spirit Mask 免死、Mender 治疗加成、Adaptive 职业自适应等）未实现，仅 lore + stats。
- 若需要把 rarity/material 也离线兜底（不依赖 API 缓存），应补 `configuration/skyblock/items` YAML 或扩展 registry（超出本 agent 文件范围）。
- 未注册到 ItemCatalog，等待主 agent 合入上述片段。
