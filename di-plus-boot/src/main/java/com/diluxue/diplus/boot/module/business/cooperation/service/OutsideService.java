package com.diluxue.diplus.boot.module.business.cooperation.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.ExcelUtil.DynamicColumn;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.cooperation.controller.admin.OutsideController.Query;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationDocumentDao;
import com.diluxue.diplus.boot.module.business.cooperation.dao.OutsideDao;
import com.diluxue.diplus.boot.module.business.cooperation.dao.OutsideDao.Movement;
import com.diluxue.diplus.boot.module.business.cooperation.dao.OutsideDao.Pick;
import com.diluxue.diplus.boot.module.business.cooperation.dao.OutsideDao.Totals;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationDocument;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationLine;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.OutsideEventEntity;
import com.diluxue.diplus.boot.module.business.cooperation.domain.vo.OutsideExcelVO;
import com.diluxue.diplus.boot.module.business.cooperation.domain.vo.OutsideVO;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyKind;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import com.diluxue.diplus.boot.module.business.reportnote.domain.dto.ReportNoteDTO;
import com.diluxue.diplus.boot.module.business.reportnote.service.ReportNotes;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import static com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind.consume;
import static com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind.refund;
import static com.diluxue.diplus.boot.module.business.cooperation.service.CooperationService.granted;

