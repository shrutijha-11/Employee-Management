package com.shruti.EmpManage.Exception;

public class EmployeeNotFoundException extends RuntimeException {
    public EmployeeNotFoundException(Long id) {
        super("Employee not found with id: " + id);
    }
    public EmployeeNotFoundException(String phoneNumber) {
        super("Employee not found with phone number: " + phoneNumber);
    }

}
