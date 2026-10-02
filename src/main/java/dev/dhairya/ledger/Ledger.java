package dev.dhairya.ledger;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

/**
 * A small thread-safe bank. Every account has its own lock, so unrelated payments run in parallel.
 * A transfer needs two locks; they are always taken in alphabetical order of account id, which makes
 * a deadlock impossible (A to B and B to A at the same time cannot wait for each other).
 */
public class Ledger {
    private final Map<String, Account> accounts = new ConcurrentHashMap<>();
    private final List<Transaction> history = new CopyOnWriteArrayList<>();
    private final AtomicLong nextId = new AtomicLong(1);

    public void openAccount(String id, String owner) {
        if (id == null || !id.matches("[A-Za-z0-9_-]{1,20}")) throw new IllegalArgumentException("bad account id: " + id);
        if (owner == null || owner.isBlank() || owner.length() > 60 || owner.matches(".*[,\\n\\r].*"))
            throw new IllegalArgumentException("bad owner name");
        if (accounts.putIfAbsent(id, new Account(id, owner)) != null) throw new IllegalArgumentException("account exists: " + id);
    }

    private Account get(String id) {
        Account a = accounts.get(id);
        if (a == null) throw new NoSuchElementException("no such account: " + id);
        return a;
    }

    private static void requirePositive(Money amount) {
        if (!amount.isPositive()) throw new IllegalArgumentException("amount must be positive");
    }

    private void record(Transaction.Type type, String from, String to, Money amount) {
        history.add(new Transaction(nextId.getAndIncrement(), type, from, to, amount, Instant.now()));
    }

    public void deposit(String id, Money amount) {
        requirePositive(amount);
        Account a = get(id);
        a.lock.lock();
        try {
            a.setBalance(a.balance().plus(amount));
            record(Transaction.Type.DEPOSIT, null, id, amount);
        } finally {
            a.lock.unlock();
        }
    }

    public void withdraw(String id, Money amount) throws InsufficientFundsException {
        requirePositive(amount);
        Account a = get(id);
        a.lock.lock();
        try {
            if (a.balance().compareTo(amount) < 0) throw new InsufficientFundsException(id, a.balance(), amount);
            a.setBalance(a.balance().minus(amount));
            record(Transaction.Type.WITHDRAWAL, id, null, amount);
        } finally {
            a.lock.unlock();
        }
    }

    public void transfer(String fromId, String toId, Money amount) throws InsufficientFundsException {
        requirePositive(amount);
        if (fromId.equals(toId)) throw new IllegalArgumentException("cannot transfer to the same account");
        Account from = get(fromId), to = get(toId);
        Account first = fromId.compareTo(toId) < 0 ? from : to;  // lock ordering
        Account second = first == from ? to : from;
        first.lock.lock();
        try {
            second.lock.lock();
            try {
                if (from.balance().compareTo(amount) < 0) throw new InsufficientFundsException(fromId, from.balance(), amount);
                from.setBalance(from.balance().minus(amount));
                to.setBalance(to.balance().plus(amount));
                record(Transaction.Type.TRANSFER, fromId, toId, amount);
            } finally {
                second.lock.unlock();
            }
        } finally {
            first.lock.unlock();
        }
    }

    public Money balance(String id) {
        Account a = get(id);
        a.lock.lock();
        try {
            return a.balance();
        } finally {
            a.lock.unlock();
        }
    }

    /** Sum of all balances. Used to check that transfers never create or destroy money. */
    public Money totalHoldings() {
        return accounts.keySet().stream().sorted().map(this::balance).reduce(Money.ZERO, Money::plus);
    }

    public List<Transaction> statement(String accountId) {
        get(accountId);
        return history.stream().filter(t -> t.involves(accountId)).sorted(Comparator.comparingLong(Transaction::id)).toList();
    }

    /** Total amount moved per transaction type, using streams to group and sum. */
    public Map<Transaction.Type, Money> volumeByType() {
        Map<Transaction.Type, Money> out = new EnumMap<>(Transaction.Type.class);
        history.forEach(t -> out.merge(t.type(), t.amount(), Money::plus));
        return out;
    }

    /** The n accounts with the highest balances. */
    public List<String> richest(int n) {
        return accounts.keySet().stream()
                .sorted(Comparator.comparing((String id) -> balance(id)).reversed().thenComparing(Comparator.naturalOrder()))
                .limit(n).collect(Collectors.toList());
    }

    public List<String> accountIds() { return accounts.keySet().stream().sorted().toList(); }
    public String ownerOf(String id) { return get(id).owner; }
    public List<Transaction> allTransactions() { return new ArrayList<>(history); }
    int transactionCount() { return history.size(); }

    /** Used by LedgerStore when loading saved data. */
    void restore(String id, String owner, Money balance) {
        openAccount(id, owner);
        get(id).setBalance(balance);
    }
}
