package fun.ascent.skyblock.data;

import fun.ascent.skyblock.data.impl.*;
import fun.ascent.skyblock.hotm.HotmData;
import fun.ascent.skyblock.player.bestiary.BestiaryProgress;
import fun.ascent.skyblock.player.SkyblockPlayer;
import fun.ascent.skyblock.player.level.SkyblockLevel;
import fun.ascent.skyblock.player.skill.SkillType;
import fun.ascent.skyblock.player.stats.StatBuilder;
import fun.ascent.skyblock.player.stats.Stats;
import fun.ascent.skyblock.quest.QuestData;
import lombok.Getter;
import net.minestom.server.entity.EquipmentSlot;
import net.minestom.server.item.ItemStack;
import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import fun.ascent.skyblock.player.profiles.SkyblockProfile.BankTransaction;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Function;

public class SkyblockDataHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger(SkyblockDataHandler.class);

    @Getter protected UUID playerUuid;
    @Getter protected UUID profileId;
    protected final Map<String, Datapoint<?>> datapoints = new ConcurrentHashMap<>();
    private boolean loaded;

    public SkyblockDataHandler(UUID playerUuid, UUID profileId) {
        this.playerUuid = playerUuid;
        this.profileId = profileId;
        initDefaults();
    }

    private static ItemStack refresh(ItemStack item) {
        if (item == null || item.isAir()) return ItemStack.AIR;
        return fun.ascent.skyblock.item.SkyblockItem.refreshStoredStack(item);
    }

    private void initDefaults() {
        for (Data data : Data.values()) {
            datapoints.put(data.getKey(), data.getDefaultDatapoint().deepClone());
        }
    }

    private void resetDefault(Data data) {
        datapoints.put(data.getKey(), data.getDefaultDatapoint().deepClone());
    }

    public synchronized void load(Document document) {
        if (document == null) return;
        // Constructor already populated defaults; only re-seed when reusing a
        // handler (avoids cloning every default datapoint twice on login).
        if (loaded) {
            initDefaults();
        }
        loaded = true;
        for (Data data : Data.values()) {
            String key = data.getKey();
            if (!document.containsKey(key)) continue;
            Object raw = document.get(key);
            if (raw == null) {
                resetDefault(data);
                continue;
            }
            if (!(raw instanceof String serialized)) {
                LOGGER.warn("Datapoint '{}' has unexpected type {}; keeping default", key, raw.getClass().getSimpleName());
                resetDefault(data);
                continue;
            }
            Datapoint<?> dp = datapoints.get(key);
            if (dp == null) {
                dp = data.getDefaultDatapoint().deepClone();
                datapoints.put(key, dp);
            }
            try {
                dp.deserialize(serialized);
                if (dp.getValue() == null) {
                    resetDefault(data);
                }
            } catch (RuntimeException e) {
                LOGGER.warn("Failed to deserialize datapoint '{}'; resetting to default: {}", key, e.toString());
                resetDefault(data);
            }
        }
    }

    public synchronized Document save() {
        Document doc = new Document();
        doc.put("_owner", playerUuid != null ? playerUuid.toString() : "");
        doc.put("_id", profileId != null ? profileId.toString() : "");
        for (Data data : Data.values()) {
            Datapoint<?> dp = datapoints.get(data.getKey());
            if (dp == null) dp = data.getDefaultDatapoint().deepClone();
            String serialized;
            try {
                serialized = dp.serialize();
            } catch (RuntimeException e) {
                LOGGER.warn("Failed to serialize datapoint '{}'; falling back to default: {}", data.getKey(), e.toString());
                try {
                    serialized = data.getDefaultDatapoint().serialize();
                } catch (RuntimeException fallbackError) {
                    LOGGER.error("Failed to serialize default datapoint '{}': {}", data.getKey(), fallbackError.toString());
                    serialized = null;
                }
            }
            if (serialized != null) {
                doc.put(data.getKey(), serialized);
            }
        }
        return doc;
    }

    public Datapoint<?> get(Data data) {
        if (data == null) return null;
        return datapoints.get(data.getKey());
    }

    public <T extends Datapoint<?>> T get(Data data, Class<T> clazz) {
        if (data == null) return null;
        Datapoint<?> dp = datapoints.get(data.getKey());
        return dp == null ? null : clazz.cast(dp);
    }

    /**
     * Syncs data from the live player to the datapoints (onQuit)
     */
    @SuppressWarnings("unchecked")
    public synchronized void syncFromPlayer(SkyblockPlayer player) {
        if (player == null) return;
        for (Data data : Data.values()) {
            if (data.onQuit == null) continue;
            try {
                Datapoint<?> produced = data.onQuit.apply(player);
                if (produced == null) continue;
                Datapoint<?> target = get(data);
                if (target == null) {
                    target = data.getDefaultDatapoint().deepClone();
                    datapoints.put(data.getKey(), target);
                }
                // Set value without triggering onChange if we had it
                ((Datapoint<Object>) target).setValue(produced.getValue());
            } catch (RuntimeException e) {
                LOGGER.warn("Failed to sync datapoint '{}' from player {}: {}", data.getKey(), player.getUuid(), e.toString());
            }
        }
    }

    /**
     * Syncs data from the datapoints to the live player (onLoad)
     */
    public synchronized void syncToPlayer(SkyblockPlayer player) {
        if (player == null) return;
        for (Data data : Data.values()) {
            if (data.onLoad == null) continue;
            try {
                Datapoint<?> dp = get(data);
                if (dp == null) {
                    dp = data.getDefaultDatapoint().deepClone();
                    datapoints.put(data.getKey(), dp);
                }
                data.onLoad.accept(player, dp);
            } catch (RuntimeException e) {
                LOGGER.warn("Failed to apply datapoint '{}' to player {}: {}", data.getKey(), player.getUuid(), e.toString());
            }
        }
    }

    public enum Data {
        PROFILE_NAME("profile_name", DatapointString.class, new DatapointString("profile_name", "Apple")),
        
        COINS("coins", DatapointDouble.class, new DatapointDouble("coins", 0.0),
            (player, dp) -> player.setCoins((Double) dp.getValue()),
            (player) -> new DatapointDouble("coins", player.getCoins())),
            
        BITS("bits", DatapointDouble.class, new DatapointDouble("bits", 0.0),
            (player, dp) -> player.setBits((Double) dp.getValue()),
            (player) -> new DatapointDouble("bits", player.getBits())),

        GOLD("gold", DatapointDouble.class, new DatapointDouble("gold", 0.0),
            (player, dp) -> player.setGold((Double) dp.getValue()),
            (player) -> new DatapointDouble("gold", player.getGold())),

        STATS("stats", DatapointMapDouble.class, new DatapointMapDouble("stats", new HashMap<>()),
            (player, dp) -> {
                Map<String, Double> map = (Map<String, Double>) dp.getValue();
                if (player.getActiveProfileData() == null || map == null) return;
                for (Map.Entry<String, Double> entry : map.entrySet()) {
                    if (entry.getKey() == null || entry.getValue() == null) continue;
                    try {
                        Stats statType = Stats.valueOf(entry.getKey().toUpperCase(Locale.ROOT));
                        var stat = StatBuilder.build(statType);
                        stat.setMaxValue(entry.getValue());
                        stat.setCurValue(entry.getValue());
                        player.getActiveProfileData().stats.put(stat.id, stat);
                    } catch (IllegalArgumentException ignored) {
                        LOGGER.debug("Ignoring unknown legacy stat '{}'", entry.getKey());
                    }
                }
            },
            (player) -> {
                if (player.getActiveProfileData() == null) return null;
                Map<String, Double> map = new HashMap<>();
                player.getActiveProfileData().stats.forEach((id, stat) -> map.put(id, stat.getCurValue()));
                return new DatapointMapDouble("stats", map);
            }),

        SKILLS("skills", DatapointMapDouble.class, new DatapointMapDouble("skills", new HashMap<>()),
            (player, dp) -> {
                Map<String, Double> map = (Map<String, Double>) dp.getValue();
                var skillData = player.getSkillData();
                if (skillData == null || map == null) return;
                for (SkillType type : SkillType.values()) {
                    Double xp = map.get(type.name());
                    if (xp != null) {
                        skillData.setRawXp(type, xp);
                    }
                }
            },
            (player) -> {
                var skillData = player.getSkillData();
                if (skillData == null) return null;
                Map<String, Double> map = new HashMap<>();
                for (SkillType type : SkillType.values()) {
                    map.put(type.name(), skillData.getRawXp(type));
                }
                return new DatapointMapDouble("skills", map);
            }),

        LEVEL("level", DatapointObject.class, new DatapointObject<>("level", new SkyblockLevel(), SkyblockLevel.class),
            (player, dp) -> {
                SkyblockLevel level = dp.getValue() instanceof SkyblockLevel sl ? sl : new SkyblockLevel();
                player.setSkyblockLevel(level);
            },
            (player) -> {
                var level = player.getSkyblockLevel();
                if (level == null) return null;
                return new DatapointObject<>("level", level, SkyblockLevel.class);
            }),

        HOTM("hotm", DatapointObject.class, new DatapointObject<>("hotm", new HotmData(), HotmData.class),
            (player, dp) -> {
                HotmData hotm = dp.getValue() instanceof HotmData hd ? hd : new HotmData();
                hotm.postLoad();
                player.setSkyblockHotmData(hotm);
            },
            (player) -> {
                var hotm = player.getSkyblockHotmData();
                if (hotm == null) return null;
                return new DatapointObject<>("hotm", hotm, HotmData.class);
            }),

        BESTIARY("bestiary", DatapointObject.class, new DatapointObject<>("bestiary", new BestiaryProgress(), BestiaryProgress.class),
            (player, dp) -> {
                if (player.getActiveProfileData() == null) return;
                BestiaryProgress progress = (BestiaryProgress) dp.getValue();
                player.getActiveProfileData().bestiaryProgress = progress != null ? progress : new BestiaryProgress();
            },
            (player) -> {
                if (player.getActiveProfileData() == null) return null;
                return new DatapointObject<>("bestiary", player.getActiveProfileData().getBestiaryProgress(), BestiaryProgress.class);
            }),

        INVENTORY("inventory", DatapointInventory.class, new DatapointInventory("inventory", new ArrayList<>()),
            (player, dp) -> {
                List<ItemStack> items = (List<ItemStack>) dp.getValue();
                if (items == null) return;
                int limit = Math.min(items.size(), player.getInventory().getItemStacks().length);
                for (int i = 0; i < limit; i++) {
                    try {
                        ItemStack item = items.get(i);
                        if (item != null && !item.isAir()) {
                            item = fun.ascent.skyblock.item.SkyblockItem.refreshStoredStack(item);
                        }
                        player.getInventory().setItemStack(i, item == null ? ItemStack.AIR : item);
                    } catch (RuntimeException e) {
                        LOGGER.warn("Failed to restore inventory slot {} for {}: {}", i, player.getUuid(), e.toString());
                        player.getInventory().setItemStack(i, ItemStack.AIR);
                    }
                }
            },
            (player) -> new DatapointInventory("inventory", Arrays.asList(player.getInventory().getItemStacks()))),

        ARMOR("armor", DatapointInventory.class, new DatapointInventory("armor", new ArrayList<>()),
            (player, dp) -> {
                List<ItemStack> items = (List<ItemStack>) dp.getValue();
                if (items != null && items.size() >= 4) {
                    player.setEquipment(EquipmentSlot.BOOTS, refresh(items.get(0)));
                    player.setEquipment(EquipmentSlot.LEGGINGS, refresh(items.get(1)));
                    player.setEquipment(EquipmentSlot.CHESTPLATE, refresh(items.get(2)));
                    player.setEquipment(EquipmentSlot.HELMET, refresh(items.get(3)));
                }
            },
            (player) -> new DatapointInventory("armor", List.of(
                player.getEquipment(EquipmentSlot.BOOTS),
                player.getEquipment(EquipmentSlot.LEGGINGS),
                player.getEquipment(EquipmentSlot.CHESTPLATE),
                player.getEquipment(EquipmentSlot.HELMET)
            ))),

        VISITED_REGIONS("visited_regions", DatapointStringList.class, new DatapointStringList("visited_regions", new ArrayList<>())),

        QUESTS("quests", DatapointObject.class, new DatapointObject<>("quests", new QuestData(), QuestData.class),
            (player, dp) -> {
                QuestData qd = (QuestData) dp.getValue();
                if (qd == null) qd = new QuestData();
                qd.setSkyblockPlayer(player);
                if (player.getActiveProfileData() != null) {
                    player.getActiveProfileData().questData = qd;
                }
            },
            (player) -> {
                if (player.getActiveProfileData() == null) return null;
                QuestData qd = player.getActiveProfileData().getQuestData();
                return new DatapointObject<>("quests", qd, QuestData.class);
            }),

        DROP_ALERTS_DISABLED("drop_alerts_disabled", DatapointBoolean.class, new DatapointBoolean("drop_alerts_disabled", false),
            (player, dp) -> player.setDropAlertsDisabled(dp.getValue() != null && (Boolean) dp.getValue()),
            (player) -> new DatapointBoolean("drop_alerts_disabled", player.hasDropAlertsDisabled())),

        BANK_DATA("bank_data", DatapointBankData.class, new DatapointBankData("bank_data", new BankData()),
            (player, dp) -> {
                BankData bd = dp.getValue() instanceof BankData data ? data : new BankData();
                if (player.getActiveProfile() != null) {
                    player.getActiveProfile().bankCoins = Double.isFinite(bd.getAmount()) ? bd.getAmount() : 0.0;
                    player.getActiveProfile().bankLimit = Double.isFinite(bd.getBalanceLimit()) && bd.getBalanceLimit() > 0
                            ? bd.getBalanceLimit() : 50000000.0;
                    player.getActiveProfile().lastClaimedInterestMonth = Math.max(0L, bd.getLastClaimedInterest());

                    if (player.getActiveProfile().bankTransactions == null) {
                        player.getActiveProfile().bankTransactions = new ArrayList<>();
                    }
                    player.getActiveProfile().bankTransactions.clear();
                    if (bd.getTransactions() != null) {
                        for (BankData.Transaction tx : bd.getTransactions()) {
                            if (tx == null) continue;
                            player.getActiveProfile().bankTransactions.add(new BankTransaction(
                                tx.timestamp, tx.amount, tx.originator, tx.type
                            ));
                        }
                    }
                }
            },
            (player) -> {
                if (player.getActiveProfile() == null) return null;
                List<BankData.Transaction> txs = new ArrayList<>();
                if (player.getActiveProfile().bankTransactions == null) {
                    player.getActiveProfile().bankTransactions = new ArrayList<>();
                }
                for (BankTransaction tx : player.getActiveProfile().bankTransactions) {
                    if (tx == null) continue;
                    txs.add(new BankData.Transaction(tx.timestamp(), tx.amount(), tx.originator(), tx.type()));
                }
                BankData bd = new BankData(
                    player.getActiveProfile().lastClaimedInterestMonth,
                    txs,
                    player.getActiveProfile().bankCoins,
                    player.getActiveProfile().bankLimit
                );
                return new DatapointBankData("bank_data", bd);
            }),

        BOOSTER_COOKIE_EXPIRES("booster_cookie_expires", DatapointLong.class, new DatapointLong("booster_cookie_expires", 0L),
            (player, dp) -> {
                if (player.getActiveProfileData() != null) {
                    player.getActiveProfileData().boosterCookieExpires = (Long) dp.getValue();
                }
            },
            (player) -> {
                if (player.getActiveProfileData() == null) return null;
                return new DatapointLong("booster_cookie_expires", player.getActiveProfileData().boosterCookieExpires);
            }),

        CLAIMED_FREE_COOKIE("claimed_free_cookie", DatapointBoolean.class, new DatapointBoolean("claimed_free_cookie", false),
            (player, dp) -> {
                if (player.getActiveProfileData() != null) {
                    player.getActiveProfileData().claimedFreeCookie = (Boolean) dp.getValue();
                }
            },
            (player) -> {
                if (player.getActiveProfileData() == null) return null;
                return new DatapointBoolean("claimed_free_cookie", player.getActiveProfileData().claimedFreeCookie);
            }),


        BITS_MULTIPLIER("bits_multiplier", DatapointDouble.class, new DatapointDouble("bits_multiplier", 1.0),
            (player, dp) -> {
                if (player.getActiveProfileData() != null) {
                    player.getActiveProfileData().bitsMultiplier = (Double) dp.getValue();
                }
            },
            (player) -> {
                if (player.getActiveProfileData() == null) return null;
                return new DatapointDouble("bits_multiplier", player.getActiveProfileData().bitsMultiplier);
            }),

        COOKIE_BITS("cookie_bits", DatapointDouble.class, new DatapointDouble("cookie_bits", 0.0),
            (player, dp) -> {
                if (player.getActiveProfileData() != null) {
                    player.getActiveProfileData().cookieBits = (Double) dp.getValue();
                }
            },
            (player) -> {
                if (player.getActiveProfileData() == null) return null;
                return new DatapointDouble("cookie_bits", player.getActiveProfileData().cookieBits);
            }),

        BITS_TIMER_SECONDS("bits_timer_seconds", DatapointLong.class, new DatapointLong("bits_timer_seconds", 0L),
            (player, dp) -> {
                if (player.getActiveProfileData() != null) {
                    player.getActiveProfileData().bitsTimerSeconds = dp.getValue() != null ? ((Long) dp.getValue()).intValue() : 0;
                }
            },
            (player) -> {
                if (player.getActiveProfileData() == null) return null;
                return new DatapointLong("bits_timer_seconds", (long) player.getActiveProfileData().bitsTimerSeconds);
            }),
        ;

        @Getter private final String key;
        @Getter
        private final Class<?> type;
        @Getter private final Datapoint<?> defaultDatapoint;
        
        public BiConsumer<SkyblockPlayer, Datapoint<?>> onLoad;
        public Function<SkyblockPlayer, Datapoint<?>> onQuit;

        Data(String key, Class<?> type, Datapoint<?> defaultDatapoint) {
            this.key = key;
            this.type = type;
            this.defaultDatapoint = defaultDatapoint;
        }

        Data(String key, Class<?> type, Datapoint<?> defaultDatapoint, 
             BiConsumer<SkyblockPlayer, Datapoint<?>> onLoad, Function<SkyblockPlayer, Datapoint<?>> onQuit) {
            this.key = key;
            this.type = type;
            this.defaultDatapoint = defaultDatapoint;
            this.onLoad = onLoad;
            this.onQuit = onQuit;
        }
    }
}
