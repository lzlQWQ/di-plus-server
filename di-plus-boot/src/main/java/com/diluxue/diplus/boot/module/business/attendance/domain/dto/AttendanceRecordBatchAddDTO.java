package com.diluxue.diplus.boot.module.business.attendance.domain.dto;

import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import lombok.Data;

/**
 * 一批不同员工的独立考勤单，由原新增服务逐单授权。
 * @author Codex
 * @since 2026/12/29
 */
@Data
public class AttendanceRecordBatchAddDTO {
    /** 每人一张原单，避免整批提交时人员关联串行。 */
    @Schema(description = "2 至 100 名不同员工的考勤单")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @NotNull
    @Size(min = 2, max = 100)
    private List<@Valid @NotNull AttendanceRecordAddDTO> items;
}
