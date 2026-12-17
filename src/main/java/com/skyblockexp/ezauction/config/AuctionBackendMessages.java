package com.skyblockexp.ezauction.config;

import org.bukkit.configuration.ConfigurationSection;

/**
 * Structured configuration for backend auction messages used outside of GUIs.
 */
public final class AuctionBackendMessages {

    private final ListingMessages listing;
    private final OrderMessages order;
    private final ClaimMessages claim;
    private final EconomyMessages economy;
    private final NotificationMessages notifications;
    private final LiveMessages live;
    private final FallbackMessages fallback;
    private final RestrictionMessages restrictions;

    public AuctionBackendMessages(ListingMessages listing, OrderMessages order, ClaimMessages claim,
            EconomyMessages economy, NotificationMessages notifications, LiveMessages live,
            FallbackMessages fallback) {
        this(listing, order, claim, economy, notifications, live, fallback, null);
    }

    public AuctionBackendMessages(ListingMessages listing, OrderMessages order, ClaimMessages claim,
            EconomyMessages economy, NotificationMessages notifications, LiveMessages live,
            FallbackMessages fallback, RestrictionMessages restrictions) {
        this.listing = listing != null ? listing : ListingMessages.defaults();
        this.order = order != null ? order : OrderMessages.defaults();
        this.claim = claim != null ? claim : ClaimMessages.defaults();
        this.economy = economy != null ? economy : EconomyMessages.defaults();
        this.notifications = notifications != null ? notifications : NotificationMessages.defaults();
        this.live = live != null ? live : LiveMessages.defaults();
        this.fallback = fallback != null ? fallback : FallbackMessages.defaults();
        this.restrictions = restrictions != null ? restrictions : RestrictionMessages.defaults();
    }

    public RestrictionMessages restrictions() {
        return restrictions;
    }

    public ListingMessages listing() {
        return listing;
    }

    public OrderMessages order() {
        return order;
    }

    public ClaimMessages claim() {
        return claim;
    }

    public EconomyMessages economy() {
        return economy;
    }

    public NotificationMessages notifications() {
        return notifications;
    }

    public LiveMessages live() {
        return live;
    }

    public FallbackMessages fallback() {
        return fallback;
    }

    public static AuctionBackendMessages defaults() {
        return new AuctionBackendMessages(ListingMessages.defaults(), OrderMessages.defaults(),
                ClaimMessages.defaults(), EconomyMessages.defaults(), NotificationMessages.defaults(),
                LiveMessages.defaults(), FallbackMessages.defaults());
    }

    public static AuctionBackendMessages from(ConfigurationSection section) {
        if (section == null) {
            return defaults();
        }
        ListingMessages listingMessages = ListingMessages.from(section.getConfigurationSection("listing"));
        OrderMessages orderMessages = OrderMessages.from(section.getConfigurationSection("order"));
        ClaimMessages claimMessages = ClaimMessages.from(section.getConfigurationSection("claim"));
        EconomyMessages economyMessages = EconomyMessages.from(section.getConfigurationSection("economy"));
        NotificationMessages notificationMessages =
                NotificationMessages.from(section.getConfigurationSection("notifications"));
        LiveMessages liveMessages = LiveMessages.from(section.getConfigurationSection("live"));
        FallbackMessages fallbackMessages = FallbackMessages.from(section.getConfigurationSection("fallback"));
        RestrictionMessages restrictionMessages =
                RestrictionMessages.from(section.getConfigurationSection("restrictions"));
        return new AuctionBackendMessages(listingMessages, orderMessages, claimMessages, economyMessages,
                notificationMessages, liveMessages, fallbackMessages, restrictionMessages);
    }

    public record ListingMessages(CreationMessages creation, PurchaseMessages purchase, CancelMessages cancel) {

        public ListingMessages {
            creation = creation != null ? creation : CreationMessages.defaults();
            purchase = purchase != null ? purchase : PurchaseMessages.defaults();
            cancel = cancel != null ? cancel : CancelMessages.defaults();
        }

        public static ListingMessages defaults() {
            return new ListingMessages(CreationMessages.defaults(), PurchaseMessages.defaults(),
                    CancelMessages.defaults());
        }

        public static ListingMessages from(ConfigurationSection section) {
            if (section == null) {
                return defaults();
            }
            CreationMessages creation = CreationMessages.from(section.getConfigurationSection("create"));
            PurchaseMessages purchase = PurchaseMessages.from(section.getConfigurationSection("purchase"));
            CancelMessages cancel = CancelMessages.from(section.getConfigurationSection("cancel"));
            return new ListingMessages(creation, purchase, cancel);
        }

