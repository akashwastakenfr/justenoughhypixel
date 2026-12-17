package fun.ascent.skyblock.pets;

import fun.ascent.skyblock.item.Rarity;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Per-player pet collection + currently summoned pet (persisted through PlayerRepository). */
public final class PetPlayerData {

    private final UUID playerId;
    private final Map<String, OwnedPet> pets = new ConcurrentHashMap<>();
    private volatile String activeKey;
    private volatile boolean dirty;

    public PetPlayerData(UUID playerId) {
        this.playerId = playerId;
    }

    public UUID getPlayerId() {
        return playerId;
    }

    public void put(OwnedPet pet) {
        pets.put(pet.key(), pet);
    }

    public OwnedPet get(String key) {
        return key == null ? null : pets.get(key);
    }

    public OwnedPet get(PetType type, Rarity rarity) {
        return pets.get(OwnedPet.key(type, rarity));
    }

    public boolean owns(String key) {
        return key != null && pets.containsKey(key);
    }

    public Collection<OwnedPet> allPets() {
        return pets.values();
    }

    public int size() {
        return pets.size();
    }

    /** Pets ordered like the Hypixel Pets menu: pet type grid order, then rarity, then XP. */
    public List<OwnedPet> sortedPets() {
        List<OwnedPet> list = new ArrayList<>(pets.values());
        list.sort(Comparator.comparingInt((OwnedPet p) -> p.getType().ordinal())
                .thenComparingInt(p -> p.getRarity().ordinal())
                .thenComparing(Comparator.comparingDouble(OwnedPet::getXp).reversed()));
        return list;
    }

    public String getActiveKey() {
        return activeKey;
    }

    public void setActiveKey(String activeKey) {
        this.activeKey = activeKey;
    }

    public OwnedPet getActivePet() {
        String key = this.activeKey;
        return key == null ? null : pets.get(key);
    }

    public boolean isDirty() {
        return dirty;
    }

    public void markDirty() {
        this.dirty = true;
    }

    public void clearDirty() {
        this.dirty = false;
    }
}
