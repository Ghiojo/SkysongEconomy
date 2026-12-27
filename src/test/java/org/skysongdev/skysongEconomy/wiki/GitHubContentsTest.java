package org.skysongdev.skysongEconomy.wiki;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Runs the client against a local server that answers like GitHub. */
class GitHubContentsTest {
    private static final String TOKEN = "github_pat_secret";
    private static final WikiPriceSettings SETTINGS = new WikiPriceSettings(true, "Ghiojo/SkysongPriceData",
            "main", "prices", Duration.ofSeconds(60), TOKEN);

    private record Received(String method, String path, String query, String authorization, String body) {
    }

    private final List<Received> received = new ArrayList<>();
    private HttpServer server;
    private GitHubContents github;
    private int status = 200;
    private String answer = "[]";

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", this::answer);
        server.start();
        URI api = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/");
        // No proxy: the sandbox's proxy settings must not catch a local test server.
        HttpClient http = HttpClient.newBuilder().proxy(HttpClient.Builder.NO_PROXY).build();
        github = new GitHubContents(http, api, SETTINGS);
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private void answer(HttpExchange exchange) throws IOException {
        received.add(new Received(exchange.getRequestMethod(), exchange.getRequestURI().getPath(),
                exchange.getRequestURI().getQuery(), exchange.getRequestHeaders().getFirst("Authorization"),
                new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)));
        byte[] body = answer.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(status, body.length);
        exchange.getResponseBody().write(body);
        exchange.close();
    }

    @Test
    void listsTheFilesOfTheFolderOnTheBranch() throws StoreException {
        answer = """
                [{"name":"c.json","type":"file","sha":"abc"},
                 {"name":"old","type":"dir","sha":"def"},
                 {"name":"item_values.json","type":"file","sha":"123"}]""";
        assertEquals(Map.of("c.json", "abc", "item_values.json", "123"), github.list());
        Received request = received.get(0);
        assertEquals("GET", request.method());
        assertEquals("/repos/Ghiojo/SkysongPriceData/contents/prices", request.path());
        assertEquals("ref=main", request.query());
        assertEquals("Bearer " + TOKEN, request.authorization());
    }

    @Test
    void aMissingFolderListsAsEmpty() throws StoreException {
        status = 404;
        answer = "{\"message\":\"Not Found\"}";
        assertEquals(Map.of(), github.list());
    }

    @Test
    void writesAFileWithItsOldSha() throws StoreException {
        github.put("c.json", "{\n\"coal\":2.5\n}\n".getBytes(StandardCharsets.UTF_8), "abc");
        Received request = received.get(0);
        assertEquals("PUT", request.method());
        assertEquals("/repos/Ghiojo/SkysongPriceData/contents/prices/c.json", request.path());
        JsonObject body = JsonParser.parseString(request.body()).getAsJsonObject();
        assertEquals("{\n\"coal\":2.5\n}\n",
                new String(Base64.getDecoder().decode(body.get("content").getAsString()), StandardCharsets.UTF_8));
        assertEquals("abc", body.get("sha").getAsString());
        assertEquals("main", body.get("branch").getAsString());
        assertEquals("Update prices: c.json", body.get("message").getAsString());
    }

    @Test
    void writesANewFileWithoutASha() throws StoreException {
        status = 201;
        github.put("z.json", "{}\n".getBytes(StandardCharsets.UTF_8), null);
        assertNull(JsonParser.parseString(received.get(0).body()).getAsJsonObject().get("sha"));
    }

    @Test
    void anOutdatedShaCanBeRetried() {
        status = 409;
        answer = "{\"message\":\"c.json does not match abc\"}";
        StoreException conflict = assertThrows(StoreException.class, () -> github.put("c.json", new byte[0], "abc"));
        assertTrue(conflict.outdated());
        assertEquals("GitHub answered 409 (c.json does not match abc)", conflict.getMessage());

        status = 422;
        answer = "{\"message\":\"\\\"sha\\\" wasn't supplied.\"}";
        assertTrue(assertThrows(StoreException.class, () -> github.put("c.json", new byte[0], null)).outdated());
    }

    @Test
    void reportsOtherAnswersWithoutTheToken() {
        status = 401;
        answer = "{\"message\":\"Bad credentials\"}";
        StoreException rejected = assertThrows(StoreException.class, github::list);
        assertFalse(rejected.outdated());
        assertEquals("GitHub answered 401 (the token is wrong or has expired)", rejected.getMessage());

        status = 502;
        answer = "<html>Bad gateway " + TOKEN + "</html>";
        StoreException broken = assertThrows(StoreException.class, () -> github.put("c.json", new byte[0], null));
        assertEquals("GitHub answered 502 (no message)", broken.getMessage());
        assertFalse(broken.getMessage().contains(TOKEN));
    }

    @Test
    void reportsAnUnreachableServer() {
        server.stop(0);
        StoreException unreachable = assertThrows(StoreException.class, github::list);
        assertTrue(unreachable.getMessage().startsWith("GitHub couldn't be reached"), unreachable.getMessage());
        assertFalse(unreachable.outdated());
    }
}