/**
 * 外协在外量独立于仓内实存。以授权领料行为主记录，核销不重复动仓，退料入仓由外协库存流程办理。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class OutsideService {
    /** 台账的独立只读目录。 */
    private static final String RESOURCE = "cooperationOutside";
    /** 实际过账时间按系统时区展示，业务日期仅用于筛选领料。 */
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    /** 单次批量装载来源的行数，避免逐笔读取生产订单、材料及库位。 */
    private static final int CHUNK = 500;
    /** 单工作表扣除表头后可用的最大行数。 */
    private static final int MAX_ROWS = 1_048_575;
    /** 只允许已裁剪的台账展示列，排除技术主键、流水列和其他单据的字段。 */
    private static final Map<String, Function<OutsideVO, String>> COLUMNS = Map.ofEntries(
            Map.entry("factoryName", OutsideVO::getFactoryName), Map.entry("materialName", OutsideVO::getMaterialName),
            Map.entry("batch", OutsideVO::getBatch), Map.entry("unit", OutsideVO::getUnit),
            Map.entry("balance", OutsideVO::getBalance), Map.entry("reserved", OutsideVO::getReserved),
            Map.entry("available", OutsideVO::getAvailable), Map.entry("quantity", OutsideVO::getQuantity),
            Map.entry("returned", OutsideVO::getReturned), Map.entry("consumed", OutsideVO::getConsumed),
            Map.entry("lossQuantity", OutsideVO::getLossQuantity), Map.entry("warehouseName", OutsideVO::getWarehouseName),
            Map.entry("spec", OutsideVO::getSpec), Map.entry("number", OutsideVO::getNumber),
            Map.entry("date", OutsideVO::getDate), Map.entry("sourceNumber", OutsideVO::getSourceNumber),
            Map.entry("kind", row -> row.kind == null ? null : CooperationKind.valueOf(row.kind).title));
    private final OutsideDao ledger;
    private final CooperationDocumentDao documents;
    private final SupplyDao supply;
    private final CooperationReferences references;
    private final CooperationAllocation allocation;
    private final CooperationStock stock;
    private final DataScopeResolver resolver;
    private final DataScopeOperations scopes;
    private final FieldAccess fields;
    private final PageDesignService design;
    /** 备注使用单独的资源与版本，不得更新领料行。 */
    private static final String NOTE = "cooperationOutsideNote";
    private final ReportNotes notes;

    /** 整份授权投影的固定列与原领料单授权的动态列。 */
    public record Sheet(List<OutsideExcelVO> rows, List<DynamicColumn> columns) {}

    /**
     * 单头已完成版本校验 -> 按原领料行固化本次退料、实耗及损耗 -> 任一行失败回滚整单。
     * 领料历史取原仓流水，不重复写入。单据版本和明细行唯一索引防止同一次过账重复落账。
     */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void record(CooperationKind kind, CooperationDocument doc, List<CooperationLine> rows, String action) {
        // 仅允许外协退料或核销的真实过账、冲销回调。
        check(kind.outside() && kind.name().equals(doc.kind) && ("post".equals(action) || "reverse".equals(action)),
                "在外流水的单据或动作不正确");
        for (var row : rows) {
            // 防止把其他单的明细登记在本单，领料行对应关系由上游加锁核验。
            check(doc.id.equals(row.documentId) && row.sourceLineId != null, "请重新核对领料行归属");
            // 记录与本次过账版本一致的实际值，冲销后修改单据不影响历史。
            var event = new OutsideEventEntity();
            event.documentId = doc.id;
            event.lineId = row.id;
            event.pickLineId = row.sourceLineId;
            event.version = doc.version;
            event.action = action;
            event.quantity = row.quantity;
            event.lossQuantity = kind == consume && row.lossQuantity != null ? row.lossQuantity : BigDecimal.ZERO;
            // 使用 MyBatis-Plus 的全局雪花主键及当前身份审计填充。
            check(ledger.insert(event) == 1, "在外库存流水写入失败");
        }
    }

    /** 只记录固定文案 -> 业务异常阻止伪成功，不暴露无权单据。 */
    private static void check(boolean valid, String message) {
        if (valid) return;
        // 不记录筛选值或业务明细。
        log.error("外协在外库存 - 校验失败，原因: {}", message);
        throw new BusinessException(UserErrorCode.PARAM_ERROR, message);
    }

    /** 缺少权限或来源不存在 -> 统一拒绝，避免主键探测。 */
    private static void require(boolean valid) {
        if (valid) return;
        // 无权和越界使用相同审计摘要。
        log.error("外协在外库存 - 拒绝访问，原因: {}", "来源或范围不可读");
        throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对台账、领料、原仓及来源权限");
    }

    /** 按台账授权逐列核对 -> 限定读操作，不推导其他模块的查看权限。 */
    private boolean see(String key) {
        // 该检查同样作用于筛选和导出。
        return fields.canView(RESOURCE, key);
    }

    /** 校验类型白名单 -> 仅允许单一领料类型使用来源动态条件 -> 校验可见筛选项。 */
    private CooperationKind validate(Query query) {
        // 无权列不接受筛选，避免通过总条数探测。
        require(granted("cooperation:outside:query") && granted("basic:warehouse:query")
                && (StringUtils.isBlank(query.factory()) || see("factoryName"))
                && (StringUtils.isBlank(query.warehouse()) || see("warehouseName"))
                && (!Boolean.TRUE.equals(query.hideZero()) || see("balance"))
                && (query.dateStart() == null && query.dateEnd() == null || see("date"))
                && (StringUtils.isBlank(query.keyword()) || see("number") || see("sourceNumber")
                        || see("materialName") || see("batch")));
        // 日期区间按单据业务日包含两个端点。
        check(query.dateStart() == null || query.dateEnd() == null || !query.dateStart().isAfter(query.dateEnd()),
                "领料开始日期不能晚于结束日期");
        check(query.sourceSort() == null && query.sourceAsc() == null
                || StringUtils.isNotBlank(query.sourceSort()) && query.sourceAsc() != null
                && query.headerSort() == null, "请选择一种排序并指定方向");
        if (StringUtils.isBlank(query.kind())) {
            // 不允许同一动态键在多个资源间混用授权。
            check(StringUtils.isBlank(query.extensionFilter()) && query.sourceSort() == null,
                    "请先选择领料类型再筛选或排序动态字段");
            return null;
        }
        // 只接受根领料枚举，不能把普通加工或收货单当成领料。
        require(see("kind"));
        for (var kind : CooperationKind.values()) {
            if (kind.pick() && kind.name().equals(query.kind())) return kind;
        }
        // 请求并非合法的领料类型。
        log.error("外协在外库存 - 查询拒绝，原因: {}", "无效领料类型");
        throw new BusinessException(UserErrorCode.PARAM_ERROR, "请选择有效的领料类型");
    }

    /** 执行流程：复核领料明细组、来源链、工厂与物料档案 -> 缺任一引用则不展示该类。 */
    private boolean readable(CooperationKind kind) {
        // 仅使用类型确定的工单类别，不使用客户端声明的来源。
        var parent = CooperationKind.valueOf(kind.source);
        // 发料仓及物料本身需在相应档案范围内，标签在批量投影时再核验。
        return granted(kind.permission + "query") && fields.canView(kind.resource, "status")
                && fields.canView(kind.resource, "quantity") && allocation.visible(kind, "sourceLineId")
                && references.visible(parent, "factoryId") && references.visible(parent, "materialId")
                && references.visible(kind, "warehouseId") && references.visible(kind, "materialId");
    }

    /** 过滤原发料仓及授权业务日期 -> 按类别分别叠加普通范围及人员只读范围 -> 附加来源动态条件。 */
    private LambdaQueryWrapper<CooperationDocument> pickups(CooperationKind selected, Query query, boolean export) {
        // 混合台账排除不可读类型。明确指定无权领料类型时拒绝查询。
        var kinds = new ArrayList<CooperationKind>();
        for (var kind : CooperationKind.values()) {
            if (!kind.pick() || selected != null && kind != selected) continue;
            if (!readable(kind)) {
                require(selected == null);
                continue;
            }
            // 不允许使用无权日期筛选反查领料。
            if ((query.dateStart() != null || query.dateEnd() != null) && !fields.canView(kind.resource, "date")) continue;
            kinds.add(kind);
        }
        if (kinds.isEmpty()) return null;
        // 仓库范围取当前身份，个人关联查看不能越过仓库。
        var warehouse = resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY);
        // 没有仓库时不允许空集合被翻译成不限仓。
        if (warehouse.kind() != ResolvedDataScope.Kind.ALL && (warehouse.kind() != ResolvedDataScope.Kind.WAREHOUSES
                || warehouse.warehouseIds().isEmpty())) return null;
        // 单据类别与各自数据范围同组，外层始终校验原发料仓和日期。
        var wrapper = Wrappers.lambdaQuery(CooperationDocument.class)
                .in(warehouse.kind() == ResolvedDataScope.Kind.WAREHOUSES, CooperationDocument::getWarehouseId, warehouse.warehouseIds())
                .ge(query.dateStart() != null, CooperationDocument::getDate, query.dateStart())
                .le(query.dateEnd() != null, CooperationDocument::getDate, query.dateEnd())
                .and(group -> kinds.forEach(kind -> group.or(branch -> {
                    branch.eq(CooperationDocument::getKind, kind.name());
                    // 人员关联只读权限不可用于导出。
                    if (export) scopes.query(branch, kind.scope, CooperationDocument::getDepartmentId);
                    else scopes.read(branch, kind.scope, CooperationDocument::getDepartmentId);
                })));
        // 只允许单一来源的扩展条件，动态筛选权限仍由页面设计服务校验。
        if (selected != null && StringUtils.isNotBlank(query.extensionFilter())) {
            design.restrict(wrapper, selected.resource, query.extensionFilter());
        }
        return wrapper;
    }

    /** 执行流程：按原单头归属查工单 -> 批量读取工厂及物料标签 -> 回填来源行引用的核验结果。 */
    private Map<Long, CooperationDocument> parents(CooperationKind kind, List<CooperationDocument> heads,
                                                  List<CooperationLine> rows) {
        // 上游查询与外协明细的来源检查保持一致，不能借关联人员的额外展示权自动转单。
        var parent = CooperationKind.valueOf(kind.source);
        // 仅允许当前领料行实际引用的加工单。
        var wrapper = Wrappers.lambdaQuery(CooperationDocument.class)
                .select(CooperationDocument::getId, CooperationDocument::getFactoryId, CooperationDocument::getNumber)
                .eq(CooperationDocument::getKind, parent.name())
                .in(CooperationDocument::getId, heads.stream().map(CooperationDocument::getSourceId).distinct().toList())
                .orderByDesc(CooperationDocument::getCreateTime, CooperationDocument::getId);
        // 工厂、仓库、材料以及来源行都通过原有请求级授权缓存批量加载。
        var source = documents.selectList(scopes.query(wrapper, parent.scope, CooperationDocument::getDepartmentId));
        references.preload(parent, source, List.of());
        references.preload(kind, heads, rows);
        allocation.preload(kind, heads, rows);
        // 主键映射仅在本次加载使用。
        return source.stream().collect(Collectors.toMap(CooperationDocument::getId, Function.identity()));
    }

    /** 按已核准原仓和领料上的物料交叉验证 -> 批量取库存批号和单位，禁止反查采购单。 */
    private Map<Long, SupplyRecord> lots(CooperationKind kind, List<CooperationLine> rows) {
        // 批号还受库存台账与原领料批次字段控制。
        if (!stock.visible(kind) || !see("batch") && !see("unit")) return Map.of();
        // 只取真实领料批次，状态变更不重写历史单位。通过类型区分采购入库和内部批次。
        var query = Wrappers.lambdaQuery(SupplyRecord.class)
                .select(SupplyRecord::getId, SupplyRecord::getKind, SupplyRecord::getLotId, SupplyRecord::getWarehouseId,
                        SupplyRecord::getMaterialId, SupplyRecord::getBatch, SupplyRecord::getUnit)
                .in(SupplyRecord::getId, rows.stream().map(CooperationLine::getStockId).distinct().toList())
                .in(SupplyRecord::getKind, SupplyKind.Inbound.name(), SupplyRecord.PROCESSED_LOT, SupplyRecord.STOCK_LOT);
        // 逐行投影时仍检查仓库、批次、物料三者匹配。
        return supply.selectList(query).stream().collect(Collectors.toMap(SupplyRecord::getId, Function.identity()));
    }

    /** 复核所有原始引用 -> 按列裁剪领料和库存维度 -> 只在授权文本中执行搜索。 */
    private OutsideVO project(CooperationDocument doc, CooperationDocument parent, CooperationLine line,
                              SupplyRecord lot, Query query) {
        // 缺少来源行或越过工厂范围时，不能让本行进入计数或下钻集合。
        var kind = CooperationKind.valueOf(doc.kind);
        if (parent == null || allocation.label(kind, "sourceLineId", line.sourceLineId) == null) return null;
        // 复用档案授权的编码与名称，不拼接任何仓库或人员主键。
        var source = CooperationKind.valueOf(kind.source);
        var factory = references.label(source, "factoryId", parent.factoryId);
        var warehouse = references.label(kind, "warehouseId", doc.warehouseId);
        var material = references.label(kind, "materialId", line.materialId);
        if (factory == null || warehouse == null || material == null) return null;
        // 仅在拥有相应字段时启用工厂、仓库快速搜索。
        if (!matches(factory, query.factory()) || !matches(warehouse, query.warehouse())) return null;
        // 技术主键仅供按当前行办理退料、核销或查看原单。
        var row = new OutsideVO();
        row.id = line.id.toString();
        row.documentId = doc.id.toString();
        if (see("number") && fields.canView(kind.resource, "number")) row.number = doc.number;
        if (see("kind")) row.kind = kind.name();
        if (see("date") && fields.canView(kind.resource, "date")) row.date = doc.date.toString();
        if (see("sourceNumber")) row.sourceNumber = parent.number;
        if (see("factoryName")) row.factoryName = factory;
        if (see("warehouseName")) row.warehouseName = warehouse;
        if (see("materialName")) row.materialName = material;
        // 规格来源于工单，不能超出任一层的列授权。
        if (row.materialName != null && see("spec") && fields.canView(kind.resource, "spec")
                && fields.canView(source.resource, "spec")) row.spec = line.spec;
        // 库存权限与本行物料、仓库同时满足才可使用该库存批次。
        if (lot != null && lot.id.equals(lot.lotId) && doc.warehouseId.equals(lot.warehouseId)
                && line.materialId.equals(lot.materialId)) {
            if (see("batch")) row.batch = lot.batch;
            // 面料与辅料分别检查采购单位字段。
            var archive = "fabric".equals(kind.materialType()) ? MaterialArchive.FABRIC : MaterialArchive.ACCESSORY;
            if (see("unit") && fields.canView(SupplyKind.Inbound.resource, "unit")
                    && fields.canView(archive.resource, "purchaseUnitId")) row.unit = lot.unit;
        }
        // 只用最终有权投影的文字匹配，避免关键字探测隐藏单号或批号。
        if (!matches(row.number, query.keyword()) && !matches(row.sourceNumber, query.keyword())
                && !matches(row.materialName, query.keyword()) && !matches(row.batch, query.keyword())) return null;
        return row;
    }

    /** 关键词为空时不限制 -> 非空时仅匹配可见文字，不解释通配符。 */
    private static boolean matches(String value, String keyword) {
        // 与原有外协联想选择使用相同的不区分大小写匹配。
        return StringUtils.isBlank(keyword) || StringUtils.containsIgnoreCase(value, keyword.strip());
    }

    /** 同类明细一起加载 -> 核对真实来源 -> 将允许统计的领料行放回原查询顺序。 */
    private Map<Long, OutsideVO> candidates(Map<Long, CooperationDocument> headers, List<CooperationLine> rows,
                                            Query query, boolean withReferences) {
        // 同一领料行只能属于一个类别，查询次序由数据库的时间及行主键确定。
        var allowed = new HashMap<Long, OutsideVO>();
        var grouped = rows.stream().collect(Collectors.groupingBy(row -> headers.get(row.documentId).kind));
        grouped.forEach((key, items) -> {
            // 子集只包含已经通过单据及仓库授权的头、行，后续再校验工单与档案。
            var kind = CooperationKind.valueOf(key);
            var heads = items.stream().map(r -> headers.get(r.documentId)).distinct().toList();
            var origins = parents(kind, heads, items);
            var batches = lots(kind, items);
            for (var line : items) {
                // 只使用数据库返回的真实归属，拒绝不可追溯的行。
                var head = headers.get(line.documentId);
                // 复用获准查看的加工单和对应领料行的批次，避免为引用列再做逐行查询。
                var parent = origins.get(head.sourceId);
                var lot = batches.get(line.stockId);
                // 原工单、仓库、档案和授权文字全部通过后才提供关联键。
                var row = project(head, parent, line, lot, query);
                if (row == null) continue;
                if (withReferences) fillReferences(row, head, parent, line, lot);
                allowed.put(line.id, row);
            }
        });
        return allowed;
    }

    /** 执行流程：仅接受管理页面的请求上下文，开放平台代办和缺少入口的后台任务不输出引用。 */
    private static boolean adminReferences() {
        // 同时检查实际入口和应用身份，避免开放平台转发到管理控制器后附带管理端数据。
        return RequestUtil.getInterfaceEntry() == ApiEntryEnum.ADMIN && RequestUtil.getOpenAccount() == null;
    }

    /**
     * 将实际业务引用映射到通过授权的台账字段。只使用本次投影的单头、原单、领料行和批次。
     * 单据和面辅料分属不同资源，先复核类型权限。批次仅返回原仓原物料的采购入库主键。
     */
    private void fillReferences(OutsideVO row, CooperationDocument head, CooperationDocument parent,
                                CooperationLine line, SupplyRecord lot) {
        // 未授权领料类型时，禁止通过模块名反推加工类别或面辅料归属。
        if (row.kind == null) return;
        // 档案名称可见才能引用该档案，原标签组装已逐项校验各自范围。
        if (row.factoryName != null) row.factoryId = parent.factoryId.toString();
        if (row.warehouseName != null) row.warehouseId = head.warehouseId.toString();
        if (row.materialName != null) row.materialId = line.materialId.toString();
        // 关联加工单沿用原始来源字段和原单号的交集，不使用台账行主键。
        var kind = CooperationKind.valueOf(row.kind);
        if (row.sourceNumber != null && fields.canView(kind.resource, "sourceId")
                && fields.canView(CooperationKind.valueOf(kind.source).resource, "number")) {
            row.sourceId = parent.id.toString();
        }
        // 批号非空代表已通过原仓、原物料与批次归属校验；内部批次不能冒充采购入库。
        if (row.batch != null && row.materialId != null && row.warehouseId != null && SupplyKind.Inbound.name().equals(lot.kind)) {
            row.inboundId = lot.id.toString();
        }
    }

    /** 实耗、损耗和退料均只扣一次 -> 仅待过账预占影响可用 -> 余额和可用量分别裁剪。 */
    boolean quantities(OutsideVO row, Totals totals, boolean hideZero) {
        // 真实在外量按领料冲销后的净额计算，不因新收成品自动减少。
        var balance = totals.quantity().subtract(totals.consumed()).subtract(totals.lossQuantity()).subtract(totals.returned());
        if (hideZero && balance.signum() == 0) return false;
        // 数量是原领料行的可见属性，具体各项合计由台账独立授权。
        if (see("quantity")) row.quantity = number(totals.quantity());
        if (see("returned")) row.returned = number(totals.returned());
        if (see("consumed")) row.consumed = number(totals.consumed());
        if (see("lossQuantity")) row.lossQuantity = number(totals.lossQuantity());
        if (see("balance")) row.balance = number(balance);
        if (see("reserved")) row.reserved = number(totals.reserved());
        if (see("available")) row.available = number(balance.subtract(totals.reserved()));
        return true;
    }

    /** 业务精度按普通十进制字符串传输 -> 去掉无意义尾零。 */
    private static String number(BigDecimal value) {
        // 避免极小数量使用科学计数法。
        return value.stripTrailingZeros().toPlainString();
    }

    /** 台账列和实际可读来源授权缺一不可。混合类型只在至少一个可见来源支持该字段时允许查询。 */
    private boolean headerVisible(String key, CooperationKind selected) {
        if (!COLUMNS.containsKey(key) || !see(key)) return false;
        for (var kind : CooperationKind.values()) {
            if (!kind.pick() || selected != null && selected != kind || !readable(kind)) continue;
            boolean visible = switch (key) {
                case "number", "date" -> fields.canView(kind.resource, key);
                case "spec" -> see("materialName") && fields.canView(kind.resource, key)
                        && fields.canView(CooperationKind.valueOf(kind.source).resource, key);
                case "batch" -> stock.visible(kind);
                case "unit" -> stock.visible(kind) && fields.canView(SupplyKind.Inbound.resource, key)
                        && fields.canView(("fabric".equals(kind.materialType()) ? MaterialArchive.FABRIC
                        : MaterialArchive.ACCESSORY).resource, "purchaseUnitId");
                default -> true;
            };
            if (visible) return true;
        }
        return false;
    }

    /** 授权范围内按明细批量装载 -> 校验全部来源 -> 汇总、零值过滤、计数后才分页。 */
    private OutsideVO.Page results(Query query, CooperationKind selected, Long lineId, boolean export) {
        var criteria = new CooperationHeaders(query.headerFilters(), query.headerSort(), key -> headerVisible(key, selected));
        var sort = criteria.getHeaderSort();
        boolean byNote = StringUtils.isNotBlank(query.noteFilter()) || query.noteSort() != null || query.noteAsc() != null;
        check(query.noteSort() == null || sort == null && query.sourceSort() == null, "只能指定一种排序");
        // 同一条件用于列表、流水定位和导出，从第一段起就在数据库校验原仓及各领料类型的单头范围。
        var scope = pickups(selected, query, export);
        if (scope == null) return new OutsideVO.Page(List.of(), 0);
        var rows = new ArrayList<OutsideVO>();
        long total = 0;
        long offset = (long) (query.pageNum() - 1) * query.pageSize();
        // 导出和仅用于流水下钻、备注操作的范围校验均不追加页面引用。
        boolean withReferences = !export && lineId == null && adminReferences();
        Pick cursor = null;
        while (true) {
            // 同秒按主键递减；始终以原始段末行推进，整段无权或零余额时也不会跳页、重读。
            var chunk = ledger.picks(scope, lineId, cursor, CHUNK);
            if (chunk.isEmpty()) break;
            cursor = chunk.getLast();
            int start = rows.size();
            var headers = new HashMap<Long, CooperationDocument>();
            chunk.forEach(pick -> headers.computeIfAbsent(pick.documentId(), id -> pick.header()));
            // 聚合范围必须在来源复核之后确定，避免泄露不可见记录的存在与数量。
            var permitted = candidates(headers, chunk.stream().map(Pick::line).toList(), query, withReferences);
            if (!permitted.isEmpty()) {
                for (var totals : ledger.totals(permitted.keySet())) {
                    // 冲销后的零余额仍可下钻，除非明确选择隐藏。
                    var row = permitted.get(totals.id());
                    if (!quantities(row, totals, Boolean.TRUE.equals(query.hideZero()))) continue;
                    // 可退量等计算列必须先完成全来源净额核对，再按有权展示的文字筛选。
                    if (!criteria.matches(key -> COLUMNS.get(key).apply(row))) continue;
                    if (export || byNote || sort != null || query.sourceSort() != null
                            || total >= offset && rows.size() < query.pageSize()) rows.add(row);
                    total++;
                }
            }
            check(!export || rows.size() <= MAX_ROWS, "超过工作表容量，请缩小筛选范围");
            if (selected != null && rows.size() > start) {
                // 只对本段真正展示的领料单复核动态字段授权，不跨段长期持有全部候选单头。
                var visible = rows.subList(start, rows.size());
                var docs = visible.stream().map(row -> headers.get(Long.valueOf(row.documentId))).distinct().toList();
                design.fill(selected.resource, docs);
                visible.forEach(row -> row.extensions = headers.get(Long.valueOf(row.documentId)).extensions);
            }
            if (chunk.size() < CHUNK) break;
        }
        if (lineId == null && !rows.isEmpty()) {
            // 关联真实领料行，不能把同一张领料单下多个物料的备注混用。
            var values = notes.read(NOTE, rows.stream().map(row -> row.id).toList());
            rows.forEach(row -> row.note = values.get(row.id));
        }
        if (byNote) {
            notes.restrict(NOTE, rows, OutsideVO::getNote, query.noteFilter(), query.noteSort(), query.noteAsc());
            total = rows.size();
        }
        if (sort != null || query.sourceSort() != null || byNote) {
            // 跨全部扫描段比较可见值。先确定完整顺序和总数，再按页截取；导出保留全部结果。
            if (sort != null) rows.sort(Comparator.comparing(COLUMNS.get(sort.getField()), criteria.order()));
            else if (query.sourceSort() != null) PageWorkbook.sortRows(rows, design.schema(selected.resource), query.sourceSort(), query.sourceAsc(),
                    row -> row.extensions);
            if (!export) return new OutsideVO.Page(rows.stream().skip(offset).limit(query.pageSize()).toList(), total);
        }
        return new OutsideVO.Page(rows, total);
    }

    /** 执行流程：验证授权筛选项 -> 一致性快照下读取台账 -> 返回准确总数。 */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public OutsideVO.Page page(Query query) {
        // 按同一读取时点合并在外和预占，避免跨页变化。
        return results(query, validate(query), null, false);
    }

    /** 执行流程：复核导出权 -> 按完整筛选取数 -> 将来源单动态值按可读标签追加。 */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Sheet export(Query query) {
        // 导出与查询必须同时授权。
        require(granted("cooperation:outside:export"));
        var kind = validate(query);
        // 单类领料同时导出授权动态值，需复核原单导出权。
        if (kind != null) require(granted(kind.permission + "export"));
        var rows = results(query, kind, null, true).list();
        // 单一来源的单头字段才有明确语义，跨模块不拼接同名动态列。
        var columns = new ArrayList<DynamicColumn>();
        if (kind != null && !rows.isEmpty()) {
            for (var visible : PageWorkbook.reportColumns(design.schema(kind.resource))) {
                // 明细动态字段不冒充单头属性，人员与字典只输出有权标签。
                var field = visible.field();
                var values = rows.stream().<Object>map(row -> row.extensions == null ? ""
                        : PageWorkbook.reportText(visible, row.extensions.getOrDefault(field.code(), List.of()))).toList();
                columns.add(new DynamicColumn("领料单 · " + field.name() + " [" + field.code() + "]", values));
            }
        }
        columns.addAll(notes.columns(NOTE, rows.stream().map(OutsideVO::getNote).toList()));
        return new Sheet(rows.stream().map(OutsideExcelVO::new).toList(), columns);
    }

    /** 按正式范围重查原领料行、仓库、加工单和授权档案 -> 保存独立备注。 */
    @Transactional(rollbackFor = Exception.class)
    public void saveNote(ReportNoteDTO input) {
        var query = new Query(1, 1, null, null, null, null, false, null, null, null);
        // 使用与导出相同的正式范围，不能使用仅供人员关联浏览的权限。
        var page = results(query, validate(query), input.getId(), true);
        require(page.total() == 1 && input.getId().toString().equals(page.list().getFirst().id));
        notes.save(NOTE, page.list().getFirst().id, input.getVersion(), input.getExtensions());
    }

    /** 先查各类单据的自身权限 -> 按原发料仓和单据范围批量读取单号 -> 无权只留台账动作。 */
    private Map<Long, String> visibleNumbers(List<Movement> movements) {
        // 台账授权和下游单号授权相互独立，不能从退料或核销事件泄露范围外的单号。
        if (!see("number")) return Map.of();
        var numbers = new HashMap<Long, String>();
        var groups = movements.stream().collect(Collectors.groupingBy(Movement::kind));
        groups.forEach((name, rows) -> {
            // 历史类型由服务端实际单据取得，不能由客户端替换。
            var kind = CooperationKind.valueOf(name);
            if (!granted(kind.permission + "query") || !fields.canView(kind.resource, "number")) return;
            // 下游授权仅允许查本次已获准下钻的单据，范围外不返回名称及键。
            var query = Wrappers.lambdaQuery(CooperationDocument.class)
                    .select(CooperationDocument::getId, CooperationDocument::getNumber, CooperationDocument::getWarehouseId)
                    .eq(CooperationDocument::getKind, name)
                    .in(CooperationDocument::getId, rows.stream().map(Movement::documentId).distinct().toList())
                    .orderByDesc(CooperationDocument::getCreateTime, CooperationDocument::getId);
            documents.selectList(scopes.read(query, kind.scope, CooperationDocument::getDepartmentId))
                    .stream().filter(doc -> references.canSeeWarehouse(doc.warehouseId))
                    .forEach(doc -> numbers.put(doc.id, doc.number));
        });
        return numbers;
    }

    /** 按台账独立授权展示变动 -> 单号还需对应原单的查询、范围与编号授权。 */
    private OutsideVO.Event event(Movement movement, Map<Long, String> numbers) {
        // 流水行标识独立于原业务单，禁止用流水行号反查来源。
        var event = new OutsideVO.Event();
        event.id = movement.id().toString();
        if (see("eventTime")) event.eventTime = movement.eventTime().format(TIME);
        if (see("actionName")) {
            // 有流水动作但无领料类型权限时，只显示通用动作，不能从单据标题反查面辅料类别。
            var kind = CooperationKind.valueOf(movement.kind());
            var label = kind.pick() && !see("kind") ? "领料" : kind.title;
            event.actionName = label + ("reverse".equals(movement.action()) ? "冲销" : "过账");
        }
        event.number = numbers.get(movement.documentId());
        // 原单号已经核验单种、查询权、记录和仓库范围。还须同时允许识别领料类型与实际流水动作。
        if (event.number != null && event.actionName != null && see("kind") && adminReferences()) {
            event.documentId = movement.documentId().toString();
            event.documentKind = movement.kind();
        }
        if (see("delta")) event.delta = number(movement.delta());
        if (see("lossQuantity") && movement.lossQuantity() != null) event.lossQuantity = number(movement.lossQuantity());
        if (see("runningBalance")) event.runningBalance = number(movement.runningBalance());
        return event;
    }

    /** 执行流程：按领料行重查完整范围 -> 先计算整段滚动余额 -> 按页补齐有权单号并裁剪。 */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public OutsideVO.Events events(Long lineId, int pageNum, int pageSize) {
        // 无可读流水字段时不能通过空行数量探测活动。
        require(see("eventTime") || see("actionName") || see("delta") || see("runningBalance"));
        // 固定原领料行，客户端不可选择忽略仓库授权或更换来源。
        var query = new Query(1, 1, null, null, null, null, false, null, null, null);
        require(results(query, validate(query), lineId, false).total() == 1);
        // 只在当前行通过关联及权限校验后读取实际历史，不以修改后的单据数量回造。
        var events = ledger.history(lineId);
        int start = (int) Math.min((long) (pageNum - 1) * pageSize, events.size());
        var page = events.subList(start, Math.min(events.size(), start + pageSize));
        var numbers = visibleNumbers(page);
        return new OutsideVO.Events(page.stream().map(row -> event(row, numbers)).toList(), events.size());
    }
}