        public record CreationMessages(
                String playersOnly,
                String itemRequired,
                String durationPositive,
                String pricePositive,
                String priceMinimum,
                String limitReached,
                String limitSingularNoun,
                String limitPluralNoun,
                String inventoryMissing,
                String removalFailed,
                String success,
                String depositCharged,
                String durationClamped) {

            private static final String DEFAULT_PLAYERS_ONLY = "&cOnly players may create auction listings.";
            private static final String DEFAULT_ITEM_REQUIRED = "&cYou must provide a valid item to list.";
            private static final String DEFAULT_DURATION_POSITIVE = "&cListings must have a positive duration.";
            private static final String DEFAULT_PRICE_POSITIVE = "&cListings must have a positive price.";
            private static final String DEFAULT_PRICE_MINIMUM =
                    "&cListings must have a price of at least &6{minimum}&c.";
            private static final String DEFAULT_LIMIT_REACHED =
                    "&cYour island level allows up to &e{limit} &cactive auction {noun}.";
            private static final String DEFAULT_LIMIT_SINGULAR_NOUN = "listing";
            private static final String DEFAULT_LIMIT_PLURAL_NOUN = "listings";
            private static final String DEFAULT_INVENTORY_MISSING = "&cYou do not have enough of that item.";
            private static final String DEFAULT_REMOVAL_FAILED =
                    "&cFailed to remove the item from your inventory.";
            private static final String DEFAULT_SUCCESS = "&aListed &b{item}&a for &6{price}&a.";
            private static final String DEFAULT_DEPOSIT_CHARGED = "&eDeposit charged: &6{amount}&e{percent}.";
            private static final String DEFAULT_DURATION_CLAMPED = "&eDuration limited to &6{duration}&e.";

            public CreationMessages {
                playersOnly = normalize(playersOnly, DEFAULT_PLAYERS_ONLY);
                itemRequired = normalize(itemRequired, DEFAULT_ITEM_REQUIRED);
                durationPositive = normalize(durationPositive, DEFAULT_DURATION_POSITIVE);
                pricePositive = normalize(pricePositive, DEFAULT_PRICE_POSITIVE);
                priceMinimum = normalize(priceMinimum, DEFAULT_PRICE_MINIMUM);
                limitReached = normalize(limitReached, DEFAULT_LIMIT_REACHED);
                limitSingularNoun = normalize(limitSingularNoun, DEFAULT_LIMIT_SINGULAR_NOUN);
                limitPluralNoun = normalize(limitPluralNoun, DEFAULT_LIMIT_PLURAL_NOUN);
                inventoryMissing = normalize(inventoryMissing, DEFAULT_INVENTORY_MISSING);
                removalFailed = normalize(removalFailed, DEFAULT_REMOVAL_FAILED);
                success = normalize(success, DEFAULT_SUCCESS);
                depositCharged = normalize(depositCharged, DEFAULT_DEPOSIT_CHARGED);
                durationClamped = normalize(durationClamped, DEFAULT_DURATION_CLAMPED);
            }

            public static CreationMessages defaults() {
                return new CreationMessages(DEFAULT_PLAYERS_ONLY, DEFAULT_ITEM_REQUIRED, DEFAULT_DURATION_POSITIVE,
                        DEFAULT_PRICE_POSITIVE, DEFAULT_PRICE_MINIMUM, DEFAULT_LIMIT_REACHED,
                        DEFAULT_LIMIT_SINGULAR_NOUN, DEFAULT_LIMIT_PLURAL_NOUN, DEFAULT_INVENTORY_MISSING,
                        DEFAULT_REMOVAL_FAILED, DEFAULT_SUCCESS, DEFAULT_DEPOSIT_CHARGED,
                        DEFAULT_DURATION_CLAMPED);
            }

            public static CreationMessages from(ConfigurationSection section) {
                if (section == null) {
                    return defaults();
                }
                return new CreationMessages(
                        section.getString("players-only"),
                        section.getString("item-required"),
                        section.getString("duration-positive"),
                        section.getString("price-positive"),
                        section.getString("price-minimum"),
                        section.getString("limit-reached"),
                        section.getString("limit-singular-noun"),
                        section.getString("limit-plural-noun"),
                        section.getString("inventory-missing"),
                        section.getString("removal-failed"),
                        section.getString("success"),
                        section.getString("deposit-charged"),
                        section.getString("duration-clamped"));
            }
        }

        public record PurchaseMessages(
                String playersOnly,
                String notFound,
                String expired,
                String ownListing,
                String noSpace,
                String addFailed,
                String success) {

            private static final String DEFAULT_PLAYERS_ONLY = "&cOnly players may purchase auction listings.";
            private static final String DEFAULT_NOT_FOUND = "&cThat auction listing could not be found.";
            private static final String DEFAULT_EXPIRED = "&cThat auction listing has already expired.";
            private static final String DEFAULT_OWN_LISTING = "&cYou cannot purchase your own listing.";
            private static final String DEFAULT_NO_SPACE = "&cYou do not have enough inventory space.";
            private static final String DEFAULT_ADD_FAILED = "&cFailed to add the item to your inventory.";
            private static final String DEFAULT_SUCCESS = "&aPurchased &b{item}&a for &6{price}&a.";

            public PurchaseMessages {
                playersOnly = normalize(playersOnly, DEFAULT_PLAYERS_ONLY);
                notFound = normalize(notFound, DEFAULT_NOT_FOUND);
                expired = normalize(expired, DEFAULT_EXPIRED);
                ownListing = normalize(ownListing, DEFAULT_OWN_LISTING);
                noSpace = normalize(noSpace, DEFAULT_NO_SPACE);
                addFailed = normalize(addFailed, DEFAULT_ADD_FAILED);
                success = normalize(success, DEFAULT_SUCCESS);
            }

            public static PurchaseMessages defaults() {
                return new PurchaseMessages(DEFAULT_PLAYERS_ONLY, DEFAULT_NOT_FOUND, DEFAULT_EXPIRED,
                        DEFAULT_OWN_LISTING, DEFAULT_NO_SPACE, DEFAULT_ADD_FAILED, DEFAULT_SUCCESS);
            }

            public static PurchaseMessages from(ConfigurationSection section) {
                if (section == null) {
                    return defaults();
                }
                return new PurchaseMessages(
                        section.getString("players-only"),
                        section.getString("not-found"),
                        section.getString("expired"),
                        section.getString("own-listing"),
                        section.getString("no-space"),
                        section.getString("add-failed"),
                        section.getString("success"));
            }
        }

