package com.diluxue.diplus.boot.module.business.attendance.domain.dto;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.module.support.audit.security.*;
import com.diluxue.diplus.boot.module.business.attendance.constant.*;
import com.diluxue.diplus.boot.module.business.attendance.domain.entity.AttendanceRecordEntity;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import java.util.Map;
import lombok.Data;
import lombok.EqualsAndHashCode;
import java.time.LocalDate;

/** 考勤与人事受控分页。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "attendanceRecord", value = {"kind", "day", "weekMask", "startMinute", "endMinute", "present", "position", "headcount", "amount", "remark", "number", "status", "createTime", "updateTime"})
public class AttendanceRecordQueryDTO extends ExtensionQuery {
    /** 业务类型，{@link RecordKind}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private RecordKind kind;
    /** 员工。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long employeeId;
    /** 考勤日期。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDate day;
    /** 单号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String number;
    /** 审批状态，{@link RecordStatus}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private RecordStatus status;

    /** 固定可筛选列 -> 追加创建时间及主键稳定排序，调用方再加权限。 */
    public LambdaQueryWrapper<AttendanceRecordEntity> toWrapper() {
        // 业务条件与表头同时影响计数及当前页。
        var wrapper = Wrappers.lambdaQuery(AttendanceRecordEntity.class)
                .eq(kind != null, AttendanceRecordEntity::getKind, kind)
                .eq(employeeId != null, AttendanceRecordEntity::getEmployeeId, employeeId)
                .eq(status != null, AttendanceRecordEntity::getStatus, status)
                .eq(day != null, AttendanceRecordEntity::getDay, day)
                .like(number != null, AttendanceRecordEntity::getNumber, number);
        // 仅将登记过的列映射到数据库。
        return PageUtil.applyHeaders(this, wrapper, Map.<String, SFunction<AttendanceRecordEntity, ?>>ofEntries(
                Map.entry("kind", AttendanceRecordEntity::getKind),
                Map.entry("day", AttendanceRecordEntity::getDay),
                Map.entry("weekMask", AttendanceRecordEntity::getWeekMask),
                Map.entry("startMinute", AttendanceRecordEntity::getStartMinute),
                Map.entry("endMinute", AttendanceRecordEntity::getEndMinute),
                Map.entry("present", AttendanceRecordEntity::getPresent),
                Map.entry("position", AttendanceRecordEntity::getPosition),
                Map.entry("headcount", AttendanceRecordEntity::getHeadcount),
                Map.entry("amount", AttendanceRecordEntity::getAmount),
                Map.entry("remark", AttendanceRecordEntity::getRemark),
                Map.entry("number", AttendanceRecordEntity::getNumber),
                Map.entry("status", AttendanceRecordEntity::getStatus),
                Map.entry("createTime", AttendanceRecordEntity::getCreateTime),
                Map.entry("updateTime", AttendanceRecordEntity::getUpdateTime)))
                .orderByDesc(AttendanceRecordEntity::getCreateTime, AttendanceRecordEntity::getId);
    }
}
