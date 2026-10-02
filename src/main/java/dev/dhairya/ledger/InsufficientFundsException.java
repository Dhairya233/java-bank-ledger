package dev.dhairya.ledger;

/** Checked on purpose: callers must decide what to do when an account cannot cover a payment. */
public class InsufficientFundsException extends Exception {
    private static final long serialVersionUID = 1L;

    public InsufficientFundsException(String accountId, Money balance, Money wanted) {
        super("account " + accountId + " has " + balance + " but " + wanted + " was requested");
    }
}