        public record CancelMessages(
                String playersOnly,
                String notFound,
                String notOwner,
                String success,
                String depositRefunded) {

            private static final String DEFAULT_PLAYERS_ONLY = "&cOnly players may cancel auction listings.";
            private static final String DEFAULT_NOT_FOUND = "&cThat auction listing could not be found.";
            private static final String DEFAULT_NOT_OWNER = "&cYou do not own that auction listing.";
            private static final String DEFAULT_SUCCESS = "&aCancelled auction for &b{item}&a.";
            private static final String DEFAULT_DEPOSIT_REFUNDED = "&aDeposit refunded: &6{amount}&a.";

            public CancelMessages {
                playersOnly = normalize(playersOnly, DEFAULT_PLAYERS_ONLY);
                notFound = normalize(notFound, DEFAULT_NOT_FOUND);
                notOwner = normalize(notOwner, DEFAULT_NOT_OWNER);
                success = normalize(success, DEFAULT_SUCCESS);
                depositRefunded = normalize(depositRefunded, DEFAULT_DEPOSIT_REFUNDED);
            }

            public static CancelMessages defaults() {
                return new CancelMessages(DEFAULT_PLAYERS_ONLY, DEFAULT_NOT_FOUND, DEFAULT_NOT_OWNER,
                        DEFAULT_SUCCESS, DEFAULT_DEPOSIT_REFUNDED);
            }

            public static CancelMessages from(ConfigurationSection section) {
                if (section == null) {
                    return defaults();
                }
                return new CancelMessages(
                        section.getString("players-only"),
                        section.getString("not-found"),
                        section.getString("not-owner"),
                        section.getString("success"),
                        section.getString("deposit-refunded"));
            }
        }
    }

    public record OrderMessages(CreationMessages creation, FulfillmentMessages fulfillment, CancelMessages cancel) {

        public OrderMessages {
            creation = creation != null ? creation : CreationMessages.defaults();
            fulfillment = fulfillment != null ? fulfillment : FulfillmentMessages.defaults();
            cancel = cancel != null ? cancel : CancelMessages.defaults();
        }

        public static OrderMessages defaults() {
            return new OrderMessages(CreationMessages.defaults(), FulfillmentMessages.defaults(),
                    CancelMessages.defaults());
        }

        public static OrderMessages from(ConfigurationSection section) {
            if (section == null) {
                return defaults();
            }
            CreationMessages creation = CreationMessages.from(section.getConfigurationSection("create"));
            FulfillmentMessages fulfillment = FulfillmentMessages.from(section.getConfigurationSection("fulfill"));
            CancelMessages cancel = CancelMessages.from(section.getConfigurationSection("cancel"));
            return new OrderMessages(creation, fulfillment, cancel);
        }

        public record CreationMessages(
                String playersOnly,
                String itemRequired,
                String durationPositive,
                String pricePositive,
                String priceMinimum,
                String success,
                String durationClamped) {

            private static final String DEFAULT_PLAYERS_ONLY = "&cOnly players may create buy orders.";
            private static final String DEFAULT_ITEM_REQUIRED = "&cYou must provide a valid item template to request.";
            private static final String DEFAULT_DURATION_POSITIVE = "&cOrders must have a positive duration.";
            private static final String DEFAULT_PRICE_POSITIVE = "&cOrders must offer a positive price.";
            private static final String DEFAULT_PRICE_MINIMUM =
                    "&cOrders must offer at least &6{minimum}&c per item. Your offer is &6{offered}&c per item.";
            private static final String DEFAULT_SUCCESS = "&aCreated buy order for &b{item}&a offering &6{price}&a.";
            private static final String DEFAULT_DURATION_CLAMPED = "&eDuration limited to &6{duration}&e.";

            public CreationMessages {
                playersOnly = normalize(playersOnly, DEFAULT_PLAYERS_ONLY);
                itemRequired = normalize(itemRequired, DEFAULT_ITEM_REQUIRED);
                durationPositive = normalize(durationPositive, DEFAULT_DURATION_POSITIVE);
                pricePositive = normalize(pricePositive, DEFAULT_PRICE_POSITIVE);
                priceMinimum = normalize(priceMinimum, DEFAULT_PRICE_MINIMUM);
                success = normalize(success, DEFAULT_SUCCESS);
                durationClamped = normalize(durationClamped, DEFAULT_DURATION_CLAMPED);
            }

            public static CreationMessages defaults() {
                return new CreationMessages(DEFAULT_PLAYERS_ONLY, DEFAULT_ITEM_REQUIRED, DEFAULT_DURATION_POSITIVE,
                        DEFAULT_PRICE_POSITIVE, DEFAULT_PRICE_MINIMUM, DEFAULT_SUCCESS, DEFAULT_DURATION_CLAMPED);
            }

            public static CreationMessages from(ConfigurationSection section) {
                if (section == null) {
                    return defaults();
                }
                return new CreationMessages(
                        section.getString("players-only"),
                        section.getString("item-required"),
                        section.getString("duration-positive"),
                        section.getString("price-positive"),
                        section.getString("price-minimum"),
                        section.getString("success"),
                        section.getString("duration-clamped"));
            }
        }

