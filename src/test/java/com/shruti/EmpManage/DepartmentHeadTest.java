package com.shruti.EmpManage;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DepartmentHeadTest extends ApiTestBase {

    private long engineering;
    private long finance;

    @BeforeEach
    void setUp() throws Exception {
        engineering = createDepartmentReturningId("Engineering", "Kolkata");
        finance = createDepartmentReturningId("Finance", "Mumbai");
    }

    // ---------- setting and clearing a head ----------

    @Test
    void validHeadIsShownAndCanBeCleared() throws Exception {
        long gita = createEmployee("Gita", "g@example.com", "Engineering", "9000000001", "2026-01-15");

        putDepartment(engineering, "Engineering", "Kolkata", gita)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.headId").value((int) gita))
                .andExpect(jsonPath("$.headName").value("Gita"));

        mockMvc.perform(get("/api/departments/" + engineering))
                .andExpect(jsonPath("$.headId").value((int) gita));

        // an empty headId clears the head
        putDepartment(engineering, "Engineering", "Kolkata", null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.headId").isEmpty())
                .andExpect(jsonPath("$.headName").isEmpty());
    }

    @Test
    void departmentWithoutAHeadHasEmptyHeadFields() throws Exception {
        mockMvc.perform(get("/api/departments/" + engineering))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.headId").isEmpty())
                .andExpect(jsonPath("$.headName").isEmpty());
    }

    // ---------- a head from another department ----------

    @Test
    void headFromAnotherDepartmentReturns400AndSavesNothing() throws Exception {
        long farah = createEmployee("Farah", "f@example.com", "Finance", "9000000002", "2026-01-15");

        putDepartment(engineering, "Engineering", "Kolkata", farah)
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/departments/" + engineering))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.headId").isEmpty());
    }

    @Test
    void missingHeadReturns404AndSavesNothing() throws Exception {
        putDepartment(engineering, "Engineering", "Kolkata", 9999L)
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/departments/" + engineering))
                .andExpect(jsonPath("$.headId").isEmpty());
    }

    @Test
    void creatingADepartmentWithAHeadSavesNothing() throws Exception {
        long gita = createEmployee("Gita", "g@example.com", "Engineering", "9000000001", "2026-01-15");

        // a new department has no employees, so an existing employee is not one of its staff
        postDepartment("Legal", "Pune", gita).andExpect(status().isBadRequest());
        postDepartment("Legal", "Pune", 9999L).andExpect(status().isNotFound());

        mockMvc.perform(get("/api/departments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name=='Legal')]").isEmpty());
    }

    // ---------- a head cannot be moved or deleted ----------

    @Test
    void headCannotMoveToAnotherDepartmentAndNothingIsSaved() throws Exception {
        long gita = createEmployee("Gita", "g@example.com", "Engineering", "9000000001", "2026-01-15");
        putDepartment(engineering, "Engineering", "Kolkata", gita).andExpect(status().isOk());

        putEmployee(gita, "Gita", "g@example.com", "9000000001", "Finance", 0)
                .andExpect(status().isConflict());

        mockMvc.perform(get("/api/employees/" + gita))
                .andExpect(jsonPath("$.department").value("Engineering"))
                .andExpect(jsonPath("$.version").value(0));
    }

    @Test
    void employeeCanMoveOnceTheyAreNoLongerTheHead() throws Exception {
        long gita = createEmployee("Gita", "g@example.com", "Engineering", "9000000001", "2026-01-15");
        putDepartment(engineering, "Engineering", "Kolkata", gita).andExpect(status().isOk());
        putDepartment(engineering, "Engineering", "Kolkata", null).andExpect(status().isOk());

        putEmployee(gita, "Gita", "g@example.com", "9000000001", "Finance", 0)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.department").value("Finance"))
                .andExpect(jsonPath("$.version").value(1));
    }

    @Test
    void deletingADepartmentHeadReturns409AndTheEmployeeStays() throws Exception {
        long gita = createEmployee("Gita", "g@example.com", "Engineering", "9000000001", "2026-01-15");
        putDepartment(engineering, "Engineering", "Kolkata", gita).andExpect(status().isOk());

        mockMvc.perform(delete("/api/employees/" + gita))
                .andExpect(status().isConflict());

        mockMvc.perform(get("/api/employees/" + gita))
                .andExpect(status().isOk());
    }

    @Test
    void employeeWhoIsNotAHeadCanStillBeDeleted() throws Exception {
        long gita = createEmployee("Gita", "g@example.com", "Engineering", "9000000001", "2026-01-15");
        long hari = createEmployee("Hari", "h@example.com", "Engineering", "9000000002", "2026-01-15");
        putDepartment(engineering, "Engineering", "Kolkata", gita).andExpect(status().isOk());

        mockMvc.perform(delete("/api/employees/" + hari))
                .andExpect(status().isNoContent());
    }

    @Test
    void departmentWithEmployeesIncludingItsHeadCannotBeDeleted() throws Exception {
        long gita = createEmployee("Gita", "g@example.com", "Engineering", "9000000001", "2026-01-15");
        putDepartment(engineering, "Engineering", "Kolkata", gita).andExpect(status().isOk());

        mockMvc.perform(delete("/api/departments/" + engineering))
                .andExpect(status().isConflict());
    }

    // ---------- helpers ----------

    private ResultActions putDepartment(long id, String name, String location, Long headId) throws Exception {
        return mockMvc.perform(put("/api/departments/" + id)
                .contentType(MediaType.APPLICATION_JSON)
                .content(departmentJson(name, location, headId)));
    }

    private ResultActions postDepartment(String name, String location, Long headId) throws Exception {
        return mockMvc.perform(post("/api/departments")
                .contentType(MediaType.APPLICATION_JSON)
                .content(departmentJson(name, location, headId)));
    }

    private String departmentJson(String name, String location, Long headId) {
        return """
                {"name": "%s", "location": "%s", "headId": %s}
                """.formatted(name, location, headId == null ? "null" : headId);
    }

    private ResultActions putEmployee(long id, String name, String email, String phone,
                                      String department, long version) throws Exception {
        return mockMvc.perform(put("/api/employees/" + id)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"fullName": "%s", "email": "%s", "department": "%s", "salary": 50000,
                         "joiningDate": "2026-01-15", "phoneNumber": "%s", "address": "12 Park Street",
                         "managerId": null, "version": %d}
                        """.formatted(name, email, department, phone, version)));
    }
}
