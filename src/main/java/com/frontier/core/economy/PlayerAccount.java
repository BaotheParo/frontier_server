package com.frontier.core.economy;

import java.util.UUID;

/**
 * Mutable RAM-cached player balance holder, synchronized on the Primary Server Thread.
 */
public final class PlayerAccount {

    private final UUID uuid;
    private String username;
    private long xu;
    private long glory;

    public PlayerAccount(UUID uuid, String username, long xu, long glory) {
        this.uuid = uuid;
        this.username = username;
        setXu(xu);
        setGlory(glory);
    }

    public UUID getUuid() {
        return uuid;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public long getXu() {
        return xu;
    }

    public void setXu(long xu) {
        AccountLedger.requireNonNegative(xu);
        this.xu = xu;
    }

    public long getGlory() {
        return glory;
    }

    public void setGlory(long glory) {
        AccountLedger.requireNonNegative(glory);
        this.glory = glory;
    }

    public void depositXu(long amount) {
        this.xu = AccountLedger.depositXu(xu, amount);
    }

    public boolean withdrawXu(long amount) {
        AccountLedger.Withdrawal result = AccountLedger.withdrawXu(xu, amount);
        this.xu = result.balance();
        return result.successful();
    }

    public void addGlory(long amount) {
        this.glory = AccountLedger.addGlory(glory, amount);
    }
}
