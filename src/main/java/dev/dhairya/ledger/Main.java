package dev.dhairya.ledger;

import java.util.Scanner;

/** Interactive console for the ledger. Type "help" for commands. */
public class Main {
    public static void main(String[] args) throws Exception {
        Ledger ledger = new Ledger();
        System.out.println("Ledger ready. Type 'help'.");
        Scanner in = new Scanner(System.in);
        while (in.hasNextLine()) {
            String[] w = in.nextLine().trim().split("\\s+");
            try {
                switch (w[0]) {
                    case "open" -> ledger.openAccount(w[1], String.join(" ", java.util.Arrays.copyOfRange(w, 2, w.length)));
                    case "deposit" -> ledger.deposit(w[1], Money.of(w[2]));
                    case "withdraw" -> ledger.withdraw(w[1], Money.of(w[2]));
                    case "transfer" -> ledger.transfer(w[1], w[2], Money.of(w[3]));
                    case "balance" -> System.out.println(ledger.balance(w[1]));
                    case "statement" -> ledger.statement(w[1]).forEach(t ->
                            System.out.printf("#%d %s %s -> %s %s%n", t.id(), t.type(), t.from(), t.to(), t.amount()));
                    case "report" -> {
                        System.out.println("Total held: " + ledger.totalHoldings());
                        System.out.println("Volume: " + ledger.volumeByType());
                        System.out.println("Richest: " + ledger.richest(3));
                    }
                    case "help" -> System.out.println("open <id> <owner> | deposit <id> <amt> | withdraw <id> <amt> | transfer <from> <to> <amt> | balance <id> | statement <id> | report | quit");
                    case "quit" -> { return; }
                    case "" -> { }
                    default -> System.out.println("unknown command; try 'help'");
                }
            } catch (InsufficientFundsException | IllegalArgumentException | java.util.NoSuchElementException e) {
                System.out.println("error: " + e.getMessage());
            } catch (ArrayIndexOutOfBoundsException e) {
                System.out.println("error: missing argument; try 'help'");
            }
        }
    }
}
