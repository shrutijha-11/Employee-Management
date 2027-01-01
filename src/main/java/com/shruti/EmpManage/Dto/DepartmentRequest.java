package com.shruti.EmpManage.Dto;

import jakarta.validation.constraints.NotBlank;
import io.swagger.v3.oas.annotations.media.Schema;
public record DepartmentRequest(

        @NotBlank(message = "Department name is required")
        String name,

        @NotBlank(message = "Location is required")
        String location,

        @Schema(description = "Id of the department head, who must work in this department. "
                + "Leave empty for no head.", example = "3")
        Long headId
) {
}