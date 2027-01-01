package com.shruti.EmpManage.Controller;

import com.shruti.EmpManage.Dto.*;
import com.shruti.EmpManage.Service.EmployeeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

/*
 * Layout of every endpoint below:
 *   1. the HTTP verb and path
 *   2. @ResponseStatus, only where the success code is not 200 (create = 201, delete = 204)
 *   3. @Operation (summary and description)
 *   4. @ApiResponse: success code first, then 400, 404 and 409 in that order
 */
@RestController
@RequestMapping("/api/employees")
@Tag(name = "Employees", description = "Employee management operations")
public class EmpCont {

    private final EmployeeService employeeService;

    public EmpCont(EmployeeService employeeService) {
        this.employeeService = employeeService;
    }

    // ---------- create ----------

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create an employee",
            description = "The department is sent by name and must already exist. "
                    + "The manager is optional. New employees are ACTIVE with version 0.")
    @ApiResponse(responseCode = "201", description = "Employee created")
    @ApiResponse(responseCode = "400",
            description = "Validation failed (including a phone number that is not exactly 10 digits), "
                    + "or the department does not exist")
    @ApiResponse(responseCode = "404", description = "Manager not found")
    @ApiResponse(responseCode = "409", description = "Email or phone number already exists")
    public EmployeeResponse createEmployee(@Valid @RequestBody EmployeeRequest request) {
        return employeeService.createEmployee(request);
    }

    // ---------- list ----------

    @GetMapping
    @Operation(summary = "List employees with pagination, sorting and optional status filter",
            description = "sortBy accepts fullName, email, department, salary or joiningDate. "
                    + "direction accepts asc or desc. Page numbers start at 0. "
                    + "status (ACTIVE or INACTIVE) is optional; without it every employee is returned.")
    @ApiResponse(responseCode = "200", description = "Page of employees")
    @ApiResponse(responseCode = "400", description = "Invalid page, size, sortBy, direction or status")
    public ResponseEntity<PageResponse<EmployeeResponse>> getAllEmployees(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "fullName") String sortBy,
            @RequestParam(defaultValue = "asc") String direction,
            @RequestParam(required = false) String status) {
        return ResponseEntity.ok(employeeService.getAllEmployees(page, size, sortBy, direction, status));
    }

    // ---------- read one ----------

    @GetMapping("/{id}")
    @Operation(summary = "Get an employee by ID")
    @ApiResponse(responseCode = "200", description = "Employee found")
    @ApiResponse(responseCode = "404", description = "Employee not found")
    public ResponseEntity<EmployeeResponse> getEmployeeById(@PathVariable Long id) {
        return ResponseEntity.ok(employeeService.getEmployeeById(id));
    }

    @GetMapping("/{id}/reports")
    @Operation(summary = "List an employee's direct reports",
            description = "Only the people who report directly to this employee, by full name A to Z, then by id.")
    @ApiResponse(responseCode = "200", description = "Direct reports (empty list if there are none)")
    @ApiResponse(responseCode = "404", description = "Employee not found")
    public ResponseEntity<List<EmployeeResponse>> getDirectReports(@PathVariable Long id) {
        return ResponseEntity.ok(employeeService.getDirectReports(id));
    }
    @GetMapping("/phone/{phoneNumber}")
    @Operation(summary = "Find an employee by phone number",
            description = "Exact match. The phone number must be exactly 10 digits.")
    @ApiResponse(responseCode = "200", description = "Employee found")
    @ApiResponse(responseCode = "400", description = "Phone number is not exactly 10 digits")
    @ApiResponse(responseCode = "404", description = "No employee has this phone number")
    public ResponseEntity<EmployeeResponse> getEmployeeByPhone(@PathVariable String phoneNumber) {
        return ResponseEntity.ok(employeeService.getEmployeeByPhone(phoneNumber));
    }

    // ---------- update ----------

    @PutMapping("/{id}")
    @Operation(summary = "Update an employee",
            description = "The request must include the employee's current version. "
                    + "If it does not match the saved version, nothing is changed and 409 is returned. "
                    + "An empty managerId clears the manager.")
    @ApiResponse(responseCode = "200", description = "Employee updated; version increased by 1")
    @ApiResponse(responseCode = "400",
            description = "Validation failed (including a phone number that is not exactly 10 digits), "
                    + "version missing, department does not exist, or the employee is set as their own manager"
                    + "or the employee is set as their own manager, or the manager choice would create a management loop"
                    + "or the employee is a department head and the request moves them to another department")
    @ApiResponse(responseCode = "404", description = "Employee or manager not found")
    @ApiResponse(responseCode = "409",
            description = "Version mismatch, or email or phone number belongs to another employee")
    public ResponseEntity<EmployeeResponse> updateEmployee(@PathVariable Long id,
                                                           @Valid @RequestBody EmployeeUpdateRequest request) {
        return ResponseEntity.ok(employeeService.updateEmployee(id, request));
    }

    // ---------- status ----------

    @PatchMapping("/{id}/status")
    @Operation(summary = "Change an employee's status",
            description = "Allowed values: ACTIVE, INACTIVE. Increases the version by 1.")
    @ApiResponse(responseCode = "200", description = "Status changed")
    @ApiResponse(responseCode = "400", description = "Unknown or missing status")
    @ApiResponse(responseCode = "404", description = "Employee not found")
    public ResponseEntity<EmployeeResponse> updateStatus(@PathVariable Long id,
                                                         @Valid @RequestBody StatusUpdateRequest request) {
        return ResponseEntity.ok(employeeService.updateStatus(id, request));
    }

    @PatchMapping("/bulk-status")
    @Operation(summary = "Change the status of several employees at once",
            description = "Sets one status on every listed employee. All-or-nothing: if the request is invalid "
                    + "or any id does not exist, nothing is changed. Employees already in that status are left "
                    + "untouched (same version, no history row). Employees that do change get a new version, "
                    + "a new updated time and one status history row.")
    @ApiResponse(responseCode = "200", description = "Employees in the request, in the order sent")
    @ApiResponse(responseCode = "400", description = "Unknown or missing status, empty id list, or repeated id")
    @ApiResponse(responseCode = "404", description = "At least one id does not exist; nothing was changed")
    public ResponseEntity<List<EmployeeResponse>> bulkUpdateStatus(@Valid @RequestBody BulkStatusRequest request) {
        return ResponseEntity.ok(employeeService.bulkUpdateStatus(request));
    }
    @PatchMapping("/{id}/salary")
    @Operation(summary = "Revise an employee's salary",
            description = "Changes only the salary. The request must include the employee's current version. "
                    + "If the salary is unchanged (50000 and 50000.00 are the same), nothing is changed. "
                    + "Otherwise the version increases by 1 and one salary history row is written.")
    @ApiResponse(responseCode = "200", description = "Employee returned, with the new salary if it changed")
    @ApiResponse(responseCode = "400", description = "Salary or version missing, salary negative or not a number")
    @ApiResponse(responseCode = "404", description = "Employee not found")
    @ApiResponse(responseCode = "409", description = "Version does not match; nothing was changed")
    public ResponseEntity<EmployeeResponse> reviseSalary(@PathVariable Long id,
                                                         @Valid @RequestBody SalaryRevisionRequest request) {
        return ResponseEntity.ok(employeeService.reviseSalary(id, request));
    }

    // ---------- delete ----------

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete an employee",
            description = "Fails with 409 if the employee is still the manager of another employee.")
    @ApiResponse(responseCode = "204", description = "Employee deleted")
    @ApiResponse(responseCode = "404", description = "Employee not found")
    @ApiResponse(responseCode = "409", description = "Employee still manages other employees or is a department head")
    public void deleteEmployee(@PathVariable Long id) {
        employeeService.deleteEmployee(id);
    }

    // ---------- history ----------

    @GetMapping("/{id}/history")
    @Operation(summary = "Get an employee's change history",
            description = "One row per field that changed on an update or status change, newest first")
    @ApiResponse(responseCode = "200", description = "History rows (empty if nothing has changed)")
    @ApiResponse(responseCode = "404", description = "Employee not found")
    public ResponseEntity<List<EmployeeHistoryResponse>> getEmployeeHistory(@PathVariable Long id) {
        return ResponseEntity.ok(employeeService.getEmployeeHistory(id));
    }

    @GetMapping("/{id}/history/paged")
    @Operation(summary = "Get an employee's change history, page by page",
            description = "Newest first. Page numbers start at 0; size is the number of rows per page.")
    @ApiResponse(responseCode = "200", description = "Page of history rows (empty content if there are none)")
    @ApiResponse(responseCode = "400", description = "page is negative or size is below 1")
    @ApiResponse(responseCode = "404", description = "Employee not found")
    public ResponseEntity<PageResponse<EmployeeHistoryResponse>> getEmployeeHistoryPaged(
            @PathVariable Long id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(employeeService.getEmployeeHistoryPage(id, page, size));
    }

    @GetMapping("/history")
    @Operation(summary = "Company change feed",
            description = "Change history for all employees, newest first. When two rows have the same time, "
                    + "the later row comes first. Page numbers start at 0; size is 1 to 100. The optional field "
                    + "filter accepts only: fullName, email, department, salary, joiningDate, status, "
                    + "phoneNumber, address, managerId.")
    @ApiResponse(responseCode = "200", description = "Page of change rows (empty content if there are none)")
    @ApiResponse(responseCode = "400",
            description = "Negative page, size below 1 or above 100, or an unknown field")
    public ResponseEntity<PageResponse<ChangeFeedRowResponse>> getChangeFeed(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String field) {
        return ResponseEntity.ok(employeeService.getChangeFeed(new ChangeFeedRequest(page, size, field)));
    }
    // ---------- searches ----------

    @GetMapping("/department/{department}")
    @Operation(summary = "List employees in a department", description = "Case-insensitive match")
    @ApiResponse(responseCode = "200", description = "Employees in the department (may be empty)")
    public ResponseEntity<List<EmployeeResponse>> getEmployeesByDepartment(@PathVariable String department) {
        return ResponseEntity.ok(employeeService.getEmployeesByDepartment(department));
    }

    @GetMapping("/search")
    @Operation(summary = "Search employees by name",
            description = "Returns employees whose full name contains the text, ignoring case")
    @ApiResponse(responseCode = "200", description = "Matching employees (may be empty)")
    @ApiResponse(responseCode = "400", description = "name is missing or blank")
    public ResponseEntity<List<EmployeeResponse>> searchByName(@RequestParam String name) {
        return ResponseEntity.ok(employeeService.searchByName(name));
    }

    @GetMapping("/salary")
    @Operation(summary = "Filter employees by salary range",
            description = "Both min and max are included in the range")
    @ApiResponse(responseCode = "200", description = "Employees in the range (may be empty)")
    @ApiResponse(responseCode = "400", description = "min or max negative, or min greater than max")
    public ResponseEntity<List<EmployeeResponse>> getBySalaryRange(@RequestParam BigDecimal min,
                                                                   @RequestParam BigDecimal max) {
        return ResponseEntity.ok(employeeService.getEmployeesBySalaryRange(min, max));
    }

    @GetMapping("/filter")
    @Operation(summary = "Combined filter",
            description = "Every filter is optional, and all the ones sent apply together. "
                    + "name is a case-insensitive partial match on the full name; department is a "
                    + "case-insensitive exact match; minSalary/maxSalary and joinedFrom/joinedTo include "
                    + "both limits. Dates use yyyy-MM-dd. Paging and sorting work as in the employee list.")
    @ApiResponse(responseCode = "200", description = "Page of matching employees (may be empty)")
    @ApiResponse(responseCode = "400",
            description = "Negative salary, minSalary greater than maxSalary, joinedFrom after joinedTo, "
                    + "bad date format, or invalid paging/sorting values")
    public ResponseEntity<PageResponse<EmployeeResponse>> filterEmployees(
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String department,
            @RequestParam(required = false) BigDecimal minSalary,
            @RequestParam(required = false) BigDecimal maxSalary,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate joinedFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate joinedTo,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "fullName") String sortBy,
            @RequestParam(defaultValue = "asc") String direction) {
        EmployeeFilterRequest filter = new EmployeeFilterRequest(
                name, department, minSalary, maxSalary, joinedFrom, joinedTo);
        return ResponseEntity.ok(employeeService.filterEmployees(filter, page, size, sortBy, direction));
    }

    // ---------- summary and reports ----------

    @GetMapping("/summary")
    @Operation(summary = "Department summary",
            description = "One row per department with the employee count and average salary")
    @ApiResponse(responseCode = "200", description = "Summary rows")
    public ResponseEntity<List<DepartmentSummaryResponse>> getDepartmentSummary() {
        return ResponseEntity.ok(employeeService.getDepartmentSummary());
    }

    @GetMapping("/dashboard")
    @Operation(summary = "Company dashboard",
            description = "Total, active and inactive employees, the average salary, and the department with "
                    + "the most employees (alphabetical on a tie). With no employees the counts and the "
                    + "average are 0 and topDepartment is null.")
    @ApiResponse(responseCode = "200", description = "Company summary")
    public ResponseEntity<DashboardResponse> getDashboard() {
        return ResponseEntity.ok(employeeService.getDashboard());
    }

    @GetMapping("/joining-report")
    @Operation(summary = "Employees who joined in one month",
            description = "Both year and month are required. Newest joining date first, with the number "
                    + "of employees who joined in that month.")
    @ApiResponse(responseCode = "200",
            description = "Matching employees and the count (empty list and 0 if nobody joined)")
    @ApiResponse(responseCode = "400",
            description = "year or month missing or not a number, month outside 1 to 12, or year out of range")
    public ResponseEntity<JoiningMonthReportResponse> getJoiningMonthReport(
            @Parameter(description = "Year, for example 2026", required = true) @RequestParam(required = false) Integer year,
            @Parameter(description = "Month from 1 to 12", required = true) @RequestParam(required = false) Integer month) {
        return ResponseEntity.ok(employeeService.getJoiningMonthReport(year, month));
    }

    // ---------- CSV export ----------

    @GetMapping("/export")
    @Operation(summary = "Export employees as CSV",
            description = "Downloads a CSV file. department and status are optional and apply together when sent. "
                    + "Columns: id, fullName, email, department, salary, joiningDate, status, createdAt, "
                    + "updatedAt, phoneNumber, address.")
    @ApiResponse(responseCode = "200", description = "CSV file (Content-Type: text/csv)",
            content = @Content(mediaType = "text/csv"))
    @ApiResponse(responseCode = "400", description = "Unknown status")
    public ResponseEntity<byte[]> exportEmployeesCsv(@RequestParam(required = false) String department,
                                                     @RequestParam(required = false) String status) {
        String csv = employeeService.exportEmployeesCsv(department, status);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, "text/csv")
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"employees.csv\"")
                .body(csv.getBytes(StandardCharsets.UTF_8));
    }
}
