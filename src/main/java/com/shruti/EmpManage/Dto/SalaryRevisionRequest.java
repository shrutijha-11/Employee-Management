package com.shruti.EmpManage.Dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
public record SalaryRevisionRequest(

        @NotNull(message = "Salary is required")
        @DecimalMin(value = "0.0", message = "Salary cannot be negative")
        @Schema(description = "New salary; cannot be negative", example = "55000")
        BigDecimal salary,

        @NotNull(message = "Version is required")
        @Schema(description = "Current version of the employee, taken from the latest GET", example = "0")
        Long version
) {
}
