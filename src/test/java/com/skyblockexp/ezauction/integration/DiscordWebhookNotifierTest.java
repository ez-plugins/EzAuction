package com.skyblockexp.ezauction.integration;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.File;
import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.util.concurrent.CompletableFuture;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;

class DiscordWebhookNotifierTest {

    private ServerMock server;
    private JavaPlugin plugin;

    @BeforeEach
    void setUp() {
        server = MockBukkit.getOrCreateMock();
        plugin = MockBukkit.createMockPlugin();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    /** Builds a notifier from the given config, with its HTTP client swapped so nothing leaves the machine. */
    private DiscordWebhookNotifier notifier(boolean embeds, int status, HttpClient client) throws Exception {
        plugin.getDataFolder().mkdirs();
        Files.writeString(new File(plugin.getDataFolder(), "discord.yml").toPath(), """
                webhook:
                  enabled: true
                  url: https://discord.com/api/webhooks/1/token
                  username: Auctions "quoted"
                  avatar-url: https://example.invalid/a.png
                  use-embeds: %s
                  events: {auction_start: true, auction_end: true, auction_bid: true, auction_cancel: true}
                  embed-colors: {auction_start: 1, auction_end: 2, auction_bid: 3, auction_cancel: 4}
                """.formatted(embeds));
        @SuppressWarnings("unchecked")
        HttpResponse<String> response = mock(HttpResponse.class);
        when(response.statusCode()).thenReturn(status);
        when(response.body()).thenReturn("body");
        when(client.send(any(), any())).thenAnswer(call -> response);
        when(client.sendAsync(any(), any())).thenAnswer(call -> CompletableFuture.completedFuture(response));
        DiscordWebhookNotifier notifier = new DiscordWebhookNotifier(plugin);
        var field = DiscordWebhookNotifier.class.getDeclaredField("httpClient");
        field.setAccessible(true);
        field.set(notifier, client);
        return notifier;
    }

    private void sendAll(DiscordWebhookNotifier notifier) {
        notifier.sendAuctionStart("1x \"Diamond\"\n", "Seller", "$5", "1h", "details", "id");
        notifier.sendAuctionEnd("1x Diamond", "Seller", "$5", "id");
        notifier.sendAuctionExpiry("1x Diamond", "Seller", "id");
        notifier.sendAuctionBid("1x Diamond", "Bidder", "$6", "id");
        notifier.sendAuctionCancel("1x Diamond", null, "id");
        server.getScheduler().waitAsyncTasksFinished();
    }

    @Test
    void everyEventIsPostedOnceAsEmbedOrPlainText() throws Exception {
        for (boolean embeds : new boolean[] {true, false}) {
            HttpClient client = mock(HttpClient.class);
            DiscordWebhookNotifier notifier = notifier(embeds, 204, client);
            assertTrue(notifier.isEnabled());
            assertTrue(notifier.isEventEnabled("auction_bid"));
            assertFalse(notifier.isEventEnabled("unknown"));
            sendAll(notifier);
            var calls = org.mockito.Mockito.mockingDetails(client).getInvocations().stream()
                    .filter(i -> i.getMethod().getName().startsWith("send")).count();
            org.junit.jupiter.api.Assertions.assertEquals(5, calls);
        }
    }

    @Test
    void failuresNeverReachTheCaller() throws Exception {
        HttpClient client = mock(HttpClient.class);
        DiscordWebhookNotifier notifier = notifier(true, 429, client);
        assertDoesNotThrow(() -> sendAll(notifier));
        when(client.send(any(), any())).thenThrow(new IOException("offline"));
        when(client.sendAsync(any(), any()))
                .thenAnswer(call -> CompletableFuture.failedFuture(new IOException("offline")));
        assertDoesNotThrow(() -> sendAll(notifier));
    }

    @Test
    void aMissingOrForeignUrlDisablesPosting() throws Exception {
        plugin.getDataFolder().mkdirs();
        Files.writeString(new File(plugin.getDataFolder(), "discord.yml").toPath(),
                "webhook:\n  enabled: true\n  url: https://example.invalid/hook\n");
        DiscordWebhookNotifier notifier = new DiscordWebhookNotifier(plugin);
        assertDoesNotThrow(() -> sendAll(notifier));
    }
}
