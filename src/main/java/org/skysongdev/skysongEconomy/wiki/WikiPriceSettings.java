package org.skysongdev.skysongEconomy.wiki;

import org.skysongdev.skysongEconomy.config.ConfigException;
import org.skysongdev.skysongEconomy.config.ConfigSection;

import java.time.Duration;
import java.util.Objects;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;

/**
 * What {@code wiki-prices.yml} says: where the price files go and with which token.
 *
 * @param enabled      whether prices are published at all
 * @param repository   the GitHub repository, as {@code owner/name}
 * @param branch       the branch the files are written to
 * @param folder       the folder in the repository that holds the files, without slashes around it
 * @param publishDelay how long after the last price change to wait before publishing
 * @param token        the GitHub token; never logged, and left out of {@link #toString()}
 */
public record WikiPriceSettings(boolean enabled, String repository, String branch, String folder,
                                Duration publishDelay, String token) {
    /** The file, in the plugin's folder. */
    public static final String FILE = "wiki-prices.yml";
    /** The environment variable that, when set, gives the token instead of the file. */
    public static final String TOKEN_VARIABLE = "SKYSONG_WIKI_TOKEN";
    /** Publishing off, as the bundled file has it. */
    public static final WikiPriceSettings OFF = new WikiPriceSettings(false, "Ghiojo/SkysongPriceData", "main",
            "prices", Duration.ofSeconds(60), "");

    private static final Pattern REPOSITORY = Pattern.compile("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+");
    private static final Pattern FOLDER_PART = Pattern.compile("[A-Za-z0-9_.-]+");

    public WikiPriceSettings {
        Objects.requireNonNull(repository, "repository");
        Objects.requireNonNull(branch, "branch");
        Objects.requireNonNull(folder, "folder");
        Objects.requireNonNull(publishDelay, "publishDelay");
        Objects.requireNonNull(token, "token");
    }

    /**
     * @param environment reads an environment variable, null when it isn't set; {@code System::getenv}
     * @throws ConfigException when a value is malformed, or publishing is on without a token
     */
    public static WikiPriceSettings parse(ConfigSection root, UnaryOperator<String> environment) {
        boolean enabled = root.bool("enabled", false);
        String repository = root.string("repository", OFF.repository()).strip();
        if (!REPOSITORY.matcher(repository).matches()) {
            throw root.error("repository", "must be owner/name, such as Ghiojo/SkysongPriceData, not '" + repository + "'");
        }
        String branch = root.string("branch", OFF.branch()).strip();
        if (branch.isEmpty()) {
            throw root.error("branch", "can't be empty");
        }
        String folder = stripSlashes(root.string("folder", OFF.folder()).strip());
        if (!isFolder(folder)) {
            throw root.error("folder", "must be a folder such as prices, not '" + folder + "'");
        }
        int delaySeconds = root.integer("publish-delay-seconds", (int) OFF.publishDelay().toSeconds());
        if (delaySeconds < 1) {
            throw root.error("publish-delay-seconds", "must be at least 1, not " + delaySeconds);
        }
        String fromEnvironment = environment.apply(TOKEN_VARIABLE);
        String token = (fromEnvironment == null || fromEnvironment.isBlank()
                ? root.string("token", "") : fromEnvironment).strip();
        if (enabled && token.isEmpty()) {
            throw root.error("token", "is empty: publishing needs a GitHub token (or the " + TOKEN_VARIABLE
                    + " environment variable)");
        }
        return new WikiPriceSettings(enabled, repository, branch, folder, Duration.ofSeconds(delaySeconds), token);
    }

    /** @return whether every part of the path is a plain name, never {@code .} or {@code ..} */
    private static boolean isFolder(String folder) {
        for (String part : folder.split("/", -1)) {
            if (!FOLDER_PART.matcher(part).matches() || part.equals(".") || part.equals("..")) {
                return false;
            }
        }
        return true;
    }

    private static String stripSlashes(String folder) {
        int start = 0;
        int end = folder.length();
        while (start < end && folder.charAt(start) == '/') {
            start++;
        }
        while (end > start && folder.charAt(end - 1) == '/') {
            end--;
        }
        return folder.substring(start, end);
    }

    /** Leaves the token out, so the settings can be logged. */
    @Override
    public String toString() {
        return "WikiPriceSettings[enabled=" + enabled + ", repository=" + repository + ", branch=" + branch
                + ", folder=" + folder + ", publishDelay=" + publishDelay + ", token=" + (token.isEmpty() ? "none" : "set") + "]";
    }
}