        public record FulfillmentMessages(
                String playersOnly,
                String notFound,
                String expired,
                String ownOrder,
                String invalid,
                String missingItems,
                String removalFailed,
                String success) {

            private static final String DEFAULT_PLAYERS_ONLY = "&cOnly players may fulfill buy orders.";
            private static final String DEFAULT_NOT_FOUND = "&cThat buy order could not be found.";
            private static final String DEFAULT_EXPIRED = "&cThat buy order has already expired.";
            private static final String DEFAULT_OWN_ORDER = "&cYou cannot fulfill your own buy order.";
            private static final String DEFAULT_INVALID = "&cThat buy order is no longer valid.";
            private static final String DEFAULT_MISSING_ITEMS =
                    "&cYou do not have the required items to fulfill this order.";
            private static final String DEFAULT_REMOVAL_FAILED =
                    "&cFailed to remove the required items from your inventory.";
            private static final String DEFAULT_SUCCESS =
                    "&aFulfilled buy order for &b{item}&a and earned &6{price}&a.";

            public FulfillmentMessages {
                playersOnly = normalize(playersOnly, DEFAULT_PLAYERS_ONLY);
                notFound = normalize(notFound, DEFAULT_NOT_FOUND);
                expired = normalize(expired, DEFAULT_EXPIRED);
                ownOrder = normalize(ownOrder, DEFAULT_OWN_ORDER);
                invalid = normalize(invalid, DEFAULT_INVALID);
                missingItems = normalize(missingItems, DEFAULT_MISSING_ITEMS);
                removalFailed = normalize(removalFailed, DEFAULT_REMOVAL_FAILED);
                success = normalize(success, DEFAULT_SUCCESS);
            }

            public static FulfillmentMessages defaults() {
                return new FulfillmentMessages(DEFAULT_PLAYERS_ONLY, DEFAULT_NOT_FOUND, DEFAULT_EXPIRED,
                        DEFAULT_OWN_ORDER, DEFAULT_INVALID, DEFAULT_MISSING_ITEMS, DEFAULT_REMOVAL_FAILED,
                        DEFAULT_SUCCESS);
            }

            public static FulfillmentMessages from(ConfigurationSection section) {
                if (section == null) {
                    return defaults();
                }
                return new FulfillmentMessages(
                        section.getString("players-only"),
                        section.getString("not-found"),
                        section.getString("expired"),
                        section.getString("own-order"),
                        section.getString("invalid"),
                        section.getString("missing-items"),
                        section.getString("removal-failed"),
                        section.getString("success"));
            }
        }

        public record CancelMessages(
                String playersOnly,
                String notFound,
                String notOwner,
                String success,
                String fundsRefunded) {

            private static final String DEFAULT_PLAYERS_ONLY = "&cOnly players may cancel buy orders.";
            private static final String DEFAULT_NOT_FOUND = "&cThat buy order could not be found.";
            private static final String DEFAULT_NOT_OWNER = "&cYou do not own that buy order.";
            private static final String DEFAULT_SUCCESS = "&aCancelled buy order for &b{item}&a.";
            private static final String DEFAULT_FUNDS_REFUNDED = "&aFunds refunded: &6{amount}&a.";

            public CancelMessages {
                playersOnly = normalize(playersOnly, DEFAULT_PLAYERS_ONLY);
                notFound = normalize(notFound, DEFAULT_NOT_FOUND);
                notOwner = normalize(notOwner, DEFAULT_NOT_OWNER);
                success = normalize(success, DEFAULT_SUCCESS);
                fundsRefunded = normalize(fundsRefunded, DEFAULT_FUNDS_REFUNDED);
            }

            public static CancelMessages defaults() {
                return new CancelMessages(DEFAULT_PLAYERS_ONLY, DEFAULT_NOT_FOUND, DEFAULT_NOT_OWNER,
                        DEFAULT_SUCCESS, DEFAULT_FUNDS_REFUNDED);
            }

            public static CancelMessages from(ConfigurationSection section) {
                if (section == null) {
                    return defaults();
                }
                return new CancelMessages(
                        section.getString("players-only"),
                        section.getString("not-found"),
                        section.getString("not-owner"),
                        section.getString("success"),
                        section.getString("funds-refunded"));
            }
        }
    }

    public record ClaimMessages(
            String playersOnly,
            String noneAvailable,
            String inventoryFull,
            String partial,
            String complete,
            String reminder) {

        private static final String DEFAULT_PLAYERS_ONLY = "&cOnly players may claim returned auction items.";
        private static final String DEFAULT_NONE_AVAILABLE = "&eYou have no returned auction items to claim.";
        private static final String DEFAULT_INVENTORY_FULL =
                "&cYour inventory is full. Clear space and try claiming your returned items again.";
        private static final String DEFAULT_PARTIAL =
                "&eClaimed &b{claimed}&e returned auction item{claimed-suffix}. &6{remaining}&e item{remaining-suffix} remain in storage.";
        private static final String DEFAULT_COMPLETE =
                "&aClaimed &b{claimed}&a returned auction item{claimed-suffix}.";
        private static final String DEFAULT_REMINDER =
                "&6You have &b{total}&6 returned auction item{returned-suffix} waiting. Use &e{command}&6 to retrieve them.";

        public ClaimMessages {
            playersOnly = normalize(playersOnly, DEFAULT_PLAYERS_ONLY);
            noneAvailable = normalize(noneAvailable, DEFAULT_NONE_AVAILABLE);
            inventoryFull = normalize(inventoryFull, DEFAULT_INVENTORY_FULL);
            partial = normalize(partial, DEFAULT_PARTIAL);
            complete = normalize(complete, DEFAULT_COMPLETE);
            reminder = normalize(reminder, DEFAULT_REMINDER);
        }

        public static ClaimMessages defaults() {
            return new ClaimMessages(DEFAULT_PLAYERS_ONLY, DEFAULT_NONE_AVAILABLE, DEFAULT_INVENTORY_FULL,
                    DEFAULT_PARTIAL, DEFAULT_COMPLETE, DEFAULT_REMINDER);
        }

        public static ClaimMessages from(ConfigurationSection section) {
            if (section == null) {
                return defaults();
            }
            return new ClaimMessages(
                    section.getString("players-only"),
                    section.getString("none-available"),
                    section.getString("inventory-full"),
                    section.getString("partial"),
                    section.getString("complete"),
                    section.getString("reminder"));
        }
    }

