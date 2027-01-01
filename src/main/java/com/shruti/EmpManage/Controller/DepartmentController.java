package com.shruti.EmpManage.Controller;

import com.shruti.EmpManage.Dto.DepartmentRequest;
import com.shruti.EmpManage.Dto.DepartmentResponse;
import com.shruti.EmpManage.Service.DepartmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/departments")
@Tag(name = "Departments", description = "Department management operations")
public class DepartmentController {

    private final DepartmentService departmentService;

    public DepartmentController(DepartmentService departmentService) {
        this.departmentService = departmentService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a department",
            description = "The head is optional and must be an employee of this department. "
                    + "A new department has no employees yet, so a head can normally only be set on update.")
    @ApiResponse(responseCode = "201", description = "Department created")
    @ApiResponse(responseCode = "400", description = "Validation failed, or the head does not work in this department")
    @ApiResponse(responseCode = "404", description = "Head not found")
    @ApiResponse(responseCode = "409", description = "Department name already exists")
    public DepartmentResponse createDepartment(@Valid @RequestBody DepartmentRequest request) {
        return departmentService.createDepartment(request);
    }

    @GetMapping
    @Operation(summary = "List all departments")
    @ApiResponse(responseCode = "200", description = "All departments")
    public ResponseEntity<List<DepartmentResponse>> getAllDepartments() {
        return ResponseEntity.ok(departmentService.getAllDepartments());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a department by ID")
    @ApiResponse(responseCode = "200", description = "Department found")
    @ApiResponse(responseCode = "404", description = "Department not found")
    public ResponseEntity<DepartmentResponse> getDepartmentById(@PathVariable Long id) {
        return ResponseEntity.ok(departmentService.getDepartmentById(id));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update a department",
            description = "An empty headId clears the head. The head must be an employee of this department.")
    @ApiResponse(responseCode = "200", description = "Department updated")
    @ApiResponse(responseCode = "400", description = "Validation failed, or the head does not work in this department")
    @ApiResponse(responseCode = "404", description = "Department or head not found")
    @ApiResponse(responseCode = "409", description = "Department name already exists")
    public ResponseEntity<DepartmentResponse> updateDepartment(@PathVariable Long id,
                                                               @Valid @RequestBody DepartmentRequest request) {
        return ResponseEntity.ok(departmentService.updateDepartment(id, request));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a department",
            description = "Fails with 409 if employees still belong to the department, including its head")
    @ApiResponse(responseCode = "204", description = "Department deleted")
    @ApiResponse(responseCode = "404", description = "Department not found")
    @ApiResponse(responseCode = "409", description = "Department still has employees")
    public void deleteDepartment(@PathVariable Long id) {
        departmentService.deleteDepartment(id);
    }
}
