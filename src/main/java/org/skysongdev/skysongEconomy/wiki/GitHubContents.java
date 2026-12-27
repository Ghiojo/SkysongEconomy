package org.skysongdev.skysongEconomy.wiki;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * A {@link PriceFileStore} over GitHub's REST contents API: one folder of one branch of one
 * repository. Each written file is its own commit.
 * <p>
 * The token goes only in the {@code Authorization} header, and no message this class makes holds
 * a header, so errors can be logged as they are.
 */
public final class GitHubContents implements PriceFileStore {
    /** GitHub's REST API. */
    public static final URI GITHUB_API = URI.create("https://api.github.com/");
    /** How long one request may take, connecting included. */
    static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(30);
    /** How long connecting may take. */
    static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);

    private final HttpClient http;
    private final URI api;
    private final WikiPriceSettings settings;

    /**
     * @param api      GitHub's API address, {@link #GITHUB_API} outside tests
     * @param settings the repository, branch, folder and token
     */
    public GitHubContents(URI api, WikiPriceSettings settings) {
        this(HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).followRedirects(HttpClient.Redirect.NORMAL).build(),
                api, settings);
    }

    GitHubContents(HttpClient http, URI api, WikiPriceSettings settings) {
        this.http = Objects.requireNonNull(http, "http");
        this.api = Objects.requireNonNull(api, "api");
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    @Override
    public Map<String, String> list() throws StoreException {
        URI uri = api.resolve(folderPath() + "?ref=" + URLEncoder.encode(settings.branch(), StandardCharsets.UTF_8));
        HttpResponse<String> response = send(request(uri).GET().build());
        if (response.statusCode() == 404) {
            // The folder doesn't exist yet: every file is new.
            return Map.of();
        }
        if (response.statusCode() != 200) {
            throw failure(response);
        }
        Map<String, String> files = new HashMap<>();
        try {
            JsonElement listing = JsonParser.parseString(response.body());
            if (!listing.isJsonArray()) {
                throw new StoreException("GitHub's answer for " + settings.folder() + " is not a folder listing", false);
            }
            for (JsonElement entry : listing.getAsJsonArray()) {
                JsonObject file = entry.getAsJsonObject();
                if ("file".equals(text(file, "type"))) {
                    files.put(text(file, "name"), text(file, "sha"));
                }
            }
        } catch (JsonParseException | IllegalStateException e) {
            throw new StoreException("GitHub's folder listing for " + settings.folder() + " couldn't be read", false);
        }
        return files;
    }

    @Override
    public void put(String name, byte[] content, @Nullable String sha) throws StoreException {
        JsonObject body = new JsonObject();
        body.addProperty("message", "Update prices: " + name);
        body.addProperty("content", Base64.getEncoder().encodeToString(content));
        body.addProperty("branch", settings.branch());
        if (sha != null) {
            body.addProperty("sha", sha);
        }
        URI uri = api.resolve(folderPath() + "/" + name);
        HttpResponse<String> response = send(request(uri)
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8)).build());
        int status = response.statusCode();
        if (status != 200 && status != 201) {
            throw failure(response);
        }
    }

    private String folderPath() {
        return "repos/" + settings.repository() + "/contents/" + settings.folder();
    }

    private HttpRequest.Builder request(URI uri) {
        return HttpRequest.newBuilder(uri)
                .timeout(REQUEST_TIMEOUT)
                .header("Accept", "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .header("User-Agent", "SkysongEconomy")
                .header("Authorization", "Bearer " + settings.token());
    }

    private HttpResponse<String> send(HttpRequest request) throws StoreException {
        try {
            return http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new StoreException("GitHub couldn't be reached (" + e.getClass().getSimpleName() + ")", false);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new StoreException("Stopped while waiting for GitHub", false);
        }
    }

    /**
     * 409 is a sha that no longer matches; GitHub also answers 422 when a sha is missing for a file
     * that exists, which a stale listing causes. Both are worth listing again for.
     */
    private static StoreException failure(HttpResponse<String> response) {
        int status = response.statusCode();
        String problem = status == 401 ? "the token is wrong or has expired" : gitHubMessage(response.body());
        return new StoreException("GitHub answered " + status + " (" + problem + ")", status == 409 || status == 422);
    }

    /** @return the {@code message} GitHub puts in an error answer, or a placeholder */
    private static String gitHubMessage(String body) {
        try {
            JsonElement answer = JsonParser.parseString(body);
            if (answer.isJsonObject() && answer.getAsJsonObject().has("message")) {
                return answer.getAsJsonObject().get("message").getAsString();
            }
        } catch (JsonParseException | IllegalStateException | UnsupportedOperationException e) {
            // Not JSON, such as a proxy's error page.
        }
        return "no message";
    }

    private static @Nullable String text(JsonObject object, String key) {
        JsonElement value = object.get(key);
        return value == null || value.isJsonNull() ? null : value.getAsString();
    }
}