    public record EconomyMessages(
            String noProvider,
            String depositInsufficient,
            String purchaseInsufficient,
            String transactionFailed,
            String invalidPrice,
            String reservePositive,
            String reserveInsufficient) {

        private static final String DEFAULT_NO_PROVIDER =
                "&cThe auction house is unavailable because no economy provider is configured.";
        private static final String DEFAULT_DEPOSIT_INSUFFICIENT =
                "&cYou cannot afford the listing deposit of &6{amount}&c.";
        private static final String DEFAULT_PURCHASE_INSUFFICIENT = "&cYou cannot afford this listing.";
        private static final String DEFAULT_TRANSACTION_FAILED = "&cTransaction failed: {error}";
        private static final String DEFAULT_INVALID_PRICE = "&cThis listing does not have a valid purchase price.";
        private static final String DEFAULT_RESERVE_POSITIVE =
                "&cOrders must reserve a positive amount of currency.";
        private static final String DEFAULT_RESERVE_INSUFFICIENT =
                "&cYou cannot afford to reserve that much currency.";

        public EconomyMessages {
            noProvider = normalize(noProvider, DEFAULT_NO_PROVIDER);
            depositInsufficient = normalize(depositInsufficient, DEFAULT_DEPOSIT_INSUFFICIENT);
            purchaseInsufficient = normalize(purchaseInsufficient, DEFAULT_PURCHASE_INSUFFICIENT);
            transactionFailed = normalize(transactionFailed, DEFAULT_TRANSACTION_FAILED);
            invalidPrice = normalize(invalidPrice, DEFAULT_INVALID_PRICE);
            reservePositive = normalize(reservePositive, DEFAULT_RESERVE_POSITIVE);
            reserveInsufficient = normalize(reserveInsufficient, DEFAULT_RESERVE_INSUFFICIENT);
        }

        public static EconomyMessages defaults() {
            return new EconomyMessages(DEFAULT_NO_PROVIDER, DEFAULT_DEPOSIT_INSUFFICIENT,
                    DEFAULT_PURCHASE_INSUFFICIENT, DEFAULT_TRANSACTION_FAILED, DEFAULT_INVALID_PRICE,
                    DEFAULT_RESERVE_POSITIVE, DEFAULT_RESERVE_INSUFFICIENT);
        }

        public static EconomyMessages from(ConfigurationSection section) {
            if (section == null) {
                return defaults();
            }
            return new EconomyMessages(
                    section.getString("no-provider"),
                    section.getString("deposit-insufficient"),
                    section.getString("purchase-insufficient"),
                    section.getString("transaction-failed"),
                    section.getString("invalid-price"),
                    section.getString("reserve-positive"),
                    section.getString("reserve-insufficient"));
        }
    }

    public record NotificationMessages(
            String sellerSold,
            String sellerDepositRefunded,
            String sellerExpired,
            String sellerReturned,
            String storageReminder,
            String buyerFulfilled,
            String buyerItemsStored,
            String buyerDeliveryFailed,
            String buyerExpired) {

        private static final String DEFAULT_SELLER_SOLD =
                "&aYour auction for &b{item}&a sold for &6{price}&a.";
        private static final String DEFAULT_SELLER_DEPOSIT_REFUNDED = "&aDeposit refunded: &6{amount}&a.";
        private static final String DEFAULT_SELLER_EXPIRED = "&eYour auction for &b{item}&e has expired.";
        private static final String DEFAULT_SELLER_RETURNED =
                "&aYour expired auction item &b{item}&a has been returned to your inventory.";
        private static final String DEFAULT_STORAGE_REMINDER =
                "&eYour inventory is full. Some items were stored. Use &6{command}&e to retrieve them.";
        private static final String DEFAULT_BUYER_FULFILLED =
                "&aYour buy order for &b{item}&a has been fulfilled for &6{price}&a.";
        private static final String DEFAULT_BUYER_ITEMS_STORED =
                "&eYour inventory was full. &6{amount}&e item{item-suffix} stored. Use &6{command}&e to retrieve them.";
        private static final String DEFAULT_BUYER_DELIVERY_FAILED =
                "&eUnable to deliver fulfilled order items. Please check your inventory.";
        private static final String DEFAULT_BUYER_EXPIRED =
                "&eYour buy order for &b{item}&e has expired. Reserved funds were refunded.";

        public NotificationMessages {
            sellerSold = normalize(sellerSold, DEFAULT_SELLER_SOLD);
            sellerDepositRefunded = normalize(sellerDepositRefunded, DEFAULT_SELLER_DEPOSIT_REFUNDED);
            sellerExpired = normalize(sellerExpired, DEFAULT_SELLER_EXPIRED);
            sellerReturned = normalize(sellerReturned, DEFAULT_SELLER_RETURNED);
            storageReminder = normalize(storageReminder, DEFAULT_STORAGE_REMINDER);
            buyerFulfilled = normalize(buyerFulfilled, DEFAULT_BUYER_FULFILLED);
            buyerItemsStored = normalize(buyerItemsStored, DEFAULT_BUYER_ITEMS_STORED);
            buyerDeliveryFailed = normalize(buyerDeliveryFailed, DEFAULT_BUYER_DELIVERY_FAILED);
            buyerExpired = normalize(buyerExpired, DEFAULT_BUYER_EXPIRED);
        }

        public static NotificationMessages defaults() {
            return new NotificationMessages(DEFAULT_SELLER_SOLD, DEFAULT_SELLER_DEPOSIT_REFUNDED,
                    DEFAULT_SELLER_EXPIRED, DEFAULT_SELLER_RETURNED, DEFAULT_STORAGE_REMINDER,
                    DEFAULT_BUYER_FULFILLED, DEFAULT_BUYER_ITEMS_STORED, DEFAULT_BUYER_DELIVERY_FAILED,
                    DEFAULT_BUYER_EXPIRED);
        }

        public static NotificationMessages from(ConfigurationSection section) {
            if (section == null) {
                return defaults();
            }
            return new NotificationMessages(
                    section.getString("seller-sold"),
                    section.getString("seller-deposit-refunded"),
                    section.getString("seller-expired"),
                    section.getString("seller-returned"),
                    section.getString("storage-reminder"),
                    section.getString("buyer-fulfilled"),
                    section.getString("buyer-items-stored"),
                    section.getString("buyer-delivery-failed"),
                    section.getString("buyer-expired"));
        }
    }

