package com.frontier.core.economy;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AccountLedgerTest {

    @Test
    void addsAndWithdrawsXuAndAddsGlory() {
        assertEquals(125, AccountLedger.depositXu(100, 25));
        assertEquals(new AccountLedger.Withdrawal(70, true), AccountLedger.withdrawXu(100, 30));
        assertEquals(18, AccountLedger.addGlory(10, 8));
    }

    @Test
    void ignoresNonPositiveAmountsAndRejectsNegativeBalances() {
        assertEquals(10, AccountLedger.depositXu(10, 0));
        assertEquals(10, AccountLedger.depositXu(10, -3));
        assertEquals(new AccountLedger.Withdrawal(10, true), AccountLedger.withdrawXu(10, 0));
        assertEquals(new AccountLedger.Withdrawal(10, false), AccountLedger.withdrawXu(10, 11));
        assertThrows(IllegalArgumentException.class, () -> AccountLedger.addGlory(-1, 1));
        assertThrows(IllegalArgumentException.class, () -> new PlayerAccount(java.util.UUID.randomUUID(), "test", -1, 0));
    }

    @Test
    void rejectsLongOverflowWithoutWrapping() {
        assertThrows(ArithmeticException.class, () -> AccountLedger.depositXu(Long.MAX_VALUE, 1));
        assertThrows(ArithmeticException.class, () -> AccountLedger.addGlory(Long.MAX_VALUE, 1));
    }
}
