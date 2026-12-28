package com.diluxue.diplus.boot.module.business.finance.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.ExcelUtil.DynamicColumn;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.boot.module.business.finance.dao.FinanceDocumentDao;
import com.diluxue.diplus.boot.module.business.finance.dao.FinanceEntryDao;
import com.diluxue.diplus.boot.module.business.finance.domain.dto.FinanceLedgerQueryDTO;
import com.diluxue.diplus.boot.module.business.finance.domain.dto.FinanceLedgerQueryDTO.View;
import com.diluxue.diplus.boot.module.business.finance.domain.entity.FinanceDocument;
import com.diluxue.diplus.boot.module.business.finance.domain.entity.FinanceEntry;
import com.diluxue.diplus.boot.module.business.finance.domain.vo.FinanceLedgerExcelVO;
import com.diluxue.diplus.boot.module.business.finance.domain.vo.FinanceLedgerVO;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.IsoFields;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static com.diluxue.diplus.boot.module.business.finance.service.FinanceService.check;
import static com.diluxue.diplus.boot.module.business.finance.service.FinanceService.granted;
import static com.diluxue.diplus.boot.module.business.finance.service.FinanceService.permit;
import static java.math.BigDecimal.ZERO;

/**
 * 财务流水的只读投影。先核对每种原单和上游授权，再以往来方向、对象类别、对象主键和原币为独立账户。
 * 每笔过账与冲销各出现一次，结算、预收预付核销、费用分配和原单科目行不能再产生发生额。
 * @author DiPlus
 * @since 2026/12/29
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class FinanceLedgerService {
    /** 单次关联查询的主键上限，按财务单主键游标分批。 */
    private static final int BATCH = 500;
    /** 既要能看金额，也要能在原单按时间区分过账和冲销。余额授权包含对象、状态、原币及明细金额。 */
    private static final List<String> REQUIRED = List.of("balance", "postTime", "reverseTime");
    /** 四种视图定位同一账户时均需可见的分组维度。 */
    private static final List<String> DIMENSIONS = List.of("payable", "partnerType", "partnerName", "currencyCode");
    /** 表头与导出共享的列顺序。前端不得以表头访问技术键或自由指定属性路径。 */
    private static final List<String> COLUMNS = List.of(FinanceLedgerQueryDTO.class
            .getAnnotation(PageParam.Headers.class).value());
    /** 列取值使用固定映射，原始精度参与排序。 */
    private static final Map<String, Function<FinanceLedgerVO, ?>> VALUES = Map.ofEntries(
            Map.entry("payable", FinanceLedgerVO::getPayable),
            Map.entry("partnerType", FinanceLedgerVO::getPartnerType),
            Map.entry("partnerName", FinanceLedgerVO::getPartnerName),
            Map.entry("currencyCode", FinanceLedgerVO::getCurrencyCode),
            Map.entry("quarter", FinanceLedgerVO::getQuarter),
            Map.entry("kind", FinanceLedgerVO::getKind),
            Map.entry("number", FinanceLedgerVO::getNumber),
            Map.entry("date", FinanceLedgerVO::getDate),
            Map.entry("eventType", FinanceLedgerVO::getEventType),
            Map.entry("entryTime", FinanceLedgerVO::getEntryTime),
            Map.entry("opening", FinanceLedgerVO::getOpening),
            Map.entry("increase", FinanceLedgerVO::getIncrease),
            Map.entry("decrease", FinanceLedgerVO::getDecrease),
            Map.entry("net", FinanceLedgerVO::getNet),
            Map.entry("closing", FinanceLedgerVO::getClosing),
            Map.entry("baseOpening", FinanceLedgerVO::getBaseOpening),
            Map.entry("baseIncrease", FinanceLedgerVO::getBaseIncrease),
            Map.entry("baseDecrease", FinanceLedgerVO::getBaseDecrease),
            Map.entry("baseNet", FinanceLedgerVO::getBaseNet),
            Map.entry("baseClosing", FinanceLedgerVO::getBaseClosing),
            Map.entry("entries", FinanceLedgerVO::getEntries));

    private final FinanceDocumentDao documents;
    private final FinanceEntryDao entries;
    private final FinanceService finance;
    private final FinanceSources sources;
    private final FieldAccess fields;
    private final DataScopeOperations scopes;
    private final PageDesignService design;

    /** 表头、可见数据及附加原单列构成一次完整的受控工作簿输出。 */
    public record Sheet(List<FinanceLedgerExcelVO> rows, List<String> columns, List<DynamicColumn> dynamic) {}

    /** 校验分页 -> 按完整账户计算余额并筛选 -> 截取当前页并补原单动态值。 */
    @Transactional(readOnly = true)
    public PageResult<FinanceLedgerVO> queryPage(FinanceLedgerQueryDTO query) {
        // 限制页码避免分页工具的整数下标溢出。
        check(query.getPageNum() > 0 && query.getPageNum() <= 1_000_000 && query.getPageSize() > 0, "分页范围无效");
        // 不能先截取一页事件再算期初。
        var page = PageUtil.subListPage(query.getPageNum().intValue(), query.getPageSize().intValue(), find(query, false));
        // 分页工具不填充页长和空结果状态。
        page.setPageSize(query.getPageSize());
        page.setEmptyFlag(page.getList().isEmpty());
        // 明细表头定位原单，汇总行不绑定任一张原单。
        fill(query, page.getList());
        return page;
    }

    /** 按相同条件读取全部行 -> 复核每类来源导出权 -> 转换授权后的固定列和原单动态值。 */
    @Transactional(readOnly = true)
    public Sheet export(FinanceLedgerQueryDTO query) {
        // 查询范围和导出范围都以原单正式授权为准。
        var rows = find(query, true);
        // 空表不触发文件下载。
        check(!rows.isEmpty(), "没有符合条件的往来记录");
        // 只导出该视图实际使用且有权的列。
        var columns = COLUMNS.stream().filter(this::visible)
                .filter(key -> rows.stream().anyMatch(row -> VALUES.get(key).apply(row) != null)).toList();
        // 明确指定单据类型的明细允许带出原单授权动态列。
        var dynamic = new ArrayList<DynamicColumn>();
        if (fill(query, rows)) {
            // 动态值统一按词典与人员来源权限转换为显示文字。
            for (var column : design.schema(query.getKind().resource).fields()) {
                if (column.field().detail()) continue;
                // 单据级字段与流水一一对齐，同单冲销保留对应原单值。
                var code = column.field().code();
                var values = new ArrayList<Object>(rows.size());
                for (var row : rows) {
                    // 未填写字段在原位置留空。
                    values.add(PageWorkbook.display(column, row.getExtensions() == null ? null : row.getExtensions().get(code)));
                }
                // 保留字段标识以区分重复名称。
                dynamic.add(new DynamicColumn(column.field().name() + " [" + code + "]", values));
            }
        }
        // 导出类型复用静态字段授权。
        return new Sheet(rows.stream().map(FinanceLedgerExcelVO::from).toList(), columns, dynamic);
    }

    /** 按确认的财务类型与授权判断 -> 合并同一原单主键 -> 每批只读取一次可见动态值。 */
    private boolean fill(FinanceLedgerQueryDTO query, List<FinanceLedgerVO> rows) {
        if (query.getKind() == null || query.getView() != View.DETAIL || rows.isEmpty()
                || rows.getFirst().getDocumentId() == null) return false;
        for (int i = 0; i < rows.size(); i += BATCH) {
            // 当前批只含已核对归属的财务单。
            var batch = rows.subList(i, Math.min(i + BATCH, rows.size()));
            var headers = new HashMap<Long, FinanceDocument>();
            for (var row : batch) {
                // 不信任浏览器传来的记录键，定位键来自服务端账务查询。
                var doc = new FinanceDocument();
                doc.id = row.getDocumentId();
                headers.put(doc.id, doc);
            }
            // 动态列的字段和选人权限由页面设计服务再次检查。
            design.fill(query.getKind().resource, List.copyOf(headers.values()));
            batch.forEach(row -> row.setExtensions(headers.get(row.getDocumentId()).extensions));
        }
        return true;
    }

    /** 只读取报表当前身份的字段查看权。 */
    private boolean visible(String key) {
        return fields.canView("financeLedger", key);
    }

    /** 顺序核对参与期初和期末的财务类型 -> 在最后一个命中区间截止；明细同秒按流水键判断。 */
    private static void verifyExport(View view, List<FinanceLedgerVO> events, FinanceLedgerVO last) {
        // 期末前的所有贡献均需原单导出权，后续未命中的变动不影响本次导出。
        for (var event : events) {
            if (view == View.DETAIL && ORDER.compare(event, last) > 0) break;
            if (view == View.QUARTER && quarter(event.getEntryTime().toLocalDate()).compareTo(last.getQuarter()) > 0) break;
            // 来源类型来自受控财务枚举。
            permit(granted(FinanceKind.valueOf(event.getKind()).permission + "export"));
        }
    }

    /** 按记账日期计算自然季度，供对账、导出授权和下钻使用。 */
    private static String quarter(LocalDate day) {
        return day.getYear() + "-Q" + day.get(IsoFields.QUARTER_OF_YEAR);
    }

    /** 检查维度与来源权限 -> 收集授权流水 -> 按视图归并 -> 过滤排序后返回。 */
    private List<FinanceLedgerVO> find(FinanceLedgerQueryDTO query, boolean exporting) {
        // 期间和查询动作必须先于原单读取。
        validate(query, exporting);
        // 账户键仅供分组，不输出主键组合。
        var accounts = new LinkedHashMap<List<Object>, List<FinanceLedgerVO>>();
        for (var kind : FinanceKind.values()) {
            // 用户可选择方向与单据类别，两者不能扩大既有权限。
            if (query.getKind() != null && query.getKind() != kind
                    || query.getPayable() != null && query.getPayable() != kind.payable) continue;
            // 混合入口排除无权的来源，显式选择无权类型时直接拒绝。
            if (!granted(kind.permission + "query") || !REQUIRED.stream().allMatch(key -> finance.authorized(kind, key))) {
                permit(query.getKind() == null);
                continue;
            }
            // 按每类单据核对动态筛选权限再查询，未指定来源时不混用字段。
            if (StringUtils.isNotBlank(query.getExtensionFilter())) permit(finance.authorized(kind, "number"));
            // 按受控账户汇集源事件。
            collect(query, kind, accounts);
        }
        // 先在完整时序上算余额，表头筛选或分页不能重置滚动余额。
        var rows = new ArrayList<FinanceLedgerVO>();
        for (var events : accounts.values()) {
            // 先计算期初和滚动余额，再应用表头。与已匹配汇总无关的其他账户不影响导出。
            var matched = summarize(query, events);
            if (query.getHeaderFilters() != null) matched.removeIf(row -> !matches(query, row));
            if (matched.isEmpty()) continue;
            // 导出的余额必须覆盖参与计算的全部源单，不能只复核最后显示的一笔。
            if (exporting) verifyExport(query.getView(), events, matched.getLast());
            rows.addAll(matched);
        }
        // 保证跨账户明细仍按流水记账时间及主键顺序展示。
        if (query.getView() == View.DETAIL) rows.sort(ORDER.reversed());
        if (query.getHeaderSort() != null) sort(query, rows);
        // 文档定位键仅用于来源已可见的原单；往来单位定位不授权时不可从账户维度推断。
        if (!visible("partnerId")) rows.forEach(row -> row.setPartnerId(null));
        // 操作审计不记录客户、条件或金额。
        log.info("往来报表 - 查询完成, view: {}", query.getView());
        return rows;
    }

    /** 校验期间与字段 -> 检查特定视图的附加条件 -> 限制动态筛选来源。 */
    private void validate(FinanceLedgerQueryDTO query, boolean exporting) {
        // 只读页面、导出动作、报表维度与报表字段独立控制。
        permit(granted("finance:ledger:query") && (!exporting || granted("finance:ledger:export")));
        PageUtil.validateHeaders(query);
        // 校验数据库日期范围，阻止非法日期在驱动层被截断。
        check(query.getStartDate().getYear() >= 1000 && query.getEndDate().getYear() <= 9999
                && !query.getStartDate().isAfter(query.getEndDate())
                && !query.getEndDate().isAfter(query.getStartDate().plusYears(5)), "请指定连续且不超过五年的记账区间");
        // 同类对象可能重名，精确下钻必须携带类型。
        check(query.getPartnerId() == null || query.getPartnerType() != null, "定位往来单位时请指定往来类型");
        permit(DIMENSIONS.stream().allMatch(this::visible) && (query.getPartnerId() == null || visible("partnerId")));
        // 报表不能按隐藏的来源、时间或季度维度筛查。
        permit(query.getKind() == null && query.getView() != View.ACTIVITY || visible("kind"));
        permit(query.getView() != View.DETAIL || visible("entryTime"));
        permit(query.getView() != View.QUARTER || visible("quarter"));
        if (Boolean.TRUE.equals(query.getZeroHidden())) {
            // 筛除零余额需要期末查看权。
            check(query.getView() == View.BALANCE || query.getView() == View.QUARTER, "仅余额表和季度对账可隐藏零余额");
            permit(visible("closing"));
        }
        if (StringUtils.isNotBlank(query.getExtensionFilter())) {
            // 原单动态条件不能用于混合来源的余额或没有原单定位的场景。
            check(query.getView() == View.DETAIL && query.getKind() != null, "动态筛选需要先在台账中指定原单类型");
            permit(visible("number"));
        }
    }

    /** 按单头主键游标读取 -> 验证对象、币种与原始来源 -> 将过账、冲销归入独立账户。 */
    private void collect(FinanceLedgerQueryDTO query, FinanceKind kind,
                         Map<List<Object>, List<FinanceLedgerVO>> accounts) {
        // 各财务类型单独游标，不按物理共表混查其他范围。
        Long before = null;
        do {
            // 受控值全部由 MP 绑定。冲销过的单据保留原正向流水。
            var wrapper = Wrappers.lambdaQuery(FinanceDocument.class)
                    .eq(FinanceDocument::getKind, kind.name())
                    .in(FinanceDocument::getStatus, FinanceKind.Status.POSTED.name(), FinanceKind.Status.REVERSED.name())
                    .eq(query.getPartnerType() != null, FinanceDocument::getPartnerType, query.getPartnerType() == null ? null : query.getPartnerType().name())
                    .eq(query.getPartnerId() != null, FinanceDocument::getPartnerId, query.getPartnerId())
                    .eq(StringUtils.isNotBlank(query.getCurrencyCode()), FinanceDocument::getCurrencyCode, query.getCurrencyCode())
                    .lt(before != null, FinanceDocument::getId, before).orderByDesc(FinanceDocument::getId);
            // 传入前已确认唯一来源类型，限制动态字段必须可见且可筛选。
            if (StringUtils.isNotBlank(query.getExtensionFilter())) design.restrict(wrapper, kind.resource, query.getExtensionFilter());
            // 与往来余额一致，只用单据正式部门和本人范围，人员扩展的只读权限不获得额外财务统计。
            var batch = documents.selectPage(new Page<>(1, BATCH, false),
                    scopes.query(wrapper, kind.scope, FinanceDocument::getDepartmentId)).getRecords();
            if (batch.isEmpty()) break;
            // 先按父单范围查询流水，再按档案与被抵扣单据权限移除不可追溯的记录。
            var events = entries.movements(batch.stream().map(FinanceDocument::getId).toList(), query.getEndDate(),
                    query.getView() == View.ACTIVITY ? query.getStartDate() : null);
            if (!events.isEmpty()) {
                // 已经按单头主键过滤，科目行和核销记录不进入流水数量。
                var relevant = events.stream().map(FinanceEntry::getDocumentId).collect(Collectors.toSet());
                var allowed = readable(query, kind, batch.stream().filter(doc -> relevant.contains(doc.id)).toList());
                for (var event : events) {
                    // 关联档案失权不应凭历史快照继续计入。
                    var row = allowed.get(event.documentId);
                    if (row == null) continue;
                    // 维度与动作从数据库取值，不从前端继承。
                    row = movement(kind, row, event);
                    var key = List.<Object>of(row.getPayable(), row.getPartnerType(), row.getPartnerId(),
                            row.getCurrencyCode(), query.getView() == View.ACTIVITY ? kind.name() : "");
                    accounts.computeIfAbsent(key, ignored -> new ArrayList<>()).add(row);
                }
            }
            // 满批时继续向更小主键读取。
            before = batch.size() < BATCH ? null : batch.getLast().id;
        } while (before != null);
    }

    /** 按往来类型隔离同号对象 -> 批量查名称、币种 -> 对每张关联单核对上游可见性。 */
    private Map<Long, FinanceLedgerVO> readable(FinanceLedgerQueryDTO query, FinanceKind kind, List<FinanceDocument> batch) {
        // 来源单号和业务日期可独立撤权，不影响其他授权金额。
        boolean number = visible("number") && finance.authorized(kind, "number");
        boolean date = visible("date") && finance.authorized(kind, "date");
        // 名称仅来自当前可见档案，绝不用受限主键拼显示值。
        var result = new HashMap<Long, FinanceLedgerVO>();
        for (var group : batch.stream().collect(Collectors.groupingBy(FinanceDocument::getPartnerType)).entrySet()) {
            // 对象和历史币种都使用原单查询采用的档案标签权限。
            var names = sources.names(kind, "partnerId", group.getKey(), group.getValue().stream()
                    .map(FinanceDocument::getPartnerId).distinct().toList(), false);
            var currencies = sources.names(kind, "currencyId", null, group.getValue().stream()
                    .map(FinanceDocument::getCurrencyId).distinct().toList(), false);
            // 先排除无关对象，未命中记账期间或名称的原单不触发下游来源查询。
            var candidates = group.getValue().stream().filter(doc -> StringUtils.isNotBlank(names.get(doc.partnerId))
                    && currencies.containsKey(doc.currencyId) && (StringUtils.isBlank(query.getPartnerName())
                    || StringUtils.containsIgnoreCase(names.get(doc.partnerId), query.getPartnerName().strip()))).toList();
            var readable = finance.ledgerReadable(kind, candidates);
            for (var doc : candidates) {
                // 单头来源权限与档案身份分别复核。
                if (!readable.contains(doc.id)) continue;
                var label = names.get(doc.partnerId);
                // 保留当前批次中的授权标签，冲销与原过账复用同一档案身份。
                var row = new FinanceLedgerVO();
                row.setPayable(kind.payable);
                row.setPartnerType(doc.partnerType);
                row.setPartnerId(doc.partnerId);
                row.setPartnerName(label);
                row.setCurrencyCode(doc.currencyCode);
                row.setKind(kind.name());
                row.setNumber(number ? doc.number : null);
                row.setDocumentId(number && visible("kind") ? doc.id : null);
                row.setDate(date ? doc.date : null);
                result.put(doc.id, row);
            }
        }
        return result;
    }

    /** 原单授权值 -> 绑定实际记账时间、带符号原币和已记账的本币。 */
    private FinanceLedgerVO movement(FinanceKind kind, FinanceLedgerVO doc, FinanceEntry event) {
        // 显式复制已可见的身份，不能用后来的汇率重算历史流水。
        var row = account(doc);
        row.setId(event.id.toString());
        row.setDocumentId(doc.getDocumentId());
        row.setNumber(doc.getNumber());
        row.setDate(doc.getDate());
        row.setKind(doc.getKind());
        row.setEntryTime(event.getCreateTime());
        row.setEventType(event.eventType);
        row.setNet(event.amount);
        // 本币需要原单汇率及本币合计授权；没有授权不能用零值补齐。
        row.setBaseNet(finance.authorized(kind, "baseAmount") ? event.baseAmount : null);
        return row;
    }

    /** 复制分组键 -> 不把代表单据的单号、日期或扩展值泄漏到汇总行。 */
    private static FinanceLedgerVO account(FinanceLedgerVO source) {
        // 账户维度完全相同的流水才能在一行中滚动。
        var row = new FinanceLedgerVO();
        row.setId(source.getId());
        row.setPayable(source.getPayable());
        row.setPartnerType(source.getPartnerType());
        row.setPartnerId(source.getPartnerId());
        row.setPartnerName(source.getPartnerName());
        row.setCurrencyCode(source.getCurrencyCode());
        return row;
    }

    /** 同秒发生的过账与冲销按实际流水主键确定先后。 */
    private static final Comparator<FinanceLedgerVO> ORDER = Comparator.comparing(FinanceLedgerVO::getEntryTime)
            .thenComparingLong(row -> Long.parseLong(row.getId()));

    /**
     * 单账户的四种报表共用同一段流水。
     * 执行流程：按时序累加期初 -> 按每笔、自然季度或整个区间切片 -> 逐段结转 -> 过滤零余额。
     * @param query 已验证的期间与视图
     * @param events 同一授权账户内截至期末的流水，按发生额视图查询时已按单据种类分开
     * @return 期间内可展示的记录，本币缺权时余额不作部分求和
     */
    static List<FinanceLedgerVO> summarize(FinanceLedgerQueryDTO query, List<FinanceLedgerVO> events) {
        // 空账户不生成零占位。
        if (events.isEmpty()) return List.of();
        // 先顺序计算余额，显示排序放在全部账户计算完以后。
        events.sort(ORDER);
        var rows = new ArrayList<FinanceLedgerVO>();
        // 期初包含首日零点以前的过账与冲销，不使用原单当前状态回溯。
        BigDecimal opening = ZERO;
        BigDecimal baseOpening = ZERO;
        int from = 0;
        while (from < events.size() && events.get(from).getEntryTime().toLocalDate().isBefore(query.getStartDate())) {
            // 授权不足的本币余额沿后续期间保持未知。
            var previous = events.get(from++);
            opening = opening.add(previous.getNet());
            baseOpening = add(baseOpening, previous.getBaseNet());
        }
        // 整个区间没有发生额时，余额仍需列示历史结余。
        boolean detail = query.getView() == View.DETAIL;
        boolean quarterly = query.getView() == View.QUARTER;
        boolean activity = query.getView() == View.ACTIVITY;
        // 只有季度报表需要依次跨过没有流水的期间。
        LocalDate cursor = query.getStartDate();
        while (!cursor.isAfter(query.getEndDate())) {
            // 自然季度的首末段只计选定日期，不能越界计入下一季。
            LocalDate next = quarterly ? cursor.withDayOfMonth(1).plusMonths(3 - (cursor.getMonthValue() - 1) % 3)
                    : query.getEndDate().plusDays(1);
            // 明细每段一笔，其他视图按期间汇总所有事件。
            int to = from;
            while (to < events.size() && events.get(to).getEntryTime().toLocalDate().isBefore(next)) {
                to++;
                if (detail) break;
            }
            if (from == to && (detail || activity)) break;
            if (to > 0) {
                // 未发生过任何授权事件的早期季度不输出虚构账户。
                var row = detail ? events.get(from) : account(events.getFirst());
                if (activity) row.setKind(events.getFirst().getKind());
                if (quarterly) {
                    // 以自然季度构造独立行标识，供表格选中及下钻。
                    row.setQuarter(quarter(cursor));
                    row.setId(row.getId() + "-" + row.getQuarter());
                }
                // 汇总当前切片，空季度的发生额为零，保留前一期余额。
                total(row, events.subList(from, to), opening, baseOpening);
                opening = row.getClosing();
                baseOpening = row.getBaseClosing();
                if (activity) {
                    // 按单据类型汇总的发生额不能冒充完整账户余额。
                    row.setOpening(null);
                    row.setClosing(null);
                    row.setBaseOpening(null);
                    row.setBaseClosing(null);
                }
                if (!Boolean.TRUE.equals(query.getZeroHidden()) || opening.signum() != 0) rows.add(row);
            }
            // 每个事件只进入一个切片。明细继续消费同一期间内的下一笔。
            from = to;
            if (!detail) cursor = next;
        }
        return rows;
    }

    /** 读取两笔本币贡献 -> 任一来源无权则整项不可显示，不以部分合计冒充完整结果。 */
    private static BigDecimal add(BigDecimal left, BigDecimal right) {
        return left == null || right == null ? null : left.add(right);
    }

    /** 保留原精度 -> 去除冗余小数位，避免整十金额转科学计数法。 */
    private static BigDecimal plain(BigDecimal amount) {
        if (amount == null) return null;
        // 金额来自已记账的数据库定点数，不经浮点数。
        var stripped = amount.stripTrailingZeros();
        return stripped.scale() < 0 ? stripped.setScale(0) : stripped;
    }

    /** 逐笔拆分正负变动 -> 推导带符号净额与期末，明细行保留当前流水身份。 */
    private static void total(FinanceLedgerVO row, List<FinanceLedgerVO> events, BigDecimal opening, BigDecimal baseOpening) {
        // 减少额以正数列示，净额等于增加减去减少。
        BigDecimal increase = ZERO;
        BigDecimal decrease = ZERO;
        BigDecimal baseIncrease = ZERO;
        BigDecimal baseDecrease = ZERO;
        for (var event : events) {
            // 正负号已在原单过账时确定，预付、预收、收付款和冲销不得再次取反。
            increase = increase.add(event.getNet().max(ZERO));
            decrease = decrease.add(event.getNet().min(ZERO).negate());
            // 本币任一笔不可见时，整段本币发生额均不可见。
            var base = event.getBaseNet();
            baseIncrease = add(baseIncrease, base == null ? null : base.max(ZERO));
            baseDecrease = add(baseDecrease, base == null ? null : base.min(ZERO).negate());
        }
        // 余额始终按原币和本币分别计算。
        row.setEntries(events.size());
        row.setOpening(plain(opening));
        row.setIncrease(plain(increase));
        row.setDecrease(plain(decrease));
        row.setNet(plain(increase.subtract(decrease)));
        row.setClosing(plain(opening.add(row.getNet())));
        row.setBaseOpening(plain(baseOpening));
        row.setBaseIncrease(plain(baseIncrease));
        row.setBaseDecrease(plain(baseDecrease));
        row.setBaseNet(baseIncrease == null ? null : plain(baseIncrease.subtract(baseDecrease)));
        row.setBaseClosing(plain(add(baseOpening, row.getBaseNet())));
    }

    /** 匹配已授权的显示值与原始编码，金额采用用户看到的十进制格式。 */
    private static boolean matches(FinanceLedgerQueryDTO query, FinanceLedgerVO row) {
        for (var filter : query.getHeaderFilters()) {
            // 白名单与权限由 PageUtil 在查询入口验证。
            var raw = VALUES.get(filter.getField()).apply(row);
            if (raw == null) return false;
            // 显示名称和原始枚举编码均支持包含匹配。
            String formatted = FinanceLedgerExcelVO.text(filter.getField(), raw);
            if (!StringUtils.containsIgnoreCase(formatted, filter.getTerm())
                    && !StringUtils.containsIgnoreCase(raw.toString(), filter.getTerm())) return false;
        }
        return true;
    }

    /** 匹配表头类型 -> 精确数字排序或文字排序，不可见的来源值不参与排序。 */
    private static void sort(FinanceLedgerQueryDTO query, List<FinanceLedgerVO> rows) {
        // 升降序不影响空值始终置末的规则。
        var order = query.getHeaderSort();
        var getter = VALUES.get(order.getField());
        // 金额与笔数按数字排序，时间和其他枚举按其格式化文字排序。
        Comparator<Object> comparison = (left, right) -> left instanceof Number
                ? new BigDecimal(left.toString()).compareTo(new BigDecimal(right.toString()))
                : String.CASE_INSENSITIVE_ORDER.compare(FinanceLedgerExcelVO.text(order.getField(), left),
                        FinanceLedgerExcelVO.text(order.getField(), right));
        rows.sort(Comparator.comparing(getter, Comparator.nullsLast(order.getAsc() ? comparison : comparison.reversed())));
    }
}
