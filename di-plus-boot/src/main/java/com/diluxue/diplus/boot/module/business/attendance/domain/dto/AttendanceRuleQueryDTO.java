package com.diluxue.diplus.boot.module.business.attendance.domain.dto;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.module.support.audit.security.*;
import com.diluxue.diplus.boot.module.business.attendance.constant.*;
import com.diluxue.diplus.boot.module.business.attendance.domain.entity.AttendanceRuleEntity;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import java.util.Map;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 考勤规则受控分页。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "attendanceRule", value = {"kind", "name", "startMinute", "endMinute",
        "secondStartMinute", "secondEndMinute", "thirdStartMinute", "thirdEndMinute", "breakMinutes", "tolerance", "paid", "disabledFlag", "remark", "createTime", "updateTime"})
public class AttendanceRuleQueryDTO extends ExtensionQuery {
    /** 规则类型，{@link RuleKind}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private RuleKind kind;
    /** 规则名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String name;

    /** 固定可筛选列 -> 追加创建时间及主键稳定排序，调用方再加权限。 */
    public LambdaQueryWrapper<AttendanceRuleEntity> toWrapper() {
        // 业务条件与表头同时影响计数及当前页。
        var wrapper = Wrappers.lambdaQuery(AttendanceRuleEntity.class)
                .eq(kind != null, AttendanceRuleEntity::getKind, kind)
                .like(name != null, AttendanceRuleEntity::getName, name);
        // 仅将登记过的列映射到数据库。
        return PageUtil.applyHeaders(this, wrapper, Map.<String, SFunction<AttendanceRuleEntity, ?>>ofEntries(
                Map.entry("kind", AttendanceRuleEntity::getKind),
                Map.entry("name", AttendanceRuleEntity::getName),
                Map.entry("startMinute", AttendanceRuleEntity::getStartMinute),
                Map.entry("endMinute", AttendanceRuleEntity::getEndMinute),
                Map.entry("secondStartMinute", AttendanceRuleEntity::getSecondStartMinute),
                Map.entry("secondEndMinute", AttendanceRuleEntity::getSecondEndMinute),
                Map.entry("thirdStartMinute", AttendanceRuleEntity::getThirdStartMinute),
                Map.entry("thirdEndMinute", AttendanceRuleEntity::getThirdEndMinute),
                Map.entry("breakMinutes", AttendanceRuleEntity::getBreakMinutes),
                Map.entry("tolerance", AttendanceRuleEntity::getTolerance),
                Map.entry("paid", AttendanceRuleEntity::getPaid),
                Map.entry("disabledFlag", AttendanceRuleEntity::getDisabledFlag),
                Map.entry("remark", AttendanceRuleEntity::getRemark),
                Map.entry("createTime", AttendanceRuleEntity::getCreateTime),
                Map.entry("updateTime", AttendanceRuleEntity::getUpdateTime)))
                .orderByDesc(AttendanceRuleEntity::getCreateTime, AttendanceRuleEntity::getId);
    }
}
