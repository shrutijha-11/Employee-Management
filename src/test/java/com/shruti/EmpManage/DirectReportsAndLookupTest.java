package com.shruti.EmpManage;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DirectReportsAndLookupTest extends ApiTestBase {

    @BeforeEach
    void setUp() throws Exception {
        createDepartment("Engineering");
    }

    // ---------- direct reports ----------

    @Test
    void directReportsAreOrderedByNameAndIncludeOnlyDirectOnes() throws Exception {
        long boss = createEmployee("Boss", "boss@example.com", "Engineering", "9000000001", "2026-01-15");
        long zara = createEmployeeWithManager("Zara", "zara@example.com", "Engineering", "9000000002", "2026-01-15", boss);
        createEmployeeWithManager("Asha", "asha@example.com", "Engineering", "9000000003", "2026-01-15", boss);
        // Meera reports to Zara, so she is NOT a direct report of Boss
        createEmployeeWithManager("Meera", "meera@example.com", "Engineering", "9000000004", "2026-01-15", zara);

        mockMvc.perform(get("/api/employees/" + boss + "/reports"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].fullName").value("Asha"))
                .andExpect(jsonPath("$[1].fullName").value("Zara"));
    }

    @Test
    void directReportsWithTheSameNameAreOrderedById() throws Exception {
        long boss = createEmployee("Boss", "boss@example.com", "Engineering", "9000000001", "2026-01-15");
        long first = createEmployeeWithManager("Sam", "sam1@example.com", "Engineering", "9000000002", "2026-01-15", boss);
        long second = createEmployeeWithManager("Sam", "sam2@example.com", "Engineering", "9000000003", "2026-01-15", boss);

        mockMvc.perform(get("/api/employees/" + boss + "/reports"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value((int) first))
                .andExpect(jsonPath("$[1].id").value((int) second));
    }

    @Test
    void employeeWithNoReportsGetsAnEmptyListWith200() throws Exception {
        long lonely = createEmployee("Lonely", "lonely@example.com", "Engineering", "9000000001", "2026-01-15");

        mockMvc.perform(get("/api/employees/" + lonely + "/reports"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void directReportsOfMissingEmployeeReturns404() throws Exception {
        mockMvc.perform(get("/api/employees/9999/reports"))
                .andExpect(status().isNotFound());
    }

    // ---------- management cycle ----------

    @Test
    void managerChoiceThatMakesALoopReturns400AndSavesNothing() throws Exception {
        long a = createEmployee("Anil", "a@example.com", "Engineering", "9000000001", "2026-01-15");
        long b = createEmployeeWithManager("Bina", "b@example.com", "Engineering", "9000000002", "2026-01-15", a);
        long c = createEmployeeWithManager("Chitra", "c@example.com", "Engineering", "9000000003", "2026-01-15", b);

        // A under C would close the loop A -> C -> B -> A
        mockMvc.perform(put("/api/employees/" + a)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(putBody("Anil", "a@example.com", "9000000001", c, 0)))
                .andExpect(status().isBadRequest());

        // the shorter loop A -> B -> A
        mockMvc.perform(put("/api/employees/" + a)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(putBody("Anil", "a@example.com", "9000000001", b, 0)))
                .andExpect(status().isBadRequest());

        // nothing was saved: no manager, version still 0
        String after = getEmployeeJson(a);
        assertNull(JsonPath.read(after, "$.managerId"));
        assertEquals(0, ((Number) JsonPath.read(after, "$.version")).intValue());
    }

    @Test
    void aLongChainWithoutALoopIsAllowed() throws Exception {
        long a = createEmployee("Anil", "a@example.com", "Engineering", "9000000001", "2026-01-15");
        long b = createEmployeeWithManager("Bina", "b@example.com", "Engineering", "9000000002", "2026-01-15", a);
        long c = createEmployeeWithManager("Chitra", "c@example.com", "Engineering", "9000000003", "2026-01-15", b);
        // asserts 201 inside the helper
        createEmployeeWithManager("Dev", "d@example.com", "Engineering", "9000000004", "2026-01-15", c);
    }

    // ---------- phone lookup ----------

    @Test
    void phoneLookupFindsTheEmployee() throws Exception {
        createEmployee("Asha Rao", "asha@example.com", "Engineering", "9876543210", "2026-01-15");

        mockMvc.perform(get("/api/employees/phone/{phone}", "9876543210"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Asha Rao"))
                .andExpect(jsonPath("$.phoneNumber").value("9876543210"));
    }

    @Test
    void phoneLookupWithNoMatchReturns404() throws Exception {
        createEmployee("Asha Rao", "asha@example.com", "Engineering", "9876543210", "2026-01-15");

        mockMvc.perform(get("/api/employees/phone/{phone}", "9123456789"))
                .andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"12345", "12345678901", "98765abcde", "98765 4321"})
    void phoneLookupWithNonTenDigitNumberReturns400(String badPhone) throws Exception {
        mockMvc.perform(get("/api/employees/phone/{phone}", badPhone))
                .andExpect(status().isBadRequest());
    }

    // ---------- helper ----------

    // matches what createEmployee(...) saved, so only the manager differs
    private String putBody(String name, String email, String phone, Long managerId, long version) {
        return """
                {"fullName": "%s", "email": "%s", "department": "Engineering", "salary": 50000,
                 "joiningDate": "2026-01-15", "phoneNumber": "%s", "address": "12 Park Street",
                 "managerId": %s, "version": %d}
                """.formatted(name, email, phone, managerId == null ? "null" : managerId, version);
    }
}
