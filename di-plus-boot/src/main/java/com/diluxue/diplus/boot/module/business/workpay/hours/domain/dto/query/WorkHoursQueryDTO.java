package com.diluxue.diplus.boot.module.business.workpay.hours.domain.dto.query;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.workpay.hours.constant.WorkHoursStatus;
import com.diluxue.diplus.boot.module.business.workpay.hours.domain.entity.WorkHoursEntity;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import jakarta.validation.constraints.*;
import java.util.Arrays;
import java.util.Map;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.apache.commons.lang3.StringUtils;

/**
 * 计时工单按员工、月份、单号和授权表头筛选。
 * @author Codex
 * @since 2026/12/31
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "workHours", value = {
        "status", "number", "workDate", "quantity", "hours", "price", "amount", "remark", "createTime", "updateTime"})
public class WorkHoursQueryDTO extends ExtensionQuery {

    /** 授权计时工单号关键词。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 50)
    private String keyword;

    /** 按 {@link WorkHoursStatus} 的常量名精确匹配。 */
    @Size(max = 16)
    private String status;

    /** 员工主键，始终与当前可见员工取交集。 */
    @Positive
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long employeeId;

    /** 按计时日期所在自然月查询。 */
    @Pattern(regexp = "[1-9][0-9]{3}-(0[1-9]|1[0-2])")
    private String month;

    /**
     * 收拢固定筛选 -> 按当前字段交集校验 -> 翻译表头及稳定排序。
     * @param scope 已过滤真实人员与来源范围的基础条件
     * @return 供分页、授权选择和整份导出共用的单表条件
     */
    public LambdaQueryWrapper<WorkHoursEntity> toWrapper(LambdaQueryWrapper<WorkHoursEntity> scope) {
        // 任意排序字段不能穿透固定白名单。
        setSortItemList(null);
        var f = FieldAccess.current();
        String term = StringUtils.stripToNull(keyword);
        boolean byAmount = getHeaderSort() != null && "amount".equals(getHeaderSort().getField())
                || getHeaderFilters() != null && getHeaderFilters().stream().anyMatch(h -> "amount".equals(h.getField()));
        // 屏蔽单价或工时时同时禁用金额条件，杜绝从排序或计数倒推。
        if (term != null && !f.canView("workHours", "number")
                || status != null && !f.canView("workHours", "status")
                || employeeId != null && !f.canView("workHours", "employeeId")
                || month != null && !f.canView("workHours", "workDate")
                || byAmount && (!f.canView("workHours", "hours") || !f.canView("workHours", "price"))) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION);
        }
        // 来源名称不参与模糊搜索，避免旁路查询上游信息。
        var q = scope
                .like(term != null, WorkHoursEntity::getNumber, term)
                .eq(employeeId != null, WorkHoursEntity::getEmployeeId, employeeId);
        if (month != null) {
            var selected = java.time.YearMonth.parse(month);
            q.between(WorkHoursEntity::getWorkDate, selected.atDay(1), selected.atEndOfMonth());
        }
        if (status != null) {
            if (Arrays.stream(WorkHoursStatus.values()).noneMatch(k -> k.equalsValue(status))) {
                throw new BusinessException(UserErrorCode.PARAM_ERROR, "请选择有效的计时状态");
            }
            q.eq(WorkHoursEntity::getStatus, status);
        }
        // 显示中文状态与原表同源，固定表头和动态条件均在分页前执行。
        var columns = Map.<String, SFunction<WorkHoursEntity, ?>>of(
                "number", WorkHoursEntity::getNumber, "workDate", WorkHoursEntity::getWorkDate,
                "hours", WorkHoursEntity::getHours, "price", WorkHoursEntity::getPrice,
                "amount", WorkHoursEntity::getAmount, "quantity", WorkHoursEntity::getQuantity,
                "remark", WorkHoursEntity::getRemark, "createTime", WorkHoursEntity::getCreateTime,
                "updateTime", WorkHoursEntity::getUpdateTime);
        return PageUtil.applyHeaders(this, q, columns, Map.of("status",
                "(CASE status WHEN 'DRAFT' THEN '草稿' WHEN 'APPROVED' THEN '已审核' WHEN 'FINANCED' THEN '已财核' WHEN 'VOID' THEN '已作废' END)"))
                .orderByDesc(WorkHoursEntity::getCreateTime, WorkHoursEntity::getId);
    }
}
