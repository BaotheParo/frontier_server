package com.frontier.core.economy;

/** Pure balance arithmetic shared by the RAM account and offline unit tests. */
public final class AccountLedger {

    private AccountLedger() {
    }

    public static long depositXu(long balance, long amount) {
        return addPositive(balance, amount);
    }

    public static Withdrawal withdrawXu(long balance, long amount) {
        requireNonNegative(balance);
        if (amount <= 0) {
            return new Withdrawal(balance, true);
        }
        if (balance < amount) {
            return new Withdrawal(balance, false);
        }
        return new Withdrawal(balance - amount, true);
    }

    public static long addGlory(long balance, long amount) {
        return addPositive(balance, amount);
    }

    public static void requireNonNegative(long balance) {
        if (balance < 0) {
            throw new IllegalArgumentException("Balance cannot be negative");
        }
    }

    private static long addPositive(long balance, long amount) {
        requireNonNegative(balance);
        return amount <= 0 ? balance : Math.addExact(balance, amount);
    }

    public record Withdrawal(long balance, boolean successful) {
    }
}
