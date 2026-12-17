package fun.ascent.skyblock.dungeon_hub.npc;

import fun.ascent.common.npc.AscentNpc;
import fun.ascent.common.npc.NpcDefinition;
import fun.ascent.common.npc.NpcSkin;
import fun.ascent.skyblock.dungeon.gui.OpheliaShopMenu;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.entity.Player;
import net.minestom.server.instance.Instance;

public record DungeonHubOpheliaNPC(Instance instance) implements NpcDefinition {
    @Override public String id() { return "dungeon_hub_ophelia"; }
    @Override public String name() { return "<light_purple>Ophelia"; }
    @Override public String[] holograms() { return new String[]{"<light_purple>Ophelia", "<yellow><bold>CLICK"}; }
    @Override public NpcSkin skin() { return new NpcSkin("eyJ0aW1lc3RhbXAiOjE1NTUwOTgzNjY3NTYsInByb2ZpbGVJZCI6IjU3MGIwNWJhMjZmMzRhOGViZmRiODBlY2JjZDdlNjIwIiwicHJvZmlsZU5hbWUiOiJMb3JkU29ubnkiLCJzaWduYXR1cmVSZXF1aXJlZCI6dHJ1ZSwidGV4dHVyZXMiOnsiU0tJTiI6eyJ1cmwiOiJodHRwOi8vdGV4dHVyZXMubWluZWNyYWZ0Lm5ldC90ZXh0dXJlLzRhYTRiODI3YTlhODVjNGVmYzE0N2ZjNTlkMGRhNjg4ZWJlN2UyNmQyNThiNTUzYzA0MWRhMmVkNmVjOGI2YjgifX19", "WF5PB9Dmgn0KOMtTPb2MNIZNK4/qC2sHJijsTNSlPpbzJUw6VklsuMmoPQJS9agq47p84yWIniciikZMN5ChvTgWmgCt2/m0n4UWByymYSLSARUFaVZ4Tjgc0iA5RlADTTHTTUDHXdGv3gl4bfypuo5Z+/DYZyuWZMyM8y2BmRGDgeIa1aXoLRFjFf9z7EZlXZAv1ZWLStBKybqtRP53kh8prDKFq8r9qfpr9kQnrJfDZyvgJr7ObEeuslYB0Z4B1Nh+yVCVA8TGr+BXLZ6AfEuynlEt5TW86ramZn1ZrzL2n27jzBmnoWilHc0UqnN1SD27Z0ocgHUr/8QTjYVyi9EQH/jkGAddZLjzOatNpgV28pnyXk+eI5K9ftiq85ovOGNmSQpHrSv0RBesquPAWlaxmbml6ieAEk1iK2Dqe+2RYhuA35YG5H9+L5E9rPvIm1abjSSxaCBZse1fZnXukzdgS10aefC+y7BAqN8EqHxj/UTljmZNhsW43p4wI+jp/6hbP1LPEBRVL8jg89B8J3B1+u2mALzlVRJq/nTDRrVTutDwv1H+9t8fCUJvigDHi4RkbpsfXVxdy4MCtwvH8yOHrsy4Mc64WEGs9J20NgXLcOJqvtm48mDuNv36j0D0U7uSFfAfTYZrBu7xWDc87PElSqCTgBp+kxQwXvV31yQ="); }
    @Override public Pos position() { return new Pos(-3.5, 125, 2.5, -125, 0); }
    @Override public String[] firstInteractionMessages() { return new String[]{"Greetings, warrior.", "I sell dungeon equipment and supplies for the Catacombs."}; }
    @Override public void onFirstInteract(Player player, AscentNpc npc) {
        npc.speak(player, firstInteractionMessages());
        OpheliaShopMenu.open(player);
    }
    @Override public void onInteract(Player player, AscentNpc npc) {
        OpheliaShopMenu.open(player);
    }
}
