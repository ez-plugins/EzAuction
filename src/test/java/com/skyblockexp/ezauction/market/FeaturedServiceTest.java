package com.skyblockexp.ezauction.market;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.skyblockexp.ezauction.model.AuctionListing;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class FeaturedServiceTest {

    private static FeaturedService service(boolean enabled, int hours, int max) {
        return new FeaturedService(new MarketConfiguration.Featured(enabled, 100.0, hours, max), null);
    }

    private static AuctionListing listing(String id) {
        return AuctionListing.global(id, UUID.randomUUID(), 10.0, System.currentTimeMillis() + 100000, null, 0.0);
    }

    @Test
    void featuredListingsMoveToTheFrontKeepingOrder() {
        FeaturedService featured = service(true, 24, 5);
        assertEquals(FeaturedService.Result.OK, featured.feature("c"));
        assertEquals(FeaturedService.Result.OK, featured.feature("b"));
        List<AuctionListing> list = new ArrayList<>(List.of(listing("a"), listing("b"), listing("c"), listing("d")));
        featured.promote(list);
        assertEquals(List.of("b", "c", "a", "d"), list.stream().map(AuctionListing::id).toList());
    }

    @Test
    void cannotFeatureTwiceOrBeyondTheLimit() {
        FeaturedService featured = service(true, 24, 2);
        assertEquals(FeaturedService.Result.OK, featured.feature("a"));
        assertEquals(FeaturedService.Result.ALREADY_FEATURED, featured.feature("a"));
        assertEquals(FeaturedService.Result.OK, featured.feature("b"));
        assertEquals(FeaturedService.Result.LIMIT_REACHED, featured.feature("c"));
        featured.remove("a");
        assertEquals(FeaturedService.Result.OK, featured.feature("c"));
    }

    @Test
    void disabledServiceNeverFeatures() {
        FeaturedService featured = service(false, 24, 5);
        assertEquals(FeaturedService.Result.LIMIT_REACHED, featured.feature("a"));
        assertFalse(featured.isFeatured("a"));
        List<AuctionListing> list = new ArrayList<>(List.of(listing("a"), listing("b")));
        featured.promote(list);
        assertEquals("a", list.get(0).id());
    }

    @Test
    void staleFeaturesAreForgotten() {
        FeaturedService featured = service(true, 24, 5);
        featured.feature("gone");
        featured.feature("here");
        featured.retainOnly(Set.of("here"));
        assertFalse(featured.isFeatured("gone"));
        assertTrue(featured.isFeatured("here"));
        assertEquals(1, featured.activeCount());
        assertTrue(featured.remainingMillis("here") > 0);
    }

    @Test
    void giftingAndFeaturedConfigDefaultsAndClamps() {
        MarketConfiguration defaults = MarketConfiguration.defaults();
        assertTrue(defaults.gifting().enabled());
        assertTrue(defaults.gifting().requireConfirm());
        assertEquals(500.0, defaults.featured().price());
        org.bukkit.configuration.file.YamlConfiguration yaml = new org.bukkit.configuration.file.YamlConfiguration();
        yaml.set("featured.price", -5);
        yaml.set("featured.max-active", 0);
        yaml.set("gifting.confirm-seconds", 99999);
        MarketConfiguration config = MarketConfiguration.from(yaml);
        assertEquals(0.0, config.featured().price(), "a negative fee is clamped to free");
        assertEquals(1, config.featured().maxActive());
        assertEquals(300, config.gifting().confirmSeconds());
    }
}
