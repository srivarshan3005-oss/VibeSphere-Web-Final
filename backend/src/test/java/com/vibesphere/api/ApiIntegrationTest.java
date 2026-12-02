package com.vibesphere.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Real HTTP against the running application and a real PostgreSQL that has every migration applied (no mocks).
 * Covers authentication, refresh-token rotation and reuse detection, anonymous access, cross-user privacy and write
 * protection for Possibility Worlds, Life Branch, Humanity Mind and Mission Earth, input validation, and notification
 * authorization and read state. Opt-in like SchemaValidationTest: needs SCHEMA_VALIDATION=true, DB_URL, DB_USERNAME,
 * DB_PASSWORD and JWT_SECRET (scripts/windows/run-backend-tests.ps1 provides them).
 *
 * Each run uses unique usernames, so it can be repeated against the same database. The registration rate limit is
 * 10 per hour per address; this class registers 3 accounts.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "spring.jpa.hibernate.ddl-auto=validate")
@EnabledIfEnvironmentVariable(named = "SCHEMA_VALIDATION", matches = "true")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class ApiIntegrationTest {

    record Resp(int status, JsonNode json, String raw) {}
    record Acct(String email, String username, String password, String access, String refresh, long id) {}

    @LocalServerPort int port;
    private final HttpClient http = HttpClient.newHttpClient();
    private final ObjectMapper mapper = new ObjectMapper();

    private Acct alice, bob, carol;
    private final String tag = Long.toString(System.nanoTime() % 100_000_000L, 36);

    // ---------- helpers ----------

    Resp call(String method, String path, String token, Object body) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api" + path))
                .header("Content-Type", "application/json");
        if (token != null) b.header("Authorization", "Bearer " + token);
        HttpRequest.BodyPublisher pub = body == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body));
        HttpResponse<String> r = http.send(b.method(method, pub).build(), HttpResponse.BodyHandlers.ofString());
        String raw = r.body() == null ? "" : r.body();
        JsonNode json = null;
        try { json = raw.isBlank() ? null : mapper.readTree(raw); } catch (Exception ignored) { /* not JSON */ }
        return new Resp(r.statusCode(), json, raw);
    }

    Acct register(String name) throws Exception {
        String username = name + tag;
        String email = username + "@example.test";
        String password = "Passw0rd!" + name;
        Resp r = call("POST", "/auth/register", null, Map.of("username", username, "displayName", name, "email", email, "password", password));
        assertEquals(201, r.status(), "register " + name + ": " + r.raw());
        return new Acct(email, username, password, r.json().get("token").asText(), r.json().get("refreshToken").asText(), r.json().get("user").get("id").asLong());
    }

    long idOf(Resp r) {
        assertTrue(r.status() == 201 || r.status() == 200, "expected success but got " + r.status() + ": " + r.raw());
        return r.json().get("id").asLong();
    }

    void assertHidden(Resp r, String secret) {
        assertTrue(r.status() == 404 || r.status() == 403, "expected 404/403 but got " + r.status() + ": " + r.raw());
        assertFalse(r.raw().contains(secret), "response leaked private content");
    }

    void assertRejected(Resp r) {
        assertTrue(r.status() >= 400 && r.status() < 500, "expected a 4xx rejection but got " + r.status() + ": " + r.raw());
    }

    @BeforeAll
    void accounts() throws Exception {
        alice = register("alice");
        bob = register("bob");
        carol = register("carol");
    }

    // ---------- authentication ----------

    @Test @Order(1)
    void anonymousRequestsToEverySystemAreUnauthorized() throws Exception {
        for (String p : new String[] {"/users/me", "/worlds", "/life/journeys", "/hm/spaces", "/earth/missions", "/notifications", "/notifications/unread-count"}) {
            assertEquals(401, call("GET", p, null, null).status(), "anonymous GET " + p);
        }
        assertEquals(401, call("POST", "/worlds", null, Map.of("title", "x")).status());
        assertEquals(401, call("GET", "/users/me", "not-a-real-token", null).status());
    }

    @Test @Order(2)
    void loginChecksThePasswordAndIssuesWorkingTokens() throws Exception {
        assertEquals(401, call("POST", "/auth/login", null, Map.of("email", alice.email(), "password", "wrong-password")).status());
        Resp ok = call("POST", "/auth/login", null, Map.of("email", alice.email(), "password", alice.password()));
        assertEquals(200, ok.status(), ok.raw());
        Resp me = call("GET", "/users/me", ok.json().get("token").asText(), null);
        assertEquals(200, me.status());
        assertEquals(alice.username(), me.json().get("username").asText());
    }

    @Test @Order(3)
    void duplicateEmailAndInvalidRegistrationAreRejected() throws Exception {
        assertEquals(409, call("POST", "/auth/register", null, Map.of("username", "other" + tag, "displayName", "x", "email", alice.email(), "password", "Passw0rd!x")).status());
        assertEquals(400, call("POST", "/auth/register", null, Map.of("username", "a", "displayName", "x", "email", "not-an-email", "password", "short")).status());
    }

    @Test @Order(4)
    void refreshRotatesTokensAndReuseOfAnOldTokenRevokesTheWholeSession() throws Exception {
        Acct c = register("rot");
        Resp first = call("POST", "/auth/refresh", null, Map.of("refreshToken", c.refresh()));
        assertEquals(200, first.status(), first.raw());
        String newRefresh = first.json().get("refreshToken").asText();
        assertNotEquals(c.refresh(), newRefresh);
        assertEquals(200, call("GET", "/users/me", first.json().get("token").asText(), null).status());

        // presenting the already-rotated token looks like theft: rejected, and the family is revoked
        assertEquals(401, call("POST", "/auth/refresh", null, Map.of("refreshToken", c.refresh())).status());
        assertEquals(401, call("POST", "/auth/refresh", null, Map.of("refreshToken", newRefresh)).status(), "family must be revoked after reuse");
    }

    @Test @Order(5)
    void logoutRevokesTheRefreshToken() throws Exception {
        Acct c = register("out");
        assertEquals(200, call("POST", "/auth/logout", null, Map.of("refreshToken", c.refresh())).status());
        assertEquals(401, call("POST", "/auth/refresh", null, Map.of("refreshToken", c.refresh())).status());
        assertEquals(401, call("POST", "/auth/refresh", null, Map.of("refreshToken", "garbage")).status());
    }

    // ---------- Possibility Worlds ----------

    @Test @Order(10)
    void privateWorldIsInvisibleAndReadOnlyProtectedForOtherUsers() throws Exception {
        String title = "Secret world " + tag;
        long id = idOf(call("POST", "/worlds", alice.access(), Map.of("title", title, "description", "d", "visibility", "PRIVATE")));
        assertEquals(200, call("GET", "/worlds/" + id, alice.access(), null).status());
        assertHidden(call("GET", "/worlds/" + id, bob.access(), null), title);
        assertRejected(call("PUT", "/worlds/" + id, bob.access(), Map.of("title", "hijacked")));
        assertRejected(call("DELETE", "/worlds/" + id, bob.access(), null));
        assertRejected(call("POST", "/worlds/" + id + "/scenarios", bob.access(), Map.of("name", "x")));
        assertFalse(call("GET", "/worlds", bob.access(), null).raw().contains(title), "private world leaked into another user's list");
        assertEquals(200, call("GET", "/worlds/" + id, alice.access(), null).status(), "owner's world must be untouched");
    }

    @Test @Order(11)
    void publicWorldIsReadableButNotEditableByOthers() throws Exception {
        long id = idOf(call("POST", "/worlds", alice.access(), Map.of("title", "Open world " + tag, "visibility", "PUBLIC")));
        assertEquals(200, call("GET", "/worlds/" + id, bob.access(), null).status());
        assertRejected(call("PUT", "/worlds/" + id, bob.access(), Map.of("title", "defaced")));
        assertEquals("Open world " + tag, call("GET", "/worlds/" + id, alice.access(), null).json().at("/world/title").asText(), "title must be unchanged");
    }

    @Test @Order(12)
    void worldValidationRejectsBlankTitleAndBadVisibility() throws Exception {
        assertEquals(400, call("POST", "/worlds", alice.access(), Map.of("title", "")).status());
        assertEquals(400, call("POST", "/worlds", alice.access(), Map.of("title", "ok", "visibility", "EVERYONE")).status());
    }

    // ---------- Life Branch ----------

    @Test @Order(20)
    void privateJourneyIsInvisibleToOtherUsersInEveryEndpoint() throws Exception {
        String title = "Private journey " + tag;
        long id = idOf(call("POST", "/life/journeys", alice.access(), Map.of("title", title, "visibility", "PRIVATE")));
        assertEquals(200, call("GET", "/life/journeys/" + id, alice.access(), null).status());
        for (String sub : new String[] {"", "/timeline", "/activity", "/reflections", "/compare?a=1&b=2"}) {
            assertHidden(call("GET", "/life/journeys/" + id + sub, bob.access(), null), title);
        }
        assertRejected(call("PUT", "/life/journeys/" + id, bob.access(), Map.of("title", "hijacked")));
        assertRejected(call("DELETE", "/life/journeys/" + id, bob.access(), null));
        assertRejected(call("POST", "/life/journeys/" + id + "/goals", bob.access(), Map.of("title", "sneaky")));
        assertRejected(call("POST", "/life/journeys/" + id + "/reflections", bob.access(), Map.of("body", "sneaky")));
        assertFalse(call("GET", "/life/journeys", bob.access(), null).raw().contains(title));
        assertFalse(call("GET", "/life/search?q=Private", bob.access(), null).raw().contains(title));
    }

    @Test @Order(21)
    void sharingGivesReadAccessAndViewersCannotWrite() throws Exception {
        String title = "Shared journey " + tag;
        long id = idOf(call("POST", "/life/journeys", alice.access(), Map.of("title", title, "visibility", "SHARED")));
        assertHidden(call("GET", "/life/journeys/" + id, bob.access(), null), title);
        assertEquals(200, call("PUT", "/life/journeys/" + id + "/members/" + bob.username(), alice.access(), Map.of("role", "VIEWER")).status());
        assertEquals(200, call("GET", "/life/journeys/" + id, bob.access(), null).status());
        assertRejected(call("PUT", "/life/journeys/" + id, bob.access(), Map.of("title", "edited by viewer")));
        assertRejected(call("PUT", "/life/journeys/" + id + "/members/" + carol.username(), bob.access(), Map.of("role", "EDITOR")));
        assertHidden(call("GET", "/life/journeys/" + id, carol.access(), null), title);
        assertEquals(204, call("DELETE", "/life/journeys/" + id + "/members/" + bob.id(), alice.access(), null).status());
        assertHidden(call("GET", "/life/journeys/" + id, bob.access(), null), title);
    }

    // ---------- Humanity Mind ----------

    @Test @Order(30)
    void privateSpaceAndItsEntriesAreInvisibleToOtherUsers() throws Exception {
        String title = "Private space " + tag;
        long space = idOf(call("POST", "/hm/spaces", alice.access(), Map.of("title", title, "visibility", "PRIVATE", "topic", "test")));
        long entry = idOf(call("POST", "/hm/spaces/" + space + "/entries", alice.access(), Map.of("kind", "IDEA", "title", "Secret idea " + tag, "body", "confidential")));
        assertHidden(call("GET", "/hm/spaces/" + space, bob.access(), null), title);
        assertHidden(call("GET", "/hm/spaces/" + space + "/entries", bob.access(), null), "Secret idea");
        assertHidden(call("GET", "/hm/entries/" + entry, bob.access(), null), "Secret idea");
        assertHidden(call("GET", "/hm/spaces/" + space + "/summary", bob.access(), null), "Secret idea");
        assertRejected(call("POST", "/hm/spaces/" + space + "/entries", bob.access(), Map.of("kind", "IDEA", "title", "intruder", "body", "x")));
        assertRejected(call("POST", "/hm/entries/" + entry + "/comments", bob.access(), Map.of("body", "intruder")));
        assertRejected(call("PUT", "/hm/entries/" + entry + "/vote", bob.access(), Map.of("value", 1)));
        assertRejected(call("POST", "/hm/entries/" + entry + "/hide", bob.access(), null));
        assertFalse(call("GET", "/hm/spaces", bob.access(), null).raw().contains(title));
        assertFalse(call("GET", "/hm/search?q=Secret", bob.access(), null).raw().contains("Secret idea"));
    }

    @Test @Order(31)
    void publicSpaceIsOpenToSignedInUsers_butModerationAndVotingRulesHold() throws Exception {
        long space = idOf(call("POST", "/hm/spaces", alice.access(), Map.of("title", "Open space " + tag, "visibility", "PUBLIC", "topic", "test")));
        long entry = idOf(call("POST", "/hm/spaces/" + space + "/entries", alice.access(), Map.of("kind", "IDEA", "title", "Open idea", "body", "hello")));

        // documented rule: any signed-in user can read AND contribute in a PUBLIC space
        assertEquals(200, call("GET", "/hm/entries/" + entry, bob.access(), null).status());
        assertEquals(201, call("POST", "/hm/spaces/" + space + "/entries", carol.access(), Map.of("kind", "DISCUSSION", "title", "outsider welcome", "body", "x")).status());

        // the author cannot vote on their own entry
        assertEquals(400, call("PUT", "/hm/entries/" + entry + "/vote", alice.access(), Map.of("value", 1)).status());

        // voting: counted once, and the same value again removes it (documented toggle)
        Resp v1 = call("PUT", "/hm/entries/" + entry + "/vote", bob.access(), Map.of("value", 1));
        assertEquals(200, v1.status(), v1.raw());
        assertEquals(1, v1.json().get("score").asInt());
        assertEquals(1, v1.json().get("myVote").asInt());
        Resp v2 = call("PUT", "/hm/entries/" + entry + "/vote", bob.access(), Map.of("value", 1));
        assertEquals(0, v2.json().get("score").asInt(), "same vote again must remove it, not double count");
        assertEquals(0, v2.json().get("myVote").asInt());
        call("PUT", "/hm/entries/" + entry + "/vote", bob.access(), Map.of("value", 1));
        Resp v3 = call("PUT", "/hm/entries/" + entry + "/vote", carol.access(), Map.of("value", 1));
        assertEquals(2, v3.json().get("score").asInt(), "two different users each count once");
        assertEquals(400, call("PUT", "/hm/entries/" + entry + "/vote", bob.access(), Map.of("value", 5)).status());

        // ordinary users cannot moderate
        assertRejected(call("POST", "/hm/entries/" + entry + "/hide", bob.access(), null));
        assertRejected(call("PUT", "/hm/entries/" + entry + "/decision", bob.access(), Map.of("status", "ACCEPTED")));
        assertEquals(400, call("POST", "/hm/spaces/" + space + "/entries", alice.access(), Map.of("kind", "BOGUS", "title", "t", "body", "b")).status());
    }

    @Test @Order(32)
    void sharedSpaceNeedsMembershipToReadOrContribute() throws Exception {
        String title = "Shared space " + tag;
        long space = idOf(call("POST", "/hm/spaces", alice.access(), Map.of("title", title, "visibility", "SHARED", "topic", "test")));
        long entry = idOf(call("POST", "/hm/spaces/" + space + "/entries", alice.access(), Map.of("kind", "IDEA", "title", "Members only idea", "body", "b")));
        assertHidden(call("GET", "/hm/spaces/" + space, carol.access(), null), title);
        assertHidden(call("GET", "/hm/entries/" + entry, carol.access(), null), "Members only idea");
        assertRejected(call("PUT", "/hm/entries/" + entry + "/vote", carol.access(), Map.of("value", 1)));
        assertRejected(call("POST", "/hm/spaces/" + space + "/entries", carol.access(), Map.of("kind", "IDEA", "title", "intruder", "body", "x")));

        Resp add = call("PUT", "/hm/spaces/" + space + "/members/" + bob.username(), alice.access(), Map.of("role", "MEMBER"));
        assertTrue(add.status() == 200 || add.status() == 201, "add member: " + add.status() + " " + add.raw());
        assertEquals(200, call("GET", "/hm/entries/" + entry, bob.access(), null).status());
        assertEquals(200, call("PUT", "/hm/entries/" + entry + "/vote", bob.access(), Map.of("value", 1)).status());
        assertRejected(call("POST", "/hm/entries/" + entry + "/hide", bob.access(), null)); // members cannot moderate
        assertHidden(call("GET", "/hm/entries/" + entry, carol.access(), null), "Members only idea");
    }

    // ---------- Mission Earth ----------

    @Test @Order(40)
    void privateMissionIsInvisibleAndCannotBeJoinedOrWrittenByOthers() throws Exception {
        String title = "Private mission " + tag;
        long id = idOf(call("POST", "/earth/missions", alice.access(), Map.of("title", title, "visibility", "PRIVATE", "kind", "MISSION")));
        assertHidden(call("GET", "/earth/missions/" + id, bob.access(), null), title);
        for (String sub : new String[] {"/updates", "/evidence", "/impacts", "/members"}) {
            assertHidden(call("GET", "/earth/missions/" + id + sub, bob.access(), null), title);
        }
        assertRejected(call("POST", "/earth/missions/" + id + "/join", bob.access(), null));
        assertRejected(call("POST", "/earth/missions/" + id + "/updates", bob.access(), Map.of("body", "intruder")));
        assertRejected(call("PUT", "/earth/missions/" + id, bob.access(), Map.of("title", "hijacked")));
        assertRejected(call("DELETE", "/earth/missions/" + id, bob.access(), null));
        assertFalse(call("GET", "/earth/missions", bob.access(), null).raw().contains(title));
    }

    // ---------- Notifications ----------

    @Test @Order(50)
    void joiningAPublicMissionNotifiesTheOwnerOnly_andReadStateAndAuthorizationHold() throws Exception {
        long mission = idOf(call("POST", "/earth/missions", alice.access(), Map.of("title", "Notify mission " + tag, "visibility", "PUBLIC", "kind", "MISSION")));
        long aliceBefore = call("GET", "/notifications/unread-count", alice.access(), null).json().get("count").asLong();
        long bobBefore = call("GET", "/notifications/unread-count", bob.access(), null).json().get("count").asLong();

        assertEquals(201, call("POST", "/earth/missions/" + mission + "/join", bob.access(), null).status());

        assertEquals(aliceBefore + 1, call("GET", "/notifications/unread-count", alice.access(), null).json().get("count").asLong());
        assertEquals(bobBefore, call("GET", "/notifications/unread-count", bob.access(), null).json().get("count").asLong(), "actor must not be notified of their own action");
        assertEquals(0, call("GET", "/notifications/unread-count", carol.access(), null).json().get("count").asLong(), "an uninvolved user must get nothing");

        JsonNode list = call("GET", "/notifications", alice.access(), null).json();
        assertTrue(list.isArray() && list.size() >= 1);
        JsonNode first = list.get(0);
        assertEquals("ME_JOINED", first.get("type").asText());
        assertFalse(first.get("read").asBoolean());
        long nid = first.get("id").asLong();
        assertFalse(call("GET", "/notifications", bob.access(), null).raw().contains("\"id\":" + nid + ","), "another user's notification must not be listed");

        // another user cannot mark it read
        call("POST", "/notifications/" + nid + "/read", bob.access(), null);
        assertEquals(aliceBefore + 1, call("GET", "/notifications/unread-count", alice.access(), null).json().get("count").asLong(), "bob must not change alice's read state");

        assertEquals(204, call("POST", "/notifications/" + nid + "/read", alice.access(), null).status());
        assertEquals(aliceBefore, call("GET", "/notifications/unread-count", alice.access(), null).json().get("count").asLong());
        assertEquals(204, call("POST", "/notifications/read-all", alice.access(), null).status());
        assertEquals(0, call("GET", "/notifications/unread-count", alice.access(), null).json().get("count").asLong());
    }

    @Test @Order(51)
    void notificationsDoNotRevealAMissionOnceAccessIsLost() throws Exception {
        String title = "Soon private " + tag;
        long mission = idOf(call("POST", "/earth/missions", alice.access(), Map.of("title", title, "visibility", "PUBLIC", "kind", "MISSION")));
        assertEquals(201, call("POST", "/earth/missions/" + mission + "/join", carol.access(), null).status());
        assertEquals(200, call("PUT", "/earth/missions/" + mission, alice.access(), Map.of("title", title, "visibility", "PRIVATE", "kind", "MISSION")).status());
        assertEquals(204, call("DELETE", "/earth/missions/" + mission + "/members/" + carol.id(), alice.access(), null).status());
        // alice's "carol joined" notification refers to a mission carol can no longer see; carol must learn nothing from alice's list
        assertFalse(call("GET", "/notifications", carol.access(), null).raw().contains(title));
        assertFalse(call("GET", "/notifications", bob.access(), null).raw().contains(title), "a user without access must never see private mission details");
    }

    @Test @Order(52)
    void notificationPaginationAndBadInputNeverCauseServerErrors() throws Exception {
        for (String q : new String[] {"?page=0&size=1", "?page=1&size=1", "?page=999&size=20", "?page=-1&size=20", "?page=0&size=0", "?page=0&size=100000", "?page=abc"}) {
            int s = call("GET", "/notifications" + q, alice.access(), null).status();
            assertTrue(s < 500, "GET /notifications" + q + " returned " + s);
        }
        int s = call("POST", "/notifications/999999999/read", alice.access(), null).status();
        assertTrue(s < 500, "marking a missing notification read returned " + s);
        assertNotNull(call("GET", "/notifications/unread-count", alice.access(), null).json().get("count"));
    }
}