    public record LiveMessages(
            String broadcast,
            String joined,
            String left,
            String bidPlaced,
            String bidTooLow,
            String bidNoFunds,
            String bidSelf,
            String won,
            String lost,
            String endedNoBids,
            String endedSold,
            String countdownReminder,
            String notificationOn,
            String notificationOff,
            String chatFilterOn,
            String chatFilterOff,
            String displayUpdated,
            String alreadyIn,
            String noActive,
            String bidUsage,
            String selectPrompt,
            String selectEntry,
            String notFound,
            String inAuction,
            String queued,
            String queuedInstant,
            String alreadyQueued,
            String queueCancelled,
            String cancelNoEntry,
            String activeCancelled,
            String cancelUsage) {

        private static final String DEFAULT_BROADCAST =
                "&6[Live Auction] &a{seller}&7 is auctioning &b{item}&7 for &6{price}&7.";
        private static final String DEFAULT_JOINED =
                "&7[Live] &a{player}&7 joined the auction for &b{item}&7.";
        private static final String DEFAULT_LEFT =
                "&7[Live] &a{player}&7 left the live auction.";
        private static final String DEFAULT_BID_PLACED =
                "&6[Live Bid] &a{player}&7 bid &6{amount}&7 on &b{item}&7! Minimum next: &6{minimum}&7.";
        private static final String DEFAULT_BID_TOO_LOW =
                "&cBid of &6{amount}&c is too low. Minimum next bid: &6{minimum}&c.";
        private static final String DEFAULT_BID_NO_FUNDS =
                "&cYou cannot afford to bid &6{amount}&c.";
        private static final String DEFAULT_BID_SELF =
                "&cYou cannot bid on your own auction.";
        private static final String DEFAULT_WON =
                "&aYou won the auction for &b{item}&a! Paid &6{price}&a.";
        private static final String DEFAULT_LOST =
                "&eYou lost the auction for &b{item}&e. Your &6{amount}&e deposit has been refunded.";
        private static final String DEFAULT_ENDED_NO_BIDS =
                "&7[Live Auction] The auction for &b{item}&7 ended with no bids.";
        private static final String DEFAULT_ENDED_SOLD =
                "&6[Live Auction] &b{item}&7 sold to &a{buyer}&7 for &6{price}&7!";
        private static final String DEFAULT_COUNTDOWN_REMINDER =
                "&6[Live] &b{item}&7 ending in &e{seconds}s&7! Top bid: &6{bid}&7 by &a{bidder}&7.";
        private static final String DEFAULT_NOTIFICATION_ON =
                "&aLive auction notifications &2enabled&a.";
        private static final String DEFAULT_NOTIFICATION_OFF =
                "&7Live auction notifications &cdisabled&7.";
        private static final String DEFAULT_CHAT_FILTER_ON =
                "&aChat filter (mute other messages during live auction) &2enabled&a.";
        private static final String DEFAULT_CHAT_FILTER_OFF =
                "&7Chat filter &cdisabled&7.";
        private static final String DEFAULT_DISPLAY_UPDATED =
                "&aLive auction display types updated to: &e{types}&a.";
        private static final String DEFAULT_ALREADY_IN =
                "&eYou are already following this live auction.";
        private static final String DEFAULT_NO_ACTIVE =
                "&eThere are no active live auctions right now.";
        private static final String DEFAULT_BID_USAGE =
                "&eUsage: &6/bid <amount> &e| &6/bid select <id> &e| &6/bid leave &e| &6/bid notify [on|off] &e| &6/bid mutechat [on|off]";
        private static final String DEFAULT_SELECT_PROMPT =
                "&6Active live auctions &7(click or use &e/bid select <id>&7 to join):";
        private static final String DEFAULT_SELECT_ENTRY =
                "&7 - &e[{id}] &b{item}&7 by &a{seller}&7 - Bid: &6{bid}&7 (&e{seconds}s&7 left)";
        private static final String DEFAULT_NOT_FOUND =
                "&cLive auction '&e{id}&c' not found or already ended.";
        private static final String DEFAULT_IN_AUCTION =
                "&6[Live] &7You are following: &b{item}&7 by &a{seller}&7. Current bid: &6{bid}&7.";
        private static final String DEFAULT_QUEUED =
                "&aYour &b{item}&a has been added to the live queue at position &e#{position}&a.";
        private static final String DEFAULT_QUEUED_INSTANT =
                "&aYour &b{item}&a live auction has started immediately.";
        private static final String DEFAULT_ALREADY_QUEUED =
                "&eYou already have an item queued for the live auction.";
        private static final String DEFAULT_QUEUE_CANCELLED =
                "&aYour live auction for &b{item}&a has been removed. Item and deposit returned.";
        private static final String DEFAULT_CANCEL_NO_ENTRY =
                "&eYou do not have a live auction in the queue to cancel.";
        private static final String DEFAULT_ACTIVE_CANCELLED =
                "&c[Live] The auction for &b{item}&c has been forcefully cancelled.";
        private static final String DEFAULT_CANCEL_USAGE =
                "&eUsage: &6/liveauction cancel &e(queue) | &6/liveauction cancel <id> &e(active, admin)";

        public LiveMessages {
            broadcast = normalize(broadcast, DEFAULT_BROADCAST);
            joined = normalize(joined, DEFAULT_JOINED);
            left = normalize(left, DEFAULT_LEFT);
            bidPlaced = normalize(bidPlaced, DEFAULT_BID_PLACED);
            bidTooLow = normalize(bidTooLow, DEFAULT_BID_TOO_LOW);
            bidNoFunds = normalize(bidNoFunds, DEFAULT_BID_NO_FUNDS);
            bidSelf = normalize(bidSelf, DEFAULT_BID_SELF);
            won = normalize(won, DEFAULT_WON);
            lost = normalize(lost, DEFAULT_LOST);
            endedNoBids = normalize(endedNoBids, DEFAULT_ENDED_NO_BIDS);
            endedSold = normalize(endedSold, DEFAULT_ENDED_SOLD);
            countdownReminder = normalize(countdownReminder, DEFAULT_COUNTDOWN_REMINDER);
            notificationOn = normalize(notificationOn, DEFAULT_NOTIFICATION_ON);
            notificationOff = normalize(notificationOff, DEFAULT_NOTIFICATION_OFF);
            chatFilterOn = normalize(chatFilterOn, DEFAULT_CHAT_FILTER_ON);
            chatFilterOff = normalize(chatFilterOff, DEFAULT_CHAT_FILTER_OFF);
            displayUpdated = normalize(displayUpdated, DEFAULT_DISPLAY_UPDATED);
            alreadyIn = normalize(alreadyIn, DEFAULT_ALREADY_IN);
            noActive = normalize(noActive, DEFAULT_NO_ACTIVE);
            bidUsage = normalize(bidUsage, DEFAULT_BID_USAGE);
            selectPrompt = normalize(selectPrompt, DEFAULT_SELECT_PROMPT);
            selectEntry = normalize(selectEntry, DEFAULT_SELECT_ENTRY);
            notFound = normalize(notFound, DEFAULT_NOT_FOUND);
            inAuction = normalize(inAuction, DEFAULT_IN_AUCTION);
            queued = normalize(queued, DEFAULT_QUEUED);
            queuedInstant = normalize(queuedInstant, DEFAULT_QUEUED_INSTANT);
            alreadyQueued = normalize(alreadyQueued, DEFAULT_ALREADY_QUEUED);
            queueCancelled = normalize(queueCancelled, DEFAULT_QUEUE_CANCELLED);
            cancelNoEntry = normalize(cancelNoEntry, DEFAULT_CANCEL_NO_ENTRY);
            activeCancelled = normalize(activeCancelled, DEFAULT_ACTIVE_CANCELLED);
            cancelUsage = normalize(cancelUsage, DEFAULT_CANCEL_USAGE);
        }

        public static LiveMessages defaults() {
            return new LiveMessages(
                    DEFAULT_BROADCAST, DEFAULT_JOINED, DEFAULT_LEFT,
                    DEFAULT_BID_PLACED, DEFAULT_BID_TOO_LOW, DEFAULT_BID_NO_FUNDS, DEFAULT_BID_SELF,
                    DEFAULT_WON, DEFAULT_LOST, DEFAULT_ENDED_NO_BIDS, DEFAULT_ENDED_SOLD,
                    DEFAULT_COUNTDOWN_REMINDER, DEFAULT_NOTIFICATION_ON, DEFAULT_NOTIFICATION_OFF,
                    DEFAULT_CHAT_FILTER_ON, DEFAULT_CHAT_FILTER_OFF, DEFAULT_DISPLAY_UPDATED,
                    DEFAULT_ALREADY_IN, DEFAULT_NO_ACTIVE, DEFAULT_BID_USAGE,
                    DEFAULT_SELECT_PROMPT, DEFAULT_SELECT_ENTRY, DEFAULT_NOT_FOUND, DEFAULT_IN_AUCTION,
                    DEFAULT_QUEUED, DEFAULT_QUEUED_INSTANT, DEFAULT_ALREADY_QUEUED,
                    DEFAULT_QUEUE_CANCELLED, DEFAULT_CANCEL_NO_ENTRY, DEFAULT_ACTIVE_CANCELLED, DEFAULT_CANCEL_USAGE);
        }

        public static LiveMessages from(ConfigurationSection section) {
            if (section == null) {
                return defaults();
            }
            return new LiveMessages(
                    section.getString("broadcast"),
                    section.getString("joined"),
                    section.getString("left"),
                    section.getString("bid-placed"),
                    section.getString("bid-too-low"),
                    section.getString("bid-no-funds"),
                    section.getString("bid-self"),
                    section.getString("won"),
                    section.getString("lost"),
                    section.getString("ended-no-bids"),
                    section.getString("ended-sold"),
                    section.getString("countdown-reminder"),
                    section.getString("notification-on"),
                    section.getString("notification-off"),
                    section.getString("chat-filter-on"),
                    section.getString("chat-filter-off"),
                    section.getString("display-updated"),
                    section.getString("already-in"),
                    section.getString("no-active"),
                    section.getString("bid-usage"),
                    section.getString("select-prompt"),
                    section.getString("select-entry"),
                    section.getString("not-found"),
                    section.getString("in-auction"),
                    section.getString("queued"),
                    section.getString("queued-instant"),
                    section.getString("already-queued"),
                    section.getString("queue-cancelled"),
                    section.getString("cancel-no-entry"),
                    section.getString("active-cancelled"),
                    section.getString("cancel-usage"));
        }
    }

