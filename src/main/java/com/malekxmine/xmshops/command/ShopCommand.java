package com.malekxmine.xmshops.command;

import com.malekxmine.xmshops.XMShops;
import com.malekxmine.xmshops.shop.Shop;
import com.malekxmine.xmshops.util.Msg;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.TileState;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class ShopCommand implements TabExecutor {
    private final XMShops plugin;

    public ShopCommand(XMShops plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "help" : args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "create" -> create(sender, args);
            case "edit" -> edit(sender);
            case "remove", "delete" -> remove(sender);
            case "list" -> list(sender, args);
            case "reload" -> {
                if (!sender.hasPermission("xmshops.admin")) { Msg.send(sender, "&cNo permission."); return true; }
                plugin.reload();
                Msg.send(sender, "&aConfig reloaded.");
            }
            default -> help(sender, label);
        }
        return true;
    }

    private void help(CommandSender s, String label) {
        Msg.send(s, "&aXMShops &7- commands:");
        s.sendMessage(Msg.c("&f/" + label + " create player [mob] &7- look at your chest, creates a shop stocked from it"));
        if (s.hasPermission("xmshops.admin")) s.sendMessage(Msg.c("&f/" + label + " create admin [mob] [name] &7- infinite-stock shop where you stand"));
        s.sendMessage(Msg.c("&f/" + label + " edit &7- edit the shop you're looking at &8(or sneak + right-click it)"));
        s.sendMessage(Msg.c("&f/" + label + " remove &7- delete the shop you're looking at"));
        s.sendMessage(Msg.c("&f/" + label + " list &7- list your shops"));
        if (s.hasPermission("xmshops.admin")) s.sendMessage(Msg.c("&f/" + label + " reload &7- reload config"));
    }

    private EntityType parseMob(Player p, String arg) {
        if (arg == null) return plugin.allowedMobs().get(0);
        try {
            EntityType t = EntityType.valueOf(arg.toUpperCase(Locale.ROOT));
            if (plugin.allowedMobs().contains(t)) return t;
        } catch (IllegalArgumentException ignored) { }
        Msg.send(p, "&cThat mob isn't allowed. Allowed: &f" + String.join(", ", mobNames()));
        return null;
    }

    private void create(CommandSender sender, String[] args) {
        if (!(sender instanceof Player p)) { Msg.send(sender, "&cOnly players can create shops."); return; }
        if (args.length < 2) { Msg.send(p, "&cUsage: /shop create <player|admin> [mob]"); return; }
        String kind = args[1].toLowerCase(Locale.ROOT);
        EntityType mob = parseMob(p, args.length >= 3 ? args[2] : null);
        if (mob == null) return;

        // centre of the block you're standing on, but keep your exact height (snow layers, slabs...)
        Location here = p.getLocation().clone();
        here.setX(here.getBlockX() + 0.5);
        here.setZ(here.getBlockZ() + 0.5);
        here.setPitch(0f);

        if (kind.equals("admin")) {
            if (!p.hasPermission("xmshops.admin")) { Msg.send(p, "&cNo permission."); return; }
            here.setYaw(p.getLocation().getYaw());
            Shop shop = new Shop(UUID.randomUUID(), Shop.Type.ADMIN);
            shop.setMob(mob);
            if (args.length >= 4) shop.setName(String.join(" ", Arrays.copyOfRange(args, 3, args.length)));
            shop.setLocation(here);
            plugin.shops().create(shop);
            Msg.send(p, "&aAdmin shop created! &7Sneak + right-click it (or &f/shop edit&7) to add trades.");
            return;
        }
        if (!kind.equals("player")) { Msg.send(p, "&cUsage: /shop create <player|admin> [mob]"); return; }
        if (!p.hasPermission("xmshops.player")) { Msg.send(p, "&cNo permission."); return; }

        Block chest = p.getTargetBlockExact(5);
        if (chest == null || !XMShops.isShopContainer(chest.getType())) {
            Msg.send(p, "&cLook at a chest, trapped chest or barrel (within 5 blocks) to link it.");
            return;
        }
        if (plugin.shops().byContainer(chest) != null) { Msg.send(p, "&cThat chest already belongs to a shop."); return; }
        boolean bypass = p.hasPermission("xmshops.bypass");
        if (!bypass) {
            BlockState st = chest.getState(false);
            String placer = st instanceof TileState ts ? ts.getPersistentDataContainer().get(plugin.shops().chestOwnerKey, PersistentDataType.STRING) : null;
            if (placer == null || !placer.equals(p.getUniqueId().toString())) {
                Msg.send(p, "&cYou can only use a chest that you placed yourself.");
                return;
            }
            int max = plugin.getConfig().getInt("max-player-shops", 5);
            if (plugin.shops().countOwned(p.getUniqueId()) >= max) {
                Msg.send(p, "&cYou already have the maximum of &f" + max + "&c shops.");
                return;
            }
        }
        if (here.distanceSquared(chest.getLocation()) > 15 * 15) { Msg.send(p, "&cStand closer to the chest."); return; }
        here.setYaw(p.getLocation().getYaw() + 180f);   // face away from the chest, towards customers
        Shop shop = new Shop(UUID.randomUUID(), Shop.Type.PLAYER);
        shop.setOwner(p.getUniqueId(), p.getName());
        shop.setMob(mob);
        shop.setLocation(here);
        shop.setChest(chest.getLocation());
        plugin.shops().create(shop);
        Msg.send(p, "&aShop created! &7Put stock in the chest, then sneak + right-click the shopkeeper to set trades.");
    }

    private Shop targeted(Player p) {
        Entity e = p.getTargetEntity(6);
        return e == null ? null : plugin.shops().byEntity(e);
    }

    private void edit(CommandSender sender) {
        if (!(sender instanceof Player p)) return;
        Shop shop = targeted(p);
        if (shop == null) { Msg.send(p, "&cLook at a shopkeeper first."); return; }
        if (!shop.canEdit(p.getUniqueId(), p.hasPermission("xmshops.admin"))) { Msg.send(p, "&cThat isn't your shop."); return; }
        plugin.editor().open(p, shop);
    }

    private void remove(CommandSender sender) {
        if (!(sender instanceof Player p)) return;
        Shop shop = targeted(p);
        if (shop == null) { Msg.send(p, "&cLook at a shopkeeper first."); return; }
        if (!shop.canEdit(p.getUniqueId(), p.hasPermission("xmshops.admin"))) { Msg.send(p, "&cThat isn't your shop."); return; }
        if (plugin.editor().isBeingEdited(shop, p)) { Msg.send(p, "&cSomeone is editing that shop right now."); return; }
        plugin.shops().delete(shop);
        Msg.send(p, "&cShop removed.");
    }

    private void list(CommandSender sender, String[] args) {
        boolean all = args.length >= 2 && args[1].equalsIgnoreCase("all") && sender.hasPermission("xmshops.admin");
        UUID me = sender instanceof Player p ? p.getUniqueId() : null;
        List<Shop> mine = new ArrayList<>();
        for (Shop s : plugin.shops().all()) {
            if (all || (me != null && me.equals(s.owner()))) mine.add(s);
        }
        if (mine.isEmpty()) { Msg.send(sender, "&7No shops found."); return; }
        Msg.send(sender, "&a" + mine.size() + " shop(s):");
        for (Shop s : mine) {
            Location l = s.location();
            String where = l == null ? s.worldName() + " (not loaded)" : l.getWorld().getName() + " " + l.getBlockX() + " " + l.getBlockY() + " " + l.getBlockZ();
            sender.sendMessage(Msg.c("&8- &r" + s.displayName() + " &7(" + (s.isAdmin() ? "admin" : s.ownerName()) + ", "
                    + s.trades().size() + " trades) &f" + where));
        }
    }

    private List<String> mobNames() {
        List<String> out = new ArrayList<>();
        for (EntityType t : plugin.allowedMobs()) out.add(t.name().toLowerCase(Locale.ROOT));
        return out;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> opts = new ArrayList<>();
        if (args.length == 1) {
            opts.addAll(List.of("create", "edit", "remove", "list", "help"));
            if (sender.hasPermission("xmshops.admin")) opts.add("reload");
        } else if (args.length == 2 && args[0].equalsIgnoreCase("create")) {
            opts.add("player");
            if (sender.hasPermission("xmshops.admin")) opts.add("admin");
        } else if (args.length == 2 && args[0].equalsIgnoreCase("list") && sender.hasPermission("xmshops.admin")) {
            opts.add("all");
        } else if (args.length == 3 && args[0].equalsIgnoreCase("create")) {
            opts.addAll(mobNames());
        }
        String cur = args[args.length - 1].toLowerCase(Locale.ROOT);
        opts.removeIf(o -> !o.startsWith(cur));
        return opts;
    }
}
