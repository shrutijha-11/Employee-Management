package com.shruti.EmpManage.Mapper;

import com.shruti.EmpManage.Dto.EmployeeHistoryResponse;
import com.shruti.EmpManage.Entity.EmployeeHistory;
import com.shruti.EmpManage.Dto.ChangeFeedRowResponse;

public class EmployeeHistoryMapper {

    private EmployeeHistoryMapper() {
    }

    public static EmployeeHistoryResponse toResponse(EmployeeHistory history) {
        return new EmployeeHistoryResponse(
                history.getId(),
                history.getEmployeeId(),
                history.getFieldName(),
                history.getOldValue(),
                history.getNewValue(),
                history.getChangedAt()
        );
    }
    public static ChangeFeedRowResponse toFeedRow(EmployeeHistory history) {
        return new ChangeFeedRowResponse(
                history.getEmployeeId(),
                history.getFieldName(),
                history.getOldValue(),
                history.getNewValue(),
                history.getChangedAt()
        );
    }
}