    public record FallbackMessages(
            String unknownItem,
            String unknownName,
            String unknownMaterial,
            String unknownValue,
            String unknownError) {

        private static final String DEFAULT_UNKNOWN_ITEM = "Unknown item";
        private static final String DEFAULT_UNKNOWN_NAME = "Unknown";
        private static final String DEFAULT_UNKNOWN_MATERIAL = "Unknown";
        private static final String DEFAULT_UNKNOWN_VALUE = "Unknown";
        private static final String DEFAULT_UNKNOWN_ERROR = "unknown error";

        public FallbackMessages {
            unknownItem = normalize(unknownItem, DEFAULT_UNKNOWN_ITEM);
            unknownName = normalize(unknownName, DEFAULT_UNKNOWN_NAME);
            unknownMaterial = normalize(unknownMaterial, DEFAULT_UNKNOWN_MATERIAL);
            unknownValue = normalize(unknownValue, DEFAULT_UNKNOWN_VALUE);
            unknownError = normalize(unknownError, DEFAULT_UNKNOWN_ERROR);
        }

        public static FallbackMessages defaults() {
            return new FallbackMessages(DEFAULT_UNKNOWN_ITEM, DEFAULT_UNKNOWN_NAME, DEFAULT_UNKNOWN_MATERIAL,
                    DEFAULT_UNKNOWN_VALUE, DEFAULT_UNKNOWN_ERROR);
        }

        public static FallbackMessages from(ConfigurationSection section) {
            if (section == null) {
                return defaults();
            }
            return new FallbackMessages(
                    section.getString("unknown-item"),
                    section.getString("unknown-name"),
                    section.getString("unknown-material"),
                    section.getString("unknown-value"),
                    section.getString("unknown-error"));
        }
    }

