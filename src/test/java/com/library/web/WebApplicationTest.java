package com.library.web;

import com.library.web.dto.ApiDtos;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.io.File;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = WebApplication.class)
@AutoConfigureMockMvc
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class WebApplicationTest {

    private static final String ADMIN_USER = "testadmin";
    private static final String ADMIN_PASS = "testpass123";

    @DynamicPropertySource
    static void configureTestDb(DynamicPropertyRegistry registry) {
        // Use a unique temp SQLite file per test run
        String tempDb = System.getProperty("java.io.tmpdir") + File.separator
                + "libracore-web-test-" + System.nanoTime() + ".db";
        registry.add("app.database.url", () -> "");
        registry.add("app.database.sqlite-path", () -> tempDb);
        registry.add("app.admin.username", () -> ADMIN_USER);
        registry.add("app.admin.password", () -> ADMIN_PASS);
        registry.add("app.database.migrate-from-sqlite", () -> "");
    }

    @Autowired
    private MockMvc mvc;

    private MockHttpSession adminSession;

    @BeforeEach
    void loginAdmin() throws Exception {
        adminSession = new MockHttpSession();
        mvc.perform(post("/api/auth/login")
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + ADMIN_USER + "\",\"password\":\"" + ADMIN_PASS + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authenticated").value(true));
    }

    @Test
    @Order(1)
    void healthEndpointIsPublicAndReturnsUp() throws Exception {
        mvc.perform(get("/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.engine").value("sqlite"));
    }

    @Test
    @Order(2)
    void unauthenticatedApiRequestReturns401() throws Exception {
        mvc.perform(get("/api/books"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").exists());
    }

    @Test
    @Order(3)
    void authLoginLogoutFlow() throws Exception {
        // Bad credentials
        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"wrong\",\"password\":\"wrong\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value(containsString("Invalid")));

        // Check session status
        mvc.perform(get("/api/auth/me").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authenticated").value(true))
                .andExpect(jsonPath("$.username").value(ADMIN_USER));

        // Logout
        mvc.perform(post("/api/auth/logout").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authenticated").value(false));
    }

    @Test
    @Order(4)
    void bookCrudAndSearch() throws Exception {
        // Create
        String bookJson = """
                {"isbn":"978-0134685991","title":"Effective Java","author":"Joshua Bloch","category":"Java","totalCopies":3}
                """;
        mvc.perform(post("/api/books").session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON).content(bookJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.title").value("Effective Java"))
                .andExpect(jsonPath("$.availableCopies").value(3));

        // List
        mvc.perform(get("/api/books").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        // Search
        mvc.perform(get("/api/books?q=bloch").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].author").value("Joshua Bloch"));

        // Update
        String updateJson = """
                {"isbn":"978-0134685991","title":"Effective Java 3rd Ed","author":"Joshua Bloch","category":"Programming","totalCopies":5}
                """;
        mvc.perform(put("/api/books/1").session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON).content(updateJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Effective Java 3rd Ed"))
                .andExpect(jsonPath("$.totalCopies").value(5));

        // Delete
        mvc.perform(delete("/api/books/1").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(containsString("deleted")));
    }

    @Test
    @Order(5)
    void memberCrudAndSearch() throws Exception {
        String memberJson = """
                {"memberCode":"STU-101","fullName":"Aarav Sharma","email":"aarav@test.edu","phone":"+91-9811100001","membershipType":"STUDENT"}
                """;
        mvc.perform(post("/api/members").session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON).content(memberJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.memberCode").value("STU-101"))
                .andExpect(jsonPath("$.membershipLabel").value("Student"));

        mvc.perform(get("/api/members?q=aarav").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].fullName").value("Aarav Sharma"));

        mvc.perform(delete("/api/members/1").session(adminSession))
                .andExpect(status().isOk());
    }

    @Test
    @Order(6)
    void issueReturnLoanWithFineCalculation() throws Exception {
        // Setup: add a book and member
        mvc.perform(post("/api/books").session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"isbn\":\"978-1111111111\",\"title\":\"Test Book\",\"author\":\"Author\",\"category\":\"CS\",\"totalCopies\":2}"))
                .andExpect(status().isCreated());

        mvc.perform(post("/api/members").session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"memberCode\":\"STU-201\",\"fullName\":\"Priya Verma\",\"email\":\"priya@test.edu\",\"phone\":\"+91-9811100002\",\"membershipType\":\"STUDENT\"}"))
                .andExpect(status().isCreated());

        // Issue: student loan (14 days)
        mvc.perform(post("/api/loans/issue").session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bookId\":1,\"memberId\":1,\"issueDate\":\"2026-10-01\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.dueDate").value("2026-10-15"))
                .andExpect(jsonPath("$.status").value("ISSUED"));

        // Active loans
        mvc.perform(get("/api/loans/active").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        // Return overdue (5 days late → 5 * ₹5 = ₹25)
        mvc.perform(post("/api/loans/1/return").session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"returnDate\":\"2026-10-20\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RETURNED"))
                .andExpect(jsonPath("$.fineAmount").value(25.0));

        // Transaction history
        mvc.perform(get("/api/loans?status=RETURNED").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    @Order(7)
    void dashboardReturnsStatsAndRecentTransactions() throws Exception {
        mvc.perform(get("/api/dashboard").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stats").exists())
                .andExpect(jsonPath("$.databaseEngine").value("sqlite"))
                .andExpect(jsonPath("$.recentTransactions").isArray());
    }

    @Test
    @Order(8)
    void demoDataLoadIsIdempotent() throws Exception {
        mvc.perform(post("/api/demo/load").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.added").isNumber());

        // Second call should add 0
        mvc.perform(post("/api/demo/load").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.added").value(0));
    }

    @Test
    @Order(9)
    void staticIndexHtmlIsServed() throws Exception {
        mvc.perform(get("/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("LibraCore")));
    }
}
