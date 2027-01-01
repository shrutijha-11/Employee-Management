package com.shruti.EmpManage.Service;

import com.shruti.EmpManage.Dto.DepartmentRequest;
import com.shruti.EmpManage.Dto.DepartmentResponse;
import com.shruti.EmpManage.Entity.Department;
import com.shruti.EmpManage.Exception.DepartmentInUseException;
import com.shruti.EmpManage.Exception.DepartmentNotFoundException;
import com.shruti.EmpManage.Exception.DuplicateDepartmentException;
import com.shruti.EmpManage.Mapper.DepartmentMapper;
import com.shruti.EmpManage.Repository.DepartmentRepo;
import com.shruti.EmpManage.Repository.EmployeeRepo;
import org.springframework.stereotype.Service;
import com.shruti.EmpManage.Entity.Employee;
import com.shruti.EmpManage.Exception.EmployeeNotFoundException;
import com.shruti.EmpManage.Exception.InvalidRequestException;


import java.util.List;

@Service
public class DepartmentService {

    private final DepartmentRepo departmentRepo;
    private final EmployeeRepo employeeRepo;

    public DepartmentService(DepartmentRepo departmentRepo, EmployeeRepo employeeRepo) {
        this.departmentRepo = departmentRepo;
        this.employeeRepo = employeeRepo;
    }

    public DepartmentResponse createDepartment(DepartmentRequest request) {
        String name = request.name().trim();
        if (departmentRepo.existsByNameIgnoreCase(name)) {
            throw new DuplicateDepartmentException(name);
        }
        Employee head = resolveHead(request.headId(), null);
        Department department = DepartmentMapper.toEntity(request);
        department.setHead(head);
        Department saved = departmentRepo.save(department);
        return DepartmentMapper.toResponse(saved);
    }

    public List<DepartmentResponse> getAllDepartments() {
        return departmentRepo.findAll().stream()
                .map(DepartmentMapper::toResponse)
                .toList();
    }

    public DepartmentResponse getDepartmentById(Long id) {
        return DepartmentMapper.toResponse(findDepartmentOrThrow(id));
    }

    public DepartmentResponse updateDepartment(Long id, DepartmentRequest request) {
        Department existing = findDepartmentOrThrow(id);
        String name = request.name().trim();
        if (departmentRepo.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new DuplicateDepartmentException(name);
        }
        Employee head = resolveHead(request.headId(), id);        // <- check this line exists
        DepartmentMapper.updateEntity(existing, request);
        existing.setHead(head);                                    // <- and this one
        return DepartmentMapper.toResponse(departmentRepo.save(existing));
    }

    public void deleteDepartment(Long id) {
        Department existing = findDepartmentOrThrow(id);
        if (employeeRepo.existsByDepartmentId(id)) {
            throw new DepartmentInUseException(id);
        }
        departmentRepo.delete(existing);
    }

    private Department findDepartmentOrThrow(Long id) {
        return departmentRepo.findById(id)
                .orElseThrow(() -> new DepartmentNotFoundException(id));
    }
    // null means "no head". The head must exist (404) and work in this department (400).
    private Employee resolveHead(Long headId, Long departmentId) {
        if (headId == null) {
            return null;
        }
        Employee head = employeeRepo.findById(headId)
                .orElseThrow(() -> new EmployeeNotFoundException(headId));
        if (departmentId == null || !head.getDepartment().getId().equals(departmentId)) {
            throw new InvalidRequestException("Employee " + headId + " does not work in this department");
        }
        return head;
    }
}
