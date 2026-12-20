package com.malekxmine.xmshops;

import com.malekxmine.xmshops.command.ShopCommand;
import com.malekxmine.xmshops.gui.ChatInput;
import com.malekxmine.xmshops.gui.Editor;
import com.malekxmine.xmshops.listener.ShopListener;
import com.malekxmine.xmshops.shop.ShopManager;
import com.malekxmine.xmshops.shop.Trading;
import org.bukkit.Material;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.EntityType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;

public final class XMShops extends JavaPlugin {
    private static XMShops instance;

    private ShopManager shops;
    private Trading trading;
    private Editor editor;
    private ChatInput chat;
    private final List<EntityType> allowedMobs = new ArrayList<>();

    public static XMShops get() { return instance; }

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();
        loadMobs();

        shops = new ShopManager(this);
        trading = new Trading(this);
        editor = new Editor(this);
        chat = new ChatInput(this);
        shops.load();

        getServer().getPluginManager().registerEvents(new ShopListener(this), this);
        getServer().getPluginManager().registerEvents(editor, this);
        getServer().getPluginManager().registerEvents(chat, this);

        ShopCommand cmd = new ShopCommand(this);
        PluginCommand pc = getCommand("shop");
        if (pc != null) {
            pc.setExecutor(cmd);
            pc.setTabCompleter(cmd);
        }

        // spawn shopkeepers once worlds are ready, then keep checking for missing ones
        getServer().getScheduler().runTask(this, shops::spawnAllLoaded);
        getServer().getScheduler().runTaskTimer(this, shops::spawnAllLoaded, 100L, 100L);
        getServer().getScheduler().runTaskTimer(this, shops::snapBack, 20L, 10L);
        getLogger().info("XMShops by MalekXMine enabled.");
    }

    @Override
    public void onDisable() {
        if (editor != null) editor.closeAll();
        if (shops != null) {
            shops.despawnAll();
            shops.save();
        }
    }

    public void reload() {
        reloadConfig();
        loadMobs();
        for (var s : shops.all()) shops.respawn(s);
    }

    private void loadMobs() {
        allowedMobs.clear();
        for (String name : getConfig().getStringList("allowed-mobs")) {
            try {
                EntityType t = EntityType.valueOf(name.trim().toUpperCase());
                if (t.isSpawnable() && t.isAlive()) allowedMobs.add(t);
                else getLogger().warning("Mob type " + name + " can't be used as a shopkeeper.");
            } catch (IllegalArgumentException ex) {
                getLogger().warning("Unknown mob type in config: " + name);
            }
        }
        if (allowedMobs.isEmpty()) allowedMobs.add(EntityType.VILLAGER);
    }

    public static boolean isShopContainer(Material m) {
        return m == Material.CHEST || m == Material.TRAPPED_CHEST || m == Material.BARREL;
    }

    public ShopManager shops() { return shops; }
    public Trading trading() { return trading; }
    public Editor editor() { return editor; }
    public ChatInput chat() { return chat; }
    public List<EntityType> allowedMobs() { return allowedMobs; }
}
