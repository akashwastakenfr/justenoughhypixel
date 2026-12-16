package fun.ascent.skyblock.cmds.impl;

import fun.ascent.skyblock.enchantment.EnchantmentNBT;
import fun.ascent.skyblock.enchantment.EnchantmentRegistry;
import fun.ascent.skyblock.item.ItemNBT;
import fun.ascent.skyblock.item.ItemRegistry;
import fun.ascent.skyblock.menus.command.blockGui.EnchantingTableMenu;
import fun.ascent.skyblock.player.SkyblockPlayer;
import net.minestom.server.command.builder.Command;
import net.minestom.server.command.builder.arguments.ArgumentType;
import net.minestom.server.command.builder.arguments.number.ArgumentInteger;
import net.minestom.server.entity.PlayerHand;
import net.minestom.server.item.ItemStack;

import java.util.Arrays;
import java.util.Locale;

import static fun.ascent.common.StringUtility.text;

public class EnchantCommand extends Command {
    public EnchantCommand() {
        super("enchant", "ench");

        var nameArg = ArgumentType.Word("enchantment");
        var levelArg = ArgumentType.Integer("level");

        setDefaultExecutor((sender, _) -> {
            if (sender instanceof SkyblockPlayer player) {
                EnchantingTableMenu.open(player, 60);
            }
        });

        addSyntax((sender, context) -> {
            if (!(sender instanceof SkyblockPlayer player)) return;
            String rawName = context.get(nameArg);
            int level = context.get(levelArg);

            ItemStack held = player.getItemInMainHand();
            String itemId = ItemNBT.getItemId(held);
            if (held.isAir() || itemId == null || ItemRegistry.getItem(itemId) == null) {
                player.sendMessage(text("<red>You must hold an enchantable SkyBlock item in your main hand."));
                return;
            }

            EnchantmentRegistry registry = resolve(rawName);
            if (registry == null) {
                player.sendMessage(text("<red>Unknown enchantment: <white>" + rawName));
                return;
            }
            int clamped = Math.max(registry.getEnchantment().getMinLevel(),
                    Math.min(registry.getEnchantment().getMaxLevel(), level));
            ItemStack enchanted = EnchantmentNBT.applyEnchantment(held, player, registry, clamped);
            player.setItemInHand(PlayerHand.MAIN, enchanted);
            player.sendMessage(text("<green>Applied <aqua>" + registry.getDisplayName() + " "
                    + fun.ascent.common.StringUtility.getAsRomanNumeral(clamped) + "<green> to your item."));
        }, nameArg, levelArg);
    }

    private static EnchantmentRegistry resolve(String rawName) {
        String normalized = rawName.toLowerCase(Locale.ROOT).replace(' ', '_').replace('-', '_');
        EnchantmentRegistry byKey = EnchantmentRegistry.fromKey(normalized);
        if (byKey != null) return byKey;
        return Arrays.stream(EnchantmentRegistry.values())
                .filter(r -> r.getDisplayName().toLowerCase(Locale.ROOT).replace(' ', '_').replace('-', '_')
                        .equals(normalized))
                .findFirst().orElse(null);
    }
}
