package dev.dhairya.ledger;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/** A tiny test runner with no dependencies. Run with tools/run-tests.sh. Exit code 1 if anything fails. */
public class TestMain {
    static int checks = 0, failures = 0;

    static void check(boolean ok, String what) {
        checks++;
        if (!ok) { failures++; System.out.println("FAIL: " + what); }
    }

    interface Throwing { void run() throws Exception; }

    static void expectThrows(Class<? extends Exception> type, Throwing action, String what) {
        try {
            action.run();
            check(false, what + " (nothing thrown)");
        } catch (Exception e) {
            check(type.isInstance(e), what + " (got " + e.getClass().getSimpleName() + ")");
        }
    }

    public static void main(String[] args) throws Exception {
        moneyTests();
        ledgerTests();
        storeTests();
        concurrencyTests();
        System.out.println(checks + " checks, " + failures + " failures");
        System.exit(failures == 0 ? 0 : 1);
    }

    static void moneyTests() {
        check(Money.of("12.34").cents() == 1234, "parse 12.34");
        check(Money.of("5").cents() == 500, "parse whole number");
        check(Money.of("0.05").toString().equals("0.05"), "format 0.05");
        check(Money.of("-3.50").toString().equals("-3.50"), "format negative");
        check(Money.of("0.10").plus(Money.of("0.20")).equals(Money.of("0.30")), "0.10 + 0.20 is exactly 0.30");
        expectThrows(IllegalArgumentException.class, () -> Money.of("1.005"), "sub-cent amounts are rejected");
        expectThrows(IllegalArgumentException.class, () -> Money.of("abc"), "text is rejected");
        expectThrows(ArithmeticException.class, () -> new Money(Long.MAX_VALUE).plus(new Money(1)), "overflow is detected");
    }

    static Ledger sample() {
        Ledger l = new Ledger();
        l.openAccount("ana", "Ana Shah");
        l.openAccount("bob", "Bob Rao");
        return l;
    }

    static void ledgerTests() throws Exception {
        Ledger l = sample();
        l.deposit("ana", Money.of("100"));
        l.withdraw("ana", Money.of("30.50"));
        l.transfer("ana", "bob", Money.of("19.50"));
        check(l.balance("ana").equals(Money.of("50")), "ana balance");
        check(l.balance("bob").equals(Money.of("19.50")), "bob balance");
        check(l.totalHoldings().equals(Money.of("69.50")), "total after deposit and withdrawal");
        check(l.statement("bob").size() == 1 && l.statement("ana").size() == 3, "statements filter by account");
        Map<Transaction.Type, Money> vol = l.volumeByType();
        check(vol.get(Transaction.Type.DEPOSIT).equals(Money.of("100")) && vol.get(Transaction.Type.TRANSFER).equals(Money.of("19.50")), "volume by type");
        check(l.richest(1).equals(List.of("ana")), "richest account");

        expectThrows(InsufficientFundsException.class, () -> l.withdraw("bob", Money.of("20")), "overdraft refused");
        expectThrows(InsufficientFundsException.class, () -> l.transfer("bob", "ana", Money.of("20")), "transfer overdraft refused");
        check(l.balance("bob").equals(Money.of("19.50")), "a refused payment changes nothing");
        expectThrows(IllegalArgumentException.class, () -> l.deposit("ana", Money.of("-5")), "negative deposit refused");
        expectThrows(IllegalArgumentException.class, () -> l.deposit("ana", Money.ZERO), "zero deposit refused");
        expectThrows(IllegalArgumentException.class, () -> l.transfer("ana", "ana", Money.of("1")), "self transfer refused");
        expectThrows(NoSuchElementException.class, () -> l.balance("nobody"), "unknown account");
        expectThrows(IllegalArgumentException.class, () -> l.openAccount("ana", "Duplicate"), "duplicate id refused");
        expectThrows(IllegalArgumentException.class, () -> l.openAccount("x y", "Bad Id"), "id with a space refused");
        expectThrows(IllegalArgumentException.class, () -> l.openAccount("c", "Eve, the, comma"), "owner with a comma refused");
    }

    static void storeTests() throws Exception {
        Ledger l = sample();
        l.deposit("ana", Money.of("12.34"));
        Path dir = Files.createTempDirectory("ledger-test");
        Path file = dir.resolve("accounts.csv");
        LedgerStore.save(l, file);
        Ledger back = LedgerStore.load(file);
        check(back.balance("ana").equals(Money.of("12.34")), "balance survives save and load");
        check(back.ownerOf("bob").equals("Bob Rao"), "owner survives save and load");
        Files.writeString(file, "id,owner,cents\nonly,two\n");
        expectThrows(java.io.IOException.class, () -> LedgerStore.load(file), "corrupt file is reported");
        Files.writeString(file, "id,owner,cents\nana,Ana,notanumber\n");
        expectThrows(java.io.IOException.class, () -> LedgerStore.load(file), "bad number is reported with its line");
    }

    /** Many threads moving money in both directions. Money must be conserved and nothing may deadlock. */
    static void concurrencyTests() throws Exception {
        Ledger l = new Ledger();
        String[] ids = {"a1", "a2", "a3", "a4", "a5"};
        for (String id : ids) { l.openAccount(id, "Owner " + id); l.deposit(id, Money.of("1000")); }
        Money before = l.totalHoldings();
        ExecutorService pool = Executors.newFixedThreadPool(8);
        AtomicInteger done = new AtomicInteger(), refused = new AtomicInteger();
        for (int t = 0; t < 8; t++) {
            final int seed = t;
            pool.submit(() -> {
                Random r = new Random(seed);
                for (int i = 0; i < 5000; i++) {
                    String from = ids[r.nextInt(ids.length)], to = ids[r.nextInt(ids.length)];
                    if (from.equals(to)) continue;
                    try {
                        l.transfer(from, to, new Money(1 + r.nextInt(30000)));
                        done.incrementAndGet();
                    } catch (InsufficientFundsException e) {
                        refused.incrementAndGet();
                    }
                }
            });
        }
        pool.shutdown();
        check(pool.awaitTermination(30, TimeUnit.SECONDS), "no deadlock: all threads finished");
        check(l.totalHoldings().equals(before), "money is conserved under concurrent transfers");
        check(done.get() > 1000 && refused.get() > 0, "the test exercised both successes and refusals");
        for (String id : ids) check(!l.balance(id).isNegative(), "no negative balance for " + id);
        check(l.transactionCount() == done.get() + ids.length, "every successful transfer was recorded exactly once");
    }
}
