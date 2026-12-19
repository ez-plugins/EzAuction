package com.skyblockexp.ezauction.market;

import java.util.Map;
import java.util.TreeMap;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;

/**
 * Builds a stable grouping key so price history compares like with like: plain items group by
 * material, while enchanted, renamed or potion items get a suffix describing what makes them different.
 */
public final class ItemKeys {

    private ItemKeys() {}

    public static String of(ItemStack item) {
        if (item == null || item.getType() == Material.AIR) {
            return "AIR";
        }
        StringBuilder key = new StringBuilder(item.getType().name());
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return key.toString();
        }
        Map<String, Integer> enchants = new TreeMap<>();
        for (Map.Entry<Enchantment, Integer> e : meta.getEnchants().entrySet()) {
            enchants.put(e.getKey().getKey().getKey(), e.getValue());
        }
        if (meta instanceof EnchantmentStorageMeta storage) {
            for (Map.Entry<Enchantment, Integer> e : storage.getStoredEnchants().entrySet()) {
                enchants.put(e.getKey().getKey().getKey(), e.getValue());
            }
        }
        if (!enchants.isEmpty()) {
            key.append('#');
            enchants.forEach((name, level) -> key.append(name).append('=').append(level).append(';'));
        }
        if (meta instanceof PotionMeta potion && potion.getBasePotionType() != null) {
            key.append("#potion=").append(potion.getBasePotionType().name());
        }
        if (meta.hasDisplayName()) {
            key.append("#named");
        }
        return key.toString();
    }
}
