package com.shruti.EmpManage.Dto;

public record DepartmentResponse(
        Long id,
        String name,
        String location,
        Long headId,
        String headName
) {
}
