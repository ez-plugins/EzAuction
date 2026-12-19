package com.skyblockexp.ezauction.market;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.skyblockexp.ezauction.gui.view.ListingCategory;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

class ListingCategoryTest {

    @BeforeEach
    void setUp() {
        MockBukkit.getOrCreateMock();
    }

    @AfterEach
    void tearDown() {
        try {
            MockBukkit.unmock();
        } catch (Throwable ignored) {
        }
    }

    @Test
    void classifiesCommonMaterials() {
        assertEquals(ListingCategory.BLOCKS, ListingCategory.classify(Material.STONE));
        assertEquals(ListingCategory.TOOLS, ListingCategory.classify(Material.DIAMOND_PICKAXE));
        assertEquals(ListingCategory.TOOLS, ListingCategory.classify(Material.NETHERITE_CHESTPLATE));
        assertEquals(ListingCategory.TOOLS, ListingCategory.classify(Material.BOW));
        assertEquals(ListingCategory.FOOD, ListingCategory.classify(Material.COOKED_BEEF));
        assertEquals(ListingCategory.BOOKS, ListingCategory.classify(Material.ENCHANTED_BOOK));
        assertEquals(ListingCategory.POTIONS, ListingCategory.classify(Material.SPLASH_POTION));
        assertEquals(ListingCategory.OTHER, ListingCategory.classify(Material.DIAMOND));
    }

    @Test
    void allMatchesEverythingAndOthersMatchOnlyTheirOwn() {
        ItemStack stone = new ItemStack(Material.STONE);
        assertTrue(ListingCategory.ALL.matches(stone));
        assertTrue(ListingCategory.BLOCKS.matches(stone));
        assertFalse(ListingCategory.TOOLS.matches(stone));
        assertFalse(ListingCategory.BLOCKS.matches(null));
    }

    @Test
    void everyMaterialBelongsToExactlyOneConcreteCategory() {
        for (Material material : Material.values()) {
            if (material.isLegacy()) {
                continue;
            }
            ListingCategory category = ListingCategory.classify(material);
            assertFalse(category == ListingCategory.ALL, material + " must not classify as ALL");
        }
    }

    @Test
    void nextCyclesThroughAllTabs() {
        ListingCategory category = ListingCategory.ALL;
        for (int i = 0; i < ListingCategory.values().length; i++) {
            category = category.next();
        }
        assertEquals(ListingCategory.ALL, category);
    }
}
