package com.malekxmine.xmshops.shop;

import com.malekxmine.xmshops.util.Items;
import org.bukkit.inventory.ItemStack;

/** One trade: the player pays cost1 (+ optional cost2) and receives result. */
public final class ShopTrade {
    private final ItemStack result;
    private final ItemStack cost1;
    private final ItemStack cost2;

    public ShopTrade(ItemStack result, ItemStack cost1, ItemStack cost2) {
        // keep the first cost slot filled if only one cost is used
        if (Items.empty(cost1) && !Items.empty(cost2)) {
            cost1 = cost2;
            cost2 = null;
        }
        this.result = Items.empty(result) ? null : result.clone();
        this.cost1 = Items.empty(cost1) ? null : cost1.clone();
        this.cost2 = Items.empty(cost2) ? null : cost2.clone();
    }

    public ItemStack result() { return result == null ? null : result.clone(); }
    public ItemStack cost1() { return cost1 == null ? null : cost1.clone(); }
    public ItemStack cost2() { return cost2 == null ? null : cost2.clone(); }

    public boolean isValid() {
        return result != null && cost1 != null;
    }
}
