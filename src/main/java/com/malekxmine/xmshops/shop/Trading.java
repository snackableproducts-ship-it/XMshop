package com.malekxmine.xmshops.shop;

import com.malekxmine.xmshops.XMShops;
import com.malekxmine.xmshops.util.Items;
import com.malekxmine.xmshops.util.Msg;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Merchant;
import org.bukkit.inventory.MerchantRecipe;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Opens the vanilla trading screen for a shop and moves stock for player shops. */
public final class Trading {
    private final XMShops plugin;
    /** player -> shop they currently have the trade screen open for */
    private final Map<UUID, UUID> open = new HashMap<>();

    public Trading(XMShops plugin) {
        this.plugin = plugin;
    }

    public void open(Player player, Shop shop) {
        if (shop.trades().isEmpty()) {
            Msg.send(player, "&cThis shop has no trades yet.");
            return;
        }
        Inventory stock = shop.isAdmin() ? null : plugin.shops().chestInventory(shop);
        if (!shop.isAdmin() && stock == null) {
            Msg.send(player, "&cThis shop's chest is missing.");
            return;
        }
        List<MerchantRecipe> recipes = new ArrayList<>();
        for (ShopTrade t : shop.trades()) {
            boolean inStock = stock == null || stock.containsAtLeast(t.result(), t.result().getAmount());
            int max = Integer.MAX_VALUE;
            MerchantRecipe r = new MerchantRecipe(t.result(), inStock ? 0 : max, max, false);
            r.addIngredient(t.cost1());
            if (t.cost2() != null) r.addIngredient(t.cost2());
            recipes.add(r);
        }
        Merchant merchant = Bukkit.createMerchant();
        merchant.setRecipes(recipes);
        open.put(player.getUniqueId(), shop.id());
        openMerchant(player, merchant);
    }

    @SuppressWarnings("deprecation")
    private static void openMerchant(Player player, Merchant merchant) {
        player.openMerchant(merchant, true);
    }

    public void closed(Player player) {
        open.remove(player.getUniqueId());
    }

    public Shop openShop(Player player) {
        UUID id = open.get(player.getUniqueId());
        return id == null ? null : plugin.shops().get(id);
    }

    /**
     * Called for each single trade in a player shop. Takes the result out of the chest and
     * puts the payment in. Returns false (and tells the player why) if the trade can't happen.
     */
    public boolean handlePlayerShopTrade(Player player, Shop shop, MerchantRecipe recipe) {
        Inventory chest = plugin.shops().chestInventory(shop);
        if (chest == null) {
            Msg.send(player, "&cThis shop's chest is missing.");
            return false;
        }
        ItemStack result = recipe.getResult().clone();
        List<ItemStack> payment = new ArrayList<>();
        for (ItemStack in : recipe.getIngredients()) if (!Items.empty(in)) payment.add(in.clone());

        if (!chest.containsAtLeast(result, result.getAmount())) {
            Msg.send(player, "&cThis shop is out of stock for that item.");
            return false;
        }
        // simulate on a copy first so we never lose items if the chest is full
        Inventory sim = Bukkit.createInventory(null, Math.max(9, ((chest.getSize() + 8) / 9) * 9));
        sim.setContents(chest.getStorageContents());
        sim.removeItem(result.clone());
        if (!sim.addItem(payment.stream().map(ItemStack::clone).toArray(ItemStack[]::new)).isEmpty()) {
            Msg.send(player, "&cThis shop's chest is full, it can't take your payment.");
            return false;
        }
        chest.removeItem(result.clone());
        chest.addItem(payment.toArray(new ItemStack[0]));
        return true;
    }
}
