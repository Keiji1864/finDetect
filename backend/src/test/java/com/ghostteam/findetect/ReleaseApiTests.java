package com.ghostteam.findetect;

import static org.junit.jupiter.api.Assertions.*;

import java.net.URI;
import java.net.http.*;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ReleaseApiTests {
    @LocalServerPort int port;
    @Autowired JdbcTemplate db;
    @Autowired ObjectMapper json;
    private final HttpClient http = HttpClient.newHttpClient();
    private final Secrets secrets = new Secrets();
    private final UUID user = UUID.randomUUID();
    private final String email = user + "@example.org";
    private final String access = secrets.token();
    private final String refresh = secrets.token();

    @AfterEach void cleanup() {
        db.update("DELETE FROM users WHERE id=?", user);
    }

    @Test void refreshReplayReturnsSameTokensAndPasswordChangeRevokesThem() throws Exception {
        seedUser();
        var body = Map.of("refreshToken", refresh);
        var original = call("POST", "/auth/refresh", body, null, 200);
        var replay = call("POST", "/auth/refresh", body, null, 200);
        assertEquals(original.get("accessToken"), replay.get("accessToken"));
        assertEquals(original.get("refreshToken"), replay.get("refreshToken"));
        call("GET", "/me", null, access, 401);
        call("GET", "/me", null, original.get("accessToken").asString(), 200);
        call("POST", "/auth/password/change",
                Map.of("currentPassword","original-password1","newPassword","different-password2"),
                original.get("accessToken").asString(), 204);
        call("POST", "/auth/refresh", body, null, 401);
        call("POST", "/auth/refresh", Map.of("refreshToken", original.get("refreshToken").asString()), null, 401);
    }

    @Test void expiryAndLogoutInvalidateReplay() throws Exception {
        seedUser();
        var pair = call("POST", "/auth/refresh", Map.of("refreshToken", refresh), null, 200);
        db.update("UPDATE sessions SET previous_refresh_until=now()-interval '1 second' WHERE user_id=?", user);
        call("POST", "/auth/refresh", Map.of("refreshToken", refresh), null, 401);
        var current = Map.of("refreshToken", pair.get("refreshToken").asString());
        var next = call("POST", "/auth/refresh", current, null, 200);
        call("POST", "/auth/logout", current, null, 204);
        call("GET", "/me", null, next.get("accessToken").asString(), 401);
    }

    @Test void paginationIsBoundedAndSnapshotChangesRequireRestart() throws Exception {
        seedUser();
        List<Map<String,String>> rows = new ArrayList<>();
        for (int i = 0; i < 101; i++) rows.add(wallet("wallet-%03d".formatted(i), "2026-01-02T10:00:00Z"));
        push(0, Map.of("accounts", rows), 413);
        push(0, Map.of("accounts", rows.subList(0,100)), 200);
        push(0, Map.of("accounts", rows.subList(100,101)), 200);

        String path = "/sync/page?revision=0";
        var first = call("GET", path, null, access, 200);
        var section = first.get("nextSection").asInt();
        var continuation = path + "&snapshot=" + first.get("revision").asLong()
                + "&section=" + section + "&after=" + first.get("nextAfter").asString();
        assertEquals(100, first.get("tables").get("accounts").size());
        var second = call("GET", continuation, null, access, 200);
        assertEquals("wallet-100", second.get("tables").get("accounts").get(0).get("id").asString());
        push(0, Map.of("accounts", List.of(wallet("new-account", "2026-01-02T10:00:00Z"))), 200);
        call("GET", continuation, null, access, 409);
        call("POST", "/sync/push", " ".repeat(4 * 1024 * 1024 + 1), access, 413);
    }

    @Test void deletionWinsAgainstOfflineEditAndClockIsCorrected() throws Exception {
        seedUser();
        String originalTime = "2026-01-02T10:00:00Z";
        var original = wallet("wallet", originalTime);
        push(0, Map.of("accounts", List.of(original)), 200);
        var otherEdit = wallet("wallet", "2026-01-05T10:00:00Z");
        otherEdit.put("name", "Edited before deletion");
        push(0, Map.of("accounts", List.of(otherEdit)), 200);
        var unsyncedFutureEdit = wallet("wallet", "2099-01-05T10:00:00Z");
        var futureEcho = push(0, Map.of("accounts", List.of(unsyncedFutureEdit)), 200);
        assertEquals("Edited before deletion", futureEcho.get("tables").get("accounts").get(0).get("name").asString());
        var deleted = wallet("wallet", "2026-01-03T10:00:00Z");
        deleted.put("deletedAt", "2026-01-03T10:00:00Z");
        var deletion = push(0, Map.of("accounts", List.of(deleted)), 200);
        var stale = wallet("wallet", "2099-01-05T10:00:00Z");
        var ignored = push(0, Map.of("accounts", List.of(stale)), 200);
        assertEquals(deletion.get("revision"), ignored.get("revision"));
        var received = ignored.get("tables").get("accounts").get(0);
        assertFalse(received.get("deletedAt").isNull());
        assertEquals("Edited before deletion", received.get("name").asString());

        stale.put("id", "future-clock");
        var corrected = push(0, Map.of("accounts", List.of(stale)), 200).get("tables").get("accounts").get(0);
        assertTrue(Instant.parse(corrected.get("modifiedAt").asString()).isBefore(Instant.now().plusSeconds(5)));
        var invalid = wallet("negative", originalTime);
        invalid.put("initialBalanceMinor", "-1");
        push(0, Map.of("accounts", List.of(invalid)), 400);
        var transaction = new LinkedHashMap<String,String>();
        transaction.put("id", "wrong-links");
        transaction.put("accountId", "missing");
        transaction.put("categoryId", "missing");
        transaction.put("amountMinor", "100");
        transaction.put("transactionDate", originalTime);
        transaction.put("enteredAt", originalTime);
        transaction.put("modifiedAt", originalTime);
        for (String column : List.of("comment","createdAt","updatedAt","deletedAt")) transaction.put(column,null);
        var good = wallet("same-batch-rolled-back", originalTime);
        push(0, Map.of("accounts", List.of(good), "transactions", List.of(transaction)), 400);
        assertEquals(0, db.queryForObject("SELECT count(*) FROM accounts WHERE user_id=? AND id=?",
                Integer.class, user, good.get("id")));
    }

    @Test void accountDeletionRemovesEmailLinkedRowsAndSessions() throws Exception {
        seedUser();
        db.update("INSERT INTO registration_failures(email) VALUES(?)", email);
        db.update("INSERT INTO password_attempts(email) VALUES(?)", email);
        call("GET", "/healthz", null, null, 200);
        call("DELETE", "/me", null, access, 204);
        assertEquals(0, db.queryForObject("SELECT count(*) FROM registration_failures WHERE email=?", Integer.class,email));
        assertEquals(0, db.queryForObject("SELECT count(*) FROM password_attempts WHERE email=?", Integer.class,email));
        call("POST", "/auth/refresh", Map.of("refreshToken", refresh), null, 401);
    }

    private void seedUser() {
        db.update("INSERT INTO users(id,email,name,password_hash) VALUES(?,?,?,?)", user,email,"Test",
                secrets.hashPassword("original-password1"));
        db.update("""
                INSERT INTO sessions(access_hash,refresh_hash,user_id,access_until,refresh_until)
                VALUES(?,?,?,now()+interval '10 minutes',now()+interval '1 day')
                """, secrets.digest(access), secrets.digest(refresh), user);
    }

    private Map<String,String> wallet(String id, String time) {
        var row = new LinkedHashMap<>(Map.of("id",id,"name","Wallet","iconId","wallet","currency","RUB",
                "initialBalanceMinor","100","modifiedAt",time,"includeInForecast","1"));
        for (String column : List.of("createdAt","updatedAt","deletedAt","legacyEmoji")) row.put(column,null);
        return row;
    }

    private JsonNode push(long revision, Map<String,?> tables, int status) throws Exception {
        return call("POST", "/sync/push", Map.of("revision",revision,"tables",tables), access, status);
    }

    private JsonNode call(String method, String path, Object body, String token, int status) throws Exception {
        String prefix = path.equals("/healthz") ? "" : "/api/v1";
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + prefix + path));
        if (token != null) request.header("Authorization","Bearer " + token);
        if (body != null) request.header("Content-Type","application/json");
        String payload = body instanceof String raw ? raw : json.writeValueAsString(body);
        var publisher = body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(payload);
        var response = http.send(request.method(method,publisher).build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(status, response.statusCode(), method + " " + path);
        return response.body().isEmpty() ? null : json.readTree(response.body());
    }
}
