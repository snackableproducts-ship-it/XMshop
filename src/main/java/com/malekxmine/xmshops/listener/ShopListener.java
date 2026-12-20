package com.malekxmine.xmshops.listener;

import com.malekxmine.xmshops.XMShops;
import com.malekxmine.xmshops.shop.Shop;
import com.malekxmine.xmshops.util.Msg;
import io.papermc.paper.event.player.PlayerPurchaseEvent;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.TileState;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.EntityTransformEvent;
import org.bukkit.event.entity.PlayerLeashEntityEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;

public final class ShopListener implements Listener {
    private final XMShops plugin;

    public ShopListener(XMShops plugin) {
        this.plugin = plugin;
    }

    // ------------------------------------------------------------------ clicking a shopkeeper

    @EventHandler(priority = EventPriority.LOW)
    public void onInteract(PlayerInteractEntityEvent e) {
        Shop shop = plugin.shops().byEntity(e.getRightClicked());
        if (shop == null) {
            if (plugin.shops().isShopEntity(e.getRightClicked())) e.setCancelled(true); // stale entity
            return;
        }
        e.setCancelled(true);
        if (e.getHand() != EquipmentSlot.HAND) return;
        Player p = e.getPlayer();
        boolean admin = p.hasPermission("xmshops.admin");
        if (p.isSneaking() && shop.canEdit(p.getUniqueId(), admin)) {
            plugin.editor().open(p, shop);
        } else {
            plugin.trading().open(p, shop);
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onInteractAt(PlayerInteractAtEntityEvent e) {
        if (plugin.shops().isShopEntity(e.getRightClicked())) e.setCancelled(true);
    }

    // ------------------------------------------------------------------ keep shopkeepers safe & still

    @EventHandler(ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (plugin.shops().isShopEntity(e.getEntity())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onCombust(EntityCombustEvent e) {
        if (plugin.shops().isShopEntity(e.getEntity())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onTarget(EntityTargetEvent e) {
        if (plugin.shops().isShopEntity(e.getEntity())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onTransform(EntityTransformEvent e) {
        if (plugin.shops().isShopEntity(e.getEntity())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onLeash(PlayerLeashEntityEvent e) {
        if (plugin.shops().isShopEntity(e.getEntity())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onChangeBlock(EntityChangeBlockEvent e) {
        if (plugin.shops().isShopEntity(e.getEntity())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent e) {
        if (plugin.shops().isShopEntity(e.getEntity())) {
            e.setCancelled(true);
            return;
        }
        e.blockList().removeIf(b -> plugin.shops().byContainer(b) != null);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent e) {
        e.blockList().removeIf(b -> plugin.shops().byContainer(b) != null);
    }

    /** Region plugins may block plugin spawns (e.g. WorldGuard mob-spawning deny) - our shopkeepers are allowed. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onSpawn(CreatureSpawnEvent e) {
        if (plugin.shops().isSpawning() && e.isCancelled() && plugin.shops().isShopEntity(e.getEntity())) {
            e.setCancelled(false);
        }
    }

    // ------------------------------------------------------------------ spawn/despawn with chunks

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent e) {
        Chunk chunk = e.getChunk();
        List<Shop> list = plugin.shops().inChunk(chunk);
        if (list.isEmpty()) return;
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!chunk.isLoaded()) return;
            for (Shop s : list) plugin.shops().spawn(s);
        });
    }

    @EventHandler
    public void onChunkUnload(ChunkUnloadEvent e) {
        for (Shop s : plugin.shops().inChunk(e.getChunk())) plugin.shops().despawn(s);
    }

    /** Clean up any leftover shopkeeper entities (e.g. after a crash). */
    @EventHandler
    public void onEntitiesLoad(EntitiesLoadEvent e) {
        for (Entity ent : e.getEntities()) {
            if (!plugin.shops().isShopEntity(ent)) continue;
            Shop shop = plugin.shops().byEntity(ent);
            if (shop == null || !ent.getUniqueId().equals(shop.entityId())) ent.remove();
        }
    }

    // ------------------------------------------------------------------ trading (player shops)

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPurchase(PlayerPurchaseEvent e) {
        Player p = e.getPlayer();
        Shop shop = plugin.trading().openShop(p);
        if (shop == null || shop.isAdmin()) return;
        if (!plugin.trading().handlePlayerShopTrade(p, shop, e.getTrade())) e.setCancelled(true);
    }

    @EventHandler
    public void onMerchantClose(InventoryCloseEvent e) {
        if (e.getInventory().getType() == InventoryType.MERCHANT && e.getPlayer() instanceof Player p) {
            plugin.trading().closed(p);
        }
    }

    // ------------------------------------------------------------------ shop chests

    /** Remember who placed each chest/barrel so only they can turn it into a shop. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        Block b = e.getBlockPlaced();
        if (!XMShops.isShopContainer(b.getType())) return;
        BlockState st = b.getState();
        if (st instanceof TileState ts) {
            ts.getPersistentDataContainer().set(plugin.shops().chestOwnerKey, PersistentDataType.STRING, e.getPlayer().getUniqueId().toString());
            ts.update();
        }
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onOpenChest(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getClickedBlock() == null) return;
        Shop shop = plugin.shops().byContainer(e.getClickedBlock());
        if (shop == null) return;
        Player p = e.getPlayer();
        if (p.getUniqueId().equals(shop.owner()) || p.hasPermission("xmshops.bypass")) return;
        e.setCancelled(true);
        Msg.send(p, "&cThis chest belongs to " + shop.ownerName() + "'s shop.");
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        Shop shop = plugin.shops().byContainer(e.getBlock());
        if (shop == null) return;
        Player p = e.getPlayer();
        boolean owner = p.getUniqueId().equals(shop.owner());
        if (!owner && !p.hasPermission("xmshops.bypass")) {
            e.setCancelled(true);
            Msg.send(p, "&cThis chest belongs to " + shop.ownerName() + "'s shop.");
            return;
        }
        // only the exact linked block (not the other half of a double chest) removes the shop
        if (shop.chestKey() != null && shop.chestKey().equals(com.malekxmine.xmshops.shop.ShopManager.blockKey(e.getBlock()))) {
            if (plugin.getConfig().getBoolean("delete-shop-when-chest-broken", true)) {
                plugin.shops().delete(shop);
                Msg.send(p, "&eYou broke the shop's chest, so the shop was removed.");
            } else {
                e.setCancelled(true);
                Msg.send(p, "&cRemove the shop first (&f/shop remove&c) before breaking its chest.");
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onHopper(InventoryMoveItemEvent e) {
        // hoppers may fill a shop chest, but never pull items out of one
        if (plugin.shops().byInventory(e.getSource()) != null) {
            e.setCancelled(true);
        }
    }
}
