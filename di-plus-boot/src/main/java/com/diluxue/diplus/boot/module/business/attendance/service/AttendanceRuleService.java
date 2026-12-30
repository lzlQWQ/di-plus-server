package com.diluxue.diplus.boot.module.business.attendance.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.domain.entity.DataChangeLogEntity;
import com.diluxue.diplus.base.module.support.datachangelog.service.DataChangeLogService;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.attendance.constant.*;
import com.diluxue.diplus.boot.module.business.attendance.dao.*;
import com.diluxue.diplus.boot.module.business.attendance.domain.dto.*;
import com.diluxue.diplus.boot.module.business.attendance.domain.entity.*;
import com.diluxue.diplus.boot.module.business.attendance.domain.vo.*;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import java.util.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 考勤规则业务规则与事务边界。
 * @author Codex
 * @since 2026/12/29
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AttendanceRuleService extends ServiceImpl<AttendanceRuleDao, AttendanceRuleEntity> {
    /** 统一列表、详情及字段校验的授权资源。 */
    private static final String RESOURCE = "attendanceRule";

    private final PageDesignService design;
    private final FieldAccess fields;
    private final UserService users;
    private final DataChangeLogService logs;

    /** 仅在已核对原单范围和日志查询权的详情读取最近二十次操作摘要。 */
    private List<String> history(Long id) {
        // 不读取操作人、原始快照及任何敏感业务值。
        var grants = RequestUtil.getUserPermission();
        if (!fields.canView(RESOURCE, "history") || !(Boolean.TRUE.equals(RequestUtil.getRequestUser().getAdministratorFlag())
                || grants != null && grants.getPermissionList() != null
                && grants.getPermissionList().contains("support:dataChangeLog:query"))) return null;
        // 按原单类型和稳定主键限定，避免跨模块同号串查。
        var query = Wrappers.lambdaQuery(DataChangeLogEntity.class)
                .select(DataChangeLogEntity::getOccurTime, DataChangeLogEntity::getOperation)
                .eq(DataChangeLogEntity::getBusinessType, DataChangeLogBusinessTypeEnum.ATTENDANCE_RULE_VALUE)
                .eq(DataChangeLogEntity::getTargetDataId, id).eq(DataChangeLogEntity::getDeleted, 0)
                .orderByDesc(DataChangeLogEntity::getOccurTime, DataChangeLogEntity::getId);
        return logs.page(new Page<DataChangeLogEntity>(1, 20, false), query).getRecords().stream()
                .map(change -> change.getOccurTime() + " · " + change.getOperation()).toList();
    }

    /** 对外统一业务错误 -> 敏感值不拼入日志或错误提示。 */
    static void check(boolean valid, String message) {
        if (!valid) {
            // 仅记录固定的规则提示。
            log.error("考勤管理 - 业务校验失败, rule: {}", message);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, message);
        }
    }

    /** 按实际提交字段检查查看及新增填写权 -> 受限字段不允许盲写。 */
    private void checkCreate(String... keys) {
        for (String key : keys) {
            // 输入裁剪后的有效属性仍须具备原字段查看权。
            check(fields.canView(RESOURCE, key) && fields.canEdit(RESOURCE + "Create", key), "缺少新增字段权限");
        }
    }
    private final AttendanceRecordDao records;

    /**
     * 公司共享规则按原详情主键和逻辑删除标记核验，不读取时段或奖扣参数。
     * @param ids 已通过考勤规则查询权的候选主键
     * @return 仍存在的规则主键
     */
    public List<Long> referenceIds(List<Long> ids) {
        if (ids.isEmpty()) return List.of();
        var query = Wrappers.lambdaQuery(AttendanceRuleEntity.class).select(AttendanceRuleEntity::getId)
                .in(AttendanceRuleEntity::getId, ids);
        return baseMapper.selectList(query).stream().map(AttendanceRuleEntity::getId).toList();
    }

    /** 校验筛选字段 -> 附加记录范围并分页 -> 批量投影关联与扩展。 */
    public PageResult<AttendanceRuleVO> queryPage(AttendanceRuleQueryDTO query) {
        // 禁止请求端自由 SQL 排序。
        log.info("考勤规则 - 分页查询, pageNum: {}", query.getPageNum());
        check(query.getPageNum() > 0 && query.getPageSize() > 0, "请指定有效分页");
        query.setSortItemList(null);
        check(query.getKind() == null || fields.canView(RESOURCE, "kind"), "筛选字段不可见");
        check(query.getName() == null || fields.canView(RESOURCE, "name"), "筛选字段不可见");
        // 动态条件在分页与计数之前进入数据库。
        var wrapper = design.restrict(query.toWrapper(), RESOURCE, query.getExtensionFilter());
        // 只在最终范围内执行分页。
        Page<AttendanceRuleEntity> page = super.page(PageUtil.convert2PageQuery(query),
                wrapper);
        return PageUtil.convert2PageResult(page, views(page.getRecords(), false));
    }

    /** 按键复核范围 -> 返回同列表口径的详情。 */
    public AttendanceRuleVO queryDetail(Long id) {
        // 主键不替代数据范围。
        log.info("考勤规则 - 查询详情, id: {}", id);
        var row = super.getById(id);
        check(row != null, "记录不存在或无权查看");
        var detail = views(List.of(row), true).getFirst();
        detail.setHistory(history(id));
        return detail;
    }

    /** 提取明确登记的展示模型 -> 按页填充姓名及动态字段。 */
    private List<AttendanceRuleVO> views(List<AttendanceRuleEntity> rows, boolean detail) {
        // 不复制未登记的内部属性。
        var result = BeanUtil.copyList(rows, AttendanceRuleVO.class);
        users.fillAuditNames(result, RESOURCE, detail);
        design.fill(RESOURCE, result);
        return result;
    }

    /** 校验字段和范围 -> 按版本保存主记录及扩展 -> 审计以原单主键归属。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.ATTENDANCE_RULE_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "新增考勤规则")
    public Long create(AttendanceRuleAddDTO input) {
        // 仅记录执行身份，不记录考勤、工资或申请原文。
        log.info("考勤规则 - 新增, userId: {}", RequestUtil.getRequestUserId());
        if (input.getKind() != null) checkCreate("kind");
        if (input.getName() != null) checkCreate("name");
        if (input.getStartMinute() != null) checkCreate("startMinute");
        if (input.getEndMinute() != null) checkCreate("endMinute");
        if (input.getSecondStartMinute() != null) checkCreate("secondStartMinute");
        if (input.getSecondEndMinute() != null) checkCreate("secondEndMinute");
        if (input.getThirdStartMinute() != null) checkCreate("thirdStartMinute");
        if (input.getThirdEndMinute() != null) checkCreate("thirdEndMinute");
        if (input.getBreakMinutes() != null) checkCreate("breakMinutes");
        if (input.getTolerance() != null) checkCreate("tolerance");
        if (input.getPaid() != null) checkCreate("paid");
        if (input.getDisabledFlag() != null) checkCreate("disabledFlag");
        if (input.getRemark() != null) checkCreate("remark");
        // 从已裁剪的请求生成新记录。
        var row = BeanUtil.copy(input, AttendanceRuleEntity.class);
        row.setVersion(0);
        row.setDisabledFlag(Boolean.TRUE.equals(row.getDisabledFlag()));
        validate(row);
        // 同一事务内校验公司规则、发号并登记动态值。
        design.validateRequired(RESOURCE, row, null);
        RequestUtil.verifyCurrentSession();
        check(super.save(row), "新增失败");
        design.save(RESOURCE, row.getId(), input.getExtensions(), true);
        return row.getId();
    }

    /** 校验字段和范围 -> 按版本保存主记录及扩展 -> 审计以原单主键归属。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.ATTENDANCE_RULE_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "修改考勤规则")
    public Long update(AttendanceRuleUpdateDTO input) {
        // 仅记录执行身份，不记录考勤、工资或申请原文。
        log.info("考勤规则 - 修改, userId: {}", RequestUtil.getRequestUserId());
        // 只合并通过字段授权、确实提交的属性。
        var old = super.baseMapper.lockRule(input.getId());
        check(old != null && old.getVersion().equals(input.getVersion()), "记录已变化，请刷新");
        var original = BeanUtil.copy(old, AttendanceRuleUpdateDTO.class);
        var merged = fields.merge(original, input);
        var row = BeanUtil.copy(merged, AttendanceRuleEntity.class);
        row.setKind(old.getKind());

        // 规则的历史计时和名称不能被后续改写，允许停用和追加备注。
        validate(row);
        if (records.reference(row.getId()) != null) {
            check(Objects.equals(row.getName(), old.getName())
                    && Objects.equals(row.getStartMinute(), old.getStartMinute())
                    && Objects.equals(row.getEndMinute(), old.getEndMinute())
                    && Objects.equals(row.getSecondStartMinute(), old.getSecondStartMinute())
                    && Objects.equals(row.getSecondEndMinute(), old.getSecondEndMinute())
                    && Objects.equals(row.getThirdStartMinute(), old.getThirdStartMinute())
                    && Objects.equals(row.getThirdEndMinute(), old.getThirdEndMinute())
                    && Objects.equals(row.getBreakMinutes(), old.getBreakMinutes())
                    && Objects.equals(row.getTolerance(), old.getTolerance())
                    && Objects.equals(row.getPaid(), old.getPaid()), "已引用的规则只能改停用标记或备注");
        }
        // 仅动态值变化也推进单据版本，任一失败整体回滚。
        design.validateRequired(RESOURCE, row, old);
        RequestUtil.verifyCurrentSession();
        boolean changed = design.save(RESOURCE, row.getId(), input.getExtensions(), false);
        if (original.equals(merged) && !changed) return old.getId();
        // 明确置空已提交的可空字段，不影响未提交属性。
        var patch = new AttendanceRuleEntity();
        patch.setVersion(old.getVersion());
        var update = Wrappers.lambdaUpdate(AttendanceRuleEntity.class).eq(AttendanceRuleEntity::getId, old.getId());
        update.set(!Objects.equals(old.getName(), row.getName()), AttendanceRuleEntity::getName, row.getName());
        update.set(!Objects.equals(old.getStartMinute(), row.getStartMinute()), AttendanceRuleEntity::getStartMinute, row.getStartMinute());
        update.set(!Objects.equals(old.getEndMinute(), row.getEndMinute()), AttendanceRuleEntity::getEndMinute, row.getEndMinute());
        update.set(!Objects.equals(old.getSecondStartMinute(), row.getSecondStartMinute()), AttendanceRuleEntity::getSecondStartMinute, row.getSecondStartMinute());
        update.set(!Objects.equals(old.getSecondEndMinute(), row.getSecondEndMinute()), AttendanceRuleEntity::getSecondEndMinute, row.getSecondEndMinute());
        update.set(!Objects.equals(old.getThirdStartMinute(), row.getThirdStartMinute()), AttendanceRuleEntity::getThirdStartMinute, row.getThirdStartMinute());
        update.set(!Objects.equals(old.getThirdEndMinute(), row.getThirdEndMinute()), AttendanceRuleEntity::getThirdEndMinute, row.getThirdEndMinute());
        update.set(!Objects.equals(old.getBreakMinutes(), row.getBreakMinutes()), AttendanceRuleEntity::getBreakMinutes, row.getBreakMinutes());
        update.set(!Objects.equals(old.getTolerance(), row.getTolerance()), AttendanceRuleEntity::getTolerance, row.getTolerance());
        update.set(!Objects.equals(old.getPaid(), row.getPaid()), AttendanceRuleEntity::getPaid, row.getPaid());
        update.set(!Objects.equals(old.getDisabledFlag(), row.getDisabledFlag()), AttendanceRuleEntity::getDisabledFlag, row.getDisabledFlag());
        update.set(!Objects.equals(old.getRemark(), row.getRemark()), AttendanceRuleEntity::getRemark, row.getRemark());
        check(super.update(patch, update), "记录已变化，请刷新");
        return old.getId();
    }

    /** 校验各类规则的可写组合 -> 排除含义冲突和零工时。 */
    static void validate(AttendanceRuleEntity row) {
        // 名称沿用大小写且保留旧分隔符。
        row.setName(row.getName().strip());
        check(row.getDisabledFlag() != null, "请指定启停状态");
        // 非班次类别不能携带排班时间，第三段必须跟在完整第二段之后。
        check((row.getSecondStartMinute() == null) == (row.getSecondEndMinute() == null)
                && (row.getThirdStartMinute() == null) == (row.getThirdEndMinute() == null),
                "请成对填写各段上下班时间");
        check(row.getThirdStartMinute() == null || row.getSecondStartMinute() != null, "请先填写第二段班次");
        check(row.getSecondStartMinute() == null || row.getKind() == RuleKind.SHIFT, "只有班次允许分段");
        if (row.getKind() == RuleKind.LEAVE) {
            // 假别不承载班次时段。
            check(row.getPaid() != null && row.getStartMinute() == null && row.getEndMinute() == null
                    && row.getBreakMinutes() == null && row.getTolerance() == null, "请明确假别是否带薪，不填班次时间");
            return;
        }
        check(row.getPaid() == null && row.getStartMinute() != null, "请填写开始时间，带薪仅用于假别");
        if (row.getKind() == RuleKind.ROLL_CALL) {
            // 点名计划仅记录每天的点名时间。
            check(row.getEndMinute() == null && row.getBreakMinutes() == null && row.getTolerance() == null,
                    "点名计划仅需开始时间");
            return;
        }
        // 班次跨日时结束分钟从当日零点起继续累计。
        check(row.getEndMinute() != null, "请填写结束时间");
        int duration = row.getEndMinute() - row.getStartMinute();
        check(duration > 0 && duration <= 1440 && duration > Objects.requireNonNullElse(row.getBreakMinutes(), 0)
                && duration > Objects.requireNonNullElse(row.getTolerance(), 0), "班次净时长须大于零且班次跨度不超过一天");
        if (row.getSecondStartMinute() != null) {
            // 段间空档已扣除，不能重复扣减未指定位置的休息时间。
            check(Objects.requireNonNullElse(row.getBreakMinutes(), 0) == 0, "分段班次请用段间空档表示休息时间");
            // 各段分别适用宽限；起止以第一段所在日的零点为基准。
            int tolerance = Objects.requireNonNullElse(row.getTolerance(), 0);
            check(row.getSecondStartMinute() >= row.getEndMinute()
                    && row.getSecondEndMinute() - row.getSecondStartMinute() > tolerance
                    && row.getSecondEndMinute() - row.getStartMinute() <= 1440, "请核对第二段时间、宽限及全天跨度");
            if (row.getThirdStartMinute() != null) {
                // 第三段不能回穿第二段或延伸到下一次起班之后。
                check(row.getThirdStartMinute() >= row.getSecondEndMinute()
                        && row.getThirdEndMinute() - row.getThirdStartMinute() > tolerance
                        && row.getThirdEndMinute() - row.getStartMinute() <= 1440, "请核对第三段时间、宽限及全天跨度");
            }
        }
    }

    /** 复核原权限 -> 保留停用规则在原单上的历史名称。 */
    Map<Long,String> names(List<Long> ids) {
        if (ids.isEmpty() || !readable()) return Map.of();
        RequestUtil.requireOpenRoute("GET /openapi/attendance/rule/{id}");
        // 只查授权名称及内部主键。
        var result = new HashMap<Long,String>();
        super.lambdaQuery().select(AttendanceRuleEntity::getId, AttendanceRuleEntity::getName)
                .in(AttendanceRuleEntity::getId, ids).list().forEach(row -> result.put(row.getId(), row.getName()));
        return result;
    }

    /** 检查查询、类别及名称授权，缺权时不提供关联值。 */
    private boolean readable() {
        // 应用来源额外要求开放接口同源授权。
        var user = RequestUtil.getRequestUser();
        var grants = RequestUtil.getUserPermission();
        return (Boolean.TRUE.equals(user.getAdministratorFlag())
                || grants != null && grants.getPermissionList() != null
                && grants.getPermissionList().contains("attendance:rule:query"))
                && fields.canView(RESOURCE, "kind") && fields.canView(RESOURCE, "name");
    }

    /** 写入前锁定规则 -> 复核类别、停用与查看权。 */
    void verify(Long id, RuleKind kind, boolean active) {
        // 按规则主键重新取值，不接受前端传入计时口径。
        check(readable(), "缺少规则查询或字段权限");
        RequestUtil.requireOpenRoute("GET /openapi/attendance/rule/{id}");
        var row = super.baseMapper.lockRule(id);
        check(row != null && row.getKind() == kind && (!active || !row.getDisabledFlag()), "规则类型不符、停用或不存在");
    }

    /** 按有效单据的引用读取历史规则 -> 缺失时中止统计。 */
    Map<Long,AttendanceRuleEntity> referenced(Set<Long> ids) {
        // 计时源字段必须全部可查看，不能用汇总反推已隐藏的时段。
        check(readable() && List.of("startMinute","endMinute","breakMinutes","tolerance","paid")
                .stream().allMatch(key -> fields.canView(RESOURCE, key)), "缺少班次或假别查看权限");
        if (ids.isEmpty()) return Map.of();
        var result = new HashMap<Long,AttendanceRuleEntity>();
        super.lambdaQuery().select(AttendanceRuleEntity::getId, AttendanceRuleEntity::getKind,
                AttendanceRuleEntity::getStartMinute, AttendanceRuleEntity::getEndMinute,
                AttendanceRuleEntity::getSecondStartMinute, AttendanceRuleEntity::getSecondEndMinute,
                AttendanceRuleEntity::getThirdStartMinute, AttendanceRuleEntity::getThirdEndMinute,
                AttendanceRuleEntity::getBreakMinutes, AttendanceRuleEntity::getTolerance,
                AttendanceRuleEntity::getPaid).in(AttendanceRuleEntity::getId, ids).list()
                .forEach(row -> result.put(row.getId(), row));
        check(result.size() == ids.size(), "考勤规则缺失，请核对原单");
        // 仅分段班次需要额外来源授权，旧单段班次的统计权限不变。
        if (result.values().stream().anyMatch(rule -> rule.getSecondStartMinute() != null)) {
            check(fields.canView(RESOURCE, "secondStartMinute") && fields.canView(RESOURCE, "secondEndMinute"),
                    "缺少第二段班次查看权限");
        }
        if (result.values().stream().anyMatch(rule -> rule.getThirdStartMinute() != null)) {
            check(fields.canView(RESOURCE, "thirdStartMinute") && fields.canView(RESOURCE, "thirdEndMinute"),
                    "缺少第三段班次查看权限");
        }
        return result;
    }
}
