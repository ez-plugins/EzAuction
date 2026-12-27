package com.skyblockexp.ezauction.harness;

import static org.mockito.Mockito.mock;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;
import net.milkbowl.vault.economy.EconomyResponse.ResponseType;
import org.bukkit.OfflinePlayer;
import org.mockito.invocation.InvocationOnMock;

/** In-memory Vault economy: balances keyed by player id, withdrawals fail when funds are short. */
public final class FakeEconomy {

    public final Map<UUID, Double> balances = new ConcurrentHashMap<>();
    /** When set, every deposit fails, as a broken economy backend would. */
    public volatile boolean rejectDeposits;
    public final Economy vault = mock(Economy.class, this::answer);

    public double balance(UUID id) {
        return balances.getOrDefault(id, 0.0D);
    }

    private Object answer(InvocationOnMock call) {
        String method = call.getMethod().getName();
        Object[] args = call.getArguments();
        UUID id = args.length > 0 && args[0] instanceof OfflinePlayer player ? player.getUniqueId() : null;
        switch (method) {
            case "isEnabled", "hasAccount", "createPlayerAccount":
                return true;
            case "getName":
                return "FakeEconomy";
            case "fractionalDigits":
                return 2;
            case "format":
                return String.format(java.util.Locale.ENGLISH, "$%.2f", (double) args[0]);
            case "getBalance":
                return balance(id);
            case "has":
                return balance(id) >= amount(args);
            case "withdrawPlayer": {
                double amount = amount(args);
                if (balance(id) < amount) {
                    return response(amount, id, ResponseType.FAILURE, "insufficient funds");
                }
                balances.merge(id, -amount, Double::sum);
                return response(amount, id, ResponseType.SUCCESS, "");
            }
            case "depositPlayer": {
                double amount = amount(args);
                if (rejectDeposits) {
                    return response(amount, id, ResponseType.FAILURE, "bank offline");
                }
                balances.merge(id, amount, Double::sum);
                return response(amount, id, ResponseType.SUCCESS, "");
            }
            default:
                Class<?> type = call.getMethod().getReturnType();
                if (type == boolean.class) {
                    return false;
                }
                if (type == int.class) {
                    return 0;
                }
                if (type == double.class) {
                    return 0.0D;
                }
                return null;
        }
    }

    private static double amount(Object[] args) {
        return (double) args[args.length - 1];
    }

    private EconomyResponse response(double amount, UUID id, ResponseType type, String error) {
        return new EconomyResponse(amount, balance(id), type, error);
    }
}
