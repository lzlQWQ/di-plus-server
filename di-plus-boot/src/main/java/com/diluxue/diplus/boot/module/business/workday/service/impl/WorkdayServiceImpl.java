package com.diluxue.diplus.boot.module.business.workday.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.workday.dao.WorkdayDao;
import com.diluxue.diplus.boot.module.business.workday.domain.dto.WorkdayDTO;
import com.diluxue.diplus.boot.module.business.workday.domain.entity.WorkdayEntity;
import com.diluxue.diplus.boot.module.business.workday.domain.vo.WorkdayExcelVO;
import com.diluxue.diplus.boot.module.business.workday.domain.vo.WorkdayVO;
import com.diluxue.diplus.boot.module.business.workday.service.WorkdayService;
import com.diluxue.diplus.boot.module.business.workday.service.WorkdayWriter;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.IsoFields;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 以日期为唯一事实来源。月内周按旧衣智截断，ISO 周年跨月连续，既有排产不被重写。
 * @author Codex
 * @since 2026/12/28
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WorkdayServiceImpl implements WorkdayService {
    /** 日历展示资源与扩展字段归属一致。 */
    private static final String RESOURCE = "workday";
    /** MySQL DATE 的最大有效日期。 */
    private static final LocalDate LAST = LocalDate.of(9999, 12, 31);
    /** 用户可识别的导出说明。 */
    private static final Map<String, String> LABELS = Map.of(
            "WORK", "工作日", "REST", "休息日", "HOLIDAY", "节假日", "EXTRA", "调班上班");

    private final WorkdayDao dao;
    private final WorkdayWriter writer;
    private final FieldAccess fields;
    private final PageDesignService design;
    private final UserService users;

    /** 验证日期查看权 -> 加载当月配置 -> 按动态条件筛选 -> 逐日填充周属性。 */
    @Override
    @Transactional(readOnly = true)
    public List<WorkdayVO> query(WorkdayDTO input) {
        canQuery();
        // 自然月没有跨月占位，日期条件须属于当前月。
        var month = YearMonth.parse(input.yearMonth());
        var dates = input.days();
        check(dates == null || dates.stream()
                .allMatch(date -> month.equals(YearMonth.from(date))), "勾选日期必须在当前月份内");
        // 动态条件只可能命中实际存在且获授权的日期。
        var query = Wrappers.lambdaQuery(WorkdayEntity.class)
                .between(WorkdayEntity::getDay, month.atDay(1), month.atEndOfMonth());
        var stored = dao.selectList(design.restrict(query, RESOURCE, input.extensionFilter())).stream()
                .collect(Collectors.toMap(WorkdayEntity::getDay, Function.identity()));
        boolean filtered = !design.filters(RESOURCE, input.extensionFilter()).isEmpty();
        // 使用固定月份上界，兼容 9999-12。
        var result = new ArrayList<WorkdayVO>();
        for (int i = 1; i <= month.lengthOfMonth(); i++) {
            var date = month.atDay(i);
            if (dates != null && !dates.contains(date)) continue;
            if (filtered && !stored.containsKey(date)) continue;
            result.add(project(date, stored.get(date)));
        }
        // 批量加载已生成行。未配置日期不具备主键，禁止绑定动态值。
        enrich(result.stream().filter(row -> row.getId() != null).toList());
        return result;
    }

    /** 计算同一日期的两套周次 -> 将当月周一至周日范围截到月首月尾。 */
    static WorkdayVO project(LocalDate date, WorkdayEntity row) {
        var value = new WorkdayVO();
        if (row != null) BeanUtils.copyProperties(row, value);
        // ISO 周年按本周四归属，即使日期跨到下一年也不会产生两个 ISO 周。
        value.setDay(date);
        value.setWeekYear(date.get(IsoFields.WEEK_BASED_YEAR));
        value.setWeekNo(date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR));
        // 旧版的月内周只需考虑月首相对周一的偏移。
        var first = date.withDayOfMonth(1);
        var last = date.with(TemporalAdjusters.lastDayOfMonth());
        value.setMonthWeek((date.getDayOfMonth() + first.getDayOfWeek().getValue() - 2) / 7 + 1);
        var monday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        value.setBeginDate(monday.isBefore(first) ? first : monday);
        value.setEndDate(monday.plusDays(6).isAfter(last) ? last : monday.plusDays(6));
        return value;
    }

    /** 批量填充已授权的动态字段和审计人员姓名，普通视图不返回 ID。 */
    private void enrich(List<WorkdayVO> rows) {
        if (rows.isEmpty()) return;
        design.fill(RESOURCE, rows);
        users.fillAuditNames(rows, RESOURCE, false);
    }

    /** 授权检查 -> 按日历主键重读值 -> 过滤人员和动态数据。 */
    @Override
    @Transactional(readOnly = true)
    public WorkdayVO webhook(Long id) {
        canQuery();
        var stored = dao.selectById(id);
        check(stored != null, "日期配置不可用");
        var row = project(stored.getDay(), stored);
        enrich(List.of(row));
        return row;
    }

    /**
     * 共用月视图 -> 转换日期性质 -> 按授权字段顺序加载只读扩展值。
     * @param input 月份和日期性质筛选条件
     * @return 当前查询范围内的工作日历与可见动态列
     */
    @Override
    @Transactional(readOnly = true)
    public ExportData exportRows(WorkdayDTO input) {
        require(granted("export"));
        var rows = query(input);
        check(!rows.isEmpty(), "当前筛选没有可导出日期");
        var fixed = rows.stream().map(row -> {
            var value = new WorkdayExcelVO();
            BeanUtils.copyProperties(row, value);
            value.setKind(row.getKind() == null ? "未配置" : LABELS.get(row.getKind()));
            return value;
        }).toList();
        // 固定列在 ExcelUtil 写流之前复核，动态列只读取当前授权可见的字段。
        var columns = design.schema(RESOURCE).fields().stream().filter(f -> !f.field().detail())
                .map(f -> new ExcelUtil.DynamicColumn(f.field().name() + " [" + f.field().code() + "]",
                        rows.stream().<Object>map(row -> PageWorkbook.reportText(f, row.getExtensions() == null
                                ? null : row.getExtensions().get(f.field().code()))).toList())).toList();
        return new ExportData(fixed, columns);
    }

    /** 复核生成权限 -> 逐月补齐缺失日期，已调整的日期与版本均保留。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public int generate(WorkdayDTO.Generate input) {
        canQuery();
        require(granted("generate") && fields.canView(RESOURCE, "kind") && fields.canEdit("workdayCreate", "day")
                && fields.canEdit("workdayCreate", "kind"));
        var week = new HashSet<>(input.weekdays());
        check(week.size() == input.weekdays().size(), "每周工作日不能重复");
        // 无记录时依靠唯一索引防止两个用户重复新增同一天。
        var month = YearMonth.parse(input.yearMonth());
        var present = dao.selectList(Wrappers.lambdaQuery(WorkdayEntity.class).select(WorkdayEntity::getDay)
                .between(WorkdayEntity::getDay, month.atDay(1), month.atEndOfMonth()))
                .stream().map(WorkdayEntity::getDay).collect(Collectors.toSet());
        RequestUtil.verifyCurrentSession();
        log.info("工作日历 - 生成, 已有天数: {}", present.size());
        try {
            // 按日期升序插入，每天有独立版本和变更记录。
            for (int day = 1; day <= month.lengthOfMonth(); day++) {
                var date = month.atDay(day);
                if (present.contains(date)) continue;
                var row = new WorkdayEntity();
                row.setDay(date);
                row.setKind(week.contains(date.getDayOfWeek().getValue()) ? "WORK" : "REST");
                row.setRemark("");
                row.setVersion(0);
                writer.create(row, input.extensions());
            }
        } catch (DuplicateKeyException duplicate) {
            log.error("工作日历 - 并发生成冲突, 已有天数: {}", present.size());
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "日历已由其他人生成，请刷新");
        }
        return month.lengthOfMonth() - present.size();
    }

    /** 复核字段权限 -> 以主键相同顺序加锁 -> 检查版本和规则 -> 整体提交。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public int update(WorkdayDTO.Update input) {
        canQuery();
        require(granted("update"));
        var days = input.days();
        check(days.stream().map(WorkdayDTO.Patch::id).distinct().count() == days.size(), "请勿重复提交同一日期");
        RequestUtil.verifyCurrentSession();
        log.info("工作日历 - 维护, 天数: {}", days.size());
        for (var change : days.stream().sorted(Comparator.comparing(WorkdayDTO.Patch::id)).toList()) {
            // 未赋予字段查看和修改时不接受补丁，缺省列则不改变原值。
            if (change.kind() != null) writable("kind");
            if (change.remark() != null) writable("remark");
            check(change.kind() != null || change.remark() != null
                    || change.extensions() != null && !change.extensions().isEmpty(), "请至少提交一项变更");
            var old = lock(change.id(), change.version());
            // 只更新用户提交的列；主键、日期、审计信息均不接受客户端覆盖。
            var row = new WorkdayEntity();
            row.setId(old.getId());
            row.setVersion(old.getVersion());
            row.setKind(change.kind());
            row.setRemark(change.remark() == null ? null : change.remark().strip());
            // 仅日期说明可追加公司规则，未提交时沿用原值参与校验，不回写旧数据。
            var merged = new WorkdayEntity();
            BeanUtils.copyProperties(old, merged);
            if (row.getKind() != null) merged.setKind(row.getKind());
            if (row.getRemark() != null) merged.setRemark(row.getRemark());
            design.validateRequired(RESOURCE, merged, old);
            writer.update(row, change.extensions());
        }
        return days.size();
    }

    /** 复核查询和日期权限，工作簿按独立入口授权修改。 */
    @Override
    public void verifyExtensionUpdate(Long id, Integer version) {
        canQuery();
        // 页面单行维护和工作簿共用原单校验，工作簿在 PageRecords.excel 额外要求导入权限。
        require(granted("update"));
        lock(id, version);
    }

    /** 同原单锁定已配置日期 -> 通过独立代理写动态值，版本冲突时回滚整个工作簿。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateExtensions(Long id, Integer version, Map<String, List<String>> extensions) {
        verifyExtensionUpdate(id, version);
        return writer.updateExtensions(id, version, extensions);
    }

    /** 在当前事务内读取日期配置，对失效行或旧版本快速失败。 */
    private WorkdayEntity lock(Long id, Integer version) {
        var row = dao.selectOne(Wrappers.lambdaQuery(WorkdayEntity.class)
                .eq(WorkdayEntity::getId, id).last("FOR UPDATE"));
        check(row != null && Objects.equals(row.getVersion(), version), "日期已变化，请刷新后重试");
        return row;
    }

    /** 只校验新排或变更的生产日期。未生成日历的自然日仍可用。 */
    @Override
    public void validateProductionDate(LocalDate date) {
        check(date != null, "请填写排产日期");
        var row = dao.selectOne(Wrappers.lambdaQuery(WorkdayEntity.class)
                .eq(WorkdayEntity::getDay, date).last("FOR SHARE"));
        check(row == null || Set.of("WORK", "EXTRA").contains(row.getKind()), "该日不能排产，请选择其他日期");
    }

    /** 复核日历来源权限 -> 批量读取休息日期 -> 包含首尾按工作日串行试排。 */
    @Override
    @Transactional(readOnly = true)
    public List<Period> plan(LocalDate start, List<Integer> durations) {
        canQuery();
        require(fields.canView(RESOURCE, "kind"));
        check(start != null && start.getYear() >= 1000 && !start.isAfter(LAST), "请核对试排开始日期");
        check(!durations.isEmpty() && durations.size() <= 500 && durations.stream()
                .allMatch(n -> n != null && n >= 1 && n <= 365), "每道工序的天数应在 1 至 365 之间");
        // 以批次总工期估算查询窗口，短任务只读取附近休息日，长任务分块，避免按天访问数据库。
        int window = Math.clamp(durations.stream().mapToInt(Integer::intValue).sum() * 2, 31, 3650);
        var through = start.minusDays(1);
        var cursor = start;
        Set<LocalDate> closed = Set.of();
        var result = new ArrayList<Period>();
        for (int days : durations) {
            // 前一工序的次日继续；首个工作日为本工序的实际开始。
            LocalDate begin = null;
            while (days > 0) {
                check(!cursor.isAfter(LAST), "试排日期超出有效范围");
                if (cursor.isAfter(through)) {
                    // 已消费的日期不再读取。仅查询假日，缺失日期自然兼容。
                    through = cursor.plusDays(window - 1L);
                    if (through.isAfter(LAST)) through = LAST;
                    closed = closedDates(cursor, through);
                }
                if (!closed.contains(cursor)) {
                    if (begin == null) begin = cursor;
                    days--;
                }
                cursor = cursor.plusDays(1);
            }
            result.add(new Period(begin, cursor.minusDays(1)));
        }
        return result;
    }

    /** 核验日期性质查看权 -> 按自然日闭区间读取休息日期，不为补齐工作日越过末日。 */
    @Override
    @Transactional(readOnly = true)
    public Set<LocalDate> closedDates(LocalDate start, LocalDate end) {
        canQuery();
        require(fields.canView(RESOURCE, "kind"));
        check(start.getYear() >= 1000 && !end.isAfter(LAST) && !end.isBefore(start), "工作日历区间无效");
        // 未配置的自然日按既有规则可排产。
        return dao.selectList(Wrappers.lambdaQuery(WorkdayEntity.class).select(WorkdayEntity::getDay)
                .between(WorkdayEntity::getDay, start, end).in(WorkdayEntity::getKind, "REST", "HOLIDAY"))
                .stream().map(WorkdayEntity::getDay).collect(Collectors.toSet());
    }

    /** 查询、工作簿、样衣试排及外发来源均先检查日历可见性。 */
    private void canQuery() {
        require(granted("query") && fields.canView(RESOURCE, "day"));
    }

    /** 读取当前业务上下文权限，开放平台按交集执行。 */
    private static boolean granted(String action) {
        var user = RequestUtil.getRequestUser();
        var permissions = RequestUtil.getUserPermission();
        return user != null && Boolean.TRUE.equals(user.getAdministratorFlag())
                || permissions != null && permissions.getPermissionList() != null
                && permissions.getPermissionList().contains("basic:workday:" + action);
    }

    /** 编辑时必须同时有当前列的查看与写入权限。 */
    private void writable(String key) {
        require(fields.canView(RESOURCE, key) && fields.canEdit(RESOURCE, key));
    }

    /** 拒绝越权操作，日志不含受控日历内容。 */
    private static void require(boolean allowed) {
        if (!allowed) {
            log.error("工作日历 - 权限不足, 操作人: {}", RequestUtil.getRequestUserId());
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对工作日历查询和字段权限");
        }
    }

    /** 向用户返回可操作提示，失败回滚整批。 */
    private static void check(boolean valid, String reason) {
        if (!valid) {
            log.error("工作日历 - 校验失败, 原因: {}", reason);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, reason);
        }
    }
}
