package dev.dhairya.ledger;

import java.math.BigDecimal;

/** An amount of money stored as whole cents, so there are no floating point rounding errors. */
public record Money(long cents) implements Comparable<Money> {
    public static final Money ZERO = new Money(0);

    /** Parses text such as "12.34". Rejects more than two decimal places instead of silently rounding. */
    public static Money of(String text) {
        try {
            BigDecimal d = new BigDecimal(text.trim());
            return new Money(d.setScale(2, java.math.RoundingMode.UNNECESSARY).movePointRight(2).longValueExact());
        } catch (ArithmeticException | NumberFormatException e) {
            throw new IllegalArgumentException("not a valid amount: " + text);
        }
    }

    public Money plus(Money other) { return new Money(Math.addExact(cents, other.cents)); }
    public Money minus(Money other) { return new Money(Math.subtractExact(cents, other.cents)); }
    public boolean isPositive() { return cents > 0; }
    public boolean isNegative() { return cents < 0; }

    @Override public int compareTo(Money other) { return Long.compare(cents, other.cents); }

    @Override public String toString() {
        long abs = Math.abs(cents);
        return (cents < 0 ? "-" : "") + abs / 100 + "." + String.format("%02d", abs % 100);
    }
}
