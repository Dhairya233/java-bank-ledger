package dev.dhairya.ledger;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Saves and loads account balances as a simple CSV file (id,owner,cents). */
public final class LedgerStore {
    private LedgerStore() {}

    public static void save(Ledger ledger, Path file) throws IOException {
        List<String> lines = new ArrayList<>();
        lines.add("id,owner,cents");
        for (String id : ledger.accountIds()) lines.add(id + "," + ledger.ownerOf(id) + "," + ledger.balance(id).cents());
        Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
        Files.write(tmp, lines, StandardCharsets.UTF_8);
        Files.move(tmp, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
    }

    public static Ledger load(Path file) throws IOException {
        Ledger ledger = new Ledger();
        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        for (int i = 1; i < lines.size(); i++) {
            if (lines.get(i).isBlank()) continue;
            String[] p = lines.get(i).split(",", -1);
            if (p.length != 3) throw new IOException("line " + (i + 1) + ": expected 3 fields");
            try {
                ledger.restore(p[0], p[1], new Money(Long.parseLong(p[2])));
            } catch (IllegalArgumentException e) {
                throw new IOException("line " + (i + 1) + ": " + e.getMessage(), e);
            }
        }
        return ledger;
    }
}
