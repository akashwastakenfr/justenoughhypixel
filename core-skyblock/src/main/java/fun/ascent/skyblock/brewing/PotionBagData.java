package fun.ascent.skyblock.brewing;

import fun.ascent.database.PlayerRepository;
import net.minestom.server.item.ItemStack;
import net.minestom.server.network.NetworkBuffer;

import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Persistent 27-slot Potion Bag storage (serialized ItemStacks in PlayerRepository).
 * Encoding is a compact "slot:base64;slot:base64" string, safe for SQLite/Mongo string fields.
 */
public final class PotionBagData {

    public static final int SIZE = 27;
    private static final String FIELD = "skyblock.potion_bag";
    private static final Map<UUID, ItemStack[]> CACHE = new ConcurrentHashMap<>();

    private PotionBagData() {}

    public static ItemStack[] load(UUID uuid) {
        if (uuid == null) return empty();
        ItemStack[] cached = CACHE.get(uuid);
        if (cached != null) return cached;
        ItemStack[] loaded = empty();
        try {
            String raw = PlayerRepository.getField(uuid, FIELD, null);
            loaded = decode(raw);
        } catch (Throwable ignored) {
        }
        CACHE.put(uuid, loaded);
        return loaded;
    }

    public static void save(UUID uuid, ItemStack[] slots) {
        if (uuid == null || slots == null) return;
        ItemStack[] copy = empty();
        for (int i = 0; i < Math.min(SIZE, slots.length); i++) {
            ItemStack item = slots[i];
            copy[i] = (item != null && !item.isAir() && BrewingItems.isBagAllowed(item)) ? item : ItemStack.AIR;
        }
        CACHE.put(uuid, copy);
        try {
            PlayerRepository.setField(uuid, FIELD, encode(copy));
        } catch (Throwable ignored) {
        }
    }

    public static int count(UUID uuid) {
        ItemStack[] slots = load(uuid);
        int n = 0;
        for (ItemStack item : slots) if (item != null && !item.isAir()) n++;
        return n;
    }

    public static void clearCache(UUID uuid) {
        if (uuid != null) CACHE.remove(uuid);
    }

    public static ItemStack[] empty() {
        ItemStack[] arr = new ItemStack[SIZE];
        for (int i = 0; i < SIZE; i++) arr[i] = ItemStack.AIR;
        return arr;
    }

    public static String encode(ItemStack[] slots) {
        List<String> parts = new ArrayList<>();
        for (int i = 0; i < Math.min(SIZE, slots.length); i++) {
            ItemStack item = slots[i];
            if (item == null || item.isAir()) continue;
            try {
                byte[] bytes = NetworkBuffer.makeArray(buffer -> buffer.write(ItemStack.NETWORK_TYPE, item));
                parts.add(i + ":" + Base64.getEncoder().encodeToString(bytes));
            } catch (Throwable ignored) {
            }
        }
        return String.join(";", parts);
    }

    public static ItemStack[] decode(String raw) {
        ItemStack[] slots = empty();
        if (raw == null || raw.isBlank()) return slots;
        for (String part : raw.split(";")) {
            if (part.isBlank()) continue;
            int sep = part.indexOf(':');
            if (sep <= 0) continue;
            try {
                int slot = Integer.parseInt(part.substring(0, sep));
                if (slot < 0 || slot >= SIZE) continue;
                byte[] bytes = Base64.getDecoder().decode(part.substring(sep + 1));
                NetworkBuffer buffer = NetworkBuffer.wrap(bytes, 0, bytes.length);
                ItemStack item = buffer.read(ItemStack.NETWORK_TYPE);
                if (item != null && !item.isAir() && BrewingItems.isBagAllowed(item)) {
                    slots[slot] = item;
                }
            } catch (Throwable ignored) {
            }
        }
        return slots;
    }
}
