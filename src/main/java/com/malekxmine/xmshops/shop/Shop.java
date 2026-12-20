package com.malekxmine.xmshops.shop;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class Shop {
    public enum Type { ADMIN, PLAYER }

    private final UUID id;
    private final Type type;
    private UUID owner;          // null for admin shops
    private String ownerName;
    private String name;
    private EntityType mob;

    // where the shopkeeper stands
    private String world;
    private double x, y, z;
    private float yaw;

    // linked chest (player shops only)
    private String chestWorld;
    private int chestX, chestY, chestZ;

    private List<ShopTrade> trades = new ArrayList<>();

    /** Live entity (not saved; shopkeepers are respawned when their chunk loads). */
    private transient UUID entityId;

    public Shop(UUID id, Type type) {
        this.id = id;
        this.type = type;
    }

    public UUID id() { return id; }
    public Type type() { return type; }
    public boolean isAdmin() { return type == Type.ADMIN; }

    public UUID owner() { return owner; }
    public String ownerName() { return ownerName; }
    public void setOwner(UUID owner, String ownerName) { this.owner = owner; this.ownerName = ownerName; }

    public String name() { return name; }
    public void setName(String name) { this.name = name; }

    public EntityType mob() { return mob; }
    public void setMob(EntityType mob) { this.mob = mob; }

    public String worldName() { return world; }

    public Location location() {
        World w = Bukkit.getWorld(world);
        return w == null ? null : new Location(w, x, y, z, yaw, 0f);
    }

    public void setLocation(Location loc) {
        this.world = loc.getWorld().getName();
        this.x = loc.getX();
        this.y = loc.getY();
        this.z = loc.getZ();
        this.yaw = loc.getYaw();
    }

    public int chunkX() { return (int) Math.floor(x) >> 4; }
    public int chunkZ() { return (int) Math.floor(z) >> 4; }

    public boolean hasChest() { return chestWorld != null; }

    public Location chestLocation() {
        if (chestWorld == null) return null;
        World w = Bukkit.getWorld(chestWorld);
        return w == null ? null : new Location(w, chestX, chestY, chestZ);
    }

    public void setChest(Location loc) {
        if (loc == null) { chestWorld = null; return; }
        chestWorld = loc.getWorld().getName();
        chestX = loc.getBlockX();
        chestY = loc.getBlockY();
        chestZ = loc.getBlockZ();
    }

    public String chestKey() {
        return chestWorld == null ? null : ShopManager.blockKey(chestWorld, chestX, chestY, chestZ);
    }

    public List<ShopTrade> trades() { return trades; }
    public void setTrades(List<ShopTrade> trades) { this.trades = new ArrayList<>(trades); }

    public UUID entityId() { return entityId; }
    public void setEntityId(UUID entityId) { this.entityId = entityId; }

    public Entity entity() {
        if (entityId == null) return null;
        Entity e = Bukkit.getEntity(entityId);
        return (e != null && e.isValid()) ? e : null;
    }

    public String displayName() {
        if (name != null && !name.isBlank()) return name;
        return isAdmin() ? "&aShop" : "&a" + ownerName + "'s Shop";
    }

    public boolean canEdit(UUID player, boolean admin) {
        return admin || (!isAdmin() && player.equals(owner));
    }
}
