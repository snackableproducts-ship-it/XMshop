package com.malekxmine.xmshops.util;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.Base64;

public final class Items {
    private Items() {}

    public static boolean empty(ItemStack it) {
        return it == null || it.getType().isAir() || it.getAmount() <= 0;
    }

    public static ItemStack button(Material mat, String name, String... lore) {
        ItemStack it = new ItemStack(mat);
        ItemMeta meta = it.getItemMeta();
        meta.displayName(Msg.item(name));
        if (lore.length > 0) meta.lore(Msg.lore(lore));
        it.setItemMeta(meta);
        return it;
    }

    public static String encode(ItemStack it) {
        if (empty(it)) return null;
        return Base64.getEncoder().encodeToString(it.serializeAsBytes());
    }

    public static ItemStack decode(String s) {
        if (s == null || s.isEmpty()) return null;
        try {
            return ItemStack.deserializeBytes(Base64.getDecoder().decode(s));
        } catch (Exception e) {
            return null;
        }
    }

    /** Readable name for messages, e.g. "16x Diamond". */
    public static String describe(ItemStack it) {
        if (empty(it)) return "nothing";
        String n = it.getType().name().toLowerCase().replace('_', ' ');
        return it.getAmount() + "x " + Character.toUpperCase(n.charAt(0)) + n.substring(1);
    }
}
