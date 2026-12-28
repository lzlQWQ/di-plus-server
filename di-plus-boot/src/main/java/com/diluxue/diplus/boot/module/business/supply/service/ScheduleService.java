package com.diluxue.diplus.boot.module.business.supply.service;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.schedule.dao.ScheduleCapacityDao;
import com.diluxue.diplus.boot.module.business.schedule.domain.dto.ScheduleDTO;
import com.diluxue.diplus.boot.module.business.schedule.domain.entity.ScheduleCapacityEntity;
import com.diluxue.diplus.boot.module.business.schedule.domain.vo.ScheduleCapacityVO;
import com.diluxue.diplus.boot.module.business.schedule.domain.vo.ScheduleExcelVO;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.dto.SupplyQueryDTO;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.workday.service.WorkdayService;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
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
        return window(input.lineId(), input.startDate(), (int) days);
    }

    /** 读取日历 -> 批量汇总有效占用 -> 合并按日配置和历史排产上的容量。 */
    private List<ScheduleCapacityVO> window(Long line, LocalDate start, int span) {
        // 只读调用日历，拒绝缺少来源查询或日期性质权限的用户。
        check(!start.isAfter(LAST), "排产日期无效");
        int count = (int) Math.min(span, ChronoUnit.DAYS.between(start, LAST) + 1);
        var end = start.plusDays(count - 1L);
        var closed = calendar.closedDates(start, end);
        // 已排汇总只返回当日总量，避免跨部门泄露生产行。
        var used = usage(line, start, end);
        var settings = settings(line, start, end);
        var output = new ArrayList<ScheduleCapacityVO>(count);
        for (int day = 0; day < count; day++) {
            // 历史未设置日期继续沿用当日排产容量。
            var date = start.plusDays(day);
            var setting = settings.get(date);
            var current = used.get(date);
            var occupied = current == null ? BigDecimal.ZERO : current.quantity;
            var limit = setting != null ? setting.getCapacity() : current == null ? null : current.capacity;
            boolean open = !closed.contains(date);
            // 休息日不支持再次排产，但保留原历史占用供核查。
            var remaining = !open ? BigDecimal.ZERO : limit == null ? null : limit.subtract(occupied).max(BigDecimal.ZERO);
            output.add(new ScheduleCapacityVO(setting == null ? null : setting.getId(),
                    setting == null ? null : setting.getVersion(), date, limit, occupied, remaining, open));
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
            if (!adding && row.capacity().compareTo(prior.getCapacity()) == 0) continue;
            var change = new ScheduleCapacityEntity();
            change.setCapacity(row.capacity());
            RequestUtil.verifyCurrentSession();
            if (adding) {
                // 产线归属已锁定，主键交由框架分配。
                change.setFactoryId(input.factoryId());
                change.setLineId(input.lineId());
                change.setBizDate(row.bizDate());
                change.setVersion(0);
                check(save(change), "日产能未能保存");
            } else {
                // 既有配置只更新容量，以客户持有的版本执行乐观锁更新。
                change.setId(prior.getId());
                change.setVersion(row.version());
                check(updateById(change), "日产能已被修改，请刷新");
            }
            count++;
        }
        return count;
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
        supply.checkScheduleLine(input.factoryId(), input.lineId(), lock);
        return allocate(window(input.lineId(), input.bizDate(), HORIZON), input.quantity(), input.capacity(), false);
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
            // 只从请求带入已核验的来源和说明，单号、日分配量由服务端决定。
            var values = new LinkedHashMap<String, String>();
            values.put("productionId", input.productionId().toString());
            values.put("factoryId", input.factoryId().toString());
            values.put("lineId", input.lineId().toString());
            if (input.mpsLineId() != null) values.put("mpsLineId", input.mpsLineId().toString());
            if (input.remark() != null && !input.remark().isBlank()) values.put("remark", input.remark());
            values.put("bizDate", row.bizDate().toString());
            values.put("capacity", row.capacity().toPlainString());
            values.put("quantity", row.quantity().toPlainString());
            // 每一张都走原子分配和逐字段授权，任一条被拒绝时整个事务回滚。
            keys.add(supply.execute(Schedule, "add", new Command(null, null, values, input.extensions())));
        }
        return keys;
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

    /** 按列表作用域读取 -> 仅导出可见来源文案 -> 对齐批量读取的动态列。 */
    @Transactional(readOnly = true)
    public ExportData exportRows(SupplyQueryDTO filter) {
        require(allowed(Schedule.permission + "exportPlan"));
        var rows = supply.scheduleRows(filter).stream().map(ScheduleService::exportRow).toList();
        design.fill(Schedule.resource, rows);
        var columns = design.schema(Schedule.resource).fields().stream().filter(f -> !f.field().detail())
                .map(f -> new ExcelUtil.DynamicColumn(f.field().name() + " [" + f.field().code() + "]",
                        rows.stream().<Object>map(row -> PageWorkbook.display(f, row.getExtensions() == null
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
