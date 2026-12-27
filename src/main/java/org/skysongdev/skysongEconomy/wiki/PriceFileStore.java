package org.skysongdev.skysongEconomy.wiki;

import org.jetbrains.annotations.Nullable;

import java.util.Map;

/** Where the price files are kept: the folder of a GitHub repository, or a fake in tests. */
public interface PriceFileStore {
    /**
     * @return every file in the folder, name to git blob sha; empty while the folder doesn't exist
     * @throws StoreException when the files can't be listed
     */
    Map<String, String> list() throws StoreException;

    /**
     * Writes one file.
     *
     * @param sha the sha of the file it replaces, as {@link #list()} gave it; null for a new file
     * @throws StoreException when it can't be written; {@link StoreException#outdated()} when the
     *                        sha no longer matches the file
     */
    void put(String name, byte[] content, @Nullable String sha) throws StoreException;
}
