package com.skyblockexp.ezauction.gui.view;

import java.util.Locale;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/**
 * Browser category tabs. {@link #ALL} matches everything; the others classify an item from its
 * material, so a listing always belongs to exactly one concrete category.
 */
public enum ListingCategory {
    ALL("all", Material.NETHER_STAR),
    BLOCKS("blocks", Material.GRASS_BLOCK),
    TOOLS("tools", Material.DIAMOND_PICKAXE),
    FOOD("food", Material.COOKED_BEEF),
    BOOKS("books", Material.ENCHANTED_BOOK),
    POTIONS("potions", Material.POTION),
    OTHER("other", Material.ENDER_PEARL);

    private final String id;
    private final Material icon;

    ListingCategory(String id, Material icon) {
        this.id = id;
        this.icon = icon;
    }

    /** Key used in the {@code market.category.*} messages. */
    public String id() {
        return id;
    }

    public Material icon() {
        return icon;
    }

    public boolean matches(ItemStack item) {
        if (this == ALL) {
            return true;
        }
        return item != null && classify(item.getType()) == this;
    }

    public ListingCategory next() {
        ListingCategory[] values = values();
        return values[(ordinal() + 1) % values.length];
    }

    /** Maps a material to its single concrete category (never {@link #ALL}). */
    public static ListingCategory classify(Material material) {
        if (material == null) {
            return OTHER;
        }
        String name = material.name();
        if (material == Material.ENCHANTED_BOOK) {
            return BOOKS;
        }
        if (name.endsWith("POTION") || material == Material.TIPPED_ARROW) {
            return POTIONS;
        }
        if (isToolOrGear(name)) {
            return TOOLS;
        }
        if (material.isEdible()) {
            return FOOD;
        }
        if (material.isBlock()) {
            return BLOCKS;
        }
        return OTHER;
    }

    private static boolean isToolOrGear(String name) {
        String n = name.toUpperCase(Locale.ROOT);
        for (String suffix : new String[] {"_SWORD", "_AXE", "_PICKAXE", "_SHOVEL", "_HOE", "_HELMET",
                "_CHESTPLATE", "_LEGGINGS", "_BOOTS"}) {
            if (n.endsWith(suffix)) {
                return true;
            }
        }
        return switch (n) {
            case "BOW", "CROSSBOW", "TRIDENT", "SHIELD", "FISHING_ROD", "ELYTRA", "MACE", "SHEARS",
                    "FLINT_AND_STEEL", "BRUSH", "SPYGLASS", "CARROT_ON_A_STICK", "WARPED_FUNGUS_ON_A_STICK" -> true;
            default -> false;
        };
    }
}
