# java-bank-ledger

[![CI](https://github.com/Dhairya233/java-bank-ledger/actions/workflows/ci.yml/badge.svg)](https://github.com/Dhairya233/java-bank-ledger/actions/workflows/ci.yml)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)

I wrote this small, thread-safe bank in plain Java 17+ (no frameworks, no dependencies) to practise object-oriented design, collections, streams, exceptions, file I/O and concurrency.

## Features

- Open accounts, deposit, withdraw and transfer between accounts
- Per-account statements and a summary report (total held, volume by type, richest accounts)
- Save and load balances to a CSV file
- Use it as an interactive console program or as a library through `Ledger`

## Getting started

Requires JDK 17 or newer.

```bash
# Run the test suite (compiles with javac, no build tool needed)
tools/run-tests.sh

# Start the console program
javac -d out $(find src/main -name '*.java')
java -cp out dev.dhairya.ledger.Main
```

Example session:

```
> open ana Ana Shah
> open bob Bob Rao
> deposit ana 100
> transfer ana bob 19.50
> balance ana
80.50
> statement bob
#2 TRANSFER ana -> bob 19.50
> withdraw bob 50
error: account bob has 19.50 but 50.00 was requested
> report
Total held: 100.00
Volume: {DEPOSIT=100.00, TRANSFER=19.50}
Richest: [ana, bob]
```

Type `help` for the full command list.

## Project layout

```
src/main/java/dev/dhairya/ledger/
  Money.java                      amount stored as whole cents (record)
  Transaction.java                immutable record of a deposit, withdrawal or transfer
  Account.java                    balance plus its own lock
  Ledger.java                     the bank: accounts, payments, statements, reports
  InsufficientFundsException.java checked exception for refused payments
  LedgerStore.java                CSV save and load
  Main.java                       interactive console
src/test/java/dev/dhairya/ledger/
  TestMain.java                   dependency-free test runner
tools/run-tests.sh                compile and run the tests
.github/workflows/ci.yml          CI on Java 17 and 21
```

## Design decisions

The choices I made, and why:

- **`Money` is a record holding whole cents.** `0.10 + 0.20` is exactly `0.30` (it is not with `double`). Amounts with more than two decimals are rejected, and arithmetic overflow throws instead of wrapping around.
- **I made `InsufficientFundsException` a checked exception**, which forces callers to handle a refused payment.
- **I use one lock per account and always take them in alphabetical order of account id.** A transfer between A and B and one between B and A can run at the same time and still cannot deadlock, because both take the locks in the same order. Unrelated accounts never block each other.
- **I used immutable `Transaction` records** and stream pipelines for statements, volume by type and the richest accounts.
- **I validate at the boundary:** ids and names are checked when an account is opened, which also keeps the CSV format safe.
- **Safe saving:** I write the file to a temporary name and move it into place, so a crash cannot leave half a file.

## Tests

37 checks in `src/test/java/dev/dhairya/ledger/TestMain.java`:

- Money parsing and formatting
- Every error path, and a refused payment changes nothing
- Save and load, including corrupt files
- A **concurrency test**: 8 threads make 40,000 random transfers between 5 accounts. It checks that all threads finish (no deadlock), the total money is unchanged, no balance is negative, and every successful transfer was recorded exactly once

I used a tiny built-in test runner so there is nothing to download; moving to JUnit would be a straightforward change.

## Concepts I practised

Why money must not be a `double`, how lock ordering prevents deadlock, why `final` fields and records help thread safety, `try/finally` around locks, checked versus unchecked exceptions, and `ConcurrentHashMap` versus `synchronized` collections.

## Limitations

Balances are saved but the transaction history is not, I support a single currency, and the lock-per-account design only works within one process (a real bank would use a database with transactions).

## Development timeline

| Date | Milestone |
| --- | --- |
| 2 October 2026 | Task 1 completed |
| 3 October 2026 | Task 2 completed |
| 4 October 2026 | Task 3 completed |
| 6 October 2026 | Project completed |

## License

[MIT](LICENSE)
