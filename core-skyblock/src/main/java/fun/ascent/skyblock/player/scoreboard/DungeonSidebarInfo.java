package fun.ascent.skyblock.player.scoreboard;

import fun.ascent.skyblock.player.SkyblockPlayer;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Reflection-based dungeon sidebar snapshot so core-skyblock does not depend
 * on the skyblock.dungeon module at compile time. All reflection lookups are
 * cached statically; missing classes/fields safely return null or defaults.
 */
public final class DungeonSidebarInfo {

    public record Member(String name, String classLetter, double health) {}

    private static volatile Method managerGet;
    private static volatile Method managerGetDungeon;
    private static volatile boolean managerResolved = false;

    private static volatile Class<?> dungeonClass;
    private static volatile Method dungeonFloor;
    private static volatile Method floorShortMethod;
    private static volatile Method floorDisplayMethod;
    private static volatile Field fBloodKeys, fWitherKeys, fStartedAt, fRoomProgress, fBlessingStacks, fMembers, fSecrets, fPuzzles;

    private static volatile Class<?> progressClass;
    private static volatile Field fProgTotal, fProgCleared;

    private static volatile boolean classRefsResolved = false;
    private static volatile Method readyClassGetter, floorClassGetter;
    private static volatile Field readyClassMap, floorClassMap;

    private final String floorShortName;
    private final String floorDisplayName;
    private final int bloodKeys;
    private final int witherKeys;
    private final long elapsedSeconds;
    private final int clearedRooms;
    private final int totalRooms;
    private final int blessingLevels;
    private final int secrets;
    private final int puzzles;
    private final List<Member> members;

    private DungeonSidebarInfo(String floorShortName, String floorDisplayName, int bloodKeys, int witherKeys,
                               long elapsedSeconds, int clearedRooms, int totalRooms, int blessingLevels,
                               int secrets, int puzzles, List<Member> members) {
        this.floorShortName = floorShortName;
        this.floorDisplayName = floorDisplayName;
        this.bloodKeys = bloodKeys;
        this.witherKeys = witherKeys;
        this.elapsedSeconds = elapsedSeconds;
        this.clearedRooms = clearedRooms;
        this.totalRooms = totalRooms;
        this.blessingLevels = blessingLevels;
        this.secrets = secrets;
        this.puzzles = puzzles;
        this.members = members;
    }

    public String floorShortName() { return floorShortName; }
    public String floorDisplayName() { return floorDisplayName; }
    public int bloodKeys() { return bloodKeys; }
    public int witherKeys() { return witherKeys; }
    public long elapsedSeconds() { return elapsedSeconds; }
    public int clearedRooms() { return clearedRooms; }
    public int totalRooms() { return totalRooms; }
    public int clearedPercent() { return totalRooms <= 0 ? 0 : (int) Math.round(100.0 * clearedRooms / totalRooms); }
    public int blessingLevels() { return blessingLevels; }
    public int secrets() { return secrets; }
    public int puzzles() { return puzzles; }
    public List<Member> members() { return members; }

