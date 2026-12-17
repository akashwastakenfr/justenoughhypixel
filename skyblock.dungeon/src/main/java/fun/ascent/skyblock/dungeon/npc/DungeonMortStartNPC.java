package fun.ascent.skyblock.dungeon.npc;

import fun.ascent.common.npc.AscentNpc;
import fun.ascent.common.npc.NpcDefinition;
import fun.ascent.common.npc.NpcSkin;
import fun.ascent.skyblock.dungeon.DungeonInstance;
import fun.ascent.skyblock.dungeon.gui.DungeonReadyMenu;
import fun.ascent.skyblock.player.SkyblockPlayer;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.entity.Player;
import net.minestom.server.instance.Instance;

/** Mort NPC inside the Catacombs starting room (ready-up NPC). */
public record DungeonMortStartNPC(Instance instance, Pos position, DungeonInstance dungeon) implements NpcDefinition {

    private static final String TEXTURE = "eyJ0aW1lc3RhbXAiOjE1Nzg0MDk0MTMxNjksInByb2ZpbGVJZCI6IjQxZDNhYmMyZDc0OTQwMGM5MDkwZDU0MzRkMDM4MzFiIiwicHJvZmlsZU5hbWUiOiJNZWdha2xvb24iLCJzaWduYXR1cmVSZXF1aXJlZCI6dHJ1ZSwidGV4dHVyZXMiOnsiU0tJTiI6eyJ1cmwiOiJodHRwOi8vdGV4dHVyZXMubWluZWNyYWZ0Lm5ldC90ZXh0dXJlLzliNTY4OTViOTY1OTg5NmFkNjQ3ZjU4NTk5MjM4YWY1MzJkNDZkYjljMWIwMzg5YjhiYmViNzA5OTlkYWIzM2QiLCJtZXRhZGF0YSI6eyJtb2RlbCI6InNsaW0ifX19fQ==";
    private static final String SIGNATURE = "VEyyNaHlOvqAGUk+r9tWnKp09JSL6jrCdphYgxbldPga6YCvWv8w8Lluebx6gX8R+TLRpg2EWpSUPRBgwEMKBolUxzV9gFQBxQD1IaUDdbVTucNCqp8tPnBEVazM9HOcje4XTwm47yucZbjnEQFndHwyPyFBORCd5vbO6JfzopR0ZD00A0lZn07JGwJz/2WTGjqM8CtP8Yi7RHykaJaso2xfYKcIBaLLE1iMm5G4ZIQZEtfgstCQ58/W9R+FBegqGfgDccwqXP/zOTDl110BE77cRTufeAjjCXZfmSjegF6ctbcA+SxJYgXpQdHlFaWO8fQhJmuauhCMBcKMzL3nP/EMlDFvnFTYlnQBTz7dUqolLqY8fX6jbr1F9eCH8Rb8CBrVsMx4kAX/G5QGKeyzoWRQtDJxAJuHp5U8Gw9c1zDW4Yapse1Gp/0Gj4r1XfWoPjEGDv7FQgdBRMlggBKxtrctbFvDCfHHExZh6y/PQfP6U9BdIy2TRbPCD2tb9r86mvYSmFd1PXV8POElLLaIJTvqqYNewe2pwgdVt4aj2JLBGrP7my8ditkR5q7bWHFTzl+8DbhF4ect5g6I3MhRjq/61InzNwky6lObsRYVHsDAj4FYc6eT5CLfLZnePzeM/RBTCf+K3Jx6eCF7XWgO1OZGr5W4y5/daWTZpKXz/yw=";

    @Override
    public String id() {
        return "dungeon_mort_" + dungeon.id().toString().substring(0, 8);
    }

    @Override
    public String name() {
        return "<gray>Mort";
    }

    @Override
    public String[] holograms() {
        return new String[]{"<gray>Mort", "<yellow><bold>CLICK TO READY"};
    }

    @Override
    public NpcSkin skin() {
        return new NpcSkin(TEXTURE, SIGNATURE);
    }

    @Override
    public void onInteract(Player player, AscentNpc npc) {
        if (player instanceof SkyblockPlayer sp) {
            if (dungeon.isRunStarted()) {
                sp.sendMessage(fun.ascent.common.StringUtility.text("<yellow>The dungeon is already in progress!"));
                return;
            }
            DungeonReadyMenu.open(sp, dungeon);
            sp.playSound(net.kyori.adventure.sound.Sound.sound(
                    net.kyori.adventure.key.Key.key("entity.experience_orb.pickup"),
                    net.kyori.adventure.sound.Sound.Source.PLAYER, 0.7f, 1.4f));
        }
    }
}
