package com.malekxmine.xmshops.gui;

import com.malekxmine.xmshops.XMShops;
import com.malekxmine.xmshops.shop.Shop;
import com.malekxmine.xmshops.util.Msg;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Asks a player to type a new shop name in chat. */
public final class ChatInput implements Listener {
    private final XMShops plugin;
    private final Map<UUID, UUID> pending = new ConcurrentHashMap<>();

    public ChatInput(XMShops plugin) {
        this.plugin = plugin;
    }

    public void ask(Player player, Shop shop) {
        pending.put(player.getUniqueId(), shop.id());
        Msg.send(player, "&eType the new shop name in chat &7(& colour codes work, max 32 chars)&e. Type &fcancel &eto stop.");
        UUID pid = player.getUniqueId();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (shop.id().equals(pending.get(pid)) && pending.remove(pid) != null) {
                Player p = Bukkit.getPlayer(pid);
                if (p != null) Msg.send(p, "&7Rename timed out.");
            }
        }, 20L * 60);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncChatEvent e) {
        UUID shopId = pending.remove(e.getPlayer().getUniqueId());
        if (shopId == null) return;
        e.setCancelled(true);
        String text = PlainTextComponentSerializer.plainText().serialize(e.message()).trim();
        Player player = e.getPlayer();
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (text.equalsIgnoreCase("cancel")) {
                Msg.send(player, "&7Rename cancelled.");
                return;
            }
            Shop shop = plugin.shops().get(shopId);
            if (shop == null) return;
            String name = text.length() > 32 ? text.substring(0, 32) : text;
            shop.setName(name);
            plugin.shops().refreshName(shop);
            plugin.shops().save();
            Msg.send(player, "&aShop renamed to &r" + name + "&a.");
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        pending.remove(e.getPlayer().getUniqueId());
    }
}
