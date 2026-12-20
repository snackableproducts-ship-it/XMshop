package com.malekxmine.xmshops.shop;

import com.malekxmine.xmshops.XMShops;
import com.malekxmine.xmshops.util.Items;
import com.malekxmine.xmshops.util.Msg;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Chest;
import org.bukkit.block.Container;
import org.bukkit.block.DoubleChest;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Ageable;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.persistence.PersistentDataType;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

public final class ShopManager {
    private final XMShops plugin;
    private final File file;
    private final Map<UUID, Shop> shops = new LinkedHashMap<>();
    private final Map<String, UUID> chestIndex = new HashMap<>();

    public final NamespacedKey shopKey;
    public final NamespacedKey chestOwnerKey;

    /** True while we spawn our own entity, so other plugins' spawn blocking can be overridden. */
    private boolean spawning;

    public ShopManager(XMShops plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "shops.yml");
        this.shopKey = new NamespacedKey(plugin, "shop");
        this.chestOwnerKey = new NamespacedKey(plugin, "chest_owner");
    }

    public boolean isSpawning() { return spawning; }

    // ------------------------------------------------------------------ lookup

    public Collection<Shop> all() { return shops.values(); }

    public Shop get(UUID id) { return shops.get(id); }

    public Shop byEntity(Entity e) {
        if (e == null) return null;
        String id = e.getPersistentDataContainer().get(shopKey, PersistentDataType.STRING);
        if (id == null) return null;
        try {
            return shops.get(UUID.fromString(id));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    public boolean isShopEntity(Entity e) {
        return e != null && e.getPersistentDataContainer().has(shopKey, PersistentDataType.STRING);
    }

    public static String blockKey(String world, int x, int y, int z) {
        return world + ";" + x + ";" + y + ";" + z;
    }

    public static String blockKey(Block b) {
        return blockKey(b.getWorld().getName(), b.getX(), b.getY(), b.getZ());
    }

    /** Shop linked to this container block, also checking the other half of a double chest. */
    public Shop byContainer(Block b) {
        if (b == null) return null;
        UUID id = chestIndex.get(blockKey(b));
        if (id != null) return shops.get(id);
        BlockState st = b.getState(false);
        if (st instanceof Chest chest) {
            InventoryHolder h = chest.getInventory().getHolder(false);
            if (h instanceof DoubleChest dc) {
                for (InventoryHolder side : new InventoryHolder[]{dc.getLeftSide(), dc.getRightSide()}) {
                    if (side instanceof BlockState bs) {
                        UUID other = chestIndex.get(blockKey(bs.getBlock()));
                        if (other != null) return shops.get(other);
                    }
                }
            }
        }
        return null;
    }

    /** Shop linked to the container behind an inventory (for hopper checks). */
    public Shop byInventory(Inventory inv) {
        if (inv == null) return null;
        InventoryHolder h = inv.getHolder(false);
        if (h instanceof DoubleChest dc) {
            for (InventoryHolder side : new InventoryHolder[]{dc.getLeftSide(), dc.getRightSide()}) {
                if (side instanceof BlockState bs) {
                    Shop s = byContainer(bs.getBlock());
                    if (s != null) return s;
                }
            }
            return null;
        }
        if (h instanceof BlockState bs) return byContainer(bs.getBlock());
        return null;
    }

    public Inventory chestInventory(Shop shop) {
        Location loc = shop.chestLocation();
        if (loc == null || !loc.isChunkLoaded()) return null;
        BlockState st = loc.getBlock().getState(false);
        return st instanceof Container c ? c.getInventory() : null;
    }

    public int countOwned(UUID owner) {
        int n = 0;
        for (Shop s : shops.values()) if (!s.isAdmin() && owner.equals(s.owner())) n++;
        return n;
    }

    public List<Shop> inChunk(Chunk chunk) {
        List<Shop> out = new ArrayList<>();
        String w = chunk.getWorld().getName();
        for (Shop s : shops.values()) {
            if (w.equals(s.worldName()) && s.chunkX() == chunk.getX() && s.chunkZ() == chunk.getZ()) out.add(s);
        }
        return out;
    }

    // ------------------------------------------------------------------ create / delete

    public Shop create(Shop shop) {
        shops.put(shop.id(), shop);
        if (shop.chestKey() != null) chestIndex.put(shop.chestKey(), shop.id());
        spawn(shop);
        save();
        return shop;
    }

    public void delete(Shop shop) {
        despawn(shop);
        shops.remove(shop.id());
        if (shop.chestKey() != null) chestIndex.remove(shop.chestKey());
        save();
    }

    // ------------------------------------------------------------------ entities

    public void spawn(Shop shop) {
        Location loc = shop.location();
        if (loc == null || !loc.isChunkLoaded()) return;
        if (shop.entity() != null) return;
        EntityType type = shop.mob();
        if (type == null || type.getEntityClass() == null || !type.isSpawnable()) type = EntityType.VILLAGER;
        World world = loc.getWorld();
        spawning = true;
        try {
            java.util.function.Consumer<Entity> init = ent -> setup(ent, shop);
            Entity e = world.spawn(loc, type.getEntityClass(), init);
            shop.setEntityId(e.getUniqueId());
        } catch (Exception ex) {
            plugin.getLogger().log(Level.WARNING, "Could not spawn shopkeeper " + shop.id(), ex);
        } finally {
            spawning = false;
        }
    }

    private void setup(Entity e, Shop shop) {
        e.getPersistentDataContainer().set(shopKey, PersistentDataType.STRING, shop.id().toString());
        e.setPersistent(false);              // never saved to disk - respawned by the plugin
        e.setInvulnerable(true);
        e.setSilent(true);
        e.customName(Msg.c(shop.displayName()));
        e.setCustomNameVisible(plugin.getConfig().getBoolean("name-visible", true));
        e.setGravity(false);                 // stays exactly where it was placed
        if (e instanceof LivingEntity le) {
            le.setAI(false);
            le.setRemoveWhenFarAway(false);
            le.setCollidable(false);
            le.setCanPickupItems(false);
            EntityEquipment eq = le.getEquipment();
            if (eq != null) eq.clear();
        }
        if (e instanceof Mob mob) mob.setTarget(null);
        if (e instanceof Ageable a) a.setAdult();
    }

    public void despawn(Shop shop) {
        Entity e = shop.entity();
        if (e != null) e.remove();
        shop.setEntityId(null);
    }

    public void respawn(Shop shop) {
        despawn(shop);
        spawn(shop);
    }

    /** Refresh name of a live shopkeeper without respawning it. */
    public void refreshName(Shop shop) {
        Entity e = shop.entity();
        if (e != null) e.customName(Msg.c(shop.displayName()));
    }

    public void spawnAllLoaded() {
        for (Shop s : shops.values()) {
            Location loc = s.location();
            if (loc != null && loc.isChunkLoaded() && s.entity() == null) spawn(s);
        }
    }

    /** Put any shopkeeper that got pushed/moved back on its spot. */
    public void snapBack() {
        for (Shop s : shops.values()) {
            Entity e = s.entity();
            if (e == null) continue;
            Location home = s.location();
            if (home == null) continue;
            Location now = e.getLocation();
            if (!now.getWorld().equals(home.getWorld()) || now.distanceSquared(home) > 0.01
                    || Math.abs(now.getYaw() - home.getYaw()) > 1f) {
                e.setVelocity(new org.bukkit.util.Vector());
                e.teleport(home);
            }
        }
    }

    public void despawnAll() {
        for (Shop s : shops.values()) despawn(s);
    }

    // ------------------------------------------------------------------ storage

    public void load() {
        shops.clear();
        chestIndex.clear();
        if (!file.exists()) return;
        YamlConfiguration yml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection root = yml.getConfigurationSection("shops");
        if (root == null) return;
        for (String key : root.getKeys(false)) {
            ConfigurationSection s = root.getConfigurationSection(key);
            if (s == null) continue;
            try {
                Shop shop = new Shop(UUID.fromString(key), Shop.Type.valueOf(s.getString("type", "ADMIN")));
                String owner = s.getString("owner");
                if (owner != null) shop.setOwner(UUID.fromString(owner), s.getString("owner-name", "?"));
                shop.setName(s.getString("name"));
                EntityType mob;
                try {
                    mob = EntityType.valueOf(s.getString("mob", "VILLAGER"));
                } catch (IllegalArgumentException ex) {
                    mob = EntityType.VILLAGER;
                }
                shop.setMob(mob);
                setRawLocation(shop, s);
                List<ShopTrade> trades = new ArrayList<>();
                for (Map<?, ?> m : s.getMapList("trades")) {
                    ShopTrade t = new ShopTrade(
                            Items.decode((String) m.get("result")),
                            Items.decode((String) m.get("cost1")),
                            Items.decode((String) m.get("cost2")));
                    if (t.isValid()) trades.add(t);
                }
                shop.setTrades(trades);
                shops.put(shop.id(), shop);
                if (shop.chestKey() != null) chestIndex.put(shop.chestKey(), shop.id());
            } catch (Exception ex) {
                plugin.getLogger().log(Level.WARNING, "Skipping broken shop entry " + key, ex);
            }
        }
        plugin.getLogger().info("Loaded " + shops.size() + " shops.");
    }

    /** Locations are stored raw so shops in unloaded worlds survive a save. */
    private final Map<UUID, Map<String, Object>> rawLocations = new HashMap<>();

    private void setRawLocation(Shop shop, ConfigurationSection s) {
        Map<String, Object> raw = new HashMap<>();
        raw.put("world", s.getString("world"));
        raw.put("x", s.getDouble("x"));
        raw.put("y", s.getDouble("y"));
        raw.put("z", s.getDouble("z"));
        raw.put("yaw", s.getDouble("yaw"));
        rawLocations.put(shop.id(), raw);
        World w = plugin.getServer().getWorld(s.getString("world", "world"));
        if (w != null) {
            shop.setLocation(new Location(w, s.getDouble("x"), s.getDouble("y"), s.getDouble("z"), (float) s.getDouble("yaw"), 0f));
        } else {
            plugin.getLogger().warning("World '" + s.getString("world") + "' for shop " + shop.id() + " is not loaded.");
        }
        if (s.contains("chest.world")) {
            World cw = plugin.getServer().getWorld(s.getString("chest.world"));
            if (cw != null) shop.setChest(new Location(cw, s.getInt("chest.x"), s.getInt("chest.y"), s.getInt("chest.z")));
        }
    }

    public void save() {
        YamlConfiguration yml = new YamlConfiguration();
        for (Shop shop : shops.values()) {
            String p = "shops." + shop.id() + ".";
            yml.set(p + "type", shop.type().name());
            if (shop.owner() != null) {
                yml.set(p + "owner", shop.owner().toString());
                yml.set(p + "owner-name", shop.ownerName());
            }
            yml.set(p + "name", shop.name());
            yml.set(p + "mob", shop.mob() == null ? "VILLAGER" : shop.mob().name());
            Location loc = shop.location();
            if (loc != null) {
                yml.set(p + "world", loc.getWorld().getName());
                yml.set(p + "x", loc.getX());
                yml.set(p + "y", loc.getY());
                yml.set(p + "z", loc.getZ());
                yml.set(p + "yaw", (double) loc.getYaw());
            } else if (rawLocations.containsKey(shop.id())) {
                for (Map.Entry<String, Object> en : rawLocations.get(shop.id()).entrySet()) yml.set(p + en.getKey(), en.getValue());
            }
            Location chest = shop.chestLocation();
            if (chest != null) {
                yml.set(p + "chest.world", chest.getWorld().getName());
                yml.set(p + "chest.x", chest.getBlockX());
                yml.set(p + "chest.y", chest.getBlockY());
                yml.set(p + "chest.z", chest.getBlockZ());
            }
            List<Map<String, Object>> trades = new ArrayList<>();
            for (ShopTrade t : shop.trades()) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("result", Items.encode(t.result()));
                m.put("cost1", Items.encode(t.cost1()));
                if (t.cost2() != null) m.put("cost2", Items.encode(t.cost2()));
                trades.add(m);
            }
            yml.set(p + "trades", trades);
        }
        try {
            plugin.getDataFolder().mkdirs();
            yml.save(file);
        } catch (IOException ex) {
            plugin.getLogger().log(Level.SEVERE, "Could not save shops.yml", ex);
        }
    }
}
