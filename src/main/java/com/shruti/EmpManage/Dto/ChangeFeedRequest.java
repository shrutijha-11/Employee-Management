package com.shruti.EmpManage.Dto;

public record ChangeFeedRequest(
        int page,
        int size,
        String field
) {
}