    /** Messages for the item blacklist, price limits and sales tax features. */
    public record RestrictionMessages(
            String blacklisted,
            String priceMaximum,
            String itemPriceMinimum,
            String itemPriceMaximum,
            String taxDeducted) {

        private static final String DEFAULT_BLACKLISTED =
                "&c{item} is not allowed on the auction house.";
        private static final String DEFAULT_PRICE_MAXIMUM =
                "&cThe price may not exceed &6{maximum}&c.";
        private static final String DEFAULT_ITEM_PRICE_MINIMUM =
                "&c{item} must be priced at least &6{minimum}&c each. Your price is &6{price}&c each.";
        private static final String DEFAULT_ITEM_PRICE_MAXIMUM =
                "&c{item} may be priced at most &6{maximum}&c each. Your price is &6{price}&c each.";
        private static final String DEFAULT_TAX_DEDUCTED =
                "&eSales tax of &6{tax}&e ({percent}%) was deducted. You received &6{net}&e.";

        public RestrictionMessages {
            blacklisted = normalize(blacklisted, DEFAULT_BLACKLISTED);
            priceMaximum = normalize(priceMaximum, DEFAULT_PRICE_MAXIMUM);
            itemPriceMinimum = normalize(itemPriceMinimum, DEFAULT_ITEM_PRICE_MINIMUM);
            itemPriceMaximum = normalize(itemPriceMaximum, DEFAULT_ITEM_PRICE_MAXIMUM);
            taxDeducted = normalize(taxDeducted, DEFAULT_TAX_DEDUCTED);
        }

        public static RestrictionMessages defaults() {
            return new RestrictionMessages(DEFAULT_BLACKLISTED, DEFAULT_PRICE_MAXIMUM,
                    DEFAULT_ITEM_PRICE_MINIMUM, DEFAULT_ITEM_PRICE_MAXIMUM, DEFAULT_TAX_DEDUCTED);
        }

        public static RestrictionMessages from(ConfigurationSection section) {
            if (section == null) {
                return defaults();
            }
            return new RestrictionMessages(
                    section.getString("blacklisted"),
                    section.getString("price-maximum"),
                    section.getString("item-price-minimum"),
                    section.getString("item-price-maximum"),
                    section.getString("tax-deducted"));
        }
    }

    private static String normalize(String value, String fallback) {
        if (value == null) {
            return fallback;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? fallback : trimmed;
    }
}

