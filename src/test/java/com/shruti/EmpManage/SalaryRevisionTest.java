package com.shruti.EmpManage;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SalaryRevisionTest extends ApiTestBase {

    private long id;

    @BeforeEach
    void setUp() throws Exception {
        createDepartment("Engineering");
        // createEmployee(...) saves the employee with a salary of 50000 and version 0
        id = createEmployee("Asha Rao", "asha@example.com", "Engineering", "9876543210", "2026-01-15");
    }

    // ---------- a salary change ----------

    @Test
    void salaryChangeUpdatesOnlyTheSalaryAndWritesOneHistoryRow() throws Exception {
        String before = getEmployeeJson(id);
        Thread.sleep(5);   // so the new updated time is clearly later

        revise(id, salaryBody("60000", 0)).andExpect(status().isOk());

        String after = getEmployeeJson(id);
        assertEquals(60000.0, salaryOf(after), 0.001);
        assertEquals(1, versionOf(after));
        String updatedBefore = JsonPath.read(before, "$.updatedAt");
        String updatedAfter = JsonPath.read(after, "$.updatedAt");
        assertTrue(updatedAfter.compareTo(updatedBefore) > 0, "updatedAt should be later");

        // every other field is untouched
        for (String field : List.of("fullName", "email", "department", "joiningDate", "status",
                "phoneNumber", "address", "createdAt")) {
            assertEquals((Object) JsonPath.read(before, "$." + field),
                    JsonPath.read(after, "$." + field), field + " should not change");
        }

        // exactly one history row, for salary, in the same text format as a normal update
        List<?> rows = salaryRows(id);
        assertEquals(1, rows.size());
        assertEquals("50000.00", JsonPath.read(rows.get(0), "$.oldValue"));
        assertEquals("60000.00", JsonPath.read(rows.get(0), "$.newValue"));
    }

    @Test
    void salaryOfZeroIsAllowed() throws Exception {
        revise(id, salaryBody("0", 0)).andExpect(status().isOk());
        assertEquals(0.0, salaryOf(getEmployeeJson(id)), 0.001);
    }

    // ---------- an unchanged salary ----------

    @ParameterizedTest
    @ValueSource(strings = {"50000", "50000.00"})
    void unchangedSalaryReturns200AndChangesNothing(String sameSalary) throws Exception {
        String before = getEmployeeJson(id);
        Thread.sleep(5);

        revise(id, salaryBody(sameSalary, 0)).andExpect(status().isOk());

        String after = getEmployeeJson(id);
        assertEquals(0, versionOf(after));
        assertEquals((Object) JsonPath.read(before, "$.updatedAt"), JsonPath.read(after, "$.updatedAt"));
        assertEquals(0, salaryRows(id).size());
    }

    // ---------- a wrong version ----------

    @Test
    void staleVersionReturns409AndChangesNothing() throws Exception {
        revise(id, salaryBody("60000", 0)).andExpect(status().isOk());   // the employee is now at version 1

        // version 0 is now out of date
        revise(id, salaryBody("70000", 0)).andExpect(status().isConflict());

        String after = getEmployeeJson(id);
        assertEquals(60000.0, salaryOf(after), 0.001);
        assertEquals(1, versionOf(after));
        assertEquals(1, salaryRows(id).size());
    }

    @Test
    void wrongVersionIsRejectedEvenWhenTheSalaryIsTheSame() throws Exception {
        revise(id, salaryBody("50000", 5)).andExpect(status().isConflict());
        assertEquals(0, versionOf(getEmployeeJson(id)));
    }

    // ---------- invalid requests ----------

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"salary\": -1, \"version\": 0}",
            "{\"salary\": 70000}",
            "{\"version\": 0}",
            "{}",
            "{\"salary\": \"abc\", \"version\": 0}"})
    void invalidBodyReturns400AndChangesNothing(String body) throws Exception {
        revise(id, body).andExpect(status().isBadRequest());

        String after = getEmployeeJson(id);
        assertEquals(50000.0, salaryOf(after), 0.001);
        assertEquals(0, versionOf(after));
        assertEquals(0, salaryRows(id).size());
    }

    @Test
    void missingEmployeeReturns404() throws Exception {
        revise(9999, salaryBody("70000", 0)).andExpect(status().isNotFound());
    }

    // ---------- helpers ----------

    private ResultActions revise(long employeeId, String body) throws Exception {
        return mockMvc.perform(patch("/api/employees/" + employeeId + "/salary")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private String salaryBody(String salary, long version) {
        return "{\"salary\": " + salary + ", \"version\": " + version + "}";
    }

    private double salaryOf(String employeeJson) {
        return ((Number) JsonPath.read(employeeJson, "$.salary")).doubleValue();
    }

    private int versionOf(String employeeJson) {
        return ((Number) JsonPath.read(employeeJson, "$.version")).intValue();
    }

    // the history rows whose field is "salary"
    private List<?> salaryRows(long employeeId) throws Exception {
        String body = mockMvc.perform(get("/api/employees/" + employeeId + "/history"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$[?(@.fieldName=='salary')]");
    }
}
