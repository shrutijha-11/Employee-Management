package com.shruti.EmpManage;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ChangeFeedTest extends ApiTestBase {

    private long asha;
    private long ravi;

    @BeforeEach
    void setUp() throws Exception {
        createDepartment("Engineering");
        asha = createEmployee("Asha", "asha@example.com", "Engineering", "9000000001", "2026-01-15");
        ravi = createEmployee("Ravi", "ravi@example.com", "Engineering", "9000000002", "2026-01-15");
    }

    // ---------- invalid requests ----------

    @ParameterizedTest
    @ValueSource(strings = {"password", "Salary", "status ", ""})
    void unknownFieldReturns400(String field) throws Exception {
        mockMvc.perform(get("/api/employees/history").param("field", field))
                .andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @CsvSource({"-1,10", "0,0", "0,-5", "0,101"})
    void negativePageOrSizeOutsideOneToHundredReturns400(int page, int size) throws Exception {
        mockMvc.perform(get("/api/employees/history")
                        .param("page", String.valueOf(page))
                        .param("size", String.valueOf(size)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void sizeOneAndSizeOneHundredAreAllowed() throws Exception {
        mockMvc.perform(get("/api/employees/history").param("size", "1")).andExpect(status().isOk());
        mockMvc.perform(get("/api/employees/history").param("size", "100")).andExpect(status().isOk());
    }

    @Test
    void everyAllowedFieldNameIsAccepted() throws Exception {
        for (String field : new String[]{"fullName", "email", "department", "salary", "joiningDate",
                "status", "phoneNumber", "address", "managerId"}) {
            mockMvc.perform(get("/api/employees/history").param("field", field))
                    .andExpect(status().isOk());
        }
    }

    // ---------- an empty feed ----------

    @Test
    void feedWithNoRowsIsEmptyWith200() throws Exception {
        mockMvc.perform(get("/api/employees/history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0))
                .andExpect(jsonPath("$.currentPage").value(0))
                .andExpect(jsonPath("$.totalRecords").value(0))
                .andExpect(jsonPath("$.totalPages").value(0));
    }

    // ---------- order, paging and row shape ----------

    @Test
    void feedIsNewestFirstAndPagesWithTotals() throws Exception {
        changeStatus(asha, "INACTIVE");
        changeStatus(ravi, "INACTIVE");
        changeStatus(asha, "ACTIVE");   // three rows, the last one is the newest

        mockMvc.perform(get("/api/employees/history").param("page", "0").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.currentPage").value(0))
                .andExpect(jsonPath("$.pageSize").value(2))
                .andExpect(jsonPath("$.totalRecords").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.content[0].employeeId").value((int) asha))
                .andExpect(jsonPath("$.content[0].newValue").value("ACTIVE"))
                .andExpect(jsonPath("$.content[1].employeeId").value((int) ravi));

        mockMvc.perform(get("/api/employees/history").param("page", "1").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.currentPage").value(1))
                .andExpect(jsonPath("$.content[0].employeeId").value((int) asha))
                .andExpect(jsonPath("$.content[0].newValue").value("INACTIVE"));
    }

    @Test
    void eachRowHasEmployeeIdFieldOldNewAndTime() throws Exception {
        changeStatus(asha, "INACTIVE");

        mockMvc.perform(get("/api/employees/history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].employeeId").value((int) asha))
                .andExpect(jsonPath("$.content[0].fieldName").value("status"))
                .andExpect(jsonPath("$.content[0].oldValue").value("ACTIVE"))
                .andExpect(jsonPath("$.content[0].newValue").value("INACTIVE"))
                .andExpect(jsonPath("$.content[0].changedAt").exists())
                .andExpect(jsonPath("$.content[0].id").doesNotExist());
    }

    @Test
    void pageBeyondTheEndIsEmptyButKeepsTheTotal() throws Exception {
        changeStatus(asha, "INACTIVE");

        mockMvc.perform(get("/api/employees/history").param("page", "50").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0))
                .andExpect(jsonPath("$.totalRecords").value(1));
    }

    // ---------- the field filter ----------

    @Test
    void fieldFilterReturnsOnlyRowsOfThatField() throws Exception {
        patch("/api/employees/" + ravi + "/salary");
        mockMvc.perform(patch("/api/employees/" + ravi + "/salary")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"salary\": 60000, \"version\": 0}"))
                .andExpect(status().isOk());
        changeStatus(asha, "INACTIVE");

        mockMvc.perform(get("/api/employees/history").param("field", "salary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRecords").value(1))
                .andExpect(jsonPath("$.content[0].fieldName").value("salary"))
                .andExpect(jsonPath("$.content[0].employeeId").value((int) ravi));

        mockMvc.perform(get("/api/employees/history").param("field", "status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRecords").value(1))
                .andExpect(jsonPath("$.content[0].fieldName").value("status"));

        mockMvc.perform(get("/api/employees/history"))
                .andExpect(jsonPath("$.totalRecords").value(2));
    }

    @Test
    void validFieldWithNoRowsIsEmptyWith200() throws Exception {
        changeStatus(asha, "INACTIVE");

        mockMvc.perform(get("/api/employees/history").param("field", "managerId"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0))
                .andExpect(jsonPath("$.totalRecords").value(0))
                .andExpect(jsonPath("$.totalPages").value(0));
    }

    // ---------- the tie rule ----------

    @Test
    void rowsWithTheSameTimeListTheLaterRowFirst() throws Exception {
        // one bulk request writes both rows with exactly the same time; Ravi's row is written last
        mockMvc.perform(patch("/api/employees/bulk-status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ids\": [" + asha + "," + ravi + "], \"status\": \"INACTIVE\"}"))
                .andExpect(status().isOk());

        String body = mockMvc.perform(get("/api/employees/history")
                        .param("field", "status").param("size", "2"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        // make sure the test really has a tie
        assertEquals((Object) JsonPath.read(body, "$.content[0].changedAt"),
                JsonPath.read(body, "$.content[1].changedAt"));
        assertEquals(ravi, ((Number) JsonPath.read(body, "$.content[0].employeeId")).longValue());
        assertEquals(asha, ((Number) JsonPath.read(body, "$.content[1].employeeId")).longValue());
    }

    // ---------- helper ----------

    private void changeStatus(long id, String status) throws Exception {
        mockMvc.perform(patch("/api/employees/" + id + "/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\": \"" + status + "\"}"))
                .andExpect(status().isOk());
    }
}
