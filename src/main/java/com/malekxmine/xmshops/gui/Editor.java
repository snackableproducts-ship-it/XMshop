package com.malekxmine.xmshops.gui;

import com.malekxmine.xmshops.XMShops;
import com.malekxmine.xmshops.shop.Shop;
import com.malekxmine.xmshops.shop.ShopTrade;
import com.malekxmine.xmshops.util.Items;
import com.malekxmine.xmshops.util.Msg;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Shop editor. Top 3 rows x 8 columns hold one trade per column:
 *   row 1 = item the customer gets, row 2 = price, row 3 = optional second price.
 * Items placed here are copies (your own items are never taken).
 */
public final class Editor implements Listener {
    private static final int TRADES_PER_PAGE = 8;
    private static final int SLOT_PREV = 36, SLOT_PAGE = 37, SLOT_NEXT = 38;
    private static final int SLOT_RENAME = 40, SLOT_MOB = 41, SLOT_MOVE = 42, SLOT_DELETE = 44, SLOT_SAVE = 49;

    private final XMShops plugin;
    private final Map<UUID, Session> sessions = new HashMap<>();

    public Editor(XMShops plugin) {
        this.plugin = plugin;
    }

    private static final class Holder implements InventoryHolder {
        final UUID shopId;
        Inventory inv;
        Holder(UUID shopId) { this.shopId = shopId; }
        @Override public Inventory getInventory() { return inv; }
    }

    private static final class Session {
        final UUID shopId;
        final List<ShopTrade> working;
        int page;
        boolean skipCommit;
        Session(UUID shopId, List<ShopTrade> trades) {
            this.shopId = shopId;
            this.working = new ArrayList<>(trades);
        }
    }

    public boolean isBeingEdited(Shop shop, Player except) {
        for (Map.Entry<UUID, Session> en : sessions.entrySet()) {
            if (en.getValue().shopId.equals(shop.id()) && !en.getKey().equals(except.getUniqueId())) return true;
        }
        return false;
    }

    public void open(Player player, Shop shop) {
        if (isBeingEdited(shop, player)) {
            Msg.send(player, "&cSomeone else is editing this shop right now.");
            return;
        }
        Holder holder = new Holder(shop.id());
        Inventory inv = Bukkit.createInventory(holder, 54, Msg.c("&8Editing: " + shop.displayName()));
        holder.inv = inv;
        Session s = new Session(shop.id(), shop.trades());
        sessions.put(player.getUniqueId(), s);
        render(inv, s, shop);
        player.openInventory(inv);
    }

    private int maxPages() {
        return Math.max(1, (plugin.getConfig().getInt("max-trades", 40) + TRADES_PER_PAGE - 1) / TRADES_PER_PAGE);
    }

    // ------------------------------------------------------------------ rendering