    private static Field findField(Class<?> cls, String name) {
        try {
            Field f = cls.getDeclaredField(name);
            f.setAccessible(true);
            return f;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Object field(Object target, Field f) {
        if (target == null || f == null) return null;
        try {
            return f.get(target);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static int intField(Object target, Field f, int def) {
        Object v = field(target, f);
        return v instanceof Number n ? n.intValue() : def;
    }

    private static synchronized void resolveManager() {
        if (managerResolved) return;
        managerResolved = true;
        try {
            Class<?> mgr = Class.forName("fun.ascent.skyblock.dungeon.DungeonManager");
            managerGet = mgr.getMethod("get");
            managerGetDungeon = mgr.getMethod("getDungeon", UUID.class);
        } catch (Throwable ignored) {
            managerGet = null;
            managerGetDungeon = null;
        }
    }

    private static synchronized void resolveDungeonRefs(Class<?> cls) {
        if (dungeonClass == cls) return;
        dungeonClass = cls;
        fBloodKeys = findField(cls, "bloodKeys");
        fWitherKeys = findField(cls, "witherKeys");
        fStartedAt = findField(cls, "startedAt");
        fRoomProgress = findField(cls, "roomProgress");
        fBlessingStacks = findField(cls, "blessingStacks");
        fMembers = findField(cls, "members");
        fSecrets = findField(cls, "secrets");
        fPuzzles = findField(cls, "puzzles");
        try {
            dungeonFloor = cls.getMethod("floor");
            Class<?> floorCls = dungeonFloor.getReturnType();
            floorShortMethod = floorCls.getMethod("shortName");
            floorDisplayMethod = floorCls.getMethod("displayName");
        } catch (Throwable ignored) {
            dungeonFloor = null;
            floorShortMethod = null;
            floorDisplayMethod = null;
        }
    }

    private static synchronized void resolveProgressRefs(Class<?> cls) {
        if (progressClass == cls) return;
        progressClass = cls;
        fProgTotal = findField(cls, "total");
        fProgCleared = findField(cls, "cleared");
    }

    private static synchronized void resolveClassRefs() {
        if (classRefsResolved) return;
        classRefsResolved = true;
        readyClassGetter = findClassGetter("fun.ascent.skyblock.dungeon.gui.DungeonReadyMenu");
        readyClassMap = findStaticField("fun.ascent.skyblock.dungeon.gui.DungeonReadyMenu", "SELECTED_CLASS");
        floorClassGetter = findClassGetter("fun.ascent.skyblock.dungeon.gui.DungeonFloorMenu");
        floorClassMap = findStaticField("fun.ascent.skyblock.dungeon.gui.DungeonFloorMenu", "SELECTED_CLASS");
    }

    private static Method findClassGetter(String className) {
        try {
            Class<?> cls = Class.forName(className);
            for (String name : new String[]{"getSelectedClass", "getMemberClass", "selectedClassOf"}) {
                try {
                    Method m = cls.getMethod(name, UUID.class);
                    if (java.lang.reflect.Modifier.isStatic(m.getModifiers())) return m;
                } catch (NoSuchMethodException ignored) {}
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static Field findStaticField(String className, String fieldName) {
        try {
            Class<?> cls = Class.forName(className);
            Field f = cls.getDeclaredField(fieldName);
            f.setAccessible(true);
            if (!java.lang.reflect.Modifier.isStatic(f.getModifiers())) return null;
            return f;
        } catch (Throwable ignored) {
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private static String lookupClassFromMap(Field mapField, UUID uuid) {
        if (mapField == null) return null;
        try {
            Object mapObj = mapField.get(null);
            if (mapObj instanceof Map<?, ?> map) {
                Object value = map.get(uuid);
                if (value != null) return String.valueOf(value);
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static String selectedClass(UUID uuid) {
        resolveClassRefs();
        String selected = null;
        if (readyClassGetter != null) {
            try { selected = (String) readyClassGetter.invoke(null, uuid); } catch (Throwable ignored) {}
        }
        if (selected == null && floorClassGetter != null) {
            try { selected = (String) floorClassGetter.invoke(null, uuid); } catch (Throwable ignored) {}
        }
        if (selected == null) selected = lookupClassFromMap(readyClassMap, uuid);
        if (selected == null) selected = lookupClassFromMap(floorClassMap, uuid);
        return normalizeClassLetter(selected);
    }

    private static String normalizeClassLetter(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String s = raw.trim();
        if (s.equalsIgnoreCase("healer")) return "H";
        if (s.equalsIgnoreCase("mage")) return "M";
        if (s.equalsIgnoreCase("berserk") || s.equalsIgnoreCase("berserker")) return "B";
        if (s.equalsIgnoreCase("archer")) return "A";
        if (s.equalsIgnoreCase("tank")) return "T";
        return String.valueOf(Character.toUpperCase(s.charAt(0)));
    }

    private static String classLetter(SkyblockPlayer player) {
        String selected = selectedClass(player.getUuid());
        if (selected != null) return selected;
        try {
            String mat = player.getEquipment(net.minestom.server.entity.EquipmentSlot.MAIN_HAND)
                    .material().name().toUpperCase();
            if (mat.contains("BOW")) return "A";
            if (mat.contains("SWORD")) return "B";
            if (mat.contains("HELMET") || mat.contains("SHIELD")) return "T";
            if (mat.contains("POTION")) return "H";
            return "M";
        } catch (Throwable ignored) {
            return "M";
        }
    }

    public static DungeonSidebarInfo find(SkyblockPlayer player) {
        if (player == null) return null;
        try {
            resolveManager();
            if (managerGet == null || managerGetDungeon == null) return null;
            Object manager = managerGet.invoke(null);
            if (manager == null) return null;
            Object dungeon = managerGetDungeon.invoke(manager, player.getUuid());
            if (dungeon == null) return null;
            resolveDungeonRefs(dungeon.getClass());
            resolveClassRefs();

            String shortName = "?";
            String displayName = "?";
            try {
                if (dungeonFloor != null) {
                    Object floor = dungeonFloor.invoke(dungeon);
                    if (floor != null) {
                        if (floorShortMethod != null) shortName = String.valueOf(floorShortMethod.invoke(floor));
                        if (floorDisplayMethod != null) displayName = String.valueOf(floorDisplayMethod.invoke(floor));
                    }
                }
            } catch (Throwable ignored) {}

            int bloodKeys = intField(dungeon, fBloodKeys, 0);
            int witherKeys = intField(dungeon, fWitherKeys, 0);
            long startedAt = 0L;
            Object startedObj = field(dungeon, fStartedAt);
            if (startedObj instanceof Number n) startedAt = n.longValue();
            long elapsed = startedAt > 0 ? Math.max(0L, (System.currentTimeMillis() - startedAt) / 1000L) : 0L;

            int cleared = 0;
            int total = 0;
            Object progressObj = field(dungeon, fRoomProgress);
            if (progressObj instanceof Map<?, ?> map) {
                for (Object prog : map.values()) {
                    if (prog == null) continue;
                    resolveProgressRefs(prog.getClass());
                    int roomTotal = intField(prog, fProgTotal, 0);
                    if (roomTotal <= 0) continue;
                    total++;
                    if (Boolean.TRUE.equals(field(prog, fProgCleared))) cleared++;
                }
            }

            int blessingLevels = 0;
            Object blessObj = field(dungeon, fBlessingStacks);
            if (blessObj instanceof Map<?, ?> map) {
                for (Object v : map.values()) {
                    if (v instanceof Number n) blessingLevels += n.intValue();
                }
            }

            int secrets = intField(dungeon, fSecrets, 0);
            int puzzles = intField(dungeon, fPuzzles, 0);

            List<Member> members = new ArrayList<>();
            Object membersObj = field(dungeon, fMembers);
            if (membersObj instanceof Map<?, ?> map) {
                for (Object value : map.values()) {
                    if (value instanceof SkyblockPlayer member) {
                        members.add(new Member(member.getUsername(), classLetter(member), member.getCurrentHealth()));
                    }
                }
            }
            return new DungeonSidebarInfo(shortName, displayName, bloodKeys, witherKeys, elapsed,
                    cleared, total, blessingLevels, secrets, puzzles, members);
        } catch (Throwable ignored) {
            return null;
        }
    }
}
