package org.skysongdev.skysongEconomy.wiki;

import org.jetbrains.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/** A {@link PriceFileStore} in memory that checks shas like GitHub, and can be told to fail. */
final class FakeStore implements PriceFileStore {
    final Map<String, String> files = new TreeMap<>();
    final List<String> puts = new ArrayList<>();
    final Deque<StoreException> putFailures = new ArrayDeque<>();
    @Nullable StoreException listFailure;
    /** How many writes succeed before {@link #putFailures} are thrown. */
    int putsBeforeFailures;
    int lists;

    @Override
    public Map<String, String> list() throws StoreException {
        lists++;
        if (listFailure != null) {
            throw listFailure;
        }
        Map<String, String> shas = new TreeMap<>();
        files.forEach((name, content) -> shas.put(name, GitBlobSha.of(content.getBytes(StandardCharsets.UTF_8))));
        return shas;
    }

    @Override
    public void put(String name, byte[] content, @Nullable String sha) throws StoreException {
        if (putsBeforeFailures > 0) {
            putsBeforeFailures--;
        } else if (!putFailures.isEmpty()) {
            throw putFailures.pop();
        }
        String current = files.get(name);
        String currentSha = current == null ? null : GitBlobSha.of(current.getBytes(StandardCharsets.UTF_8));
        if (!Objects.equals(currentSha, sha)) {
            throw new StoreException("GitHub answered 409 (sha does not match)", true);
        }
        files.put(name, new String(content, StandardCharsets.UTF_8));
        puts.add(name);
    }
}