    private void render(Inventory inv, Session s, Shop shop) {
        inv.clear();
        for (int col = 0; col < TRADES_PER_PAGE; col++) {
            int idx = s.page * TRADES_PER_PAGE + col;
            if (idx < s.working.size()) {
                ShopTrade t = s.working.get(idx);
                if (t != null) {
                    inv.setItem(col, t.result());
                    inv.setItem(9 + col, t.cost1());
                    inv.setItem(18 + col, t.cost2());
                }
            }
        }
        inv.setItem(8, Items.button(Material.LIME_STAINED_GLASS_PANE, "&a← They get", "&7Row 1: the item the", "&7customer receives."));
        inv.setItem(17, Items.button(Material.YELLOW_STAINED_GLASS_PANE, "&e← Price", "&7Row 2: what the", "&7customer pays."));
        inv.setItem(26, Items.button(Material.ORANGE_STAINED_GLASS_PANE, "&6← Second price", "&7Row 3: optional extra", "&7cost for the same trade."));

        ItemStack filler = Items.button(Material.GRAY_STAINED_GLASS_PANE, " ");
        for (int i = 27; i < 54; i++) inv.setItem(i, filler);

        inv.setItem(SLOT_PREV, Items.button(Material.ARROW, "&ePrevious page"));
        inv.setItem(SLOT_PAGE, Items.button(Material.PAPER, "&fPage " + (s.page + 1) + "/" + maxPages(),
                "&7Put an item in a slot to set it.",
                "&7Left-click: &f+1 &7 Right-click: &f-1",
                "&7Shift-click: &fclear slot"));
        inv.setItem(SLOT_NEXT, Items.button(Material.ARROW, "&eNext page"));
        inv.setItem(SLOT_RENAME, Items.button(Material.NAME_TAG, "&bRename shop", "&7Current: " + shop.displayName(), "&7Click, then type the name in chat."));
        inv.setItem(SLOT_MOB, Items.button(spawnEgg(shop.mob()), "&dShopkeeper: &f" + pretty(shop.mob()),
                "&7Left-click: next mob", "&7Right-click: previous mob"));
        inv.setItem(SLOT_MOVE, Items.button(Material.COMPASS, "&eMove shop here", "&7Moves the shopkeeper to", "&7where you are standing."));
        inv.setItem(SLOT_DELETE, Items.button(Material.BARRIER, "&cDelete shop", "&7Shift-click to delete.", shop.isAdmin() ? "" : "&7The chest and its items stay."));
        inv.setItem(SLOT_SAVE, Items.button(Material.LIME_CONCRETE, "&a&lSave & close"));
    }

    private static Material spawnEgg(EntityType type) {
        Material m = type == null ? null : Material.matchMaterial(type.name() + "_SPAWN_EGG");
        return m != null ? m : Material.EGG;
    }

    private static String pretty(EntityType type) {
        if (type == null) return "Villager";
        String n = type.name().toLowerCase().replace('_', ' ');
        return Character.toUpperCase(n.charAt(0)) + n.substring(1);
    }

    /** Copy the visible page back into the working list. */
    private void capture(Inventory inv, Session s) {
        for (int col = 0; col < TRADES_PER_PAGE; col++) {
            int idx = s.page * TRADES_PER_PAGE + col;
            while (s.working.size() <= idx) s.working.add(null);
            ShopTrade t = new ShopTrade(inv.getItem(col), inv.getItem(9 + col), inv.getItem(18 + col));
            boolean blank = Items.empty(inv.getItem(col)) && Items.empty(inv.getItem(9 + col)) && Items.empty(inv.getItem(18 + col));
            s.working.set(idx, blank ? null : t);
        }
    }

    private void commit(Player player, Session s, Shop shop) {
        List<ShopTrade> out = new ArrayList<>();
        int incomplete = 0;
        for (ShopTrade t : s.working) {
            if (t == null) continue;
            if (t.isValid()) out.add(t);
            else incomplete++;
        }
        shop.setTrades(out);
        plugin.shops().save();
        Msg.send(player, "&aSaved &f" + out.size() + "&a trade" + (out.size() == 1 ? "" : "s") + ".");
        if (incomplete > 0) Msg.send(player, "&e" + incomplete + " incomplete trade(s) were skipped (they need an item and a price).");
    }

    // ------------------------------------------------------------------ events

