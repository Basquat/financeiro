package com.financeiro.casal;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Every SQL statement is a network round trip to the database (100 ms+ when app and DB sit in different
 * regions), so the requests the app fires on open must stay cheap no matter how much data the user has.
 */
@SpringBootTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class QueryBudgetTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired EntityManagerFactory emf;

    @Test
    void appOpenRequestsUseFewQueries() throws Exception {
        String email = "q" + UUID.randomUUID().toString().substring(0, 8) + "@t.app";
        var reg = json.readTree(mvc.perform(post("/api/auth/register").contentType("application/json")
                .content("{\"name\":\"Q\",\"email\":\"" + email + "\",\"password\":\"Teste@1234\"}"))
                .andReturn().getResponse().getContentAsString());
        String auth = "Bearer " + reg.get("token").asText();
        long uid = reg.get("user").get("id").asLong();
        for (int a = 0; a < 5; a++) {
            long acc = json.readTree(mvc.perform(post("/api/accounts").header("Authorization", auth).contentType("application/json")
                    .content("{\"name\":\"C" + a + "\",\"isJoint\":false}")).andReturn().getResponse().getContentAsString()).get("id").asLong();
            for (int t = 0; t < 10; t++) {
                mvc.perform(post("/api/transactions").header("Authorization", auth).contentType("application/json")
                        .content("{\"title\":\"x\",\"amount\":10,\"transactionDate\":\"2026-02-" + (10 + t) + "T10:00:00\",\"type\":\"EXPENSE\","
                                + "\"category\":\"Outros\",\"accountId\":" + acc + "}")).andExpect(status().isOk());
            }
        }

        Statistics stats = emf.unwrap(SessionFactory.class).getStatistics();
        Map<String, Long> counts = new LinkedHashMap<>();
        for (String url : new String[]{"/api/users/me", "/api/accounts", "/api/transactions/user/" + uid,
                "/api/installment-plans/user/" + uid, "/api/shared-goals", "/api/partner"}) {
            stats.clear();
            mvc.perform(get(url).header("Authorization", auth)).andExpect(status().isOk());
            counts.put(url, stats.getPrepareStatementCount());
        }
        System.out.println("QUERY BUDGET " + counts);
        // was 49 (82 with /api/insights) before batch fetching, one-query balances and the single-query auth lookup
        long total = counts.values().stream().mapToLong(Long::longValue).sum();
        assertTrue(total <= 22, "app open fired " + total + " queries: " + counts);
    }
}
