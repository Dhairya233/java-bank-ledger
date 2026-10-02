package dev.dhairya.ledger;

import java.util.concurrent.locks.ReentrantLock;

/** One account. The balance may only be read or changed while holding the account's lock. */
final class Account {
    final String id;
    final String owner;
    final ReentrantLock lock = new ReentrantLock();
    private Money balance = Money.ZERO;

    Account(String id, String owner) {
        this.id = id;
        this.owner = owner;
    }

    Money balance() { return balance; }
    void setBalance(Money m) { balance = m; }
}
