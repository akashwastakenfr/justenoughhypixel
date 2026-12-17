package fun.ascent.skyblock.util;

import fun.ascent.skyblock.player.SkyblockPlayer;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.coordinate.Vec;
import net.minestom.server.instance.Instance;
import net.minestom.server.instance.block.Block;

import static fun.ascent.common.StringUtility.text;

public final class ItemTeleport {

    private static final double STEP = 0.25;
    private static final double EYE_HEIGHT = 1.62;
    private static final String BLOCKED_MESSAGE = "<red>There are blocks in the way!";

    private ItemTeleport() {}

    public static boolean teleport(SkyblockPlayer player, int distance, boolean isEtherwarp) {
        return teleport(player, distance, isEtherwarp, true);
    }

    public static boolean teleport(SkyblockPlayer player, int distance, boolean isEtherwarp, boolean playSound) {
        Instance instance = player.getInstance();
        if (instance == null) return false;

        Pos origin = player.getPosition();
        Pos destination = isEtherwarp
                ? findEtherwarpDestination(instance, origin, distance)
                : findNormalDestination(instance, origin, distance);
        if (destination == null) {
            player.sendMessage(text(BLOCKED_MESSAGE));
            return false;
        }

        player.teleport(destination);
        player.setVelocity(Vec.ZERO);
        if (playSound) {
            float pitch = isEtherwarp ? 0.8f : 1f;
            player.playSound(Sound.sound(Key.key("entity.enderman.teleport"), Sound.Source.PLAYER, 1f, pitch));
        }
        return true;
    }

    public static boolean teleport(SkyblockPlayer player, int distance) {
        return teleport(player, distance, false, true);
    }

    /**
     * Instant Transmission / Wither Impact teleport resolver (AOTV/AOTE/Hyperion).
     *
     * <p>Walks the view ray step-by-step and stops before any solid block or
     * door (never phases through walls). The landing feet height follows the
     * ray ({@code rayY - eyeHeight}) and may end in mid-air (e.g. looking up),
     * but the player's feet and head blocks must be collision-free. Returns the
     * last collision-free position before an obstacle, or {@code null} if the
     * ray is immediately blocked.</p>
     */
    public static Pos findNormalDestination(Instance instance, Pos origin, int distance) {
        if (instance == null || distance <= 0) return null;

        Pos eye = origin.add(0, EYE_HEIGHT, 0);
        double[] dir = viewDirection(origin);
        double dirX = dir[0], dirY = dir[1], dirZ = dir[2];

        int steps = (int) Math.floor(distance / STEP);
        int startX = origin.blockX();
        int startY = origin.blockY();
        int startZ = origin.blockZ();
        Pos lastValid = null;

        for (int i = 1; i <= steps; i++) {
            double d = STEP * i;
            double rx = eye.x() + dirX * d;
            double ry = eye.y() + dirY * d;
            double rz = eye.z() + dirZ * d;
            int bx = floor(rx);
            int by = floor(ry);
            int bz = floor(rz);

            Block rayBlock = blockAt(instance, bx, by, bz);
            if (rayBlock == null || isSolidBarrier(rayBlock)) break;

            int feetY = floor(ry - EYE_HEIGHT + 1e-6);
            if (!isBodyClear(instance, bx, feetY, bz)) {
                continue;
            }
            if (bx != startX || feetY != startY || bz != startZ) {
                lastValid = new Pos(bx + 0.5, feetY, bz + 0.5, origin.yaw(), origin.pitch());
            }
        }

        return lastValid;
    }

    /**
     * Ether Transmission resolver. The ray must actually hit the top face of a
     * solid block from above within {@code distance}; the block above the hit
     * block must have two air blocks (feet + head) and the hit block itself is
     * the floor. Rays that pass through walls, hit a wall side/ceiling, or end
     * in mid-air/void return {@code null}.
     */
    public static Pos findEtherwarpDestination(Instance instance, Pos origin, int distance) {
        if (instance == null || distance <= 0) return null;

        Pos eye = origin.add(0, EYE_HEIGHT, 0);
        double[] dir = viewDirection(origin);
        double dirX = dir[0], dirY = dir[1], dirZ = dir[2];

        int steps = (int) Math.floor(distance / STEP);
        for (int i = 1; i <= steps; i++) {
            double d = STEP * i;
            double rx = eye.x() + dirX * d;
            double ry = eye.y() + dirY * d;
            double rz = eye.z() + dirZ * d;
            int bx = floor(rx);
            int by = floor(ry);
            int bz = floor(rz);

            Block block = blockAt(instance, bx, by, bz);
            if (block == null) return null;
            if (!isObstacle(block)) continue;

            // Only a top-face hit may be used as a landing target.
            double prevY = eye.y() + dirY * (STEP * (i - 1));
            int topY = by + 1;
            boolean fromAbove = prevY >= topY - 1e-6;
            if (!fromAbove) return null;
            if (!isBodyClear(instance, bx, topY, bz)) return null;
            if (!isSolidGround(instance, bx, by, bz)) return null;
            if (bx == origin.blockX() && topY == origin.blockY() && bz == origin.blockZ()) return null;

            return new Pos(bx + 0.5, topY, bz + 0.5, origin.yaw(), origin.pitch());
        }
        return null;
    }

    private static double[] viewDirection(Pos pos) {
        double yawRad = Math.toRadians(pos.yaw());
        double pitchRad = Math.toRadians(pos.pitch());
        return new double[] {
                -Math.sin(yawRad) * Math.cos(pitchRad),
                -Math.sin(pitchRad),
                Math.cos(yawRad) * Math.cos(pitchRad)
        };
    }

    private static int floor(double value) {
        return (int) Math.floor(value);
    }

    /** Reads a block without throwing when the chunk is not loaded; unloaded counts as unknown/solid barrier. */
    private static Block blockAt(Instance instance, int x, int y, int z) {
        try {
            return instance.getBlock(x, y, z);
        } catch (Exception unloadedChunk) {
            return null;
        }
    }

    private static boolean isSolidGround(Instance instance, int x, int y, int z) {
        Block block = blockAt(instance, x, y, z);
        return block != null && block.isSolid();
    }

    /** Two collision-free blocks (feet + head) required at the landing spot. */
    private static boolean isBodyClear(Instance instance, int x, int feetY, int z) {
        Block feet = blockAt(instance, x, feetY, z);
        Block head = blockAt(instance, x, feetY + 1, z);
        return feet != null && head != null
                && !isSolidBarrier(feet) && !isSolidBarrier(head)
                && !feet.isLiquid() && !head.isLiquid();
    }

    /** Solid collision or door-like block: blocks normal line-of-sight teleports. */
    private static boolean isSolidBarrier(Block block) {
        if (block == null) return true;
        if (block.isAir()) return false;
        if (block.isSolid()) return true;
        String name = block.key().value();
        return name.endsWith("_door")
                || name.endsWith("_trapdoor")
                || name.endsWith("_fence_gate")
                || name.endsWith("_fence")
                || name.contains("iron_bars");
    }

    private static boolean isObstacle(Block block) {
        if (block == null) return true;
        if (block.isAir()) return false;
        return isSolidBarrier(block) || block.isLiquid();
    }
}
