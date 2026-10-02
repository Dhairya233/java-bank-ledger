package dev.dhairya.ledger;

import java.time.Instant;

/** An immutable record of something that happened. from or to is null when only one account is involved. */
public record Transaction(long id, Type type, String from, String to, Money amount, Instant at) {
    public enum Type { DEPOSIT, WITHDRAWAL, TRANSFER }

    public boolean involves(String accountId) {
        return accountId.equals(from) || accountId.equals(to);
    }
}
