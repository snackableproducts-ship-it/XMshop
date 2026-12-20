package com.malekxmine.xmshops.util;

import com.malekxmine.xmshops.XMShops;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.command.CommandSender;

import java.util.ArrayList;
import java.util.List;

/** Small helpers for &-coloured text. */
public final class Msg {
    private static final LegacyComponentSerializer AMP = LegacyComponentSerializer.legacyAmpersand();

    private Msg() {}

    public static Component c(String text) {
        return AMP.deserialize(text);
    }

    /** Item names/lore: same as c() but without the default italic. */
    public static Component item(String text) {
        return AMP.deserialize(text).decoration(TextDecoration.ITALIC, false);
    }

    public static List<Component> lore(String... lines) {
        List<Component> out = new ArrayList<>();
        for (String l : lines) out.add(item(l));
        return out;
    }

    public static void send(CommandSender to, String text) {
        to.sendMessage(c(XMShops.get().getConfig().getString("prefix", "&8[&aShops&8] &7") + text));
    }
}
