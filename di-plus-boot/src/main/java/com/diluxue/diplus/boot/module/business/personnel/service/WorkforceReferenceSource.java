package com.diluxue.diplus.boot.module.business.personnel.service;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.attendance.service.AttendanceRecordService;
import com.diluxue.diplus.boot.module.business.attendance.service.AttendanceRuleService;
import com.diluxue.diplus.boot.module.business.performance.service.PerformanceService;
import com.diluxue.diplus.boot.module.business.workpay.service.WorkpayService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 员工、日人力、考勤、绩效及工资主档的动态字段来源。各领域仅返回授权主键，统一由页面设计服务投影。
 *
 * @author DiPlus
 * @since 2026/12/30
 */
@Service
@RequiredArgsConstructor
public class WorkforceReferenceSource implements PageRecords.ReferenceSource {
    /** 每个模块只能使用自身真实的主表标识。 */
    private static final Set<PageModule> MODULES = Set.of(PageModule.personnelEmployee, PageModule.personnelTeam,
            PageModule.personnelCapacity, PageModule.attendanceRecord, PageModule.attendanceRule,
            PageModule.performanceAccount, PageModule.performanceRule, PageModule.workpaySheet);

    private final PersonnelService personnel;
    private final AttendanceRecordService attendance;
    private final AttendanceRuleService attendanceRules;
    private final PerformanceService performance;
    private final WorkpayService workpay;

    /** 仅声明已核验的主档，不包括工票明细、历史日志或按月汇总行。 */
    @Override
    public Set<PageModule> referenceModules() {
        return MODULES;
    }

    /** 复核有效身份与查询权，批量读取可见主键并仅按本次请求顺序返回。 */
    @Override
    @Transactional(readOnly = true)
    public Collection<Long> referenceIds(PageModule module, List<Long> ids) {
        var actor = RequestUtil.getRequestUser();
        if (module == null || !MODULES.contains(module) || actor == null || actor.getUserId() == null
                || ids == null || ids.size() > 100 || ids.stream().anyMatch(id -> id == null || id <= 0)) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION);
        }
        if (!Boolean.TRUE.equals(actor.getAdministratorFlag())) {
            var rights = RequestUtil.getUserPermission();
            if (rights == null || rights.getPermissionList() == null || !rights.getPermissionList().contains(module.queryPermission())) {
                throw new BusinessException(UserErrorCode.NO_PERMISSION);
            }
        }
        // 空集合也进入领域授权，不得把缺少关联权限当作可读取列定义。
        var keys = ids.stream().distinct().toList();
        var visible = switch (module) {
            case personnelEmployee -> personnel.referenceEmployeeIds(keys);
            case personnelTeam -> personnel.referenceTeamIds(keys);
            case personnelCapacity -> personnel.referenceCapacityIds(keys);
            case attendanceRecord -> attendance.referenceIds(keys);
            case attendanceRule -> attendanceRules.referenceIds(keys);
            case performanceAccount -> performance.referenceAccountIds(keys);
            case performanceRule -> performance.referenceRuleIds(keys);
            case workpaySheet -> workpay.referenceIds(keys);
            default -> throw new BusinessException(UserErrorCode.NO_PERMISSION);
        };
        var allowed = new HashSet<>(visible);
        return keys.stream().filter(allowed::contains).toList();
    }
}