    @EventHandler(ignoreCancelled = true)
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder(false) instanceof Holder holder)) return;
        if (!(e.getWhoClicked() instanceof Player player)) return;
        Session s = sessions.get(player.getUniqueId());
        Shop shop = plugin.shops().get(holder.shopId);
        if (s == null || shop == null) { e.setCancelled(true); player.closeInventory(); return; }
        Inventory top = e.getView().getTopInventory();
        int raw = e.getRawSlot();

        if (raw >= top.getSize()) {
            // own inventory: allow normal clicks, but nothing may be shoved into the editor
            if (e.isShiftClick() || e.getAction() == InventoryAction.COLLECT_TO_CURSOR) e.setCancelled(true);
            return;
        }
        e.setCancelled(true);
        int row = raw / 9, col = raw % 9;

        if (row <= 2 && col < TRADES_PER_PAGE) {
            ItemStack cursor = e.getView().getCursor();
            ItemStack current = top.getItem(raw);
            if (!Items.empty(cursor)) {
                top.setItem(raw, cursor.clone());
            } else if (!Items.empty(current)) {
                if (e.getClick() == ClickType.SHIFT_LEFT || e.getClick() == ClickType.SHIFT_RIGHT) {
                    top.setItem(raw, null);
                } else if (e.getClick() == ClickType.LEFT) {
                    current.setAmount(Math.min(current.getMaxStackSize(), current.getAmount() + 1));
                    top.setItem(raw, current);
                } else if (e.getClick() == ClickType.RIGHT) {
                    if (current.getAmount() <= 1) top.setItem(raw, null);
                    else { current.setAmount(current.getAmount() - 1); top.setItem(raw, current); }
                }
            }
            return;
        }

        switch (raw) {
            case SLOT_PREV, SLOT_NEXT -> {
                int target = s.page + (raw == SLOT_NEXT ? 1 : -1);
                if (target < 0 || target >= maxPages()) return;
                capture(top, s);
                s.page = target;
                render(top, s, shop);
            }
            case SLOT_RENAME -> {
                capture(top, s);
                commit(player, s, shop);
                s.skipCommit = true;
                Bukkit.getScheduler().runTask(plugin, () -> {
                    player.closeInventory();
                    plugin.chat().ask(player, shop);
                });
            }
            case SLOT_MOB -> {
                List<EntityType> mobs = plugin.allowedMobs();
                if (mobs.isEmpty()) return;
                int i = mobs.indexOf(shop.mob());
                i = e.isRightClick() ? (i - 1 + mobs.size()) % mobs.size() : (i + 1) % mobs.size();
                capture(top, s);
                shop.setMob(mobs.get(i));
                plugin.shops().respawn(shop);
                plugin.shops().save();
                render(top, s, shop);
            }
            case SLOT_MOVE -> {
                Location to = player.getLocation();
                if (!to.getWorld().getName().equals(shop.worldName())) {
                    Msg.send(player, "&cYou can only move a shop within the same world.");
                    return;
                }
                if (!shop.isAdmin() && shop.chestLocation() != null && shop.chestLocation().distanceSquared(to) > 15 * 15 && !player.hasPermission("xmshops.bypass")) {
                    Msg.send(player, "&cPlayer shops must stay within 15 blocks of their chest.");
                    return;
                }
                capture(top, s);
                Location spot = to.clone();
                spot.setX(to.getBlockX() + 0.5);
                spot.setZ(to.getBlockZ() + 0.5);
                spot.setYaw(to.getYaw());
                spot.setPitch(0f);
                shop.setLocation(spot);
                plugin.shops().respawn(shop);
                plugin.shops().save();
                Msg.send(player, "&aShop moved to your position.");
            }
            case SLOT_DELETE -> {
                if (!e.isShiftClick()) {
                    Msg.send(player, "&eShift-click to confirm deleting this shop.");
                    return;
                }
                s.skipCommit = true;
                plugin.shops().delete(shop);
                Msg.send(player, "&cShop deleted.");
                Bukkit.getScheduler().runTask(plugin, () -> player.closeInventory());
            }
            case SLOT_SAVE -> Bukkit.getScheduler().runTask(plugin, () -> player.closeInventory());
            default -> { }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrag(InventoryDragEvent e) {
        if (!(e.getView().getTopInventory().getHolder(false) instanceof Holder)) return;
        int topSize = e.getView().getTopInventory().getSize();
        for (int raw : e.getRawSlots()) {
            if (raw < topSize) { e.setCancelled(true); return; }
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        if (!(e.getInventory().getHolder(false) instanceof Holder holder)) return;
        if (!(e.getPlayer() instanceof Player player)) return;
        Session s = sessions.remove(player.getUniqueId());
        Shop shop = plugin.shops().get(holder.shopId);
        if (s == null || shop == null || s.skipCommit) return;
        capture(e.getInventory(), s);
        commit(player, s, shop);
    }

    public void closeAll() {
        for (UUID id : new ArrayList<>(sessions.keySet())) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) p.closeInventory();
        }
        sessions.clear();
    }
}
