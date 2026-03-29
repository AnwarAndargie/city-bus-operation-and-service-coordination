package com.busnexus.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class BackendApiIT {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(20)).build();
    private final String baseUrl = System.getProperty("api.base-url", "http://localhost:8080");

    private String adminToken;
    private String passengerToken;
    private String passengerTwoToken;
    private String dispatcherToken;
    private String dispatcherTwoToken;
    private Long messageId;
    private Long templateId;
    private Long dictionaryId;

    @BeforeAll
    void authenticateUsers() throws Exception {
        waitForHealth();
        adminToken = login("admin01", "password");
        passengerToken = login("passenger01", "password");
        passengerTwoToken = login("passenger02", "password");
        dispatcherToken = login("dispatcher01", "password");
        dispatcherTwoToken = login("dispatcher02", "password");
    }

    @Test
    @Order(1)
    void authenticationEndpointsShouldHandleSuccessAndErrors() throws Exception {
        JsonNode invalidLogin = exchange("POST", "/api/v1/auth/login", null,
                json("username", "admin01", "password", "wrongpass"), 401);
        assertEquals("AUTH_FAILED", invalidLogin.path("errorCode").asText());

        JsonNode disabledLogin = exchange("POST", "/api/v1/auth/login", null,
                json("username", "disabled01", "password", "password"), 403);
        assertEquals("AUTH_FAILED", disabledLogin.path("errorCode").asText());

        exchange("POST", "/api/v1/auth/login", null,
                json("username", "admin01", "password", "short"), 400);
        exchange("GET", "/api/v1/auth/me", null, null, 401);

        JsonNode me = exchange("GET", "/api/v1/auth/me", adminToken, null, 200);
        assertEquals("admin01", me.path("data").path("username").asText());

        String tempToken = login("admin01", "password");
        exchange("POST", "/api/v1/auth/logout", tempToken, null, 200);
        exchange("GET", "/api/v1/auth/me", tempToken, null, 401);
    }

    @Test
    @Order(2)
    void passengerSearchEndpointsShouldReturnResultsAndValidationErrors() throws Exception {
        JsonNode search = exchange("GET", "/api/v1/passenger/search?q=central&page=1&size=20", passengerToken, null, 200);
        assertTrue(search.path("data").path("items").size() >= 1);
        assertTrue(search.path("data").path("items").get(0).has("finalScore"));
        assertEquals(uniqueIds(search.path("data").path("items")).size(), search.path("data").path("items").size());

        JsonNode outOfRangePage = exchange("GET", "/api/v1/passenger/search?q=central&page=999&size=20", passengerToken, null, 200);
        assertEquals(0, outOfRangePage.path("data").path("items").size());

        JsonNode maxBoundaryPage = exchange("GET", "/api/v1/passenger/search?q=central&page=1&size=100", passengerToken, null, 200);
        assertTrue(maxBoundaryPage.path("data").path("items").size() <= 100);

        JsonNode suggestions = exchange("GET", "/api/v1/passenger/search/suggestions?q=central&limit=10", passengerToken, null, 200);
        assertTrue(suggestions.path("data").size() >= 1);

        exchange("GET", "/api/v1/passenger/search", passengerToken, null, 400);
        exchange("GET", "/api/v1/passenger/search/suggestions?q=", passengerToken, null, 400);
        exchange("GET", "/api/v1/passenger/messages", adminToken, null, 403);
    }

    @Test
    @Order(3)
    void notificationPreferencesAndMessageCenterShouldSupportReadAndUpdateFlow() throws Exception {
        JsonNode before = exchange("GET", "/api/v1/passenger/preferences/notifications", passengerToken, null, 200);
        assertEquals(10, before.path("data").path("remindBeforeMinutes").asInt());

        exchange("PUT", "/api/v1/passenger/preferences/notifications", passengerToken,
                json("enabled", true, "dndEnabled", true, "dndStart", "21:30", "dndEnd", "06:45", "remindBeforeMinutes", 12), 200);
        JsonNode after = exchange("GET", "/api/v1/passenger/preferences/notifications", passengerToken, null, 200);
        assertEquals(12, after.path("data").path("remindBeforeMinutes").asInt());

        exchange("PUT", "/api/v1/passenger/preferences/notifications", passengerToken,
                json("enabled", true, "dndEnabled", true, "dndStart", "25:00", "dndEnd", "06:45", "remindBeforeMinutes", 12), 400);
        exchange("PUT", "/api/v1/passenger/preferences/notifications", passengerToken,
                json("enabled", true, "dndEnabled", true, "dndStart", "21:30", "dndEnd", "06:45", "remindBeforeMinutes", -1), 400);

        JsonNode messages = exchange("GET", "/api/v1/passenger/messages?page=1&size=20", passengerToken, null, 200);
        assertTrue(messages.path("data").path("items").size() >= 1);
        messageId = messages.path("data").path("items").get(0).path("id").asLong();

        exchange("PATCH", "/api/v1/passenger/messages/" + messageId + "/read", passengerToken, null, 200);
        JsonNode updated = exchange("GET", "/api/v1/passenger/messages?page=1&size=20", passengerToken, null, 200);
        assertEquals("READ", findById(updated.path("data").path("items"), messageId).path("status").asText());

        exchange("PATCH", "/api/v1/passenger/messages/" + messageId + "/read", passengerTwoToken, null, 403);
    }

    @Test
    @Order(4)
    void reservationEndpointsShouldCreateAndValidateReservations() throws Exception {
        JsonNode before = exchange("GET", "/api/v1/passenger/reservations?page=1&size=20", passengerToken, null, 200);
        long beforeTotal = before.path("data").path("total").asLong();

        String scheduled = OffsetDateTime.now().plusHours(1).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
        JsonNode created = exchange("POST", "/api/v1/passenger/reservations", passengerToken,
                json("stopId", 1, "routeNumber", "12", "scheduledStartTime", scheduled), 200);
        long reservationId = created.path("data").path("id").asLong();

        exchange("POST", "/api/v1/passenger/reservations", passengerToken,
                json("stopId", 1, "routeNumber", "12", "scheduledStartTime", scheduled), 200);

        JsonNode after = exchange("GET", "/api/v1/passenger/reservations?page=1&size=20", passengerToken, null, 200);
        assertEquals(beforeTotal + 2, after.path("data").path("total").asLong());
        assertEquals("RESERVED", findById(after.path("data").path("items"), reservationId).path("status").asText());

        exchange("POST", "/api/v1/passenger/reservations", passengerToken,
                json("stopId", 2, "routeNumber", "12", "scheduledStartTime", scheduled), 400);
    }

    @Test
    @Order(5)
    void adminEndpointsShouldMutateStateAndCreateDispatcherTasks() throws Exception {
        int tasksBefore = listTasks().size();

        JsonNode templatesBefore = exchange("GET", "/api/v1/admin/templates", adminToken, null, 200);
        JsonNode createdTemplate = exchange("POST", "/api/v1/admin/templates", adminToken,
                json("code", "JAVA_API_TEMPLATE", "title", "API Template", "body", "Body", "sensitivityLevel", "LOW", "enabled", true), 200);
        templateId = createdTemplate.path("data").path("id").asLong();
        assertEquals(templatesBefore.path("data").size() + 1,
                exchange("GET", "/api/v1/admin/templates", adminToken, null, 200).path("data").size());

        exchange("PUT", "/api/v1/admin/templates/" + templateId, adminToken,
                json("code", "JAVA_API_TEMPLATE", "title", "API Template Updated", "body", "Updated", "sensitivityLevel", "LOW", "enabled", true), 200);
        assertEquals("API Template Updated",
                findById(exchange("GET", "/api/v1/admin/templates", adminToken, null, 200).path("data"), templateId).path("title").asText());

        JsonNode dictionariesBefore = exchange("GET", "/api/v1/admin/dictionaries", adminToken, null, 200);
        JsonNode createdDictionary = exchange("POST", "/api/v1/admin/dictionaries", adminToken,
                json("dictionaryType", "JAVA_API", "dictionaryKey", "KEY_1", "dictionaryValue", "Value 1", "enabled", true), 200);
        dictionaryId = createdDictionary.path("data").path("id").asLong();
        exchange("PUT", "/api/v1/admin/dictionaries/" + dictionaryId, adminToken,
                json("dictionaryType", "JAVA_API", "dictionaryKey", "KEY_1", "dictionaryValue", "Value 2", "enabled", true), 200);
        assertEquals("Value 2",
                findById(exchange("GET", "/api/v1/admin/dictionaries", adminToken, null, 200).path("data"), dictionaryId).path("dictionaryValue").asText());

        exchange("PUT", "/api/v1/admin/sorting-weights", adminToken,
                json("frequencyPriorityWeight", 0.7, "stopPopularityWeight", 0.3, "versionComment", "Java API weights"), 200);
        assertEquals("Java API weights",
                exchange("GET", "/api/v1/admin/sorting-weights", adminToken, null, 200).path("data").get(0).path("versionComment").asText());
        exchange("PUT", "/api/v1/admin/sorting-weights", adminToken,
                json("frequencyPriorityWeight", -0.1, "stopPopularityWeight", 0.3, "versionComment", "Invalid"), 400);
        exchange("GET", "/api/v1/admin/templates", passengerToken, null, 403);

        assertTrue(listTasks().size() >= tasksBefore + 5);

        exchange("DELETE", "/api/v1/admin/dictionaries/" + dictionaryId, adminToken, null, 200);
        assertEquals(dictionariesBefore.path("data").size(),
                exchange("GET", "/api/v1/admin/dictionaries", adminToken, null, 200).path("data").size());

        exchange("DELETE", "/api/v1/admin/templates/" + templateId, adminToken, null, 200);
    }

    @Test
    @Order(6)
    void dispatcherEndpointsShouldSupportApproveRejectReturnAndBatch() throws Exception {
        Long approveTaskId = createTemplateTask("DISPATCH_APPROVE_TEMPLATE", "Approve task");
        Long rejectTaskId = createDictionaryTask("DISPATCH_REJECT", "KEY_REJECT");
        Long returnTaskId = createSortingTask();
        Long batchTaskA = createDictionaryTask("DISPATCH_BATCH", "KEY_A");
        Long batchTaskB = createDictionaryTask("DISPATCH_BATCH", "KEY_B");

        JsonNode detail = exchange("GET", "/api/v1/dispatcher/tasks/" + approveTaskId, dispatcherToken, null, 200);
        assertEquals("UNDER_REVIEW", detail.path("data").path("workflowStatus").asText());

        exchange("POST", "/api/v1/dispatcher/tasks/" + approveTaskId + "/approve", dispatcherToken, json("comment", "approved"), 200);
        assertEquals("APPROVED", exchange("GET", "/api/v1/dispatcher/tasks/" + approveTaskId, dispatcherToken, null, 200).path("data").path("status").asText());

        exchange("POST", "/api/v1/dispatcher/tasks/" + rejectTaskId + "/reject", dispatcherToken, json("comment", "rejected"), 200);
        assertEquals("REJECTED", exchange("GET", "/api/v1/dispatcher/tasks/" + rejectTaskId, dispatcherToken, null, 200).path("data").path("status").asText());

        exchange("POST", "/api/v1/dispatcher/tasks/" + returnTaskId + "/return", dispatcherToken, json("comment", "needs changes"), 200);
        assertEquals("RETURNED", exchange("GET", "/api/v1/dispatcher/tasks/" + returnTaskId, dispatcherToken, null, 200).path("data").path("status").asText());

        exchange("POST", "/api/v1/dispatcher/tasks/batch", dispatcherToken,
                json("taskIds", List.of(batchTaskA, batchTaskB), "action", "APPROVE", "comment", "batch approved"), 200);
        assertEquals("APPROVED", exchange("GET", "/api/v1/dispatcher/tasks/" + batchTaskA, dispatcherToken, null, 200).path("data").path("status").asText());
        assertEquals("APPROVED", exchange("GET", "/api/v1/dispatcher/tasks/" + batchTaskB, dispatcherToken, null, 200).path("data").path("status").asText());

        exchange("POST", "/api/v1/dispatcher/tasks/999999/approve", dispatcherToken, json("comment", "missing"), 404);
        exchange("GET", "/api/v1/dispatcher/tasks", passengerToken, null, 403);
    }

    @Test
    @Order(7)
    void integrationImportEndpointsShouldCreateJobsAndTasks() throws Exception {
        JsonNode jobsBefore = exchange("GET", "/api/v1/admin/integration/jobs?page=1&size=100", adminToken, null, 200);
        int tasksBefore = listTasks().size();

        JsonNode imported = exchange("POST", "/api/v1/admin/integration/import", adminToken,
                json("sourceType", "JSON", "payload",
                        "{\"records\":[{\"routeNumber\":\"55\",\"routeName\":\"River Loop\",\"stopName\":\"North Gate\",\"address\":\"North Rd\",\"apartmentType\":\"studio\",\"area\":\"58 sqm\",\"price\":\"120 yuan/day\",\"note\":\"abnormal warning\"}]}"), 200);
        assertTrue(imported.path("data").path("abnormalCleaningDetected").asBoolean());
        assertEquals(jobsBefore.path("data").path("total").asLong() + 1,
                exchange("GET", "/api/v1/admin/integration/jobs?page=1&size=100", adminToken, null, 200).path("data").path("total").asLong());
        assertTrue(listTasks().size() >= tasksBefore + 2);

        long jobId = imported.path("data").path("id").asLong();
        JsonNode job = exchange("GET", "/api/v1/admin/integration/jobs/" + jobId, adminToken, null, 200);
        assertEquals("SUCCESS", job.path("data").path("status").asText());

        exchange("POST", "/api/v1/admin/integration/import", adminToken,
                json("sourceType", "JSON"), 400);
    }

    @Test
    @Order(8)
    void jointApprovalShouldRejectDuplicateApproverAndRequireSecondDispatcher() throws Exception {
        Long jointTaskId = createJointApprovalTask();

        exchange("POST", "/api/v1/dispatcher/tasks/" + jointTaskId + "/approve", dispatcherToken,
                json("comment", "first approval"), 200);
        JsonNode afterFirst = exchange("GET", "/api/v1/dispatcher/tasks/" + jointTaskId, dispatcherToken, null, 200);
        assertEquals("UNDER_REVIEW", afterFirst.path("data").path("status").asText());

        JsonNode duplicate = exchange("POST", "/api/v1/dispatcher/tasks/" + jointTaskId + "/approve", dispatcherToken,
                json("comment", "duplicate approval"), 400);
        assertEquals("WORKFLOW_TRANSITION_INVALID", duplicate.path("errorCode").asText());

        exchange("POST", "/api/v1/dispatcher/tasks/" + jointTaskId + "/approve", dispatcherTwoToken,
                json("comment", "second approval"), 200);
        JsonNode finalState = exchange("GET", "/api/v1/dispatcher/tasks/" + jointTaskId, dispatcherTwoToken, null, 200);
        assertEquals("APPROVED", finalState.path("data").path("status").asText());
    }

    @Test
    @Order(9)
    void batchOperationShouldRollbackWhenOneTaskIsMissing() throws Exception {
        Long batchTaskA = createDictionaryTask("BATCH_ROLLBACK", "KEY_ROLLBACK_A");
        Long batchTaskB = createDictionaryTask("BATCH_ROLLBACK", "KEY_ROLLBACK_B");

        exchange("POST", "/api/v1/dispatcher/tasks/batch", dispatcherToken,
                json("taskIds", List.of(batchTaskA, 999999L, batchTaskB), "action", "APPROVE", "comment", "rollback check"), 404);

        JsonNode listing = exchange("GET", "/api/v1/dispatcher/tasks?page=1&size=100", dispatcherToken, null, 200)
                .path("data").path("items");
        assertEquals("PENDING", findById(listing, batchTaskA).path("status").asText());
        assertEquals("PENDING", findById(listing, batchTaskB).path("status").asText());
    }

    @Test
    @Order(10)
    void workflowEndpointsShouldBlockNonOwnerDispatcherFromAssignedInstances() throws Exception {
        Long taskId = createTemplateTask("WF_OWNER_GUARD", "Workflow owner guard");
        JsonNode ownedDetail = exchange("GET", "/api/v1/dispatcher/tasks/" + taskId, dispatcherToken, null, 200);
        long workflowInstanceId = ownedDetail.path("data").path("workflowInstanceId").asLong();
        assertTrue(workflowInstanceId > 0);

        exchange("GET", "/api/v1/dispatcher/workflows/instances/" + workflowInstanceId, dispatcherTwoToken, null, 403);
        exchange("GET", "/api/v1/dispatcher/workflows/instances/" + workflowInstanceId + "/history", dispatcherTwoToken, null, 403);
        exchange("GET", "/api/v1/dispatcher/workflows/instances/" + workflowInstanceId, dispatcherToken, null, 200);
    }

    @Test
    @Order(11)
    void systemDiagnosticsShouldRequireAdminRole() throws Exception {
        exchange("GET", "/api/v1/system/diagnostics", passengerToken, null, 403);
        exchange("GET", "/api/v1/system/diagnostics", adminToken, null, 200);
    }

    private void waitForHealth() throws Exception {
        for (int i = 0; i < 60; i++) {
            try {
                if (exchange("GET", "/actuator/health", null, null, 200).path("status").asText().equals("UP")) {
                    return;
                }
            } catch (AssertionError ignored) {
            }
            Thread.sleep(2000L);
        }
        fail("Backend health endpoint did not become ready");
    }

    private String login(String username, String password) throws Exception {
        return exchange("POST", "/api/v1/auth/login", null,
                json("username", username, "password", password), 200).path("data").path("token").asText();
    }

    private JsonNode exchange(String method, String path, String token, Object body, int expectedStatus) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + path))
                .timeout(Duration.ofSeconds(20))
                .header("Content-Type", "application/json");
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        String payload = body == null ? "" : objectMapper.writeValueAsString(body);
        builder.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(payload));
        HttpResponse<String> response = httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(expectedStatus, response.statusCode(), response.body());
        return response.body().isBlank() ? objectMapper.createObjectNode() : objectMapper.readTree(response.body());
    }

    private JsonNode findById(JsonNode items, long id) {
        for (JsonNode item : items) {
            if (item.path("id").asLong() == id) {
                return item;
            }
        }
        fail("Item with id " + id + " not found");
        return null;
    }

    private List<Long> listTasks() throws Exception {
        JsonNode response = exchange("GET", "/api/v1/dispatcher/tasks?page=1&size=100", dispatcherToken, null, 200);
        List<Long> ids = new ArrayList<>();
        for (JsonNode item : response.path("data").path("items")) {
            ids.add(item.path("id").asLong());
        }
        return ids;
    }

    private Long latestPendingTaskId(List<Long> beforeIds) throws Exception {
        JsonNode response = exchange("GET", "/api/v1/dispatcher/tasks?page=1&size=100", dispatcherToken, null, 200);
        for (JsonNode item : response.path("data").path("items")) {
            long id = item.path("id").asLong();
            if (!beforeIds.contains(id) && "PENDING".equals(item.path("status").asText())) {
                return id;
            }
        }
        fail("No new pending task found");
        return null;
    }

    private Long createTemplateTask(String code, String title) throws Exception {
        List<Long> beforeIds = listTasks();
        exchange("POST", "/api/v1/admin/templates", adminToken,
                json("code", code, "title", title, "body", title, "sensitivityLevel", "LOW", "enabled", true), 200);
        return latestPendingTaskId(beforeIds);
    }

    private Long createDictionaryTask(String type, String key) throws Exception {
        List<Long> beforeIds = listTasks();
        exchange("POST", "/api/v1/admin/dictionaries", adminToken,
                json("dictionaryType", type, "dictionaryKey", key, "dictionaryValue", key, "enabled", true), 200);
        return latestPendingTaskId(beforeIds);
    }

    private Long createSortingTask() throws Exception {
        List<Long> beforeIds = listTasks();
        exchange("PUT", "/api/v1/admin/sorting-weights", adminToken,
                json("frequencyPriorityWeight", 0.65, "stopPopularityWeight", 0.35, "versionComment", "return task"), 200);
        return latestPendingTaskId(beforeIds);
    }

    private Long createJointApprovalTask() throws Exception {
        List<Long> beforeIds = listTasks();
        exchange("POST", "/api/v1/admin/integration/import", adminToken,
                json("sourceType", "JSON", "payload",
                        "{\"records\":[{\"routeNumber\":\"77\",\"routeName\":\"Joint Loop\",\"stopName\":\"Joint Stop\",\"address\":\"Joint Road\",\"area\":\"45 sqm\",\"price\":\"4200 yuan/month\"}]}"), 200);
        return latestPendingTaskId(beforeIds);
    }

    private JsonNode json(Object... keyValues) {
        var node = objectMapper.createObjectNode();
        for (int i = 0; i < keyValues.length; i += 2) {
            node.set(String.valueOf(keyValues[i]), objectMapper.valueToTree(keyValues[i + 1]));
        }
        return node;
    }

    private List<Long> uniqueIds(JsonNode items) {
        List<Long> ids = new ArrayList<>();
        for (JsonNode item : items) {
            long id = item.path("stopId").asLong();
            if (!ids.contains(id)) {
                ids.add(id);
            }
        }
        return ids;
    }
}
