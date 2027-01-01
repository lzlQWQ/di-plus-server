package com.diluxue.diplus.boot.module.business.supply.service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.personnel.domain.dto.CapacityPlanDTO;
import com.diluxue.diplus.boot.module.business.personnel.domain.vo.CapacityPlanVO;
import com.diluxue.diplus.boot.module.business.personnel.service.PersonnelService;
import com.diluxue.diplus.boot.module.business.schedule.dao.ScheduleCapacityDao;
import com.diluxue.diplus.boot.module.business.schedule.domain.dto.ScheduleDTO;
import com.diluxue.diplus.boot.module.business.schedule.domain.dto.ScheduleTeamDTO;
import com.diluxue.diplus.boot.module.business.schedule.domain.entity.ScheduleCapacityEntity;
import com.diluxue.diplus.boot.module.business.schedule.domain.vo.ScheduleCapacityVO;
import com.diluxue.diplus.boot.module.business.schedule.domain.vo.ScheduleCapacityVO.Hours;
import com.diluxue.diplus.boot.module.business.schedule.domain.vo.ScheduleTeamVO;
import com.diluxue.diplus.boot.module.business.schedule.domain.vo.ScheduleExcelVO;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.dto.SupplyQueryDTO;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.workday.service.WorkdayService;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.DayOfWeek;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import static com.diluxue.diplus.boot.module.business.supply.service.SupplyKind.Schedule;
import static com.diluxue.diplus.boot.module.business.supply.service.SupplyService.*;

