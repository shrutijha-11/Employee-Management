package com.shruti.EmpManage.Exception;

public class EmployeeIsDepartmentHeadException extends RuntimeException {
    public EmployeeIsDepartmentHeadException(String message) {
        super(message);
    }
}
