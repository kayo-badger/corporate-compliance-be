package com.fw.finora.billing;

import com.fw.finora.entity.*;
import com.fw.finora.entity.service.*;
import com.fw.finora.repository.*;
import com.fw.finora.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import static org.assertj.core.api.Assertions.*;

/** Real HTTP, security filters, transactions and PostgreSQL. No existing database is used. */
@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.profiles.active=billing-test", "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop", "spring.jpa.open-in-view=false",
        "spring.rabbitmq.listener.simple.auto-startup=false", "spring.rabbitmq.listener.direct.auto-startup=false",
        "spring.rabbitmq.dynamic=false", "rabbitmq.queues.mail=billing-test-mail",
        "spring.mail.username=billing-test@example.invalid", "spring.mail.host=localhost",
        "media.path=/tmp/bcms-billing-test-media", "media.file.path=/tmp/bcms-billing-test-media",
        "app.cors.origin=http://localhost:3001",
        "app.jwt.secret=YmlsbGluZy1pbnRlZ3JhdGlvbi10ZXN0LWtleS1vbmx5LW5vdC1hLXNlY3JldA==",
        "springdoc.api-docs.enabled=false", "springdoc.swagger-ui.enabled=false"
})
@SuppressWarnings("unchecked")
class BillingApiTest {
    @Container static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");
    @DynamicPropertySource static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }
    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;
    @Autowired CompanyRepository companies;
    @Autowired ClientRepository clients;
    @Autowired ServiceCategoryRepository categories;
    @Autowired ServiceRepository services;
    @Autowired AppUserRepository users;
    @Autowired PasswordEncoder passwords;
    @Autowired JwtService jwt;
    @Autowired ObjectMapper json;
    final HttpClient http = HttpClient.newHttpClient();
    String token;
    String memberToken;
    Company company;
    com.fw.finora.entity.service.Service catalogueService;
    ServiceCategory category;

    @BeforeEach void seed() {
        jdbc.execute("TRUNCATE company_bill_payment, company_bill_line, company_bill, company_discount, company, client, service, service_category, app_user CASCADE");
        Client client = new Client(); client.setFullName("Billing Test Client"); client.setPhone("9800000000");
        client.setStatus(ClientStatus.ACTIVE); clients.save(client);
        company = new Company(); company.setRegisteredName("Acme Billing Test"); company.setOwner(client);
        company.setCompanyType(CompanyType.PRIVATE_LIMITED); company.setPan("123456789"); companies.save(company);
        category = new ServiceCategory(); category.setName("Registration"); categories.save(category);
        catalogueService = new com.fw.finora.entity.service.Service(); catalogueService.setName("Company registration");
        catalogueService.setCategory(category); catalogueService.setStatus(ServiceStatus.ACTIVE);
        catalogueService.setFirmFee(1000); catalogueService.setGovtFee(200); catalogueService.setCurrency("NPR");
        services.save(catalogueService);
        token = user("billing-admin@example.invalid", "9800000001", true);
        memberToken = user("billing-member@example.invalid", "9800000002", false);
    }
    private String user(String email, String phone, boolean admin) {
        AppUser user = new AppUser(); user.setEmail(email); user.setPhoneNumber(phone); user.setFirstName("Billing");
        user.setLastName("Tester"); user.setIsActive(true); user.setIsSuperuserUser(admin); user.setIsFirstLogin(false);
        user.setPassword(passwords.encode("BillingTest123!")); users.save(user);
        Date now = new Date();
        return jwt.generateAccessToken(List.of(), email, now, new Date(now.getTime() + 3_600_000));
    }
    private LocalDate today() { return LocalDate.now(ZoneId.of("Asia/Kathmandu")); }
    private Map<String, Object> input() {
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("requestKey", UUID.randomUUID().toString()); input.put("companyId", company.getId());
        input.put("issueDate", today().toString()); input.put("dueDate", today().plusDays(14).toString());
        input.put("items", List.of(Map.of("serviceId", catalogueService.getId(), "description", "Registration service",
                "quantity", 1, "firmFee", 1000, "govtFee", 200)));
        input.put("extraDiscountType", "PERCENTAGE"); input.put("extraDiscountValue", 0); input.put("taxRate", 0);
        return input;
    }
    private Map<String, Object> payment(String key, Number amount) {
        return Map.of("requestKey", key, "amount", amount, "paidOn", today().toString(), "method", "BANK_TRANSFER", "reference", "QA-123");
    }
    private record Result(int status, Map<String, Object> body) {
        Map<String, Object> data() { return (Map<String, Object>) body.get("data"); }
        long id() { return ((Number) data().get("id")).longValue(); }
    }
    private Result call(String method, String path, Object body) throws Exception { return callAs(token, method, path, body); }
    private Result callAs(String auth, String method, String path, Object body) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/company-bill-app" + path));
        builder.header("Content-Type", "application/json");
        if (auth != null) builder.header("Authorization", "Bearer " + auth);
        builder.method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)));
        var response = http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
        return new Result(response.statusCode(), response.body().isBlank() ? Map.of() : json.readValue(response.body(), Map.class));
    }
    private void amount(Object value, String expected) { assertThat(new BigDecimal(value.toString())).isEqualByComparingTo(expected); }
    private long create(Map<String, Object> request) throws Exception {
        var response = call("POST", "/add", request);
        assertThat(response.status).withFailMessage(response.body.toString()).isEqualTo(200);
        return response.id();
    }

    @Test void issuesListsAndReadsBillsWithSavedAmounts() throws Exception {
        long id = create(input());
        var detail = call("GET", "/get/" + id, null);
        assertThat(detail.data().get("billNumber").toString()).startsWith("BILL-");
        amount(detail.data().get("balance"), "1200");
        var list = call("GET", "/get?companyId=" + company.getId() + "&search=Acme&limit=1", null);
        assertThat(((Number) list.data().get("totalElements")).intValue()).isEqualTo(1);
        assertThat(call("GET", "/get?search=missing", null).data().get("totalElements")).isEqualTo(0);
        jdbc.update("UPDATE service SET firm_fee=9000 WHERE id=?", catalogueService.getId());
        amount(call("GET", "/get/" + id, null).data().get("balance"), "1200");
    }
    @Test void previewsAndCreatesTheSameDiscountedTaxedTotal() throws Exception {
        var discount = Map.of("companyId", company.getId(), "type", "PERCENTAGE", "value", 10,
                "categoryId", category.getId(), "active", true);
        assertThat(call("PUT", "/discounts", discount).status).isEqualTo(200);
        Map<String, Object> request = input(); request.put("extraDiscountValue", 10); request.put("taxRate", 13);
        amount(call("POST", "/preview", request).data().get("total"), "1115.30");
        long id = create(request);
        var detail = call("GET", "/get/" + id, null);
        amount(((Map<?, ?>) detail.data().get("amounts")).get("standingDiscount"), "100");
        call("PUT", "/discounts", Map.of("companyId", company.getId(), "type", "FIXED", "value", 1, "active", false));
        amount(((Map<?, ?>) call("GET", "/get/" + id, null).data().get("amounts")).get("total"), "1115.30");
    }
    @Test void recordsPartialThenFullPaymentsAndRejectsOverpaymentAndVoid() throws Exception {
        long id = create(input());
        var first = call("POST", "/" + id + "/payments", payment(UUID.randomUUID().toString(), 200));
        assertThat(first.data().get("status")).isEqualTo("PARTIALLY_PAID"); amount(first.data().get("balance"), "1000");
        assertThat(call("POST", "/" + id + "/payments", payment(UUID.randomUUID().toString(), 1001)).status).isEqualTo(409);
        assertThat(call("POST", "/" + id + "/void", Map.of("reason", "Duplicate")).status).isEqualTo(409);
        var last = call("POST", "/" + id + "/payments", payment(UUID.randomUUID().toString(), 1000));
        assertThat(last.data().get("status")).isEqualTo("PAID"); amount(last.data().get("balance"), "0");
        assertThat((List<?>) last.data().get("payments")).hasSize(2);
    }
    @Test void duplicateRequestsDoNotCreateDuplicateBillsOrPayments() throws Exception {
        var request = input(); long id = create(request);
        assertThat(create(request)).isEqualTo(id);
        var payment = payment(UUID.randomUUID().toString(), 200);
        call("POST", "/" + id + "/payments", payment);
        var replay = call("POST", "/" + id + "/payments", payment);
        amount(replay.data().get("paidAmount"), "200");
        assertThat((List<?>) replay.data().get("payments")).hasSize(1);
        request.put("taxRate", 13);
        assertThat(call("POST", "/add", request).status).isEqualTo(409);
    }
    @Test void concurrentPaymentsCannotOverpayTheBill() throws Exception {
        long id = create(input());
        try (var executor = Executors.newFixedThreadPool(2)) {
            var gate = new CountDownLatch(1);
            var a = executor.submit(() -> { gate.await(); return call("POST", "/" + id + "/payments", payment(UUID.randomUUID().toString(), 800)).status; });
            var b = executor.submit(() -> { gate.await(); return call("POST", "/" + id + "/payments", payment(UUID.randomUUID().toString(), 800)).status; });
            gate.countDown(); assertThat(List.of(a.get(), b.get())).containsExactlyInAnyOrder(200, 409);
        }
        amount(call("GET", "/get/" + id, null).data().get("paidAmount"), "800");
    }
    @Test void voidedBillsStayInHistoryButAreExcludedFromSummary() throws Exception {
        long id = create(input());
        assertThat(call("POST", "/" + id + "/void", Map.of("reason", "Issued in error")).data().get("status")).isEqualTo("VOID");
        amount(call("GET", "/summary", null).data().get("billed"), "0");
        assertThat(call("POST", "/" + id + "/payments", payment(UUID.randomUUID().toString(), 1)).status).isEqualTo(409);
        assertThat(call("GET", "/get?status=VOID", null).data().get("totalElements")).isEqualTo(1);
    }
    @Test void overdueAndSummaryUseTheOutstandingAmount() throws Exception {
        var request = input(); request.put("issueDate", today().minusDays(10).toString()); request.put("dueDate", today().minusDays(1).toString());
        long id = create(request);
        call("POST", "/" + id + "/payments", payment(UUID.randomUUID().toString(), 200));
        assertThat(call("GET", "/get/" + id, null).data().get("status")).isEqualTo("OVERDUE");
        assertThat(call("GET", "/get?status=OVERDUE", null).data().get("totalElements")).isEqualTo(1);
        var totals = call("GET", "/summary", null).data();
        amount(totals.get("outstanding"), "1000"); amount(totals.get("overdueAmount"), "1000"); amount(totals.get("collected"), "200");
    }
    @Test void invalidInputsAreRejectedWithoutCreatingBills() throws Exception {
        var input = input(); input.put("extraDiscountValue", 101);
        assertThat(call("POST", "/add", input).status).isEqualTo(400);
        input = input(); input.put("items", List.of());
        assertThat(call("POST", "/add", input).status).isEqualTo(400);
        input = input(); input.put("dueDate", today().minusDays(1).toString());
        assertThat(call("POST", "/add", input).status).isEqualTo(400);
        input = input(); input.put("items", List.of(Map.of("description", "Invalid cents", "quantity", 1, "firmFee", 1.001, "govtFee", 0)));
        assertThat(call("POST", "/add", input).status).isEqualTo(400);
        assertThat(call("GET", "/get?limit=1000", null).status).isEqualTo(400);
        assertThat(call("GET", "/get?fromDate=2026-12-31&toDate=2026-01-01", null).status).isEqualTo(400);
        assertThat(call("GET", "/get", null).data().get("totalElements")).isEqualTo(0);
    }
    @Test void billingPermissionsAreEnforced() throws Exception {
        assertThat(callAs(null, "GET", "/get", null).status).isIn(401, 403);
        assertThat(callAs(memberToken, "GET", "/get", null).status).isEqualTo(403);
        assertThat(callAs(memberToken, "POST", "/add", input()).status).isEqualTo(403);
        assertThat(callAs(memberToken, "PUT", "/discounts", Map.of("companyId", company.getId(), "type", "FIXED", "value", 1, "active", true)).status).isEqualTo(403);
        assertThat(call("GET", "/options/companies?search=Acme", null).status).isEqualTo(200);
        assertThat(call("GET", "/options/services?search=registration", null).status).isEqualTo(200);
    }

    @Test void readOnlyBillingUsersCanReadButCannotWrite() throws Exception {
        grant("view_company_bill", "VIEW");
        long id = create(input());
        assertThat(callAs(memberToken, "GET", "/get", null).status).isEqualTo(200);
        assertThat(callAs(memberToken, "GET", "/summary", null).status).isEqualTo(200);
        assertThat(callAs(memberToken, "GET", "/discounts", null).status).isEqualTo(200);
        assertThat(callAs(memberToken, "POST", "/add", input()).status).isEqualTo(403);
        assertThat(callAs(memberToken, "POST", "/" + id + "/payments", payment(UUID.randomUUID().toString(), 1)).status).isEqualTo(403);
    }

    @Test void discountManagersCanManageRulesWithoutAccessToBills() throws Exception {
        grant("manage_company_discount", "OTHER");
        assertThat(callAs(memberToken, "PUT", "/discounts", Map.of("companyId", company.getId(), "type", "FIXED", "value", 50, "active", true)).status).isEqualTo(200);
        assertThat(callAs(memberToken, "GET", "/options/categories", null).status).isEqualTo(200);
        assertThat(callAs(memberToken, "GET", "/options/companies", null).status).isEqualTo(200);
        assertThat(callAs(memberToken, "GET", "/get", null).status).isEqualTo(403);
    }

    @Test void malformedValuesAndNullItemsReturnValidationErrors() throws Exception {
        var request = input(); request.put("extraDiscountType", "UNSUPPORTED");
        assertThat(call("POST", "/add", request).status).isEqualTo(400);
        request = input(); request.put("items", Collections.singletonList(null));
        assertThat(call("POST", "/add", request).status).isEqualTo(400);
        request = input(); request.put("issueDate", "invalid-date");
        assertThat(call("POST", "/add", request).status).isEqualTo(400);
        request = input(); request.put("issueDate", today().plusDays(1).toString());
        assertThat(call("POST", "/add", request).status).isEqualTo(400);
    }

    @Test void concurrentDuplicateBillSubmissionsCreateOnlyOneBill() throws Exception {
        var request = input();
        try (var executor = Executors.newFixedThreadPool(2)) {
            var gate = new CountDownLatch(1);
            var a = executor.submit(() -> { gate.await(); return create(request); });
            var b = executor.submit(() -> { gate.await(); return create(request); });
            gate.countDown(); assertThat(a.get()).isEqualTo(b.get());
        }
        assertThat(call("GET", "/get", null).data().get("totalElements")).isEqualTo(1);
    }

    private void grant(String code, String type) {
        Long permissionId = jdbc.queryForObject("SELECT nextval('permission_sequence')", Long.class);
        Long roleId = jdbc.queryForObject("SELECT nextval('roles_sequence')", Long.class);
        Long userId = jdbc.queryForObject("SELECT id FROM app_user WHERE email='billing-member@example.invalid'", Long.class);
        jdbc.update("INSERT INTO permission(id,name,code,permission_type) VALUES(?,?,?,?)", permissionId, code, code, type);
        jdbc.update("INSERT INTO roles(id,name,is_active) VALUES(?,?,true)", roleId, "billing-role-" + roleId);
        jdbc.update("INSERT INTO user_role_permissions(roles_id,permissions_id) VALUES(?,?)", roleId, permissionId);
        jdbc.update("INSERT INTO app_user_roles(app_user_id,roles_id) VALUES(?,?)", userId, roleId);
    }
}