/**
 * 产线日设置及订单排程。排程结果始终写入原生产排产单，沿用原单的明细额度、制单权限和报工链。
 * @author Codex
 * @since 2026/12/28
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class ScheduleService extends ServiceImpl<ScheduleCapacityDao, ScheduleCapacityEntity> {
    /** MySQL DATE 能表达的最后一天。 */
    private static final LocalDate LAST = LocalDate.of(9999, 12, 31);
    /** 自动排期最多向后检索一年，含首日。 */
    private static final int HORIZON = 365;
    private final SupplyService supply;
    private final SupplyDao records;
    private final FieldAccess fields;
    private final WorkdayService calendar;
    private final PageDesignService design;
    private final DataChangeLogDao logs;
    private final ObjectProvider<ScheduleService> self;
    private final PersonnelService personnel;
    /** 工时口径三项必须同时维护，防止通过单项重算推导受限配置。 */
    private static final List<String> LABOR_FIELDS = List.of("workers", "shiftHours", "minutesPerPiece");
    /** 小时换算为标准工时分钟。 */
    private static final BigDecimal MINUTES = BigDecimal.valueOf(60);

    /** 已裁剪的排产导出清单与同序动态列。 */
    public record ExportData(List<ScheduleExcelVO> rows, List<ExcelUtil.DynamicColumn> columns) {}

    /** 复核产能入口 -> 同时检查派生值与来源字段，防止通过总量反查受限列。 */
    private void authorize() {
        // 产能配置按公司共享，具体排产单仍由原供给范围独立控制。
        require(allowed(Schedule.permission + "query") && allowed(Schedule.permission + "capacityQuery"));
        for (var key : List.of("factoryId", "lineId", "bizDate", "capacity", "occupied", "available")) {
            require(fields.canView(Schedule.resource, key));
        }
    }

    /** 验证日期 -> 查询授权工厂和生产线 -> 按自然日汇总产能及占用。 */
    @Transactional(readOnly = true)
    public List<ScheduleCapacityVO> capacities(ScheduleDTO.Calendar input) {
        // 新增或修改产能不是查询的前提。
        authorize();
        var days = ChronoUnit.DAYS.between(input.startDate(), input.endDate()) + 1;
        check(days > 0 && days <= 93 && !input.endDate().isAfter(LAST), "产能查询请指定连续的 1 至 93 天");
        supply.checkScheduleLine(input.factoryId(), input.lineId(), false);
        return window(input.lineId(), input.startDate(), (int) days, null, true);
    }

    /** 校验原产能与排产字段 -> 验证产线和期间 -> 同一读快照分别读取全线产能和可见明细，再按周期合计。 */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<ScheduleCapacityVO.Macro> macroPlans(ScheduleDTO.Calendar input, String period) {
        // 汇总与下钻都需要原产能、排产单号、生产行、数量和状态的查看权。
        authorize();
        for (var key : List.of("number", "productionId", "status", "quantity")) {
            require(fields.canView(Schedule.resource, key));
        }
        // 最长覆盖完整闰年，日期首尾都计入。
        var span = ChronoUnit.DAYS.between(input.startDate(), input.endDate()) + 1;
        check(span > 0 && span <= 366 && !input.endDate().isAfter(LAST), "宏观计划请指定连续的 1 至 366 天");
        // 查询日历之前先验证工厂与产线的对应关系。
        supply.checkScheduleLine(input.factoryId(), input.lineId(), false);
        // 整个区间批量查询，用于周、月首尾不足完整周期的情况。
        var days = window(input.lineId(), input.startDate(), (int) span, null, true);
        return summarize(days, supply.visiblePlans(input), period);
    }

    /** 按日索引已授权排产 -> 以周一或月初划分自然周期 -> 日期仅使用输入区间实际覆盖的部分。 */
    static List<ScheduleCapacityVO.Macro> summarize(List<ScheduleCapacityVO> days, List<ScheduleCapacityVO.Plan> plans,
                                                   String period) {
        // 日期晚于日历调整时也不遗漏原有排产。
        var details = plans.stream().collect(Collectors.groupingBy(ScheduleCapacityVO.Plan::bizDate));
        // 沿用日历顺序，跨年周不按年份拆分。
        var periods = days.stream().collect(Collectors.groupingBy(day -> switch (period) {
            case "MONTH" -> day.bizDate().withDayOfMonth(1);
            case "WEEK" -> day.bizDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            case "DAY" -> day.bizDate();
            default -> throw new IllegalArgumentException("无效的排产统计周期");
        }, LinkedHashMap::new, Collectors.toList()));
        // 每个期间输出一组指标和同范围的可见原单。
        return periods.values().stream().map(group -> {
            // 工作日没有产能时保留未知；显式配置的零是停工。
            var working = group.stream().filter(ScheduleCapacityVO::working).toList();
            int missing = (int) working.stream().filter(day -> day.capacity() == null).count();
            // 保留历史休息日上的占用，但这些日期不贡献可排数量。
            var occupied = group.stream().map(ScheduleCapacityVO::occupied).reduce(BigDecimal.ZERO, BigDecimal::add);
            var capacity = missing > 0 ? null : working.stream().map(ScheduleCapacityVO::capacity)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            // 余量按日下限合计，避免一个休息日的既有占用扣减另一工作日的额度。
            var available = missing > 0 ? null : working.stream().map(ScheduleCapacityVO::available)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            // 百分数保留两位，分母未知或为零时不显示负载率。
            var rate = capacity == null || capacity.signum() == 0 ? null :
                    occupied.movePointRight(2).divide(capacity, 2, RoundingMode.HALF_UP);
            // 只从可见排产集计算分状态件数，禁止依据全线总数倒推不可见订单状态。
            var rows = group.stream().flatMap(day -> details.getOrDefault(day.bizDate(), List.of()).stream()).toList();
            var drafts = rows.stream().filter(row -> "DRAFT".equals(row.status())).map(ScheduleCapacityVO.Plan::quantity)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            var releases = rows.stream().filter(row -> "APPROVED".equals(row.status())).map(ScheduleCapacityVO.Plan::quantity)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            // 首尾日期取本组真实日历边界，避免跨月跨年时多展示日期。
            return new ScheduleCapacityVO.Macro(group.getFirst().bizDate(), group.getLast().bizDate(),
                    working.size(), missing, capacity, occupied, available, rate, drafts, releases, rows, periodHours(working));
        }).toList();
    }

    /**
     * 执行流程：只纳入本期工作日 -> 先复核合计完整性 -> 仅在所有工作日可拆分时汇总两项。
     * @param working 当前期间内的工作日
     * @return 合计与可见分项，任何工作日缺工时或无工作日时不作合计
     */
    private static Hours periodHours(List<ScheduleCapacityVO> working) {
        // 全部休息、未配置或缺少工时查看权，不能把无记录显示为零。
        if (working.isEmpty() || working.stream().anyMatch(day -> day.laborHours() == null)) return null;
        var hours = working.stream().map(ScheduleCapacityVO::laborHours).toList();
        var total = hours.stream().map(Hours::total).reduce(BigDecimal.ZERO, BigDecimal::add);
        // 不展示部分日期的分项合计，避免混淆或从差额推断其他日期的数据。
        if (hours.stream().anyMatch(day -> day.regular() == null || day.extra() == null)) {
            return new Hours(total, null, null);
        }
        var regular = hours.stream().map(Hours::regular).reduce(BigDecimal.ZERO, BigDecimal::add);
        var extra = hours.stream().map(Hours::extra).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new Hours(total, regular, extra);
    }

    /**
     * 执行流程：按已存人数与合计工时复算总人时 -> 对照当日快照和授权 -> 同时返回两项或仅合计。
     * @param setting 原产线日配置
     * @param visible 当前允许展示分项的日人力键
     * @return 管理端日人时，未按工时配置的日期为空
     */
    private static Hours savedHours(ScheduleCapacityEntity setting, Set<Long> visible) {
        if (setting == null || setting.getWorkers() == null || setting.getShiftHours() == null) return null;
        // 旧档没有快照时不回读当前人力、不假设加班为零。
        var total = setting.getShiftHours().multiply(BigDecimal.valueOf(setting.getWorkers()));
        var regular = setting.getRegularPersonHours();
        var extra = setting.getExtraPersonHours();
        if (setting.getSourceCapacityId() == null || !visible.contains(setting.getSourceCapacityId())
                || regular == null || extra == null || regular.signum() < 0 || extra.signum() < 0
                || regular.add(extra).compareTo(total) != 0) return new Hours(total, null, null);
        return new Hours(total, regular, extra);
    }

    /** 读取日历 -> 批量汇总有效占用 -> 合并按日配置和历史排产上的容量。 */
    private List<ScheduleCapacityVO> window(Long line, LocalDate start, int span) {
        // 试排、顺延及跨线规划只读产能，不为内部计算查询人力来源。
        return window(line, start, span, null, false);
    }

    /** 日历、原产能及来源同批读取，来源主键只在服务内用于判断是否可刷新。 */
    private List<ScheduleCapacityVO> window(Long line, LocalDate start, int span, Map<LocalDate, Long> sources,
                                            boolean includeHours) {
        // 只读调用日历，拒绝缺少来源查询或日期性质权限的用户。
        check(!start.isAfter(LAST), "排产日期无效");
        int count = (int) Math.min(span, ChronoUnit.DAYS.between(start, LAST) + 1);
        var end = start.plusDays(count - 1L);
        var closed = calendar.closedDates(start, end);
        // 已排汇总只返回当日总量，避免跨部门泄露生产行。
        var used = usage(line, start, end);
        var settings = settings(line, start, end);
        // 管理端查看原工时需要全部工时输入可见。开放平台和代办响应不新增分项或合计。
        var showHours = includeHours && RequestUtil.getInterfaceEntry() == ApiEntryEnum.ADMIN
                && RequestUtil.getOpenAccount() == null
                && LABOR_FIELDS.stream().allMatch(key -> fields.canView(Schedule.resource, key));
        // 仅按已保存的来源键核对两个档案的授权，不读取今天的人力值。
        var ids = showHours ? settings.values().stream().filter(day -> day.getRegularPersonHours() != null
                        && day.getExtraPersonHours() != null)
                .map(ScheduleCapacityEntity::getSourceCapacityId).filter(Objects::nonNull).distinct().toList() : List.<Long>of();
        var visible = ids.isEmpty() ? Set.<Long>of() : Set.copyOf(personnel.visibleScheduleCapacityIds(ids));
        var output = new ArrayList<ScheduleCapacityVO>(count);
        for (int day = 0; day < count; day++) {
            // 历史未设置日期继续沿用当日排产容量。
            var date = start.plusDays(day);
            var setting = settings.get(date);
            if (sources != null && setting != null && setting.getSourceCapacityId() != null) {
                sources.put(date, setting.getSourceCapacityId());
            }
            var current = used.get(date);
            var occupied = current == null ? BigDecimal.ZERO : current.quantity;
            var limit = setting != null ? setting.getCapacity() : current == null ? null : current.capacity;
            boolean open = !closed.contains(date);
            // 休息日不支持再次排产，但保留原历史占用供核查。
            var remaining = !open ? BigDecimal.ZERO : limit == null ? null : limit.subtract(occupied).max(BigDecimal.ZERO);
            output.add(new ScheduleCapacityVO(setting == null ? null : setting.getId(),
                    setting == null ? null : setting.getVersion(), date, limit, occupied, remaining, open,
                    setting == null || !fields.canView(Schedule.resource, "workers") ? null : setting.getWorkers(),
                    setting == null || !fields.canView(Schedule.resource, "shiftHours") ? null : setting.getShiftHours(),
                    setting == null || !fields.canView(Schedule.resource, "minutesPerPiece") ? null : setting.getMinutesPerPiece(),
                    showHours ? savedHours(setting, visible) : null));
        }
        return output;
    }

    /** 按生产线及自然日读取配置 -> 按业务唯一键构建日期索引。 */
    private Map<LocalDate, ScheduleCapacityEntity> settings(Long line, LocalDate start, LocalDate end) {
        // 与列表共享同一逻辑，不按天逐次查库。
        return lambdaQuery().eq(ScheduleCapacityEntity::getLineId, line)
                .between(ScheduleCapacityEntity::getBizDate, start, end).list().stream()
                .collect(Collectors.toMap(ScheduleCapacityEntity::getBizDate, Function.identity()));
    }

    /** 聚合全公司产能占用 -> 按日期索引，禁止返回供给单据身份。 */
    private Map<LocalDate, SupplyRecord> usage(Long line, LocalDate start, LocalDate end) {
        // 库内只取总量，不将单号和来源带出。
        return records.scheduleUsage(line, start, end).stream()
                .collect(Collectors.toMap(SupplyRecord::getBizDate, Function.identity()));
    }

    /** 串行锁定产线 -> 核对全批日期与权限 -> 调整未产生冲突的日容量，冲突整批回滚。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public int updateCapacities(ScheduleDTO.Capacities input) {
        // 手工件数不允许覆盖按工时保存的配置。
        return updateCapacities(input, Map.of(), Map.of());
    }

    /** 人数乘人均小时 -> 换算分钟 -> 向下取整，余下分钟不可拼成一件。 */
    static BigDecimal dailyLimit(ScheduleDTO.Labor day) {
        // 一次除法直接向下取整，避免中间浮点误差多排一件。
        return day.shiftHours().multiply(BigDecimal.valueOf(day.workers())).multiply(MINUTES)
                .divide(day.minutesPerPiece(), 0, RoundingMode.DOWN);
    }

    /** 复核工时设置权 -> 按日换算整件 -> 进入相同产线锁和原配置版本校验。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public int updateWorkloads(ScheduleDTO.Workloads input) {
        // 手工配置有实际改动时解除原班组来源。
        return updateWorkloads(input, Map.of());
    }

    /** 审核工时读权与来源操作，预览和实际写入共用。 */
    private void authorizeTeam() {
        // 应用持有班组联动接口权时仍须有产能读取权。
        RequestUtil.requireOpenRoute("GET /openapi/production/schedule/capacities");
        authorize();
        require(allowed(Schedule.permission + "refreshTeam"));
        require(allowed(Schedule.permission + "workload") && LABOR_FIELDS.stream().allMatch(k -> fields.canView(Schedule.resource, k)));
        require(allowed(Schedule.permission + "capacityAdd") || allowed(Schedule.permission + "capacityUpdate"));
    }

    /** 读取已获准的班组日人力及对应生产线当日设置，预览不写入任何数据。 */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<ScheduleTeamVO> previewTeam(ScheduleTeamDTO input) {
        // 先校验产线和班组，两个来源均合法后才汇总占用。
        authorizeTeam();
        supply.checkScheduleLine(input.factoryId(), input.lineId(), false);
        var range = new CapacityPlanDTO(input.teamId(), input.startDate(), input.endDate());
        var days = personnel.previewPlan(range, true);
        int span = (int) ChronoUnit.DAYS.between(input.startDate(), input.endDate()) + 1;
        // 不向客户端暴露未选班组的来源标识。
        var sources = new HashMap<LocalDate, Long>();
        var target = window(input.lineId(), input.startDate(), span, sources, true).stream()
                .collect(Collectors.toMap(ScheduleCapacityVO::bizDate, Function.identity()));
        return days.stream().map(day -> new ScheduleTeamVO(day, target.get(day.workDate()),
                day.id().equals(sources.get(day.workDate())))).toList();
    }

    /** 仅以保存的人力重算工时，复核产线人数上限及工时一致性。 */
    static ScheduleDTO.Labor laborFromTeam(CapacityPlanVO source, ScheduleTeamDTO.Target target, BigDecimal minutes) {
        // 合计人数不能超过既有产线工时口径，日人力的两个分项上限不能相加放宽。
        int workers = source.people() + source.extraPeople();
        check(workers >= 0 && workers <= 99999, "班组当日总人数超出产线设置范围");
        var hours = source.hours().add(source.extraHours());
        check(source.hours().signum() >= 0 && source.extraHours().signum() >= 0 && hours.compareTo(BigDecimal.valueOf(24)) <= 0
                && hours.multiply(BigDecimal.valueOf(workers)).compareTo(source.personHours()) == 0,
                "日人力工时与合计不一致，请核对后重新预览");
        return new ScheduleDTO.Labor(target.id(), target.version(), source.workDate(), workers, hours, minutes);
    }

    /** 依据显式勾选的来源刷新日容量，锁与审计均复用既有按工时设置流程。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public int refreshTeam(ScheduleTeamDTO.Refresh input) {
        // 不允许通过新入口绕过原产能、工时接口及字段授权。
        authorizeTeam();
        RequestUtil.requireOpenRoute("PUT /openapi/production/schedule/workloads");
        supply.checkScheduleLine(input.factoryId(), input.lineId(), false);
        var selection = new CapacityPlanDTO.Apply(input.teamId(), input.teamVersion(),
                input.days().stream().map(ScheduleTeamDTO.Target::source).toList());
        // 锁定日人力和班组后再锁生产线，日期完全取自来源。
        var days = personnel.lockScheduleDays(selection);
        var targets = input.days().stream().collect(Collectors.toMap(row -> row.source().id(), Function.identity()));
        var sources = days.stream().collect(Collectors.toMap(CapacityPlanVO::workDate, Function.identity()));
        var labor = days.stream().map(day -> laborFromTeam(day, targets.get(day.id()), input.minutesPerPiece())).toList();
        try {
            // 任一来源已被占用时不得将同批次其他记录部分落库。
            return updateWorkloads(new ScheduleDTO.Workloads(input.factoryId(), input.lineId(), labor), sources);
        } catch (DuplicateKeyException conflict) {
            // 不披露其他产线和班组详情。
            check(false, "所选日期的日人力或日产能已被使用，请核对后重新预览");
            throw conflict;
        }
    }

    /** 从工时输入换算日容量，关联来源只允许由锁内计算产生。 */
    private int updateWorkloads(ScheduleDTO.Workloads input, Map<LocalDate, CapacityPlanVO> sources) {
        // 试图使用工时配置的用户必须可查看全部实参。
        require(allowed(Schedule.permission + "workload") && LABOR_FIELDS.stream().allMatch(k -> fields.canView(Schedule.resource, k)));
        // 每个日期只能提供一套算法输入。
        var labor = new LinkedHashMap<LocalDate, ScheduleDTO.Labor>();
        // 原有批量配置负责校验日期区间、版本、产线及已用额度。
        var days = new ArrayList<ScheduleDTO.Day>();
        for (var day : input.days()) {
            // 在换算前禁止覆盖同日请求。
            check(labor.put(day.bizDate(), day) == null, "同一日期不能重复配置");
            // 客户端不提交计算结果。
            days.add(new ScheduleDTO.Day(day.id(), day.version(), day.bizDate(), dailyLimit(day)));
        }
        // 只有本次工时设置动作可写入换算依据。
        return updateCapacities(new ScheduleDTO.Capacities(input.factoryId(), input.lineId(), days), labor, sources);
    }

    /** 既有手工设置和其他来源都不能被批量刷新，手工编辑保持原有入口。 */
    static void verifyTeamSource(ScheduleCapacityEntity prior, Long source) {
        // 只允许同一条已绑定的日人力刷新。
        check(source == null || prior == null || source.equals(prior.getSourceCapacityId()), "该日已有独立产能，请重新预览");
    }

    /**
     * 执行流程：先比对原工时三项 -> 若有可比较的快照再核分项 -> 不因缺少旧快照自动改写配置。
     * @param prior 同一生产线和日期的原配置
     * @param labor 已复核的工时输入
     * @param source 锁内日人力，手工配置时为空
     * @return 配置与原快照无需更新
     */
    private static boolean unchangedLabor(ScheduleCapacityEntity prior, ScheduleDTO.Labor labor, CapacityPlanVO source) {
        if (!labor.workers().equals(prior.getWorkers()) || labor.shiftHours().compareTo(prior.getShiftHours()) != 0
                || labor.minutesPerPiece().compareTo(prior.getMinutesPerPiece()) != 0) return false;
        // 手工未修改工时不解除原关联。旧档无快照时只保留原合计。
        if (source == null || prior.getRegularPersonHours() == null || prior.getExtraPersonHours() == null) return true;
        // 正班与加班此消彼长时，件数即使相同也要保留当前已确认的拆分。
        var workers = BigDecimal.valueOf(labor.workers());
        return source.hours().multiply(workers).compareTo(prior.getRegularPersonHours()) == 0
                && source.extraHours().multiply(workers).compareTo(prior.getExtraPersonHours()) == 0;
    }

    /** 锁定产线 -> 复核权限和占用 -> 逐日经审计代理写入，任一失败整批撤销。 */
    private int updateCapacities(ScheduleDTO.Capacities input, Map<LocalDate, ScheduleDTO.Labor> labor,
                                 Map<LocalDate, CapacityPlanVO> sources) {
        // 锁定与单张排产相同的生产线，避免刚排上之后下调上限。
        authorize();
        var dates = new TreeSet<LocalDate>();
        for (var row : input.days()) {
            check(dates.add(row.bizDate()), "同一日期不能重复配置");
        }
        check(ChronoUnit.DAYS.between(dates.first(), dates.last()) < 93, "请在连续的 93 日内调整产能");
        supply.checkScheduleLine(input.factoryId(), input.lineId(), true);
        // 读取日历权限并校验日期，不禁止用户在休息日提前配置未来容量。
        calendar.closedDates(dates.first(), dates.last());
        var existing = settings(input.lineId(), dates.first(), dates.last());
        var usage = usage(input.lineId(), dates.first(), dates.last());
        int count = 0;
        for (var row : input.days()) {
            // 以服务端实际配置决定新增、修改，不能通过省略版本绕过编辑权。
            var prior = existing.get(row.bizDate());
            boolean adding = prior == null;
            require(allowed(Schedule.permission + (adding ? "capacityAdd" : "capacityUpdate")));
            if (adding) {
                for (var key : List.of("factoryId", "lineId", "bizDate", "capacity")) {
                    fields.requireEdit(Schedule.resource + "Create", key);
                }
            } else {
                fields.requireEdit(Schedule.resource, "capacity");
            }
            // 有占用时保持历史排产当天的同一容量约束。
            verifyCapacity(row, prior, usage.get(row.bizDate()));
            // 即使前端禁用被绕过，仍按锁内读取的同日来源判断。
            var source = sources.get(row.bizDate());
            verifyTeamSource(prior, source == null ? null : source.id());
            // 工时输入独立授权，直接改件数不能令已保存的工时依据失真。
            var hours = labor.get(row.bizDate());
            if (hours == null) {
                check(adding || prior.getWorkers() == null, "该日已按工时设置，请通过工时调整");
                if (!adding && row.capacity().compareTo(prior.getCapacity()) == 0) continue;
            } else {
                // 人员与工时按日配置，修改冲突时禁止改写已有生产计划的依据。
                for (var key : LABOR_FIELDS) fields.requireEdit(Schedule.resource + (adding ? "Create" : ""), key);
                check(!usage.containsKey(row.bizDate()), "该日已有排产，请先调整原排产");
                if (!adding && unchangedLabor(prior, hours, source)) continue;
            }
            // 只写入已校验的输入和服务端换算的容量。
            var change = new ScheduleCapacityEntity();
            change.setCapacity(row.capacity());
            // 只接收加锁后的日人力，正班和加班使用同一人数。手工变更时三个可空字段一起解除。
            if (source != null) {
                var workers = BigDecimal.valueOf(hours.workers());
                change.setSourceCapacityId(source.id());
                change.setRegularPersonHours(workers.multiply(source.hours()));
                change.setExtraPersonHours(workers.multiply(source.extraHours()));
            }
            if (hours != null) {
                // 三项一并保存，防止部分更新后展示混合口径。
                change.setWorkers(hours.workers());
                change.setShiftHours(hours.shiftHours());
                change.setMinutesPerPiece(hours.minutesPerPiece());
            }
            RequestUtil.verifyCurrentSession();
            if (adding) {
                // 产线归属已锁定，主键交由框架分配。
                change.setFactoryId(input.factoryId());
                change.setLineId(input.lineId());
                change.setBizDate(row.bizDate());
                change.setVersion(0);
                // 在批量事务内通过代理记录本次新增。
                self.getObject().createDay(change);
            } else {
                // 既有配置只更新容量，以客户持有的版本执行乐观锁更新。
                change.setId(prior.getId());
                change.setVersion(row.version());
                // 并发冲突时本批已写入的日配置也会回滚。
                self.getObject().updateDay(change);
            }
            count++;
        }
        // 不在业务日志中记录考勤、工时或订单。
        log.info("生产排产 - 维护日容量, days: {}", count);
        return count;
    }

    /** 原事务校验后的新配置 -> 保存并返回主键作为审计目标。 */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.SCHEDULE_CAPACITY_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "新增产线日容量")
    public Long createDay(ScheduleCapacityEntity day) {
        // 不能在并发冲突时另行覆盖已有产能。
        check(super.save(day), "日产能未能保存");
        return day.getId();
    }

    /** 原事务锁定的日配置 -> 按版本写入，保存前后快照。 */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.SCHEDULE_CAPACITY_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#day.id", operation = "调整产线日容量")
    public void updateDay(ScheduleCapacityEntity day) {
        // 版本变化必须刷新后重新确认。
        check(super.updateById(day), "日产能已被修改，请刷新");
    }

    /** 复核原生产线与配置 -> 查询该日最近一百条变更 -> 仅返回操作与时间。 */
    @Transactional(readOnly = true)
    public List<ScheduleCapacityVO.History> history(ScheduleDTO.History input) {
        // 与日历使用相同的产线、工作日和产能权限。
        require(allowed("support:dataChangeLog:query"));
        // 只允许用已授权的产线和日期定位审计记录。
        var day = capacities(new ScheduleDTO.Calendar(input.factoryId(), input.lineId(), input.bizDate(), input.bizDate())).getFirst();
        if (day.id() == null) return List.of();
        // 历史配置原值不进入响应。
        var query = new DataChangeLogQueryDTO();
        query.setBusinessType(DataChangeLogBusinessTypeEnum.SCHEDULE_CAPACITY_VALUE);
        query.setTargetDataId(day.id());
        // 统一使用已有审计分页读取，隐藏人员和差异。
        return logs.queryByTarget(new Page<>(1, 100, false), query).stream()
                .map(row -> new ScheduleCapacityVO.History(row.getOccurTime(), row.getOperation())).toList();
    }

    /** 校验真实记录与预期版本 -> 比对当日有效排产数量及容量。 */
    static void verifyCapacity(ScheduleDTO.Day row, ScheduleCapacityEntity prior, SupplyRecord used) {
        // 新增不允许指定主键，修改必须同时命中版本和配置主键。
        check(prior == null ? row.id() == null && row.version() == null :
                Objects.equals(prior.getId(), row.id()) && Objects.equals(prior.getVersion(), row.version()),
                "产能配置已变化，请刷新");
        check(used == null || used.capacity.compareTo(row.capacity()) == 0
                && used.quantity.compareTo(row.capacity()) <= 0, "该日已有排产，请先调整原排产");
    }

    /** 授权和来源额度复核 -> 只读计算分单方案。 */
    @Transactional(readOnly = true)
    public List<ScheduleDTO.Allocation> preview(ScheduleDTO input) {
        // 查询过程不锁生产线，不创建任何业务数据。
        return plan(input, false);
    }

    /** 核验明细和制单 -> 锁产线 -> 计算日程。 */
    private List<ScheduleDTO.Allocation> plan(ScheduleDTO input, boolean lock) {
        // 复用来源审批和余量检查，再按单线排产。
        verifySource(input, lock);
        supply.checkScheduleLine(input.factoryId(), input.lineId(), lock);
        return allocate(window(input.lineId(), input.bizDate(), HORIZON), input.quantity(), input.capacity(), false);
    }

    /** 核验新增与转单权限 -> 按总需求复核生产行和制单行。 */
    private void verifySource(ScheduleDTO input, boolean lock) {
        // 试排与正式拆单使用同样的授权，不让试排成为探测订单余额的旁路。
        authorize();
        require(allowed(Schedule.permission + "split") && allowed(Schedule.permission + "add")
                && allowed(Schedule.permission + "transfer") && fields.canView(Schedule.resource, "status"));
        for (var key : Schedule.required) {
            require(fields.canView(Schedule.resource, key));
            fields.requireEdit(Schedule.resource + "Create", key);
        }
        if (input.mpsLineId() != null) {
            require(fields.canView(Schedule.resource, "mpsLineId"));
            fields.requireEdit(Schedule.resource + "Create", "mpsLineId");
        }
        // 复用正式额度检查，同时约束生产行和较窄的制单行。
        var row = new SupplyRecord();
        row.kind = Schedule.name();
        row.productionId = input.productionId();
        row.mpsLineId = input.mpsLineId();
        row.quantity = input.quantity();
        supply.checkSchedule(row, lock);
    }

    /** 逐工作日扣减剩余待排量 -> 顺延要求整张能放下 -> 超限时拒绝局部排程。 */
    static List<ScheduleDTO.Allocation> allocate(List<ScheduleCapacityVO> window, BigDecimal demand,
                                                   BigDecimal fallback, boolean whole) {
        // 使用精确十进制保留历史小数数量，不做浮点取整。
        var remaining = demand;
        var output = new ArrayList<ScheduleDTO.Allocation>();
        for (var day : window) {
            if (!day.working()) continue;
            // 未设置日期的容量只取自本次试排参数或原单，配置为零时不可退回默认值。
            var capacity = day.capacity() == null ? fallback : day.capacity();
            var free = capacity.subtract(day.occupied());
            if (free.signum() <= 0 || whole && free.compareTo(remaining) < 0) continue;
            var quantity = remaining.min(free);
            output.add(new ScheduleDTO.Allocation(day.bizDate(), capacity, quantity));
            check(output.size() <= 100, "单次最多拆分 100 张，请减少本次数量");
            remaining = remaining.subtract(quantity);
            if (remaining.signum() == 0) break;
        }
        check(remaining.signum() == 0, "未来 365 日产能不足，请调整产线、起日或数量");
        return output;
    }

    /** 先核对数量和日期 -> 按十进制数值比较，允许浏览器移除末尾无效零。 */
    static void verifyPreview(List<ScheduleDTO.Allocation> expected, List<ScheduleDTO.Allocation> actual) {
        check(expected != null && expected.size() == actual.size(), "请重新试排并确认结果");
        for (int i = 0; i < actual.size(); i++) {
            // 校验顺序和每一分单的容量、数量和业务日。
            var left = expected.get(i);
            var right = actual.get(i);
            check(left.bizDate().equals(right.bizDate()) && left.capacity().compareTo(right.capacity()) == 0
                    && left.quantity().compareTo(right.quantity()) == 0, "试排结果已变化，请重新确认");
        }
    }

    /** 锁后重算并核对预览 -> 复用单张创建、动态字段和事件 -> 返回所有新草稿主键。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public List<String> split(ScheduleDTO input) {
        var rows = plan(input, true);
        verifyPreview(input.days(), rows);
        var keys = new ArrayList<String>();
        for (var row : rows) {
            // 单线沿用原生产线及产能。
            keys.add(createDraft(input, row, input.factoryId(), input.lineId()));
        }
        return keys;
    }

    /** 组装经校验的产线和来源 -> 调用原功能保存草稿、扩展和供给事件。 */
    private String createDraft(ScheduleDTO input, ScheduleDTO.Allocation row, Long factoryId, Long lineId) {
        // 只从请求带入已核验的来源和说明，单号、日分配量由服务端决定。
        var values = new LinkedHashMap<String, String>();
        values.put("productionId", input.productionId().toString());
        values.put("factoryId", factoryId.toString());
        values.put("lineId", lineId.toString());
        if (input.mpsLineId() != null) values.put("mpsLineId", input.mpsLineId().toString());
        if (input.remark() != null && !input.remark().isBlank()) values.put("remark", input.remark());
        values.put("bizDate", row.bizDate().toString());
        values.put("capacity", row.capacity().toPlainString());
        values.put("quantity", row.quantity().toPlainString());
        // 每一张都走原子分配和逐字段授权，任一条被拒绝时整个事务回滚。
        return supply.execute(Schedule, "add", new Command(null, null, values, input.extensions()));
    }

    /** 只读核验生产单及候选产线 -> 优先最早完成，再减少同日拆分。 */
    @Transactional(readOnly = true)
    public List<ScheduleDTO.Placement> previewCross(ScheduleDTO.Cross input) {
        // 不写入排产、不占用生产单额度。
        return cross(input, false);
    }

    /** 先复核订单行与制单 -> 按固定顺序校验或锁住所有产线 -> 批量读取各线日历。 */
    private List<ScheduleDTO.Placement> cross(ScheduleDTO.Cross input, boolean lock) {
        // 防止将原单线的分配结果与跨线确认混用。
        require(allowed(Schedule.permission + "optimize"));
        var plan = input.plan();
        check(plan.days() == null, "请仅在跨线确认中指定试排结果");
        // 生产单和制单必须先于生产线加锁，需求量只扣一次。
        verifySource(plan, lock);
        // 请求顺序决定相同余量时的优先级。
        var lines = new ArrayList<>(input.alternatives());
        lines.addFirst(new ScheduleDTO.Line(plan.factoryId(), plan.lineId(), plan.capacity()));
        // 生产线主键全局唯一，同线重复会虚增可用量。
        check(lines.stream().map(ScheduleDTO.Line::lineId).distinct().count() == lines.size(), "生产线不能重复");
        // 产线锁顺序与用户排列先后无关。
        lines.stream().sorted(Comparator.comparing(ScheduleDTO.Line::lineId))
                .forEach(line -> supply.checkScheduleLine(line.factoryId(), line.lineId(), lock));
        // 已排数据仅聚合容量与数量，不携带其他排产单。
        var windows = new LinkedHashMap<ScheduleDTO.Line, List<ScheduleCapacityVO>>();
        for (var line : lines) windows.put(line, window(line.lineId(), plan.bizDate(), HORIZON));
        // 跨线拆分总数仍须受单次一百张限制。
        return optimize(windows, plan.quantity());
    }

    /** 逐日汇集正余量 -> 当天从大到小分配 -> 完成即止，无法排完则整批拒绝。 */
    static List<ScheduleDTO.Placement> optimize(Map<ScheduleDTO.Line, List<ScheduleCapacityVO>> windows, BigDecimal demand) {
        // 按自然日升序，避开休假日及配置停产日。
        var calendar = new TreeMap<LocalDate, List<ScheduleDTO.Placement>>();
        windows.forEach((line, days) -> {
            for (var day : days) {
                if (!day.working()) continue;
                // 有日配置或历史占用时遵守原上限。
                var capacity = day.capacity() == null ? line.capacity() : day.capacity();
                // 先扣除有效单据占用，零余量不能进入试排。
                var free = capacity.subtract(day.occupied());
                if (free.signum() > 0) calendar.computeIfAbsent(day.bizDate(), ignored -> new ArrayList<>())
                        .add(new ScheduleDTO.Placement(line.factoryId(), line.lineId(), day.bizDate(), capacity, day.occupied(), free));
            }
        });
        // 同日按剩余容量降序取线，仅最后一张允许部分占用。
        var rows = new ArrayList<ScheduleDTO.Placement>();
        for (var day : calendar.values()) {
            // 稳定排序保留同量候选线的录入次序。
            day.sort(Comparator.comparing(ScheduleDTO.Placement::quantity).reversed());
            for (var slot : day) {
                // 最后一张只分配剩余需求量。
                var quantity = demand.min(slot.quantity());
                rows.add(new ScheduleDTO.Placement(slot.factoryId(), slot.lineId(), slot.bizDate(), slot.capacity(), slot.occupied(), quantity));
                check(rows.size() <= 100, "单次最多拆分 100 张，请减少本次数量");
                demand = demand.subtract(quantity);
                if (demand.signum() == 0) break;
            }
            if (demand.signum() == 0) break;
        }
        // 不返回无法满足需求的部分结果。
        check(demand.signum() == 0, "未来 365 日跨线产能不足");
        return rows;
    }

    /** 核对产线、日期和数值 -> 拒绝任何错序、缺失或变化的预览。 */
    static void verifyCross(List<ScheduleDTO.Placement> expected, List<ScheduleDTO.Placement> actual) {
        // 确认必须覆盖全部分配。
        check(expected != null && expected.size() == actual.size(), "请重新跨线试排并确认");
        for (int i = 0; i < actual.size(); i++) {
            // 用户实际确认的产线和日期。
            var left = expected.get(i);
            // 事务锁下重新计算的结果。
            var right = actual.get(i);
            // 余量足以重复容纳同一需求时也要校验原占用，不能重放已落库的试排。
            check(left.factoryId().equals(right.factoryId()) && left.lineId().equals(right.lineId())
                    && left.occupied().compareTo(right.occupied()) == 0
                    && left.bizDate().equals(right.bizDate()) && left.capacity().compareTo(right.capacity()) == 0
                    && left.quantity().compareTo(right.quantity()) == 0, "跨线结果已变化，请重新试排");
        }
    }

    /** 锁后重算 -> 复核用户确认 -> 逐张创建，任一失败则全部回滚。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public List<String> splitCross(ScheduleDTO.Cross input) {
        // 使用持锁复算结果保存，禁止直接按用户提交的分单落库。
        var actual = cross(input, true);
        verifyCross(input.days(), actual);
        log.info("生产排产 - 跨线拆分, count: {}", actual.size());
        return actual.stream().map(row -> createDraft(input.plan(),
                new ScheduleDTO.Allocation(row.bizDate(), row.capacity(), row.quantity()), row.factoryId(), row.lineId())).toList();
    }

    /** 验证原草稿与目标线 -> 只接受指定工作日 -> 以差异更新原单，释放原日占用。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String move(ScheduleDTO.Move input) {
        // 甘特调整不可修改需求、生产明细或制单。
        authorize();
        require(allowed(Schedule.permission + "move") && allowed(Schedule.permission + "update")
                && allowed(Schedule.permission + "transfer"));
        for (var key : List.of("quantity", "productionId", "scheduleLocked", "status")) {
            require(fields.canView(Schedule.resource, key));
        }
        // 先锁定有权限的原单，复核生产行和制单。
        var row = supply.shiftTarget(input.id(), input.version());
        // 禁止无实际调整的请求和无权修改的列。
        var values = new LinkedHashMap<String, String>();
        if (!input.bizDate().equals(row.bizDate)) values.put("bizDate", input.bizDate().toString());
        if (!input.factoryId().equals(row.factoryId)) values.put("factoryId", input.factoryId().toString());
        if (!input.lineId().equals(row.lineId)) values.put("lineId", input.lineId().toString());
        check(!values.isEmpty(), "请选择其他日期或生产线");
        for (var key : values.keySet()) fields.requireEdit(Schedule.resource, key);
        // 原线与目标线按同一顺序加锁，避免互换产线时反向等待。
        if (row.lineId < input.lineId()) supply.checkScheduleLine(row.factoryId, row.lineId, true);
        supply.checkScheduleLine(input.factoryId(), input.lineId(), true);
        if (row.lineId > input.lineId()) supply.checkScheduleLine(row.factoryId, row.lineId, true);
        // 仅查询目标当天，未配置且未排产时继承原单容量。
        var day = window(input.lineId(), input.bizDate(), 1).getFirst();
        check(day.working(), "目标日期为休息日");
        var capacity = day.capacity() == null ? row.capacity : day.capacity();
        check(capacity.subtract(day.occupied()).compareTo(row.quantity) >= 0, "目标日期剩余产能不足");
        if (capacity.compareTo(row.capacity) != 0) {
            // 不得借拖动动作绕开容量修改权限。
            fields.requireEdit(Schedule.resource, "capacity");
            values.put("capacity", capacity.toPlainString());
        }
        // 单条带版本更新同时释放旧位置，原动态字段保持不变。
        log.info("生产排产 - 甘特调整, id: {}", input.id());
        return supply.execute(Schedule, "update", new Command(input.id(), input.version(), values, null));
    }

    /** 复核分组与审核或冲销授权 -> 按固定主键顺序执行原单操作，失败整组回滚。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public int processGroup(ScheduleDTO.Group input, boolean release) {
        // 独立授权不能取代原单审核、冲销权限。
        var action = release ? "approve" : "reverse";
        require(allowed(Schedule.permission + "query") && allowed(Schedule.permission + action)
                && allowed(Schedule.permission + (release ? "releaseGroup" : "reverseGroup")));
        for (var key : List.of("status", "productionId", "factoryId", "lineId", "bizDate", "quantity")) {
            require(fields.canView(Schedule.resource, key));
        }
        // 同一原单不能在一组中靠不同版本重复办理。
        check(input.rows().stream().map(ScheduleDTO.Lock::id).distinct().count() == input.rows().size(), "组内排产单重复");
        for (var row : input.rows().stream().sorted(Comparator.comparing(ScheduleDTO.Lock::id)).toList()) {
            // 原单入口复核数据范围、来源、版本、状态、裁剪与报工占用并记录事件。
            supply.execute(Schedule, action, new Command(row.id(), row.version(), null, null));
        }
        log.info("生产排产 - 分组办理, count: {}", input.rows().size());
        return input.rows().size();
    }

    /** 验证原草稿 -> 按生产单、制单、产线顺序加锁 -> 整张移到首个有余量的工作日。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public LocalDate shift(ScheduleDTO.Shift input) {
        authorize();
        require(allowed(Schedule.permission + "shift") && allowed(Schedule.permission + "update")
                && allowed(Schedule.permission + "transfer"));
        for (var key : List.of("quantity", "productionId", "scheduleLocked", "status")) {
            require(fields.canView(Schedule.resource, key));
        }
        fields.requireEdit(Schedule.resource, "bizDate");
        // 原日期不进入搜索区间，避免排除本单占用时误减其他排产。
        var row = supply.shiftTarget(input.id(), input.version());
        check(input.bizDate().isAfter(row.bizDate), "顺延起日应晚于原排产日");
        supply.checkScheduleLine(row.factoryId, row.lineId, true);
        var day = allocate(window(row.lineId, input.bizDate(), HORIZON), row.quantity, row.capacity, true).getFirst();
        var values = new LinkedHashMap<String, String>();
        values.put("bizDate", day.bizDate().toString());
        // 仅日期变化时不要求产能编辑权。目标日期上限不同则按实际变更要求授权。
        if (day.capacity().compareTo(row.capacity) != 0) values.put("capacity", day.capacity().toPlainString());
        supply.execute(Schedule, "update", new Command(input.id(), input.version(), values, null));
        return day.bizDate();
    }

    /** 传递唯一动作和预期版本 -> 复用排产范围、状态检查和事件记录。 */
    public String changeLock(ScheduleDTO.Lock input, boolean locked) {
        return supply.execute(Schedule, locked ? "lock" : "unlock",
                new Command(input.id(), input.version(), null, null));
    }

    /**
     * 按排产列表范围读取 -> 导出可见来源文案 -> 对齐批量读取的动态展示值。
     * @param filter 生产排产的完整列表条件
     * @return 与原单授权一致的排产固定列和动态列
     */
    @Transactional(readOnly = true)
    public ExportData exportRows(SupplyQueryDTO filter) {
        require(allowed(Schedule.permission + "exportPlan"));
        var rows = supply.scheduleRows(filter).stream().map(ScheduleService::exportRow).toList();
        design.fill(Schedule.resource, rows);
        // 完整排产导出的动态值只用于阅读，保留独立动态维护工作簿的规则。
        var columns = design.schema(Schedule.resource).fields().stream().filter(f -> !f.field().detail())
                .map(f -> new ExcelUtil.DynamicColumn(f.field().name() + " [" + f.field().code() + "]",
                        rows.stream().<Object>map(row -> PageWorkbook.reportText(f, row.getExtensions() == null
                                ? null : row.getExtensions().get(f.field().code()))).toList())).toList();
        return new ExportData(rows, columns);
    }

    /** 从已裁剪的单据投影转换 -> 用来源名称替代主键，隐藏字段保持空值。 */
    static ScheduleExcelVO exportRow(Map<String, Object> row) {
        var item = new ScheduleExcelVO();
        item.setId(Long.valueOf(row.get("id").toString()));
        item.setNumber((String) row.get("number"));
        item.setStatus(switch (Objects.toString(row.get("status"), "")) {
            case "DRAFT" -> "草稿";
            case "APPROVED" -> "已审核";
            case "VOID" -> "已作废";
            case "REVERSED" -> "已冲销";
            default -> null;
        });
        if (row.get("scheduleLocked") instanceof Boolean locked) item.setScheduleLocked(locked ? "已锁排" : "未锁排");
        item.setBizDate((String) row.get("bizDate"));
        item.setProductionId((String) row.get("productionIdLabel"));
        item.setMpsLineId((String) row.get("mpsLineIdLabel"));
        item.setFactoryId((String) row.get("factoryIdLabel"));
        item.setLineId((String) row.get("lineIdLabel"));
        item.setCapacity((String) row.get("capacity"));
        item.setQuantity((String) row.get("quantity"));
        item.setRemark((String) row.get("remark"));
        item.setCreateTime((String) row.get("createTime"));
        item.setUpdateTime((String) row.get("updateTime"));
        return item;
    }
}
