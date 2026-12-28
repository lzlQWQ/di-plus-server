package com.diluxue.diplus.boot.module.business.finished.domain.vo;

import com.fasterxml.jackson.annotation.JsonValue;
import java.time.LocalDateTime;
import java.util.Map;

/** 检验单、分页及操作历史。未授权的项目不产生键。 */
public record FinishedInspectionVO(@JsonValue Map<String, Object> fields) {
    /** 审计摘要不返回原始业务内容。 */
    public record History(LocalDateTime occurTime, String operation) {}
}
