package com.diluxue.diplus.boot.module.business.stock.transport.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.audit.context.AuditContextHolder;
import com.diluxue.diplus.base.module.support.audit.event.AuditChangeSourceTypeEnum;
import com.diluxue.diplus.base.module.support.audit.event.AuditFieldChange;
import com.diluxue.diplus.base.module.support.audit.event.DataChangeAuditEventCommand;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockVO;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.base.module.support.file.service.FileService;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockUpdateDTO;
import com.diluxue.diplus.boot.module.business.stock.packing.domain.vo.PackingVO;
import com.diluxue.diplus.boot.module.business.stock.packing.service.PackingService;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import com.diluxue.diplus.boot.module.business.stock.service.StockReferences;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import com.diluxue.diplus.boot.module.business.stock.service.StockSkuCatalog;
import com.diluxue.diplus.boot.module.business.stock.transport.dao.TransportDao;
import com.diluxue.diplus.boot.module.business.stock.transport.dao.TransportLineDao;
import com.diluxue.diplus.boot.module.business.stock.transport.domain.dto.TransportUpdateDTO;
import com.diluxue.diplus.boot.module.business.stock.transport.domain.entity.Transport;
import com.diluxue.diplus.boot.module.business.stock.transport.domain.entity.TransportLine;
import com.diluxue.diplus.boot.module.business.stock.transport.domain.vo.TransportVO;
import com.diluxue.diplus.boot.module.business.stock.transport.domain.vo.TransportVO.Source;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyKind;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.stream.Collectors;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 预约与装运。货品按来源锁定，装运任务本身不写库存或外部系统。
 * @author DiPlus
 * @since 2026/12/29
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TransportService implements PageRecords.ReferenceSource {
    @org.springframework.beans.factory.annotation.Autowired
    private org.springframework.beans.factory.ObjectProvider<com.diluxue.diplus.boot.module.business.product.priceratio.service.ProductPriceRatioService> ratios;
    private final TransportDao documents;
    private final TransportLineDao lines;
    private final FieldAccess fields;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final PageDesignService design;
    private final StockService stock;
    private final StockReferences references;
    private final StockSkuCatalog skus;
    private final SupplyService supply;
    private final PackingService packing;
    private final BizNoUtil numbers;
    private final FileService files;
    private final AuditEventPublisher publisher;
    private final DataChangeLogDao logs;

    /** 派工计价前锁定原任务 -> 只接受有原操作范围的草稿或待审派工。 */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public String lockDispatch(Long id) {
        action("query");
        require(view("kind", "status", "number"));
        var doc = read(id, true);
        check("DISPATCH".equals(doc.getKind()) && Set.of("DRAFT", "SUBMITTED").contains(doc.getStatus()), "请选择草稿或待审的派工申请");
        return doc.getNumber();
    }

    /** 原单可见 -> 按业务类型读取授权历史 -> 只返回操作及时间。 */
    public List<StockVO.History> history(Long id) {
        action("query");
        require(view("status") && StpAdminUtil.hasPermission("support:dataChangeLog:query"));
        read(id, false);
        var query = new DataChangeLogQueryDTO();
        query.setBusinessType(DataChangeLogBusinessTypeEnum.STOCK_TRANSPORT_VALUE);
        query.setTargetDataId(id);
        return logs.queryByTarget(new Page<>(1, 100, false), query).stream()
                .map(row -> new StockVO.History(row.getOccurTime(), row.getOperation())).toList();
    }

    /** 授权和版本复核 -> 全量校验货品来源 -> 返回动态列工作簿所需原行。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public Transport workbook(Long id, boolean writing) {
        action(writing ? "import" : "export");
        require(view("lines", "sourceType", "sourceId", "status"));
        var doc = read(id, writing);
        if (writing) {
            action("update");
            edit(false, "lines");
            check("DRAFT".equals(doc.getStatus()), "仅草稿可导入明细动态列");
        }
        var items = rows(id);
        check(!items.isEmpty(), "没有装运货品明细");
        items.forEach(row -> require(historyLabel(doc, row, writing) != null));
        design.fillRows(RESOURCE, id, "lines", items, TransportLine::getId);
        doc.setLines(items);
        return doc;
    }

    /** 任务共用单头，以各自允许的来源集合限制拼柜与转入库。 */
    @RequiredArgsConstructor
    public enum Kind implements BaseEnum {
        BOOKING("预约申请", Set.of("LOT")), INBOUND("预约入库", Set.of("PROGRESS")), DISPATCH("派工申请", Set.of()),
        CABINET("预装柜", Set.of("SALE", "PACKING", "FABRIC", "ACCESSORY")),
        AIR("空运", Set.of("PURCHASE")), PLAN("发货计划", Set.of("ALLOCATE"));
        /** 与任务类型表头一致的显示名称。 */
        @Getter
        private final String desc;
        /** 可选择的来源代码。 */
        final Set<String> sources;

        /** 读取枚举名 -> 返回原有的任务类型代码。 */
        @Override
        public String getValue() {
            // 数据库存储和查询区仍沿用原代码。
            return name();
        }
    }

    /** 状态仅由动作迁移，客户端不能写入。 */
    @RequiredArgsConstructor
    public enum State implements BaseEnum {
        DRAFT("草稿"), SUBMITTED("已提交"), APPROVED("已审核"), ASSIGNED("已派工"),
        CONVERTED("已转入库"), FINISHED("已完结"), VOID("已作废");

        /** 与流程状态表头一致的显示名称。 */
        @Getter
        private final String desc;

        /** 读取枚举名 -> 返回原有的流程状态代码。 */
        @Override
        public String getValue() {
            // 展示文案不改变流程状态机的取值。
            return name();
        }
    }

    /** 仅用服务端枚举构造固定表达式，查询文本由 PageUtil 单独绑定。 */
    private static final Map<String, String> HEADER_LABELS = Map.of(
            "kind", "CASE kind " + labelBranches(Kind.values()) + " END",
            "status", "CASE status " + labelBranches(State.values()) + " END");

    /**
     * 遍历任务类型或状态 -> 为每个存储代码生成对应中文名 -> 拼成表头查排使用的固定分支。
     * @param values 仅在类初始化时传入的业务枚举
     * @return 不含请求参数的 CASE 分支
     */
    private static String labelBranches(BaseEnum[] values) {
        // 将中文标签中的单引号按 SQL 字符串字面值处理，代码固定为枚举名。
        return Arrays.stream(values).map(value -> "WHEN '" + value.getValue() + "' THEN '"
                + value.getDesc().replace("'", "''") + "'").collect(Collectors.joining(" "));
    }

    /** 与页面设计、字段授权一致的业务资源。 */
    private static final String RESOURCE = "stockTransport";
    /** 部门及创建人共用独立的物流操作范围。 */
    private static final DataScopeTypeEnum SCOPE = DataScopeTypeEnum.STOCK_TRANSPORT;
    /** 只允许显式提交这些头字段。 */
    private static final List<String> HEAD = List.of("kind", "date", "warehouseId", "destination", "reference", "crew", "fileId", "remark");
    /** 计算箱数与来源采购单键不允许覆盖。 */
    private static final List<String> ITEM = List.of("sourceType", "sourceId", "quantity", "capacity", "lineRemark");
    /** 可为查询条件的业务字段。 */
    private static final List<String> FILTERS = List.of("number", "kind", "status");
    /** 普通调用不可用外部标识扩大范围。 */
    private static final String DENIED = "请核对装运、来源、仓库和字段权限";

    /** 校验业务不变量 -> 整笔失败时仅记录固定提示。 */
    private static void check(boolean valid, String message) {
        if (!valid) {
            // 不记录用户输入和来源详情。
            log.error("预约与装运 - 业务校验失败, 原因: {}", message);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, message);
        }
    }

    /** 检查操作和来源交集 -> 失权与范围外记录返回相同错误。 */
    private static void require(boolean granted) {
        if (!granted) {
            // 避免通过错误提示探测关联对象。
            log.error("预约与装运 - 拒绝越权, 操作人: {}", RequestUtil.getRequestUserId());
            throw new BusinessException(UserErrorCode.NO_PERMISSION, DENIED);
        }
    }

    /** 先查页面 -> 叠加独立动作权限。 */
    private void action(String key) {
        // 开放接口同时走代办人员的授权。
        require(StpAdminUtil.hasPermission("stock:transport:query") && StpAdminUtil.hasPermission("stock:transport:" + key));
    }

    /** 汇合涉及的字段 -> 所有依赖必须可见。 */
    private boolean view(String... keys) {
        // 列组和具体字段互相独立。
        return Arrays.stream(keys).allMatch(key -> fields.canView(RESOURCE, key));
    }

    /** 核对管理端入口 -> 排除开放应用身份，原开放接口和内部调用保持既有投影。 */
    private static boolean adminReferences() {
        // 即使应用代办人员拥有菜单，也不能在开放接口获得页面专用关联键。
        return RequestUtil.getInterfaceEntry() == ApiEntryEnum.ADMIN && RequestUtil.getOpenAccount() == null
                && RequestUtil.getRequestUser() != null;
    }

    /** 复核查看和对应的新增或修改权 -> 审核等动作另行授权。 */
    private void edit(boolean add, String key) {
        // 权限变化不能覆盖已有字段值。
        require(view(key) && fields.canEdit(RESOURCE + (add ? "Create" : ""), key));
    }

    /**
     * 区分操作与查询仓库 -> 缺仓库授权时仅保留非仓储任务，有授权时追加可见仓库 -> 统一收紧部门和本人范围。
     * @param q 已附加业务条件和排序的单头查询
     * @param write 是否需要仓库操作范围
     * @return 供查询及计数共用的受限条件
     */
    private LambdaQueryWrapper<Transport> scoped(LambdaQueryWrapper<Transport> q, boolean write) {
        // 附带仓库的任务始终复核当前可见范围。
        var scope = resolver.resolve(write ? DataScopeTypeEnum.WAREHOUSE_OPERATE : DataScopeTypeEnum.WAREHOUSE_QUERY);
        if (!StpAdminUtil.hasPermission("basic:warehouse:query") || !fields.canView("basicWarehouse", "name")
                || !fields.canView("basicWarehouse", "code")) {
            // 失去仓库基础资料查看权后不能通过总数推断仓储任务。
            q.isNull(Transport::getWarehouseId);
        } else if (scope.kind() != ResolvedDataScope.Kind.ALL) {
            // 无任何仓库权限时只能读取非仓库任务。
            q.and(w -> {
                w.isNull(Transport::getWarehouseId);
                if (scope.kind() == ResolvedDataScope.Kind.WAREHOUSES && !scope.warehouseIds().isEmpty()) {
                    w.or().in(Transport::getWarehouseId, scope.warehouseIds());
                }
            });
        }
        // Transport 继承 BaseEntity，使用公共创建人列，仓库条件中的 OR 不得绕过部门限制。
        return scopes.query(q, SCOPE, Transport::getDepartmentId);
    }

    /**
     * 登记预约装运单据 -> 仅使用单头自身主键。
     * @return 本服务负责的只读展示来源
     */
    @Override
    public Set<PageModule> referenceModules() {
        // 单头动态列与装运货品明细、附件不共享主键。
        return Set.of(PageModule.stockTransport);
    }

    /**
     * 核对查询操作 -> 空键立即结束，非空按主键限定原列表 ->
     * 无仓库权限时仅允许无仓任务，否则限定授权仓库 -> 叠加部门及本人范围并返回主键。
     * @param module 当前预约装运资源
     * @param ids 原预约与装运单据主键
     * @return 原列表允许展示单头动态列的单据主键
     * @throws BusinessException 操作未授权或模块错误时拒绝
     */
    @Override
    public List<Long> referenceIds(PageModule module, List<Long> ids) {
        // 只走原页面查询授权，不触发打印、文件读取或单据转换。
        require(module == PageModule.stockTransport);
        action("query");
        if (ids.isEmpty()) return List.of();
        // 先收敛请求键，再将仓库范围和创建人范围同时作用于本次集合。
        var query = Wrappers.lambdaQuery(Transport.class).select(Transport::getId)
                .in(Transport::getId, ids).orderByDesc(Transport::getCreateTime, Transport::getId);
        // 列表单头动态字段由该范围授权，明细来源权限不提升为主单权限。
        return documents.selectList(scoped(query, false)).stream().map(Transport::getId).toList();
    }

    /** 精确读取原单 -> 操作时加锁 -> 复核仓库双重授权。 */
    private Transport read(Long id, boolean lock) {
        // 主键和操作范围在同一次读取中验证。
        var doc = documents.selectOne(scoped(Wrappers.lambdaQuery(Transport.class).eq(Transport::getId, id), lock)
                .last(lock, "FOR UPDATE"));
        require(doc != null && (doc.getWarehouseId() == null || references.canSeeWarehouse(doc.getWarehouseId())));
        return doc;
    }

    /** 读取已授权父记录 -> 按稳定行键取得未删除明细。 */
    private List<TransportLine> rows(Long id) {
        // 追加主键保证创建时间相同时行位置稳定。
        return lines.selectList(Wrappers.lambdaQuery(TransportLine.class).eq(TransportLine::getTransportId, id)
                .orderByDesc(TransportLine::getCreateTime).orderByAsc(TransportLine::getId));
    }

    /**
     * 校验查询区字段 -> 合并动态筛选与获授权的表头查排 -> 附加稳定次序及仓库、部门范围 -> 计数分页后批量填充扩展及可见关联。
     * @param input 查询区使用代码，表头使用页面显示值，未传表头时沿用原默认顺序
     * @return 同一授权范围内的总数和当前页单头
     * @throws BusinessException 表头字段无权、未登记或筛选条件重复时拒绝查询
     */
    @Transactional(readOnly = true)
    public TransportVO.Listing page(TransportUpdateDTO.Query input) {
        // 列表仅读单头自有列，来源号和来源数量仅在授权详情中解析。
        action("query");
        check(input.getPageNum() > 0 && input.getPageSize() > 0, "分页参数无效");
        require((input.getNumber() == null || view("number")) && (input.getKind() == null || view("kind"))
                && (input.getStatus() == null || view("status")));
        // 授权条件不能在执行分页后再过滤。
        var query = Wrappers.lambdaQuery(Transport.class)
                .select(Transport::getId, Transport::getVersion, Transport::getNumber, Transport::getKind, Transport::getStatus,
                        Transport::getDate, Transport::getDestination, Transport::getReference, Transport::getCrew,
                        Transport::getRemark, Transport::getCreateTime, Transport::getUpdateTime,
                        Transport::getWarehouseId, Transport::getStockDocumentId)
                .like(input.getNumber() != null, Transport::getNumber, input.getNumber())
                .eq(input.getKind() != null, Transport::getKind, input.getKind())
                .eq(input.getStatus() != null, Transport::getStatus, input.getStatus());
        // 公司动态列按服务端已登记的筛选规则处理。
        design.restrict(query, RESOURCE, input.getExtensionFilter());
        // 表头白名单与实时查看权先行校验，普通单头列使用静态 getter，枚举列按中文显示值过滤和排序。
        PageUtil.applyHeaders(input, query, Map.of("number", Transport::getNumber, "date", Transport::getDate,
                "destination", Transport::getDestination, "reference", Transport::getReference, "crew", Transport::getCrew,
                "remark", Transport::getRemark, "createTime", Transport::getCreateTime, "updateTime", Transport::getUpdateTime),
                HEADER_LABELS);
        // 表头同值及无表头请求均以原创建时间、主键降序稳定分页。
        query.orderByDesc(Transport::getCreateTime, Transport::getId);
        // 计数与明细复用同一查询，旧排序参数不能覆盖本模块的授权列。
        var page = documents.selectPage(new Page<>(input.getPageNum(), input.getPageSize()), scoped(query, false));
        // 仅为本页可见主键批量补充扩展值。
        design.fill(RESOURCE, page.getRecords());
        // 关联查询只补充有权展示的键与名称，不改变已授权任务的次序及总数。
        return new TransportVO.Listing(page.getTotal(), pageHeaders(page.getRecords()));
    }

    /**
     * 非管理端沿用原单头 -> 管理端按预约类型分别汇集仓库，按单据键汇集已转入库单 ->
     * 由库存服务批量复核 -> 仅成对写入有权的名称和标识。
     * @param docs 当前授权页的单头
     * @return 与原单顺序一致的展示记录
     */
    private List<TransportVO.Record> pageHeaders(List<Transport> docs) {
        // 空页和原开放接口不读取用于页面展示的关联资料。
        if (docs.isEmpty() || !adminReferences()) return docs.stream().map(this::header).toList();
        // 同一仓库在预约和入库入口的授权互不替代。
        var warehouses = new EnumMap<StockKind, Map<Long, String>>(StockKind.class);
        // 仅原仓库字段可见时复核两个入口，最多各查询一次。
        if (view("warehouseId")) {
            // 忽略非仓储任务，避免历史异常键借用入库入口。
            docs.stream().filter(TransportService::warehouseTask)
                    .collect(Collectors.groupingBy(this::warehouseKind, Collectors.mapping(Transport::getWarehouseId, Collectors.toSet())))
                    .forEach((kind, ids) -> warehouses.put(kind, references.transportWarehouseLabels(kind, ids)));
        }
        // 只把已转入库的目标单键交给自制入库服务，未授权时不查询。
        var ids = view("stockDocumentId") ? docs.stream().filter(TransportService::converted)
                .map(Transport::getStockDocumentId).collect(Collectors.toSet()) : Set.<Long>of();
        // 只保留有编号查看权、同业务类型及在入库范围内的记录。
        var numbers = ids.isEmpty() ? Map.<Long, String>of() : stock.transportReceiptNumbers(ids);
        // 回到当前页，按原任务类型与原关联主键精确匹配。
        return docs.stream().map(doc -> {
            // 保留单头原有的字段和扩展值。
            var result = header(doc);
            // 只为具有仓库语义的任务附加同一入口的标签。
            if (warehouseTask(doc)) {
                // 未授权仓库不输出键或名称。
                var name = warehouses.getOrDefault(warehouseKind(doc), Map.of()).get(doc.getWarehouseId());
                if (name != null && !name.isBlank()) {
                    // 仓库标签与主键始终成对出现。
                    result.fields().put("warehouseId", doc.getWarehouseId().toString());
                    result.fields().put("warehouseName", name);
                }
            }
            // 异常状态或已撤转任务不能借用其他任务的入库编号。
            if (converted(doc)) {
                // 未命中授权入库记录时不回显外键。
                var number = numbers.get(doc.getStockDocumentId());
                if (number != null && !number.isBlank()) {
                    // 已授权入库编号仅绑定对应入库主键。
                    result.fields().put("stockDocumentId", doc.getStockDocumentId().toString());
                    result.fields().put("stockDocumentNumber", number);
                }
            }
            return result;
        }).toList();
    }

    /** 读取持久化任务类型 -> 仅预约申请与预约入库可展示成品仓。 */
    private static boolean warehouseTask(Transport doc) {
        // 禁止其他任务借用同仓预约的授权标签。
        return doc.getWarehouseId() != null && (Kind.BOOKING.name().equals(doc.getKind()) || Kind.INBOUND.name().equals(doc.getKind()));
    }

    /** 校验任务类别和已转状态 -> 只接受未撤转的真实目标键。 */
    private static boolean converted(Transport doc) {
        // 仅预约入库的转单动作能够建立该关系。
        return Kind.INBOUND.name().equals(doc.getKind()) && State.CONVERTED.name().equals(doc.getStatus())
                && doc.getStockDocumentId() != null;
    }

    /** 复制显式可见属性 -> 标识和精度值统一转文本。 */
    private void project(Object source, Map<String, Object> output, List<String> keys) {
        // Bean 属性由服务端白名单决定，不接受客户端表达式。
        var bean = new BeanWrapperImpl(source);
        for (var key : keys) {
            if (!view(key)) continue;
            // 只投影实际存在的值，不生成无权键。
            var value = bean.getPropertyValue(key);
            if (value != null) output.put(key, value instanceof Long ? value.toString()
                    : value instanceof BigDecimal n ? n.stripTrailingZeros().toPlainString() : value);
        }
    }

    /** 输出单头自有信息 -> 附加动态列，关联字段由调用方在来源复核后补充。 */
    private TransportVO.Record header(Transport doc) {
        // 版本仅用于并发核验。
        var out = new LinkedHashMap<String, Object>();
        out.put("id", doc.getId().toString());
        out.put("version", doc.getVersion());
        project(doc, out, FILTERS);
        project(doc, out, List.of("date", "destination", "reference", "crew", "remark", "createTime", "updateTime"));
        out.put("extensions", doc.getExtensions());
        return new TransportVO.Record(out);
    }

    /**
     * 查询详情或已审预约票 -> 按任务类别与状态复核来源 -> 仅回显能配对的可见关联与明细。
     * @param id 原运输任务主键
     * @param ticket 是否读取已生效的预约申请票据
     * @return 通过任务范围和字段权限校验的详情
     * @throws BusinessException 无权访问任务、票据状态不符或仓库不可见
     */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public TransportVO.Record detail(Long id, boolean ticket) {
        // 票据打印仅允许已生效的预约任务。
        action(ticket ? "ticket" : "query");
        var doc = read(id, false);
        if (ticket) {
            require(view("number", "status", "kind", "lines", "sourceId", "sourceType", "quantity", "capacity", "boxes"));
            check("BOOKING".equals(doc.getKind()) && Set.of("APPROVED", "FINISHED").contains(doc.getStatus()), "请先审核预约申请");
        }
        // 单头动态值和原单同事务读取。
        design.fill(RESOURCE, List.of(doc));
        var result = header(doc);
        var out = result.fields();
        if (warehouseTask(doc) && view("warehouseId")) {
            // 仓库键与名称始终同时授权。
            var name = references.label(warehouseKind(doc), "warehouseId", doc.getWarehouseId());
            require(name != null && !name.isBlank());
            out.put("warehouseId", doc.getWarehouseId().toString());
            out.put("warehouseName", name);
        }
        if (converted(doc) && view("stockDocumentId")) {
            // 已撤转或错误类别的历史键不能用于查询入库单。
            var receipt = stock.detail(StockKind.selfin, doc.getStockDocumentId());
            // 编号和关联键必须来自同一原单，开放应用仅保留已授权的编号。
            if (doc.getStockDocumentId().toString().equals(receipt.get("id"))
                    && receipt.get("number") instanceof String number && !number.isBlank()) {
                out.put("stockDocumentNumber", number);
                if (adminReferences()) out.put("stockDocumentId", doc.getStockDocumentId().toString());
            }
        }
        if (doc.getFileId() != null && view("fileId")) {
            // 只返回公共文件的预览字段。
            out.put("file", attachment(doc.getFileId(), false));
            out.put("fileId", doc.getFileId().toString());
        }
        if (view("lines")) {
            // 原单头已授权，明细动态值按整组读取。
            var items = rows(id);
            design.fillRows(RESOURCE, id, "lines", items, TransportLine::getId);
            // 批次归属整单去重校验，历史标签仍保留原来源权限。
            var lots = lotReferences(doc, items);
            // 每行只消费本单对应批次的可见关联。
            out.put("lines", items.stream().map(row -> visible(doc, row, lots)).toList());
        }
        return result;
    }

    /**
     * 核对管理端预约申请及字段 -> 排除非本单、非批次行 -> 批量核验同仓历史批次和成品归属。
     * @param doc 已通过范围复核的单头
     * @param rows 本单货品行
     * @return 按真实批次键索引的可见成品标识，无权时留空
     */
    private Map<Long, Map<String, String>> lotReferences(Transport doc, List<TransportLine> rows) {
        // 仅预约申请使用成品批次，不能用其他单据的行键反推档案。
        if (!adminReferences() || !Kind.BOOKING.name().equals(doc.getKind()) || doc.getWarehouseId() == null
                || !view("warehouseId", "sourceType", "sourceId")) return Map.of();
        // 同一单头的全部批次只进行一次集合复核。
        var ids = rows.stream().filter(row -> doc.getId().equals(row.getTransportId()) && "LOT".equals(row.getSourceType()))
                .map(TransportLine::getSourceId).filter(Objects::nonNull).collect(Collectors.toSet());
        // 绝不将空集合解释为查询整仓。
        return ids.isEmpty() ? Map.of() : references.transportLotReferences(doc.getWarehouseId(), ids);
    }

    /**
     * 核对来源可见性 -> 采购在标签可见且原父单匹配时回显，批次只用同仓可见成品 -> 投影原数量与箱数。
     * @param doc 已授权的预约或装运单
     * @param row 原单货品行
     * @param lots 当前预约可见批次的款号及规格
     * @return 已按字段与来源授权裁剪的明细
     * @throws BusinessException 来源失权或失效时拒绝读取
     */
    private TransportVO.Record visible(Transport doc, TransportLine row, Map<Long, Map<String, String>> lots) {
        // 既有行的主键供版本内定位。
        var out = new LinkedHashMap<String, Object>();
        out.put("id", row.getId().toString());
        if (view("sourceType", "sourceId")) {
            // 失权时拒绝拿存量快照代替来源授权。
            var source = historySource(doc, row, false);
            // 授权标签和当前行的真实来源必须在同一次回查中取得。
            require(source != null && source.label() != null);
            // 采购选择标签含采购行数量，无装运数量查看权时不能借拼接标签回显。
            if (!"PURCHASE".equals(row.getSourceType()) || view("quantity")) {
                // 原详情和预约票均须先取得可见标签，再读取该行的只读引用。
                out.put("sourceLabel", source.label());
                if (!source.label().isBlank() && doc.getId().equals(row.getTransportId())) {
                    // 原采购单、采购明细及已存归属三者一致时才输出面料或辅料采购引用。
                    if ("PURCHASE".equals(row.getSourceType()) && Kind.AIR.name().equals(doc.getKind())
                            && row.getSourceParentId() != null && row.getSourceParentId().toString().equals(source.sourceParentId())
                            && row.getSourceId().toString().equals(source.value())) {
                        // 采购行键保留为 sourceId，不会被替换为采购单键。
                        out.put("sourceParentId", source.sourceParentId());
                        out.put("sourceParentKind", source.sourceParentKind());
                    } else if ("PACKING".equals(row.getSourceType()) && Kind.CABINET.name().equals(doc.getKind())
                            && row.getSourceId().toString().equals(source.value()) && source.saleId() != null) {
                        // 仅给本行真实装箱来源附带已授权的原销售出库单，作废历史仍只显示计划号。
                        out.put("saleId", source.saleId());
                        out.put("saleNumber", source.saleNumber());
                    } else if ("LOT".equals(row.getSourceType())) {
                        // 只复制目标档案键，避免其他库存维度或余额随投影流出。
                        var keys = lots.get(row.getSourceId());
                        if (keys != null && keys.containsKey("itemId")) {
                            // 历史批次可能仅有款号，没有可用的真实 SKU。
                            out.put("itemId", keys.get("itemId"));
                            if (keys.containsKey("skuId")) out.put("skuId", keys.get("skuId"));
                        }
                    }
                }
            }
            project(row, out, ITEM);
            if (view("quantity", "capacity")) project(row, out, List.of("boxes"));
        }
        out.put("rowExtensions", row.getRowExtensions());
        return new TransportVO.Record(out);
    }

    /** 只接受公共文件管理对象 -> 建立新绑定时核对上传及归属 -> 返回预览信息。 */
    private FileVO attachment(Long id, boolean bind) {
        // 用户不得用其他目录的文件键拼接空运附件。
        var list = files.getFileListByIds(List.of(id));
        check(list.size() == 1, "请重新选择有效附件");
        var file = list.getFirst();
        require(FileFolderTypeEnum.COMMON.equalsValue(file.getFolderType()));
        if (bind) require(StpAdminUtil.hasPermission("support:file:upload") && (StpAdminUtil.hasPermission("support:file:query")
                || Objects.equals(RequestUtil.getRequestUserId(), file.getCreateBy())));
        // 文件路径和创建人不进入业务响应。
        var preview = new FileVO();
        preview.setId(file.getId());
        preview.setFileName(file.getFileName());
        preview.setFileType(file.getFileType());
        preview.setFileUrl(file.getFileUrl());
        return preview;
    }


    /** 按类型固定预约仓库使用的原业务入口。 */
    private StockKind warehouseKind(Transport doc) {
        // 仓库档案与库存入口均独立授权。
        return "BOOKING".equals(doc.getKind()) ? StockKind.allocate : StockKind.selfin;
    }

    /** 按来源类型委托原模块 -> 只投影当前授权的候选与剩余量。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public List<Source> sources(TransportUpdateDTO.Lookup input) {
        // 页面入口与来源授权分别复核。
        action("query");
        var type = input.sourceType();
        if (type.equals("BOOKING") || type.equals("INBOUND")) {
            // 仓库选择不暴露任何货品或库存数。
            require(view("warehouseId"));
            return stock.options(type.equals("BOOKING") ? StockKind.allocate : StockKind.selfin,
                    "warehouseId", input.keyword(), null, null).stream()
                    .map(row -> new Source(row.get("value").toString(), row.get("label").toString(), null)).toList();
        }
        require(view("lines", "sourceType", "sourceId", "quantity"));
        if ("LOT".equals(type)) require(view("warehouseId") && input.warehouseId() != null);
        // 入口不能指定排除自己的单据，避免回加其他草稿占量。
        var options = candidates(type, input.keyword(), input.warehouseId(), null, false, true);
        // 公开代办、无可见状态或不属于装柜和发货的任务保持原候选。
        if (options.isEmpty() || !Set.of("SALE", "PACKING", "ALLOCATE").contains(type)
                || !adminReferences() || !view("kind", "status")) return options;
        // 仅追加页面建议量，候选主键与原数量不变。
        return shipmentSuggestions(type, options);
    }

    /**
     * 沿用已获授权的来源行 -> 按任务单头范围和有效状态过滤 -> 只扣减同类同键的可见占用。
     * @param type 预装柜的销售出库或装箱计划，或发货计划的配货单
     * @param options 原业务已经过来源、仓库和行授权的候选
     * @return 保留原单数量，并给出本范围建议量。保存时仍锁定来源并复核全局占用。
     */
    private List<Source> shipmentSuggestions(String type, List<Source> options) {
        // 发货计划和预装柜不共享来源键，异类同号的记录不能相互抵扣。
        var kind = "ALLOCATE".equals(type) ? Kind.PLAN : Kind.CABINET;
        // 候选来自已授权的来源服务，按真实主键去重。
        var ids = options.stream().map(row -> Long.valueOf(row.value())).collect(Collectors.toSet());
        // 只取与本批来源直接关联的装运量、来源键和归属任务键，未复核单头前不能据此抵扣。
        var related = lines.selectList(Wrappers.lambdaQuery(TransportLine.class)
                .select(TransportLine::getTransportId, TransportLine::getSourceId, TransportLine::getQuantity)
                .eq(TransportLine::getSourceType, type).in(TransportLine::getSourceId, ids));
        // 只处理挂在当前用户可见单头下的货品行。作废释放，已完结仍计入。
        var tasks = related.stream().map(TransportLine::getTransportId).distinct().toList();
        // 已通过装运查询范围检查且仍占量的任务键，整批去重。
        var visible = new HashSet<Long>();
        // 每批最多绑定 500 个单头参数，防止历史分批过多使查询过长。
        for (int i = 0; i < tasks.size(); i += 500) {
            // 两类装运任务不带仓库键，来源仓权限已由各自候选入口复核。
            var query = Wrappers.lambdaQuery(Transport.class).select(Transport::getId)
                    .in(Transport::getId, tasks.subList(i, Math.min(i + 500, tasks.size())))
                    .eq(Transport::getKind, kind.name()).isNull(Transport::getWarehouseId)
                    .notIn(Transport::getStatus, State.VOID.name(), State.CONVERTED.name());
            // 叠加部门及本人权限，只追加已获准读取的任务。
            documents.selectList(scoped(query, false)).forEach(doc -> visible.add(doc.getId()));
        }
        // 扣减仅在授权交集内进行，不输出全局余额、其他任务主键或数量。
        var used = new HashMap<Long, BigDecimal>();
        // 只遍历本批候选下的实际持久化装运行。
        for (var row : related) {
            if (visible.contains(row.getTransportId()) && row.getQuantity().signum() > 0) {
                // 按来源主键汇总已授权的正数，保留完整小数位。
                used.merge(row.getSourceId(), row.getQuantity(), BigDecimal::add);
            }
        }
        // 按原检索顺序构建页面候选，便于与初次选中结果复核。
        return options.stream().map(item -> {
            // 没有本范围占用时使用原单总量作为建议上限。
            var occupied = used.getOrDefault(Long.valueOf(item.value()), BigDecimal.ZERO);
            // 历史超量最多显示零，禁止负数作为本次建议数量。
            var remaining = new BigDecimal(item.available()).subtract(occupied).max(BigDecimal.ZERO);
            // 保留原销售关联和来源量，建议量使用十进制文本避免精度损失。
            return new Source(item.value(), item.label(), item.available(), null, null, null, null,
                    item.saleId(), item.saleNumber(), remaining.toPlainString());
        }).toList();
    }

    /** 复用装箱与原库存单的授权投影 -> 仅销售装箱附带真实出库单键及可见单号。 */
    private Source packingSource(PackingVO row) {
        // 计划可用于入库或出库，不根据计划号、同号主键或标签推断销售单。
        var value = row.getId().toString();
        // 计划整件数量始终属于计划，由原装箱入口核准。
        var quantity = row.getQuantity().toString();
        // 仅管理端且装箱类别、单号、原销售单权限均有效才能附加原单信息。
        if (!adminReferences() || !StockKind.sale.name().equals(row.getKind()) || row.getDocumentId() == null
                || row.getDocumentNumber() == null || row.getDocumentNumber().isBlank()
                || !view("kind") || !StpAdminUtil.hasPermission("stock:sale:query") || !stock.authorized(StockKind.sale, "number")) {
            return new Source(value, row.getNumber(), quantity);
        }
        // 原库存单键只供反查，实际装运来源仍为装箱计划。
        return new Source(value, row.getNumber(), quantity, null, null, null, null,
                row.getDocumentId().toString(), row.getDocumentNumber(), null);
    }

    /** 读取当前可用来源 -> 编辑和提交时按主键锁定，查询时按授权的单号过滤。 */
    private List<Source> candidates(String type, String keyword, Long warehouse, Long id, boolean lock, boolean active) {
        // 所有展示标签来自原业务服务；装运单只持久化原键。
        return switch (type) {
            case "PROGRESS", "LOT" -> {
                // 预约申请选成品批次，预约入库只选有效已审报工。
                var kind = "LOT".equals(type) ? StockKind.allocate : StockKind.selfin;
                stock.require(kind, "query");
                require(stock.authorized(kind, "available"));
                var list = id == null ? stock.options(kind, kind == StockKind.allocate ? "lotId" : "progressId", keyword, null, warehouse)
                        : kind == StockKind.allocate ? references.allocationLots(warehouse) : references.appointmentProgress(id, lock);
                // 仅管理端可选批次复用已裁剪的库存款号与规格，报工和锁定校验不外带关联键。
                var showItem = id == null && kind == StockKind.allocate && adminReferences() && stock.authorized(kind, "styleId");
                // 规格字段在款号基础上独立核验。
                var showSku = showItem && stock.authorized(kind, "skuId");
                // 对应档案标签与标识须在同一条授权候选中出现。
                yield list.stream().filter(row -> row.get("available") != null && (id == null || id.toString().equals(row.get("value"))))
                        .map(row -> {
                            // 款号只来自可见的成品档案，不能根据批次号猜测。
                            var item = showItem && !row.get("label").toString().isBlank()
                                    && row.get("styleName") instanceof String name && !name.isBlank()
                                    ? Objects.toString(row.get("styleId"), null) : null;
                            // 已分规格的成品须同时有真实可见款号及规格标签。
                            var sku = item != null && showSku && row.get("skuName") instanceof String name && !name.isBlank()
                                    ? Objects.toString(row.get("skuId"), null) : null;
                            // 保留原选项批次键、文案和精确可用量。
                            return new Source(row.get("value").toString(), row.get("label").toString(),
                                    row.get("available").toString(), null, null, item, sku);
                        }).toList();
            }
            case "SALE", "ALLOCATE" -> stock.transportSources("SALE".equals(type) ? StockKind.sale : StockKind.allocate, keyword, id, lock)
                    .stream().map(row -> new Source(row.id.toString(), row.number, row.totalQuantity.toPlainString())).toList();
            case "PACKING" -> (id == null ? packing.transportSources(keyword) : List.of(packing.loadForTransport(id)))
                    .stream().map(this::packingSource).toList();
            case "FABRIC", "ACCESSORY" -> supply.transportDeliveries("FABRIC".equals(type)
                    ? SupplyKind.FabricDelivery : SupplyKind.AccessoryDelivery, id, keyword, lock, active)
                    .stream().map(row -> new Source(row.value(), row.label(), row.remaining())).toList();
            case "PURCHASE" -> supply.transportPurchases(id, keyword, lock, active).stream()
                    .map(this::purchaseSource).toList();
            default -> {
                // 不允许任意来源名称触发其他模块的查询。
                check(false, "不支持的装运来源");
                yield List.of();
            }
        };
    }

    /**
     * 复核管理端原标签授权 -> 对照供货模块同一采购行返回的主键及来源资源 -> 仅输出已核对的采购单归属。
     * @param row 供货模块按采购范围、字段、物料和仓库权限筛选的候选
     * @return 采购行选择值与可见父单标识，不支持的来源保留原选项
     */
    private Source purchaseSource(SupplyService.Option row) {
        // 未提供关联标签、数量不可见或非页面请求时不解析只读引用。
        var parent = adminReferences() && view("quantity") && row.label() != null && !row.label().isBlank()
                && row.referenceKeys() != null ? row.referenceKeys().get("purchaseId") : null;
        // 原撤审守卫用的父键和供货模块复核的档案键必须一致，类别不能从单号推断。
        if (parent == null || row.batch() == null || !row.batch().equals(parent.id())
                || !(OrderKind.FABRIC_PURCHASE.resource.equals(parent.source()) || OrderKind.ACCESSORY_PURCHASE.resource.equals(parent.source()))) {
            // 不放行申购、生产等其他订单类型。
            return new Source(row.value(), row.label(), row.remaining());
        }
        // 可用于展示的采购主键与原采购行键保持独立。
        return new Source(row.value(), row.label(), row.remaining(), parent.id(), parent.source(), null, null);
    }

    /** 按已存来源复核关联权限 -> 写入和工作簿只复用授权标签，不输出展示关联键。 */
    private String historyLabel(Transport doc, TransportLine row, boolean writing) {
        // 保留历史来源失权时的空标签语义。
        var source = historySource(doc, row, writing);
        return source == null ? null : source.label();
    }

    /**
     * 作废销售及装箱按原单复核 -> 批次和报工按历史标签复核 -> 其他来源精确回查，采购主单与名称复用同一结果。
     * @param doc 已授权单据
     * @param row 该单据保存的来源行
     * @param writing 是否需按写入语义锁定来源
     * @return 有效来源，失效时返回空值或原业务权限异常
     */
    private Source historySource(Transport doc, TransportLine row, boolean writing) {
        // 作废后允许来源逆向。仅限读取当前柜单或发货计划的原行，不改变选单、编辑或流转条件。
        if (!writing && State.VOID.name().equals(doc.getStatus())
                && Set.of("SALE", "ALLOCATE", "PACKING").contains(row.getSourceType())) {
            require(doc.getId() != null && doc.getId().equals(row.getTransportId())
                    && row.getSourceId() != null && Kind.valueOf(doc.getKind()).sources.contains(row.getSourceType()));
            // 作废装箱沿用装箱计划原文案，不增加出库引用。
            if ("PACKING".equals(row.getSourceType())) return new Source(row.getSourceId().toString(),
                    packing.transportHistoryLabel(row.getSourceId()), null);
            var kind = "SALE".equals(row.getSourceType()) ? StockKind.sale : StockKind.allocate;
            // 作废销售或配货只返回原入口允许显示的编号。
            return new Source(row.getSourceId().toString(), stock.transportHistoryLabel(kind, row.getSourceId()), null);
        }
        // 只按已授权的原始主键取历史标签，不回退到存储的自由文本。
        if (Set.of("LOT", "PROGRESS").contains(row.getSourceType())) {
            var kind = warehouseKind(doc);
            stock.require(kind, "query");
            require(stock.authorized(kind, "quantity"));
            // 可用量归零后仍允许按已保存的原来源取标签。
            return new Source(row.getSourceId().toString(),
                    references.label(kind, kind == StockKind.selfin ? "progressId" : "lotId", row.getSourceId()), null);
        }
        // 其他来源按精确键回查，不接受同号替代。
        return candidates(row.getSourceType(), null, doc.getWarehouseId(), row.getSourceId(), writing, false)
                .stream().findFirst().orElse(null);
    }

    /** 校验装箱数量和容量 -> 按行向上取整，不跨款合并尾箱。 */
    static Integer boxes(BigDecimal quantity, Integer capacity) {
        if (capacity == null) return null;
        // 仅整件可以按件装箱，箱数受数据库整型上限约束。
        check(capacity > 0 && quantity.signum() > 0 && quantity.stripTrailingZeros().scale() <= 0, "整箱件数及装箱数量必须为正整数");
        var result = quantity.divide(BigDecimal.valueOf(capacity), 0, RoundingMode.CEILING);
        check(result.compareTo(BigDecimal.valueOf(Integer.MAX_VALUE)) <= 0, "箱数超过上限");
        return result.intValueExact();
    }

    /** 使用当前锁定的来源上限 -> 扣除其他未释放任务 -> 拒绝超量。 */
    private void verifySource(Transport doc, TransportLine row) {
        // 预约可用量和采购行分别由原模块锁后重读。
        var type = row.getSourceType();
        BigDecimal limit;
        if ("PURCHASE".equals(type)) {
            // 只从已审采购明细取父键，供撤审守卫使用。
            var found = supply.transportPurchases(row.getSourceId(), null, true, true);
            require(found.size() == 1);
            row.setSourceParentId(Long.valueOf(found.getFirst().batch()));
            limit = new BigDecimal(found.getFirst().remaining());
        } else {
            // 来源标识不允许在旧行上换成其他类型。
            var found = candidates(type, null, doc.getWarehouseId(), row.getSourceId(), true, true);
            check(found.size() == 1, "来源不可见、失效或已无可用量，请重新选择");
            limit = new BigDecimal(found.getFirst().available());
        }
        // 已转入库由正式入库草稿占量，不再重复扣除。已发运的预约批次不继续占用计划量。
        var active = Wrappers.lambdaQuery(TransportLine.class).eq(TransportLine::getSourceType, type)
                .eq(TransportLine::getSourceId, row.getSourceId()).ne(doc.getId() != null, TransportLine::getTransportId, doc.getId())
                .inSql(TransportLine::getTransportId, "SELECT id FROM stock_transport WHERE deleted = 0 "
                        + "AND status NOT IN ('VOID','CONVERTED') AND (kind <> 'BOOKING' OR status <> 'FINISHED')");
        // 不能按当前用户的记录范围缩小全局占量，也不能回传其他部门的总量。
        var reserved = lines.selectList(active.select(TransportLine::getQuantity)).stream()
                .map(TransportLine::getQuantity).reduce(BigDecimal.ZERO, BigDecimal::add);
        check(reserved.add(row.getQuantity()).compareTo(limit) <= 0, "本次数量超过当前来源剩余额度，请核对其他装运任务");
    }

    /** 所有来源逐行锁定成功后再按完整柜单核验外箱，不能分批或跨柜拆走其中一份计划。 */
    private void verifyBundles(List<TransportLine> rows) {
        // 装箱和直接销售两种来源分别校验，避免同柜重复或绕过原装箱关系。
        var quantities = rows.stream().filter(row -> "PACKING".equals(row.getSourceType()))
                .collect(Collectors.toMap(TransportLine::getSourceId, TransportLine::getQuantity));
        var sales = rows.stream().filter(row -> "SALE".equals(row.getSourceType()))
                .map(TransportLine::getSourceId).collect(Collectors.toSet());
        if (quantities.isEmpty() && sales.isEmpty()) return;
        packing.requireWholeBundles(quantities, sales);
        // 同一批货只能按销售出库或装箱计划中的一种占量，其他部门和已完结柜单同样生效。
        var alternatives = packing.transportLinks(quantities.keySet(), sales);
        var excludedSales = new HashSet<Long>();
        var excludedPlans = new HashSet<Long>();
        for (var link : alternatives.entrySet()) {
            if (quantities.containsKey(link.getValue())) excludedSales.add(link.getKey());
            if (sales.contains(link.getKey())) excludedPlans.add(link.getValue());
        }
        check(Collections.disjoint(excludedSales, sales), "同一销售出库与对应装箱计划不能重复装柜");
        if (excludedSales.isEmpty() && excludedPlans.isEmpty()) return;
        // 保存新行及编辑移除旧行之后再查，允许草稿一次性改换来源，但禁止部分混用。
        var conflict = Wrappers.lambdaQuery(TransportLine.class)
                .inSql(TransportLine::getTransportId, "SELECT id FROM stock_transport WHERE deleted = 0 AND status <> 'VOID'")
                .and(q -> {
                    if (!excludedSales.isEmpty()) q.eq(TransportLine::getSourceType, "SALE").in(TransportLine::getSourceId, excludedSales);
                    if (!excludedPlans.isEmpty()) q.or(!excludedSales.isEmpty())
                            .eq(TransportLine::getSourceType, "PACKING").in(TransportLine::getSourceId, excludedPlans);
                });
        check(!lines.exists(conflict), "同一销售出库已有另一种来源的装柜记录，请统一按原来源装运");
    }

    /** 客户端显式提交集合 -> 逐字段校验并赋值，省略和未授权属性不会覆盖原值。 */
    private boolean patch(Object target, Map<String, String> values, boolean add, List<String> allowed) {
        // 未登记字段不得传入任意 Bean 属性路径。
        var bean = new BeanWrapperImpl(target);
        boolean changed = false;
        for (var entry : values.entrySet()) {
            // 主表类型和既有行来源固定，换来源应先作废或重新建行。
            var key = entry.getKey();
            check(allowed.contains(key), "存在未登记的输入字段");
            edit(add, key);
            var value = parse(key, entry.getValue());
            var old = bean.getPropertyValue(key);
            if (Objects.equals(value, old) || value instanceof BigDecimal n && old instanceof BigDecimal prior && prior.compareTo(n) == 0) continue;
            check(old == null || !Set.of("kind", "sourceType", "sourceId").contains(key), "既有任务类型和来源不可改写，请重新建单或换行");
            bean.setPropertyValue(key, value);
            changed = true;
        }
        return changed;
    }

    /** 按白名单转数字或日期 -> 拒绝超范围输入及带精度损失的数量。 */
    static Object parse(String key, String raw) {
        if (raw == null || raw.isBlank()) return null;
        // 业务文本保留内部空格，货品编码不转数字。
        var text = raw.strip();
        try {
            return switch (key) {
                case "date" -> LocalDate.parse(text);
                case "warehouseId", "sourceId", "fileId" -> {
                    check(text.matches("[1-9][0-9]{0,18}"), "来源标识不正确");
                    yield Long.valueOf(text);
                }
                case "capacity" -> Integer.valueOf(text);
                case "quantity" -> {
                    check(text.matches("[0-9]{1,12}(\\.[0-9]{1,6})?"), "数量最多 12 位整数和 6 位小数");
                    yield new BigDecimal(text);
                }
                case "kind" -> Kind.valueOf(text).name();
                default -> {
                    // 字符长度与业务表字段一致。
                    int max = switch (key) {
                        case "destination" -> 180;
                        case "crew", "reference" -> 120;
                        case "remark" -> 500;
                        case "lineRemark" -> 240;
                        default -> 24;
                    };
                    check(text.length() <= max, "装运字段过长");
                    yield text;
                }
            };
        } catch (IllegalArgumentException | DateTimeParseException e) {
            // 不记录原始文本，避免敏感值进入错误日志。
            log.error("预约与装运 - 输入格式不正确, 字段: {}", key);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "请核对日期、类型或数量格式");
        }
    }

    /** 新建确定当前部门和范围 -> 修改锁定版本和草稿 -> 同事务保存单头、明细与动态列。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String save(TransportUpdateDTO input, boolean add) {
        // 新建不得指定已有版本，修改必须提供原主键和版本。
        action(add ? "add" : "update");
        require(view("status", "kind"));
        check(add ? input.getId() == null && input.getVersion() == null : input.getId() != null && input.getVersion() != null, "请核对单号和版本");
        var doc = new Transport();
        var previous = add ? null : read(input.getId(), true);
        if (add) {
            // 新单按建档人员所在部门授权，不允许从请求传入人员或部门。
            var dept = RequestUtil.getRequestUser().getDepartmentId();
            var scope = resolver.resolve(SCOPE);
            require(dept != null && switch (scope.kind()) {
                case ALL, SELF_OR_DEPARTMENTS -> true;
                case SELF -> scope.departmentId() == null || Objects.equals(scope.departmentId(), dept);
                case DEPARTMENTS -> scope.departmentIds().contains(dept);
                default -> false;
            });
            doc.setDepartmentId(dept);
            doc.setStatus(State.DRAFT.name());
            doc.setVersion(0);
            doc.setDeleted(false);
        } else {
            // 后续合并操作仅针对读取到的最新版。
            check("DRAFT".equals(previous.getStatus()) && input.getVersion().equals(previous.getVersion()), "只允许修改当前版本的草稿");
            BeanUtils.copyProperties(previous, doc);
        }
        // 写入前校验全部业务约束，受限字段保持原有值。
        boolean changed = patch(doc, input.getValues(), add, HEAD);
        check(doc.getKind() != null && doc.getDate() != null && doc.getDestination() != null, "请选择类型、日期并填写地点");
        var kind = Kind.valueOf(doc.getKind());
        check((kind == Kind.INBOUND || kind == Kind.BOOKING) == (doc.getWarehouseId() != null), "仅库存预约必须选择仓库");
        check(kind == Kind.AIR || doc.getFileId() == null, "仅空运任务允许绑定空运附件");
        if (doc.getFileId() != null) attachment(doc.getFileId(), add || !Objects.equals(previous.getFileId(), doc.getFileId()));
        if (doc.getWarehouseId() != null) {
            // 提交和审核均使用实际仓库操作范围。
            require(view("warehouseId") && references.label(warehouseKind(doc), "warehouseId", doc.getWarehouseId()) != null);
            references.lockAppointmentWarehouse(warehouseKind(doc), doc.getWarehouseId(), true);
        }
        // 主记录和动态列共用同一事务与版本。
        design.validateRequired(RESOURCE, doc, previous);
        RequestUtil.verifyCurrentSession();
        if (add) {
            doc.setNumber(numbers.generateOrderNo(BizOrderTypeEnum.STOCK_TRANSPORT));
            check(documents.insert(doc) == 1, "装运单创建失败");
        }
        changed |= saveItems(doc, input.getLines(), add);
        changed |= design.save(RESOURCE, doc.getId(), input.getExtensions(), add);
        // 无差异时不改变版本、不发布变更。
        if (!add && changed) persist(doc, State.DRAFT.name());
        if (add || changed) audit(doc, add ? null : previous.getStatus(), add ? "新建" : "修改");
        return doc.getId().toString();
    }

    /** 按父键和稳定行号合并 -> 在来源锁内重算箱数及占量 -> 保存行和动态列。 */
    private boolean saveItems(Transport doc, List<TransportUpdateDTO.Item> items, boolean add) {
        // 无货品的派工单仅按地点和班次派工。
        var kind = Kind.valueOf(doc.getKind());
        if (kind == Kind.DISPATCH) {
            check(items == null || items.isEmpty(), "派工申请不接受货品行");
            return false;
        }
        require(view("lines", "sourceType", "sourceId", "quantity"));
        var stored = rows(doc.getId());
        if (items == null) {
            check(!stored.isEmpty(), "请先选择装运货品");
            // 即使只调整单头，也不允许跨仓或绕过已失效来源。
            stored.forEach(row -> verifySource(doc, row));
            verifyBundles(stored);
            return false;
        }
        edit(add, "lines");
        check(!items.isEmpty(), "请先选择装运货品");
        var original = stored.stream().collect(Collectors.toMap(TransportLine::getId, row -> row));
        var changed = false;
        var current = new ArrayList<TransportLine>();
        var seen = new HashSet<String>();
        for (var input : items) {
            // 原行必须在当前单据中恰好出现一次，新行不得借用其他单据的键。
            var fresh = input.getId() == null;
            var row = fresh ? new TransportLine() : original.remove(input.getId());
            require(row != null);
            var modified = patch(row, input.getValues(), add, ITEM);
            check(kind.sources.contains(Objects.toString(row.getSourceType(), "")) && row.getSourceId() != null
                    && row.getQuantity() != null && row.getQuantity().signum() > 0, "请核对任务类型、来源和正数数量");
            check(seen.add(row.getSourceType() + "/" + row.getSourceId()), "同一来源请合并在一行");
            check(kind != Kind.BOOKING || row.getCapacity() != null, "预约申请请填写整箱件数");
            row.setBoxes(boxes(row.getQuantity(), row.getCapacity()));
            row.setTransportId(doc.getId());
            row.setRowExtensions(input.getRowExtensions());
            verifySource(doc, row);
            if (fresh) {
                // 草稿允许移除后再带入相同来源，沿用原主键与创建信息。
                var previous = add ? null : lines.previous(row);
                row.setDeleted(false);
                if (previous == null) {
                    row.setVersion(0);
                    check(lines.insert(row) == 1, "装运明细创建失败");
                } else {
                    check(Boolean.TRUE.equals(previous.getDeleted()), "请在原货品行修改数量，不能替换原行主键");
                    row.setId(previous.getId());
                    row.setVersion(previous.getVersion());
                    check(lines.restore(row, RequestUtil.getRequestUserId(), java.time.LocalDateTime.now()) == 1, "装运明细已变更");
                }
            } else if (modified) {
                check(lines.updateById(row) == 1, "装运明细已变更");
            }
            current.add(row);
            changed |= modified || fresh;
        }
        if (!original.isEmpty()) {
            // 整行删除需要拥有该行每个已填列的修改权，避免借替换数组删除受限信息。
            for (var row : original.values()) {
                require(historyLabel(doc, row, true) != null);
                var bean = new BeanWrapperImpl(row);
                ITEM.stream().filter(key -> bean.getPropertyValue(key) != null).forEach(key -> edit(false, key));
                check(lines.deleteById(row.getId()) == 1, "移除装运明细失败");
            }
            changed = true;
        }
        verifyBundles(current);
        // 原行键和分配的新键逐项对应，动态字段不能跨行移植。
        return design.saveRows(RESOURCE, doc.getId(), "lines", current, items.stream().map(TransportUpdateDTO.Item::getId).toList(),
                current.stream().map(TransportLine::getId).toList(), add) || changed;
    }


    /** 按任务类型和当前状态确定目标 -> 禁止跳过审批、提前派工或错序撤回。 */
    static State next(Kind kind, State from, String operation) {
        // 只能走当前申请允许的动作，撤销按逆序进行。
        State target = switch (operation) {
            case "submit" -> from == State.DRAFT ? State.SUBMITTED : null;
            case "withdraw" -> from == State.SUBMITTED ? State.DRAFT : null;
            case "approve" -> from == State.SUBMITTED ? State.APPROVED : null;
            case "unapprove" -> from == State.APPROVED ? State.SUBMITTED : null;
            case "dispatch" -> kind == Kind.DISPATCH && from == State.APPROVED ? State.ASSIGNED : null;
            case "recall" -> kind == Kind.DISPATCH && from == State.ASSIGNED ? State.APPROVED : null;
            case "finish" -> kind != Kind.INBOUND && from == (kind == Kind.DISPATCH ? State.ASSIGNED : State.APPROVED)
                    ? State.FINISHED : null;
            case "reopen" -> kind != Kind.INBOUND && from == State.FINISHED
                    ? (kind == Kind.DISPATCH ? State.ASSIGNED : State.APPROVED) : null;
            case "convert" -> kind == Kind.INBOUND && from == State.APPROVED ? State.CONVERTED : null;
            case "cancelConversion" -> kind == Kind.INBOUND && from == State.CONVERTED ? State.APPROVED : null;
            case "void" -> from == State.DRAFT ? State.VOID : null;
            default -> null;
        };
        check(target != null, "当前任务类型或状态不支持该操作");
        return target;
    }

    /** 锁定来源和单头 -> 检查状态前置条件 -> 正向转入库或解除后作废草稿 -> 统一登记审计。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String transition(TransportUpdateDTO.Action input, String operation) {
        // 不接受业务字段，转换按当前锁定的实际行提交。
        action(operation);
        require(view("kind", "status"));
        var doc = read(input.id(), true);
        check(doc.getVersion().equals(input.version()), "单据版本已变化，请刷新");
        var kind = Kind.valueOf(doc.getKind());
        var previous = doc.getStatus();
        var target = next(kind, State.valueOf(previous), operation);
        // 派工单与计价共用原单行锁，关联计价须先在价格管理撤销。
        if (kind == Kind.DISPATCH && Set.of("withdraw", "void").contains(operation)) {
            ratios.getObject().guardDispatch(doc.getId());
        }
        var stored = rows(doc.getId());
        if (doc.getWarehouseId() != null) {
            require(view("warehouseId"));
            references.lockAppointmentWarehouse(warehouseKind(doc), doc.getWarehouseId(),
                    Set.of("submit", "approve", "finish", "convert", "reopen").contains(operation));
        }
        // 正向动作重新计算可用，撤回只校验历史来源权限，避免额度用尽后无法释放。
        if (kind != Kind.DISPATCH) {
            require(view("lines", "sourceType", "sourceId", "quantity") && !stored.isEmpty());
            for (var row : stored) {
                if (Set.of("submit", "approve", "finish", "convert", "reopen").contains(operation)) verifySource(doc, row);
                else require(historyLabel(doc, row, true) != null);
            }
        }
        if (kind == Kind.CABINET && Set.of("submit", "approve", "finish", "reopen").contains(operation)) {
            verifyBundles(stored);
        }
        if (Set.of("submit", "approve").contains(operation)) {
            if (kind == Kind.AIR || kind == Kind.CABINET) {
                require(view("reference"));
                check(doc.getReference() != null, "请填写航班或柜号");
            }
            if (doc.getFileId() != null) {
                require(view("fileId"));
                attachment(doc.getFileId(), false);
            }
        }
        if ("dispatch".equals(operation)) {
            require(view("crew"));
            check(doc.getCrew() != null, "派工前请在草稿填写班次与设备");
        }
        // 撤转先清除关联再作废原单，冲销后的库存流水及原始单据必须保留。
        Long remove = null;
        Integer version = null;
        if ("convert".equals(operation)) {
            require(view("date", "stockDocumentId"));
            RequestUtil.requireOpenRoute("POST /openapi/stock/selfin");
            doc.setStockDocumentId(createReceipt(doc, stored));
        } else if ("cancelConversion".equals(operation)) {
            require(view("stockDocumentId"));
            RequestUtil.requireOpenRoute("POST /openapi/stock/selfin/transitions/void");
            stock.require(StockKind.selfin, "void");
            remove = doc.getStockDocumentId();
            var receipt = stock.detail(StockKind.selfin, remove);
            check("DRAFT".equals(receipt.get("status")), "请在原成品入库单冲销、撤审至草稿后再撤转");
            version = (Integer) receipt.get("version");
            doc.setStockDocumentId(null);
        }
        doc.setStatus(target.name());
        persist(doc, previous);
        if (remove != null) {
            // 目标版本若已改变则作废失败，连同解除关联一并回滚。
            stock.transition(StockKind.selfin, "void", new StockUpdateDTO.Transition(remove, version));
        }
        audit(doc, previous, operation);
        return doc.getId().toString();
    }

    /** 重新读取报工和款色码 -> 唯一规格映射 -> 通过原授权服务生成自制入库草稿。 */
    private Long createReceipt(Transport doc, List<TransportLine> stored) {
        // 不使用内部旁路创建，不隐式审核或过账。
        stock.require(StockKind.selfin, "add");
        stock.require(StockKind.selfin, "transfer");
        require(stock.authorized(StockKind.selfin, "skuId"));
        var transfer = new StockUpdateDTO();
        transfer.put("date", doc.getDate().toString());
        transfer.put("warehouseId", doc.getWarehouseId().toString());
        var entries = new ArrayList<StockUpdateDTO.Item>();
        for (var line : stored) {
            // 子件保持制单已指定的规格，普通报工按可见款色和尺码唯一匹配。
            var source = references.appointmentProgress(line.getSourceId(), true).getFirst();
            var sku = source.get("skuId");
            if (sku == null) {
                require(stock.authorized(StockKind.selfin, "color") && stock.authorized(StockKind.selfin, "size"));
                sku = skus.appointmentSku(Long.valueOf(source.get("styleId").toString()),
                        Objects.toString(source.get("color"), ""), Objects.toString(source.get("size"), ""));
                check(sku != null, "报工对应规格缺失或不唯一，请核对款号、颜色和尺码");
            }
            // 仅写报工、数量、货品规格，单号和批次按库存模块规则分配。
            var item = new StockUpdateDTO.Item();
            item.put("progressId", line.getSourceId().toString());
            item.put("quantity", line.getQuantity().toPlainString());
            item.put("skuId", sku.toString());
            entries.add(item);
        }
        transfer.setLines(entries);
        return Long.valueOf(stock.save(StockKind.selfin, transfer, true));
    }

    /** 原状态、原记录范围及实体版本联合更新 -> 冲突时中断整单。 */
    private void persist(Transport doc, String previous) {
        // 乐观锁插件负责对版本进行比对及递增。
        RequestUtil.verifyCurrentSession();
        doc.setUpdateTime(null);
        var update = Wrappers.lambdaUpdate(Transport.class).eq(Transport::getId, doc.getId())
                .eq(Transport::getStatus, previous);
        check(documents.update(doc, scopes.update(update, SCOPE, Transport::getDepartmentId, Transport::getCreateBy)) == 1,
                "版本、状态或权限已变更，请刷新");
    }

    /** 读取所有仍存在引用的任务，不按操作者部门过滤，也不暴露被引用单号。 */
    private void guard(LambdaQueryWrapper<TransportLine> query) {
        // 反向动作必须覆盖其他部门和已完结任务。
        check(!lines.exists(query.inSql(TransportLine::getTransportId,
                "SELECT id FROM stock_transport WHERE deleted = 0 AND status <> 'VOID'")), "已有有效装运任务，请先撤回并作废");
    }

    /** 原库存单锁内复核关联 -> 禁止改写预约草稿及撤销有效拼柜或发货计划。 */
    public void guardStock(Long id, String operation) {
        if (Set.of("edit", "delete", "void").contains(operation)) {
            // 原单的冲销和撤审仍须允许，以便撤转。
            check(!documents.exists(Wrappers.lambdaQuery(Transport.class).eq(Transport::getStockDocumentId, id)),
                    "该入库单来自预约，请先从预约单撤转");
        }
        if (Set.of("reverse", "unapprove", "void", "delete", "close").contains(operation)) {
            guard(Wrappers.lambdaQuery(TransportLine.class).in(TransportLine::getSourceType, "SALE", "ALLOCATE")
                    .eq(TransportLine::getSourceId, id));
        }
    }

    /** 原送货和报工单撤销 -> 核对有效的拼柜与预约行。 */
    public void guardSupply(Long id) {
        // 供应记录共表，限定对应的三种业务类型。
        guard(Wrappers.lambdaQuery(TransportLine.class).in(TransportLine::getSourceType, "FABRIC", "ACCESSORY", "PROGRESS")
                .eq(TransportLine::getSourceId, id));
    }

    /** 采购单撤回 -> 按已保存采购行的归属检查空运引用。 */
    public void guardPurchase(Long id) {
        // 先与空运建单共锁，再判断其他事务最新提交的引用。
        supply.lockTransportPurchase(id);
        // 不依赖可能已经变更的行序号。
        guard(Wrappers.lambdaQuery(TransportLine.class).eq(TransportLine::getSourceParentId, id));
    }

    /** 预装柜引用装箱任务 -> 原装箱操作撤回前检查。 */
    public void guardPacking(Long id) {
        // 只锁定真实存在的装箱来源。
        guard(Wrappers.lambdaQuery(TransportLine.class).eq(TransportLine::getSourceType, "PACKING")
                .eq(TransportLine::getSourceId, id));
    }

    /** 记录审批前后状态及版本 -> 冻结实际经办来源 -> 仅在事务提交后发布脱敏摘要。 */
    private void audit(Transport doc, String previous, String operation) {
        // 外部应用及人工经办身份不可混淆。
        var source = RequestUtil.getOpenAccount() == null ? AuditChangeSourceTypeEnum.HUMAN : AuditChangeSourceTypeEnum.THIRD_PARTY;
        var action = previous == null ? DataChangeLogActionEnum.INSERT : DataChangeLogActionEnum.UPDATE;
        var changes = new ArrayList<AuditFieldChange>();
        if (!Objects.equals(previous, doc.getStatus())) {
            changes.add(AuditFieldChange.builder().field("status").label("状态").before(previous).after(doc.getStatus()).build());
        }
        // 只记录不包含附件、部门、客户或地址的业务摘要。
        changes.add(AuditFieldChange.builder().field("version").label("版本")
                .before(previous == null ? null : Integer.toString(doc.getVersion() - 1)).after(doc.getVersion().toString()).build());
        var label = switch (operation) {
            case "submit" -> "提交";
            case "withdraw" -> "撤回";
            case "approve" -> "审核";
            case "unapprove" -> "撤审";
            case "dispatch" -> "派工";
            case "recall" -> "撤销派工";
            case "finish" -> "完结";
            case "reopen" -> "撤销完结";
            case "convert" -> "转成品入库";
            case "cancelConversion" -> "撤销转入库";
            case "void" -> "作废";
            default -> operation;
        } + "预约与装运单";
        var event = new DataChangeAuditEventCommand(AuditContextHolder.get(), doc.getId(),
                DataChangeLogBusinessTypeEnum.STOCK_TRANSPORT_VALUE, action.getValue(), source.getValue(), null, label,
                null, null, null, null, label, changes);
        // 事务回滚不投递成功日志。
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            /** 外层库存和物流事务共同提交 -> 异步写入。 */
            @Override
            public void afterCommit() {
                // 使用统一审计发布器。
                publisher.publish(event);
            }
        });
        log.info("预约与装运 - 写入, id: {}", doc.getId());
    }
}
