package com.diluxue.diplus.boot.module.business.quality.physical.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.audit.context.AuditContextHolder;
import com.diluxue.diplus.base.module.support.audit.event.AuditChangeSourceTypeEnum;
import com.diluxue.diplus.base.module.support.audit.event.AuditFieldChange;
import com.diluxue.diplus.base.module.support.audit.event.DataChangeAuditEventCommand;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.base.module.support.file.service.FileService;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.mps.dao.MpsLineDao;
import com.diluxue.diplus.boot.module.business.mps.dao.MpsOrderDao;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsLine;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsOrder;
import com.diluxue.diplus.boot.module.business.mps.service.MpsService;
import com.diluxue.diplus.boot.module.business.order.dao.OrderLineDao;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.quality.physical.dao.PhysicalDao;
import com.diluxue.diplus.boot.module.business.quality.constant.PhysicalType;
import com.diluxue.diplus.boot.module.business.quality.domain.entity.QualityCriterionEntity;
import com.diluxue.diplus.boot.module.business.quality.service.QualityCriterionService;
import com.diluxue.diplus.boot.module.business.quality.physical.domain.dto.PhysicalAddDTO;
import com.diluxue.diplus.boot.module.business.quality.physical.domain.dto.PhysicalAddDTO.Action;
import com.diluxue.diplus.boot.module.business.quality.physical.domain.dto.PhysicalAddDTO.Edit;
import com.diluxue.diplus.boot.module.business.quality.physical.domain.dto.PhysicalAddDTO.Line;
import com.diluxue.diplus.boot.module.business.quality.physical.domain.dto.PhysicalQueryDTO;
import com.diluxue.diplus.boot.module.business.quality.physical.domain.entity.PhysicalEntity;
import com.diluxue.diplus.boot.module.business.quality.physical.domain.entity.PhysicalEntity.Source;
import com.diluxue.diplus.boot.module.business.quality.physical.domain.entity.PhysicalEntity.State;
import com.diluxue.diplus.boot.module.business.quality.physical.domain.entity.PhysicalEntity.Test;
import com.diluxue.diplus.boot.module.business.quality.physical.domain.vo.PhysicalExcelVO;
import com.diluxue.diplus.boot.module.business.quality.physical.domain.vo.PhysicalVO;
import com.diluxue.diplus.boot.module.business.quality.physical.domain.vo.PhysicalVO.Candidate;
import com.diluxue.diplus.boot.module.business.stock.dao.StockDocumentDao;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockUpdateDTO;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyKind;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import java.math.BigDecimal;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum.QUALITY_PHYSICAL;
import static com.diluxue.diplus.boot.module.business.quality.physical.domain.entity.PhysicalEntity.State.*;

/** 理化报告业务。锁顺序为上游原单、理化单、库存单；每笔只处理一个送检来源。 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PhysicalService implements PageRecords.ReferenceSource {
    /** 当前业务主资源及其独立新增授权。 */
    private static final String RESOURCE = "qualityPhysical";
    /** 独立菜单操作。 */
    private static final String PREFIX = "quality:physical:";
    /** 未命中权限、版本及并发冲突均不能透露其他部门记录详情。 */
    private static final String STALE = "理化单或来源已变化，请刷新后再操作";
    /** 检测明细组。 */
    private static final String TESTS = "tests";
    /** 业务操作与日志映射。 */
    @RequiredArgsConstructor
    public enum OperationType {
        ADD("add", "送检"),
        UPDATE("update", "编辑"),
        GENERATE("generate", "转物测"),
        CLOSE("close", "关闭待转"),
        REOPEN("reopen", "反关闭"),
        REJECT("reject", "退回待转"),
        RESTORE("restore", "撤销退回"),
        SUBMIT("submit", "提交"),
        WITHDRAW("withdraw", "撤交"),
        APPROVE("approve", "审核"),
        UNAPPROVE("unapprove", "反审"),
        COUNT("count", "预缩盘点"),
        CANCELCOUNT("cancelCount", "解除盘点"),
        VOID("void", "作废");
        /** 当前权限尾码。 */
        final String key;
        /** 不含业务值的审计动作。 */
        final String title;
    }

    private final PhysicalDao dao;
    private final FieldAccess fields;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final PageDesignService design;
    private final FileService files;
    private final UserService users;
    private final SnowflakeIdGenerator ids;
    private final BizNoUtil numbers;
    private final SupplyService supply;
    private final SupplyDao supplies;
    private final MpsService mps;
    private final MpsOrderDao orders;
    private final MpsLineDao lines;
    private final TradeOrderDao tradeOrders;
    private final OrderLineDao orderLines;
    private final ProductItemDao styles;
    private final AutomationService automation;
    private final StockService stock;
    private final StockDocumentDao stockDocs;
    private final AuditEventPublisher publisher;
    private final DataChangeLogDao logs;
    private final QualityCriterionService criteria;

    /** 使用锁定的送检来源分类 -> 入库批次另按可操作的物料档案判别。 */
    private PhysicalType physicalType(PhysicalEntity doc) {
        // 禁止由界面指定类别，以免跨来源带入项目。
        return switch (Source.valueOf(doc.getSourceType())) {
            case FabricPurchase, FabricDelivery, FabricQuality -> PhysicalType.FABRIC;
            case AccessoryPurchase, AccessoryDelivery, AccessoryQuality -> PhysicalType.ACCESSORY;
            case MpsLine, OrderColor -> PhysicalType.FINISHED;
            case Inbound -> {
                // 原批次及物料档案需在操作仓内可用，不能将未知类型当作辅料。
                var lot = supplies.selectById(doc.getSourceId());
                if (supply.canUseLot(lot, MaterialArchive.FABRIC, true)) yield PhysicalType.FABRIC;
                require(supply.canUseLot(lot, MaterialArchive.ACCESSORY, true));
                yield PhysicalType.ACCESSORY;
            }
        };
    }

    /** 在转单事务内锁定默认项目 -> 复核新增行权限 -> 为新行分配稳定键并校验动态列。 */
    private void generateDefaults(PhysicalEntity doc) {
        // 对外应用也必须获准读取检验参数。禁用自动化时仍按原有空草稿转单。
        RequestUtil.requireOpenRoute("GET /openapi/quality/criterion/page");
        var templates = criteria.physicalDefaults(physicalType(doc));
        if (templates.isEmpty()) return;
        // 原待转任务不得覆盖数据。外部应用同时需要获得修改物测报告的授权。
        check(doc.getTests().isEmpty(), "待转任务已有项目，请刷新核对原报告");
        RequestUtil.requireOpenRoute("PUT /openapi/quality/physical");
        require(granted(PREFIX + "update"));
        write(TESTS, false);
        write(TESTS, true);
        write("testName", true);
        // 单边限值只需相应字段的新增权限。
        if (templates.stream().anyMatch(item -> item.getPhysicalMin() != null)) write("lowerLimit", true);
        if (templates.stream().anyMatch(item -> item.getPhysicalMax() != null)) write("upperLimit", true);
        // 使用行键维护动态值，不把来源参数主键当成报告行标识。
        var tests = templates.stream().map(item -> newTest(item, ids.nextLongId())).toList();
        doc.setTests(tests);
        doc.setPassed(null);
        design.saveRows(RESOURCE, doc.getId(), TESTS, tests, Collections.nCopies(tests.size(), null),
                tests.stream().map(Test::getRowKey).toList(), false);
    }

    /** 固化当时的参数版本、名称及有符号界限 -> 校验区间 -> 返回待测行。 */
    static Test newTest(QualityCriterionEntity item, Long key) {
        // 每个项目独立分配明细主键，不复制实测值、图片或其他单据的动态值。
        var test = new Test();
        test.setRowKey(key);
        test.setCriterionId(item.getId());
        test.setCriterionVersion(item.getVersion());
        test.setTestName(item.getName());
        test.setLowerLimit(item.getPhysicalMin());
        test.setUpperLimit(item.getPhysicalMax());
        test.setReportImages(List.of());
        evaluate(test);
        return test;
    }

    /** 校验当前业务条件 -> 失败只写固定摘要并终止整笔。 */
    static void check(boolean allowed, String error) {
        if (allowed) return;
        // 错误均来自固定业务文案，无用户输入。
        log.error("理化物测 - 校验失败, reason: {}", error);
        throw new BusinessException(UserErrorCode.PARAM_ERROR, error);
    }

    /** 校验操作或字段 -> 越权统一拒绝。 */
    private static void require(boolean allowed) {
        if (allowed) return;
        // 不返回具体被隐藏的来源和字段。
        log.error("理化物测 - 授权不足, resource: {}", RESOURCE);
        throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对物测单、来源及字段授权");
    }

    /** 按当前请求身份解析后台及应用代办操作权限。 */
    private static boolean granted(String key) {
        // 用户和按钮授权均来自当前会话。
        var user = RequestUtil.getRequestUser();
        var rights = RequestUtil.getUserPermission();
        return user != null && Boolean.TRUE.equals(user.getAdministratorFlag())
                || rights != null && rights.getPermissionList() != null && rights.getPermissionList().contains(key);
    }

    /** 同一组字段逐一核验 -> 任何一列未授权即拒绝派生值。 */
    private boolean view(String... keys) {
        // 明细列与主字段共享同一个资源目录。
        return Arrays.stream(keys).allMatch(key -> fields.canView(RESOURCE, key));
    }

    /** 检查本单查看 -> 检查新增或修改权。 */
    private void write(String key, boolean create) {
        // 新行使用新增授权，已存行使用修改授权。
        require(view(key) && fields.canEdit(create ? RESOURCE + "Create" : RESOURCE, key));
    }

    /** 核验制单、订单及款色码字段 -> 使用无人员扩展的严格记录范围。 */
    private boolean mpsVisible() {
        // 来源摘要包含款号、色、码，任一不可见时整组来源不可选。
        return granted("mps:order:query") && List.of("number", "status", "lines", "itemCode", "color", "sizeName")
                .stream().allMatch(mps::authorized);
    }

    /** 供货记录先校验菜单、编号和状态 -> 收敛上游及仓库 -> 追加严格记录范围。 */
    private List<SupplyRecord> materials(Source type, List<Long> subset, String keyword, boolean active) {
        // 固定枚举映射，成品来源走制单查询。
        var kind = SupplyKind.valueOf(type.name());
        if (!granted(kind.permission + "query") || !fields.canView(kind.resource, "number")
                || !fields.canView(kind.resource, "status")) return List.of();
        // 单选时仅处理指定主键。
        if (subset != null && subset.isEmpty()) return List.of();
        var query = Wrappers.lambdaQuery(SupplyRecord.class).eq(SupplyRecord::getKind, kind.name())
                .in(subset != null, SupplyRecord::getId, subset)
                .like(StringUtils.isNotBlank(keyword), SupplyRecord::getNumber, keyword)
                .eq(active, SupplyRecord::getStatus, kind == SupplyKind.Inbound ? "POSTED" : APPROVED.name());
        if (kind.inspection() || kind.delivery()) {
            // 上游采购、物料及检验来源由原单模块复核。
            var allowed = kind.inspection() ? supply.inspectionIds(kind, subset) : supply.deliveryIds(kind, subset);
            if (allowed.isEmpty()) return List.of();
            query.in(SupplyRecord::getId, allowed);
        } else if (!supply.canReadLots()) return List.of();
        // 无仓库来源保留，有仓库时必须匹配仓库范围。
        var scope = resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY);
        if (scope.kind() != ResolvedDataScope.Kind.ALL) {
            query.and(q -> q.isNull(SupplyRecord::getWarehouseId)
                    .or(!scope.warehouseIds().isEmpty()).in(!scope.warehouseIds().isEmpty(),
                            SupplyRecord::getWarehouseId, scope.warehouseIds()));
        }
        // 条件与范围在源表执行，不能先截断来源再计算理化单总数。
        query.orderByDesc(SupplyRecord::getCreateTime, SupplyRecord::getId);
        var rows = supplies.selectList(scopes.query(query, kind.scope, SupplyRecord::getDepartmentId, SupplyRecord::getCreateBy));
        if (kind != SupplyKind.Inbound) return rows;
        // 由入库原业务按批次和仓库收窄，再按物料类别汇总核验原物料，禁止逐行查询。
        var lotIds = supply.physicalLotIds(rows);
        // 保留原始顺序和经过上游授权的入库行，不查内部衍生批次。
        return rows.stream().filter(row -> lotIds.contains(row.getId())).toList();
    }

    /** 按真实采购类型和两重范围取行 -> 校验指定仓 -> 返回采购明细主键及单头版本。 */
    private List<Candidate> purchases(Source type, List<Long> selected, String keyword, boolean active) {
        // 列表、详情和来源搜索复用同一授权投影，历史查询不需要启用档案。
        return purchases(type, selected, keyword, active, false);
    }

    /** 核对采购、物料字段 -> 写入只锁有权原单 -> 锁内重查采购明细和最新行结案 -> 逐仓核权。 */
    private List<Candidate> purchases(Source type, List<Long> selected, String keyword, boolean active, boolean lock) {
        // 来源类型同时决定采购单和档案类别，不能以同 ID 跨面辅类别取数。
        var kind = type == Source.AccessoryPurchase ? OrderKind.ACCESSORY_PURCHASE : OrderKind.FABRIC_PURCHASE;
        var archive = MaterialArchive.of(kind.accessory());
        if (!SupplyService.canReadPurchase(kind, fields) || !granted(archive.permission + "query")
                || !fields.canView(archive.resource, "code") || !fields.canView(archive.resource, "name")) return List.of();
        // 只取授权采购头的必要列；采购仓仅作内部权限判断，未授权不得显示其来源。
        var query = Wrappers.lambdaQuery(TradeOrderEntity.class)
                .select(TradeOrderEntity::getId, TradeOrderEntity::getOrderNo, TradeOrderEntity::getVersion,
                        TradeOrderEntity::getKind, TradeOrderEntity::getWarehouse)
                .eq(TradeOrderEntity::getKind, kind.name())
                .like(StringUtils.isNotBlank(keyword), TradeOrderEntity::getOrderNo, keyword);
        if (selected != null) {
            // 送检键必须为采购明细；传入采购单头、其他类别或已移除的行均不命中。
            if (selected.isEmpty()) return List.of();
            var ids = orderLines.selectList(Wrappers.lambdaQuery(OrderLineEntity.class)
                            .select(OrderLineEntity::getOrderId).in(OrderLineEntity::getId, selected))
                    .stream().map(OrderLineEntity::getOrderId).distinct().toList();
            if (ids.isEmpty()) return List.of();
            query.in(TradeOrderEntity::getId, ids);
        }
        // 写操作与采购反审、行结案共锁原单。历史和解除仅核对原始关联及权限。
        if (active) query.in(TradeOrderEntity::getStatus, APPROVED.name(), "FINANCED");
        var scoped = scopes.query(query, kind.scope, TradeOrderEntity::getDepartmentId, TradeOrderEntity::getCreateBy);
        var ordersById = tradeOrders.selectList(scoped.last(lock, "FOR UPDATE")).stream()
                .collect(Collectors.toMap(TradeOrderEntity::getId, Function.identity()));
        if (ordersById.isEmpty()) return List.of();
        // 重新检查真实行、物料和最新结案事件，查询仓权限按仓库标签去重。
        var rows = supplies.physicalPurchases(kind.accessory(), resolver.resolve(kind.scope),
                resolver.resolve(archive.scope), selected, StringUtils.trimToNull(keyword), active);
        // 普通查看按单头批量核验指定仓，未指定仓的历史单沿用既有口径。
        var visible = lock ? Set.<Long>of() : supply.physicalWarehouseOrders(kind, rows.stream()
                .map(row -> ordersById.get(row.getOrderId())).filter(Objects::nonNull)
                .filter(order -> !StringUtils.isBlank(order.getWarehouse()))
                .map(TradeOrderEntity::getId).collect(Collectors.toSet()));
        // 写入时保留原来的按仓加锁和重新读取，不用只读范围代替操作范围。
        var warehouses = new HashMap<String, Boolean>();
        // 按采购原行顺序仅组装可用选项。
        var result = new ArrayList<Candidate>();
        for (var row : rows) {
            // 只展示原单号、行号和已授权的物料名称，不带出费用、供应商和仓库。
            var order = ordersById.get(row.getOrderId());
            if (order == null) continue;
            // 只读可用性由全量业务仓判定，重复仓名不可见。正向与释放动作仍走原单的锁定路径。
            if (lock) {
                // 同一个仓库在本次写入中只锁一次。
                if (!warehouses.computeIfAbsent(order.getWarehouse(),
                        key -> supply.transportWarehouse(order, true, active))) continue;
            } else if (!StringUtils.isBlank(order.getWarehouse()) && !visible.contains(order.getId())) continue;
            result.add(new Candidate(row.getId(), order.getVersion(), StringUtils.joinWith(" / ",
                    order.getOrderNo(), "第" + row.getPositionNo() + "行", row.getItemName()), localOwner(order.getId())));
        }
        return result;
    }

    /** 锁原单 -> 检查当前可送检状态及采购版本 -> 从服务端取回明细摘要。 */
    private Candidate lockPurchase(Source type, Long id, Integer version) {
        // 写入时仅认可当前版本，避免沿用财审、调价或反审前的选择。
        var rows = purchases(type, List.of(id), null, true, true);
        check(rows.size() == 1 && Objects.equals(rows.getFirst().sourceVersion(), version), STALE);
        return rows.getFirst();
    }

    /** 逆向操作不依赖原版本 -> 锁定原单并复核同类别行、物料和操作仓。 */
    private void releasePurchase(Source type, Long id) {
        // 行关闭或仓库停用不能阻止解除原有占用。
        check(purchases(type, List.of(id), null, false, true).size() == 1, STALE);
    }

    /** 由制单范围查询配码行 -> 映射到制单号及版本。 */
    private List<Candidate> finished(List<Long> selected, String keyword, boolean active) {
        if (!mpsVisible()) return List.of();
        // 严格范围不能借用“本人关联”。
        var visible = mps.visibleOrderIds(false);
        if (visible.isEmpty()) return List.of();
        // 限制制单号，返回的颜色尺码均已在上游授权。
        var master = orders.selectList(Wrappers.lambdaQuery(MpsOrder.class).in(MpsOrder::getId, visible)
                .select(MpsOrder::getId, MpsOrder::getNumber, MpsOrder::getVersion)
                .eq(active, MpsOrder::getStatus, MpsService.APPROVED)
                .like(StringUtils.isNotBlank(keyword), MpsOrder::getNumber, keyword))
                .stream().collect(Collectors.toMap(MpsOrder::getId, Function.identity()));
        if (master.isEmpty()) return List.of();
        // 按配码主键区分同款不同色码。
        return lines.selectList(Wrappers.lambdaQuery(MpsLine.class).in(MpsLine::getOrderId, master.keySet())
                        .in(selected != null, MpsLine::getId, selected).orderByDesc(MpsLine::getCreateTime, MpsLine::getId))
                .stream().map(row -> candidate(master.get(row.orderId), row)).toList();
    }

    /** 制单和配码按真实归属拼装授权摘要 -> 返回行键和主单版本。 */
    private static Candidate candidate(MpsOrder doc, MpsLine line) {
        // 不泄露制单成本、产量或工序。
        return new Candidate(line.id, doc.version, StringUtils.joinWith(" / ", doc.number, line.itemCode, line.color, line.sizeName),
                localOwner(doc.id));
    }

    /** 生产订单直接送检只使用订单、配码与款号权限，无需下达制单。 */
    private boolean orderColorVisible() {
        return granted("order:productionorder:query") && granted("product:item:query")
                && List.of("orderNo", "status", "adjustmentStatus", "lines").stream().allMatch(k -> fields.canView("productionOrder", k))
                && List.of("itemId", "itemCode", "color", "colorCode", "po").stream().allMatch(k -> fields.canView("productionOrderLine", k))
                && fields.canView("productItem", "code") && fields.canView("productItem", "colors");
    }

    /** 同一 PO、款、色跨尺码只产生一个候选。历史报告按各自原始行键验证，不按今日的 PO 二次合并。 */
    static List<Candidate> colorCandidates(Map<Long, TradeOrderEntity> masters, List<OrderLineEntity> rows,
                                           Set<Long> styleIds, boolean groupSizes) {
        var seen = new HashSet<List<Object>>();
        var result = new ArrayList<Candidate>();
        // 配码按同单主键升序读取，以最早的一行做色行键，避免同色多尺码重复送检。
        for (var row : rows) {
            var order = masters.get(row.getOrderId());
            if (order == null || row.getItemId() == null || !styleIds.contains(row.getItemId())
                    || StringUtils.isBlank(row.getItemCode()) || StringUtils.isBlank(row.getColor())) continue;
            var po = StringUtils.trimToEmpty(row.getPo());
            var code = StringUtils.trimToEmpty(row.getColorCode());
            if (groupSizes && !seen.add(List.of(order.getId(), row.getItemId(), po, code, row.getColor()))) continue;
            var label = StringUtils.joinWith(" / ", order.getOrderNo(), "PO " + StringUtils.defaultIfBlank(po, "—"),
                    row.getItemCode(), StringUtils.isBlank(code) ? row.getColor() : code + " " + row.getColor());
            // 只保留该真实色行的生产单，不从同款或同色推定。
            result.add(new Candidate(row.getId(), order.getVersion(), label, localOwner(order.getId())));
        }
        return result;
    }

    /**
     * 查真实归属 -> 严格订单范围与状态 -> 复核款号范围 -> 合报仅接受同一张生产订单。
     * @param selected 原配码行键，未指定时按关键字查候选
     * @param keyword 生产订单号
     * @param active 生效来源按同色首行归组，历史查阅保留原行
     * @param lock 写入时锁定原单，读取报告时不占写锁
     * @param singleOrder 同单合报按真实订单主键判定，跨单拒绝
     * @return 当前授权下可见的候选行及原单版本
     */
    private List<Candidate> orderColors(List<Long> selected, String keyword, boolean active, boolean lock, boolean singleOrder) {
        if (!orderColorVisible()) return List.of();
        var query = Wrappers.lambdaQuery(TradeOrderEntity.class)
                .select(TradeOrderEntity::getId, TradeOrderEntity::getOrderNo, TradeOrderEntity::getVersion)
                .eq(TradeOrderEntity::getKind, OrderKind.PRODUCTION_ORDER.name())
                .like(StringUtils.isNotBlank(keyword), TradeOrderEntity::getOrderNo, keyword);
        if (selected != null) {
            // 仅用真实配码归属缩小主单范围，不能把生产订单主键当作色行键。
            var orderIds = orderLines.selectList(Wrappers.lambdaQuery(OrderLineEntity.class)
                            .select(OrderLineEntity::getOrderId).in(OrderLineEntity::getId, selected))
                    .stream().map(OrderLineEntity::getOrderId).distinct().toList();
            if (orderIds.isEmpty()) return List.of();
            query.in(TradeOrderEntity::getId, orderIds);
        }
        if (active) query.in(TradeOrderEntity::getStatus, APPROVED.name(), "FINANCED")
                .and(q -> q.isNull(TradeOrderEntity::getAdjustmentStatus).or().ne(TradeOrderEntity::getAdjustmentStatus, "PENDING"));
        var scoped = scopes.query(query, OrderKind.PRODUCTION_ORDER.scope, TradeOrderEntity::getDepartmentId);
        var masters = tradeOrders.selectList(scoped.last(lock, "FOR UPDATE")).stream()
                .collect(Collectors.toMap(TradeOrderEntity::getId, Function.identity()));
        if (masters.isEmpty()) return List.of();
        // 只比较已授权的真实主键，展示串可能包含分隔符，不能按单号前缀判断。
        if (singleOrder) check(masters.size() == 1, "合并打印请选择同一张生产订单的色行报告");
        // 历史报告只核原行；新增时须读全同单配码，防止用另一尺码的主键绕过唯一约束。
        var rows = orderLines.selectList(Wrappers.lambdaQuery(OrderLineEntity.class)
                .select(OrderLineEntity::getId, OrderLineEntity::getOrderId, OrderLineEntity::getItemId,
                        OrderLineEntity::getItemCode, OrderLineEntity::getPo, OrderLineEntity::getColorCode, OrderLineEntity::getColor)
                .in(OrderLineEntity::getOrderId, masters.keySet()).in(!active && selected != null, OrderLineEntity::getId, selected)
                .orderByDesc(OrderLineEntity::getOrderId).orderByAsc(OrderLineEntity::getId));
        // 写入只锁实际选中的款号。同款其他尺码仍参与首行判定，不扩大到订单中未选的其他款。
        boolean lockStyle = lock && active;
        var ids = rows.stream().filter(row -> !lockStyle || selected != null && selected.contains(row.getId()))
                .map(OrderLineEntity::getItemId).filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) return List.of();
        var allowed = styles.selectList(scopes.query(Wrappers.lambdaQuery(ProductItemEntity.class)
                        .select(ProductItemEntity::getId).in(ProductItemEntity::getId, ids)
                        .orderByAsc(lockStyle, ProductItemEntity::getId),
                DataScopeTypeEnum.PRODUCT_ITEM, ProductItemEntity::getDepartmentId).last(lockStyle, "FOR SHARE"))
                .stream().map(ProductItemEntity::getId).collect(Collectors.toSet());
        var choices = colorCandidates(masters, rows, allowed, active);
        if (selected == null || !active) return choices;
        return choices.stream().filter(row -> selected.contains(row.sourceId())).toList();
    }

    /** 锁定来源并检查色行键和原单版本；释放时仍复核原始权限，不要求旧版本。 */
    private Candidate lockOrderColor(Long id, Integer version, boolean releasing) {
        var rows = orderColors(List.of(id), null, !releasing, true, false);
        check(rows.size() == 1 && (releasing || Objects.equals(rows.get(0).sourceVersion(), version)), STALE);
        return rows.get(0);
    }

    /** 按类型读取已审来源 -> 过滤重复候选 -> 返回最新一百条。 */
    public List<Candidate> sources(PhysicalQueryDTO input) {
        // 只提供获准送检的来源字段。
        require(granted(PREFIX + "query") && granted(PREFIX + "add") && view("sourceType", "sourceId"));
        write("sourceId", true);
        write("sourceType", true);
        var type = input.getSourceType();
        check(type != null, "请先选送检来源类型");
        // 原单据权限和仓库在分页、保存时同样核对。
        var list = switch (type) {
            case MpsLine -> finished(null, input.getKeyword(), true);
            case OrderColor -> orderColors(null, input.getKeyword(), true, false, false);
            case FabricPurchase, AccessoryPurchase -> purchases(type, null, input.getKeyword(), true);
            default -> materials(type, null, input.getKeyword(), true).stream()
                    .map(row -> new Candidate(row.id, row.version, row.number)).toList();
        };
        // 按全范围占用防止重复送检，详情仍按理化单范围限制。
        var occupied = dao.selectList(Wrappers.lambdaQuery(PhysicalEntity.class).select(PhysicalEntity::getSourceId)
                .eq(PhysicalEntity::getSourceType, type.name()).ne(PhysicalEntity::getStatus, VOID.name()))
                .stream().map(PhysicalEntity::getSourceId).collect(Collectors.toSet());
        return list.stream().filter(row -> !occupied.contains(row.sourceId())).limit(100).toList();
    }

    /** 上游锁先于理化单 -> 依据主单保存的真实来源检查原单状态、版本和操作仓。 */
    private Candidate lockSource(Source type, Long id, Integer version) {
        switch (type) {
            case OrderColor -> { return lockOrderColor(id, version, false); }
            case FabricPurchase, AccessoryPurchase -> { return lockPurchase(type, id, version); }
            case MpsLine -> {
                // 先检查可见配码，再锁定制单与生产订单。
                require(mpsVisible());
                var line = lines.selectById(id);
                check(line != null, STALE);
                var doc = mps.get(line.orderId, true);
                check(MpsService.APPROVED.equals(doc.status) && Objects.equals(doc.version, version)
                        && lines.selectById(id) != null, STALE);
                return candidate(doc, line);
            }
            default -> { /* 其余来源统一使用下方供货记录授权。 */ }
        }
        // 先查受控范围再锁来源，拒绝伪造类型或跨仓送检。
        var available = materials(type, List.of(id), null, true);
        check(available.size() == 1 && supplies.lock(id) != null, STALE);
        var row = supplies.selectById(id);
        check(row != null && Objects.equals(row.version, version) && type.name().equals(row.kind)
                && (type == Source.Inbound ? "POSTED" : APPROVED.name()).equals(row.status), STALE);
        if (row.warehouseId != null) {
            // 涉仓写入必须同时有操作仓权限。
            var scope = resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE);
            require(scope.kind() == ResolvedDataScope.Kind.ALL || scope.warehouseIds().contains(row.warehouseId));
        }
        return new Candidate(id, version, row.number);
    }

    /**
     * 仅允许管理端看已验证的来源单。执行流程：检查管理入口和开放身份 -> 非管理端不提供原单键。
     * @param id 来源服务实际授权的单头主键
     * @return 管理端引用键或空值
     */
    private static Long localOwner(Long id) {
        // 其他系统仍按原开放接口读取已授权的候选行，不增加后台投影。
        return RequestUtil.getInterfaceEntry() == ApiEntryEnum.ADMIN && RequestUtil.getOpenAccount() == null ? id : null;
    }

    /**
     * 保持既有查询契约 -> 不为导出、操作复核及跨表扩展引用收集管理端键。
     * @param input 查询条件
     * @param ids 目标物测单集合，列表及导出时不按主键筛选
     * @param read 是否采用只读范围
     * @return 授权查询条件
     */
    private LambdaQueryWrapper<PhysicalEntity> visible(PhysicalQueryDTO input, List<Long> ids, boolean read) {
        // 只收窄来源可见性，不另外构造单头映射。
        return visible(input, ids, read, null);
    }

    /**
     * 按来源和业务记录双重核验访问权限。
     * 执行流程：复核来源字段 -> 对指定物测单或原分页条件收集来源 -> 按种类分别批查 ->
     * 无可见来源时匹配零行，否则以类型和来源键共同限定主单 -> 叠加物测单权限范围。
     * @param input 原单筛选条件
     * @param ids 详情与引用只查这些主单，普通列表及导出传空引用
     * @param read 仅查询时保留原单已明确授权的关联查看
     * @param owners 当前管理端查询已核验的来源行与所属单头，其他调用不收集
     * @return 受原业务和来源范围约束的查询对象
     * @throws BusinessException 缺少查询权或来源字段权限时拒绝
     */
    private LambdaQueryWrapper<PhysicalEntity> visible(PhysicalQueryDTO input, List<Long> ids, boolean read,
                                                       Map<Source, Map<Long, Long>> owners) {
        // 先校验来源必要权限，不能通过空条件或猜测主键绕过。
        require(granted(PREFIX + "query") && view("sourceId", "sourceType"));
        // 来源主键不是跨类型统一的编号，必须按类型分别限定。
        var valid = new EnumMap<Source, List<Long>>(Source.class);
        // 只回查有权主单实际引用的原单，空列表不能扫描全部入库批次及所有制单配码。
        var refs = Wrappers.lambdaQuery(PhysicalEntity.class)
                .select(PhysicalEntity::getSourceType, PhysicalEntity::getSourceId)
                .in(ids != null, PhysicalEntity::getId, ids)
                .eq(input.getSourceId() != null, PhysicalEntity::getSourceId, input.getSourceId())
                .eq(input.getSourceType() != null, PhysicalEntity::getSourceType, Objects.toString(input.getSourceType(), null));
        var grouped = dao.selectList(read
                ? scopes.read(refs, QUALITY_PHYSICAL, PhysicalEntity::getDepartmentId, PhysicalEntity::getCreateBy)
                : scopes.query(refs, QUALITY_PHYSICAL, PhysicalEntity::getDepartmentId, PhysicalEntity::getCreateBy)).stream()
                .collect(Collectors.groupingBy(doc -> Source.valueOf(doc.getSourceType()),
                        Collectors.mapping(PhysicalEntity::getSourceId, Collectors.toList())));
        for (var type : grouped.keySet()) {
            var subset = grouped.get(type).stream().distinct().toList();
            // 只保留已核验的来源，不允许通过隐藏来源的单号或总数反查。
            List<Long> keys;
            switch (type) {
                case MpsLine, OrderColor, FabricPurchase, AccessoryPurchase -> {
                    // 同批已验证的候选同时给出行键和主键，避免在列表或详情中按每一行重复查主单。
                    var choices = switch (type) {
                        case MpsLine -> finished(subset, null, false);
                        case OrderColor -> orderColors(subset, null, false, false, false);
                        default -> purchases(type, subset, null, false);
                    };
                    // 物测单的查询条件始终使用原始行键，不能用主键替代。
                    keys = choices.stream().map(Candidate::sourceId).toList();
                    if (owners != null) {
                        // 同值的采购行、色行和配码行按真实类型隔离，开放调用不提供单头键。
                        owners.put(type, choices.stream().filter(candidate -> candidate.sourceDocumentId() != null)
                                .collect(Collectors.toMap(Candidate::sourceId, Candidate::sourceDocumentId)));
                    }
                }
                // 其他来源本身就是主单，原始键可直接复核。
                default -> keys = materials(type, subset, null, false).stream().map(SupplyRecord::getId).toList();
            }
            if (!keys.isEmpty()) valid.put(type, keys);
        }
        var query = Wrappers.lambdaQuery(PhysicalEntity.class).in(ids != null, PhysicalEntity::getId, ids);
        // 空来源和多类型来源必须在分页计数、导出和详情上使用同一过滤条件。
        restrictSources(query, valid);
        if (input.getStatus() != null) {
            require(view("status"));
            query.eq(PhysicalEntity::getStatus, input.getStatus().name());
        }
        if (StringUtils.isNotBlank(input.getKeyword())) {
            require(view("number"));
            query.and(q -> q.like(PhysicalEntity::getNumber, input.getKeyword().strip())
                    .or().like(PhysicalEntity::getSourceNumber, input.getKeyword().strip()));
        }
        // 仅允许登记表头及动态筛选；默认按建档时间倒序。
        var headers = Map.<String, SFunction<PhysicalEntity, ?>>of("number", PhysicalEntity::getNumber,
                "sourceType", PhysicalEntity::getSourceType, "status", PhysicalEntity::getStatus,
                "remark", PhysicalEntity::getRemark, "createTime", PhysicalEntity::getCreateTime);
        PageUtil.applyHeaders(input, query, headers).orderByDesc(PhysicalEntity::getCreateTime, PhysicalEntity::getId);
        design.restrict(query, RESOURCE, input.getExtensionFilter());
        // 本人关联仅限展示，变更、审核及导出复核实际部门与创建人。
        return read ? scopes.read(query, QUALITY_PHYSICAL, PhysicalEntity::getDepartmentId, PhysicalEntity::getCreateBy)
                : scopes.query(query, QUALITY_PHYSICAL, PhysicalEntity::getDepartmentId, PhysicalEntity::getCreateBy);
    }

    /** 先处理空来源 -> 非空时按类型与来源键成对匹配，不允许不同业务主键串用。 */
    static void restrictSources(LambdaQueryWrapper<PhysicalEntity> query, Map<Source, List<Long>> valid) {
        if (valid.isEmpty()) {
            // 主键不可为空。使用列谓词，避免单独的 apply 片段在数据权限重组时被丢弃而产生 WHERE ()。
            query.isNull(PhysicalEntity::getId);
            return;
        }
        // 每个类型分别括住自己的来源集合，再与其他查询条件取交集。
        query.and(group -> valid.forEach((type, keys) -> group.or(q ->
                q.eq(PhysicalEntity::getSourceType, type.name()).in(PhysicalEntity::getSourceId, keys))));
    }

    /** 检查自身范围 -> 按数据库真实来源重新收敛 -> 可选行锁。 */
    private PhysicalEntity read(Long id, boolean writing) {
        // 普通读写遵循当前来源有效性。
        return read(id, writing, false);
    }

    /** 反向解除允许来源已改版，但须按原主键、部门、仓库和字段重新验权。 */
    private PhysicalEntity read(Long id, boolean writing, boolean releasing) {
        // 业务复核分支只需要原单，不为写入、撤销、历史或打印路径创建额外投影。
        return read(id, writing, releasing, null);
    }

    /**
     * 复核原物测单。执行流程：读取当前授权单据 -> 正向写入锁来源，解除时复核原主键 ->
     * 用原始行和真实来源类型重新校验归属 -> 按需锁定并返回可见物测单。
     * @param id 物测单主键
     * @param writing 是否在写入事务中
     * @param releasing 是否执行反向解除
     * @param owners 查看详情时用于接收已授权的来源归属，其他调用为空
     * @return 真实有效的物测主单
     * @throws BusinessException 记录失效或来源不可见时拒绝
     */
    private PhysicalEntity read(Long id, boolean writing, boolean releasing, Map<Source, Map<Long, Long>> owners) {
        // 主表范围先行，不能信任外部指定的来源。
        var base = Wrappers.lambdaQuery(PhysicalEntity.class).eq(PhysicalEntity::getId, id)
                .select(PhysicalEntity::getSourceId, PhysicalEntity::getSourceType, PhysicalEntity::getSourceVersion);
        var ref = dao.selectOne(writing
                ? scopes.query(base, QUALITY_PHYSICAL, PhysicalEntity::getDepartmentId, PhysicalEntity::getCreateBy)
                : scopes.read(base, QUALITY_PHYSICAL, PhysicalEntity::getDepartmentId, PhysicalEntity::getCreateBy));
        check(ref != null, STALE);
        var filter = new PhysicalQueryDTO();
        filter.setSourceType(Source.valueOf(ref.getSourceType()));
        filter.setSourceId(ref.getSourceId());
        if (writing && !releasing) lockSource(filter.getSourceType(), ref.getSourceId(), ref.getSourceVersion());
        if (writing && releasing) {
            // 释放时不新建库存或重复占用，只持有来源锁并检查操作仓。
            switch (filter.getSourceType()) {
                case OrderColor -> lockOrderColor(ref.getSourceId(), null, true);
                case FabricPurchase, AccessoryPurchase -> releasePurchase(filter.getSourceType(), ref.getSourceId());
                case MpsLine -> {
                    var line = lines.selectById(ref.getSourceId());
                    check(line != null && mpsVisible(), STALE);
                    mps.get(line.orderId, true);
                }
                default -> {
                    check(supplies.lock(ref.getSourceId()) != null, STALE);
                    var row = supplies.selectById(ref.getSourceId());
                    check(row != null && row.kind.equals(ref.getSourceType()), STALE);
                    var scope = resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE);
                    require(row.warehouseId == null || scope.kind() == ResolvedDataScope.Kind.ALL
                            || scope.warehouseIds().contains(row.warehouseId));
                }
            }
        }
        // 详情与资格校验共用本次来源读取，不使用另一次可能不一致的反查。
        var query = visible(filter, List.of(id), !writing, owners);
        if (writing) query.last("FOR UPDATE");
        var doc = dao.selectOne(query);
        check(doc != null, STALE);
        return doc;
    }

    /** 独立结果查看权和所有计算依据必须同时具备。 */
    private boolean resultVisible() {
        return view(TESTS, "testName", "lowerLimit", "upperLimit", "measured", "passed");
    }

    /** 已授权图片按批次取回 -> 只保留预览文件名和临时地址。 */
    private Map<Long, FileVO> pictures(List<Test> tests) {
        if (!view("reportImages")) return Map.of();
        // 单次批量取回报告文件，不把文件人员或对象键带出。
        var keys = tests.stream().flatMap(line -> line.getReportImages().stream()).distinct().toList();
        if (keys.isEmpty()) return Map.of();
        var result = new HashMap<Long, FileVO>();
        for (var file : files.getFileListByIds(keys)) {
            if (!image(file)) continue;
            // 历史失效的链接只读保留，禁止伪造其他文件。
            var preview = new FileVO();
            preview.setId(file.getId());
            preview.setFileName(file.getFileName());
            preview.setFileUrl(file.getFileUrl());
            preview.setFileType(file.getFileType());
            result.put(file.getId(), preview);
        }
        return result;
    }

    /** 原始数据 -> 静态字段裁剪 -> 详情动态明细与文件 -> 授权人员。 */
    private List<PhysicalVO> views(List<PhysicalEntity> docs, boolean detail, boolean images) {
        if (docs.isEmpty()) return List.of();
        var result = new ArrayList<PhysicalVO>();
        // 批量加载当前可见盘点键，列表据此区分“预缩盘点”和“解除盘点”。
        var countIds = docs.stream().map(PhysicalEntity::getCountId).filter(Objects::nonNull).distinct().toList();
        var numbers = countNumbers(countIds);
        for (var doc : docs) {
            // 保留内部主键和版本，其他列按字段逐一投影。
            var out = new PhysicalVO();
            out.setId(doc.getId());
            out.setVersion(doc.getVersion());
            out.setSourceType(doc.getSourceType());
            out.setSourceNumber(doc.getSourceNumber());
            out.setSourceId(doc.getSourceId());
            if (view("number")) out.setNumber(doc.getNumber());
            if (view("status")) out.setStatus(doc.getStatus());
            if (view("remark")) out.setRemark(doc.getRemark());
            if (resultVisible()) out.setPassed(doc.getPassed());
            if (view("createBy")) out.setCreateBy(doc.getCreateBy());
            if (view("createTime")) out.setCreateTime(doc.getCreateTime());
            if (view("updateBy")) out.setUpdateBy(doc.getUpdateBy());
            if (view("updateTime")) out.setUpdateTime(doc.getUpdateTime());
            if (doc.getCountId() != null && numbers.containsKey(doc.getCountId())) {
                out.setCountId(doc.getCountId());
                out.setCountNumber(numbers.get(doc.getCountId()));
            }
            if (detail && view(TESTS)) {
                // 稳定键与项目值同行，不授权列不以同组别名回传。
                design.fillRows(RESOURCE, doc.getId(), TESTS, doc.getTests(), Test::getRowKey);
                var filesById = images ? pictures(doc.getTests()) : Map.<Long, FileVO>of();
                out.setTests(doc.getTests().stream().map(t -> new PhysicalVO.Line(t.getRowKey(),
                        view("testName") ? t.getTestName() : null, view("lowerLimit") ? t.getLowerLimit() : null,
                        view("upperLimit") ? t.getUpperLimit() : null, view("measured") ? t.getMeasured() : null,
                        resultVisible() ? evaluate(t) : null, images && view("reportImages")
                        ? t.getReportImages().stream().map(filesById::get).filter(Objects::nonNull).toList() : null,
                        t.getRowExtensions())).toList());
            }
            result.add(out);
        }
        // 主表一次批量填充，人员主键按现有规则裁剪。
        design.fill(RESOURCE, result);
        users.fillAuditNames(result, RESOURCE, false);
        return result;
    }

    /** 筛选及记录范围进入 SQL -> 主表批量授权投影。 */
    @Transactional(readOnly = true)
    public PageResult<PhysicalVO> page(PhysicalQueryDTO input) {
        // 归属映射仅存于当前请求，按真实来源类型及来源行键分组。
        var owners = new EnumMap<Source, Map<Long, Long>>(Source.class);
        // 与列表授权同时读取主单归属，不增加数据库往返。
        var page = dao.selectPage(PageUtil.convert2PageQuery(input), visible(input, null, true, owners));
        // 只给本次可见页追加合法的管理端引用键。
        var rows = views(page.getRecords(), false, false);
        rows.forEach(row -> attachOwner(row, owners));
        return PageUtil.convert2PageResult(page, rows);
    }

    /** 原单和引用双重复核 -> 返回一份受控详情。 */
    @Transactional(readOnly = true)
    public PhysicalVO detail(Long id) {
        // 从当前详情已核验的来源取真实主键，与列表采用相同类型隔离规则。
        var owners = new EnumMap<Source, Map<Long, Long>>(Source.class);
        var row = views(List.of(read(id, false, false, owners)), true, true).getFirst();
        // 预览及打印等路径继续使用原有字段。
        attachOwner(row, owners);
        return row;
    }

    /**
     * 按类型取合法来源集合 -> 按真实业务行键匹配 -> 无来源归属时不附带新键。
     * @param row 已经原权限校验的物测单
     * @param owners 同一次查询中授权的行与主档关系
     */
    private static void attachOwner(PhysicalVO row, Map<Source, Map<Long, Long>> owners) {
        // 来源类型是关系的一部分，主键相同也不得从其他类型兜底。
        row.setSourceDocumentId(owners.getOrDefault(Source.valueOf(row.getSourceType()), Map.of()).get(row.getSourceId()));
    }

    /**
     * 合并打印同一生产订单的报告。校验打印权 -> 批量读取本次可见报告 -> 逐份核版本与状态
     * -> 按真实配码核对生效订单、款号及来源版本 -> 全部通过才返回原顺序的无图投影。
     * @param input 选中的报告及对应版本，禁止夹带其他业务来源
     * @return 各自独立的理化报告，任一报告无权、未转、跨单或过期时整批拒绝
     */
    @Transactional(readOnly = true)
    public List<PhysicalVO> orderColorPrints(PhysicalQueryDTO.OrderColorPrint input) {
        // 应用同时复核单份打印路径。只具查询权或未获准逐项查看的身份不能借合报读取检测内容。
        RequestUtil.requireOpenRoute("GET /openapi/quality/physical/{id}/print");
        require(granted(PREFIX + "query") && granted(PREFIX + "print")
                && view("sourceType", "sourceId", "status", TESTS, "testName") && orderColorVisible());
        // 以勾选位置配对报告和版本，不合并内容相同的两份报告。
        var selected = input.getIds();
        check(selected.size() == input.getVersions().size() && new HashSet<>(selected).size() == selected.size(),
                "请核对报告与版本是否一一对应，不能重复选择同一份报告");
        // 与单份打印使用相同的理化单可读范围，只读取所选生产订单色行报告。
        var query = Wrappers.lambdaQuery(PhysicalEntity.class).in(PhysicalEntity::getId, selected)
                .eq(PhysicalEntity::getSourceType, Source.OrderColor.name()).orderByAsc(PhysicalEntity::getId);
        var documents = dao.selectList(scopes.read(query, QUALITY_PHYSICAL,
                PhysicalEntity::getDepartmentId, PhysicalEntity::getCreateBy)).stream()
                .collect(Collectors.toMap(PhysicalEntity::getId, Function.identity()));
        // 先按全部选中键核对身份，避免把某份失权或失效报告当成无数据略过。
        var ordered = new ArrayList<PhysicalEntity>();
        for (int index = 0; index < selected.size(); index++) {
            // 只凭原单已保存的来源送检，版本和项目不得由前端补齐。
            var doc = documents.get(selected.get(index));
            check(doc != null && Source.OrderColor.name().equals(doc.getSourceType()) && doc.getSourceId() != null
                    && Objects.equals(doc.getVersion(), input.getVersions().get(index)), STALE);
            check((DRAFT.name().equals(doc.getStatus()) || SUBMITTED.name().equals(doc.getStatus())
                    || APPROVED.name().equals(doc.getStatus())) && doc.getTests() != null && !doc.getTests().isEmpty(),
                    "请选择已有检测项目的待检测、已提交或已审核报告");
            ordered.add(doc);
        }
        // 同一色行不能重复出现。按生产订单主键归属、款号授权和跨尺码首行规则复核全部来源。
        var sources = ordered.stream().map(PhysicalEntity::getSourceId).distinct().toList();
        check(sources.size() == ordered.size(), "同一生产订单色行只能选择一份报告");
        var versions = orderColors(sources, null, true, false, true).stream()
                .collect(Collectors.toMap(Candidate::sourceId, Candidate::sourceVersion));
        // 任何原订单调整、配码移除或款号权限变化都不得产生一份不完整的合报。
        check(ordered.stream().allMatch(doc -> doc.getSourceVersion() != null
                && doc.getSourceVersion().equals(versions.get(doc.getSourceId()))), STALE);
        // 复用报告项目逐列授权，不签发文件预览地址，不修改检测、审核或库存状态。
        log.info("理化物测 - 合并打印生产订单色行, count: {}", ordered.size());
        return views(ordered, true, false);
    }

    /** 控制器仅接收服务端授权后的固定列和动态列。 */
    public record ExportData(List<PhysicalExcelVO> rows, List<ExcelUtil.DynamicColumn> columns) {}

    /** 全量授权结果 -> 项目展开 -> 逐行保持主表和明细动态值。 */
    @Transactional(readOnly = true)
    public ExportData exportRows(PhysicalQueryDTO input) {
        require(granted(PREFIX + "export"));
        var records = views(dao.selectList(visible(input, null, false)), true, false);
        check(!records.isEmpty(), "当前筛选没有可导出的记录");
        var rows = new ArrayList<PhysicalExcelVO>();
        // 单头按本次授权及公司列表配置选列，项目明细单独检查整组和逐列授权。
        var schema = design.schema(RESOURCE);
        // 只读导出保留各项目自己的动态值，不能用单头的上表标记排除已授权明细。
        var columns = new ArrayList<>(PageWorkbook.reportColumns(schema));
        if (view(TESTS)) {
            // 限定当前报告的测试项目组，避免追加其他组的字段。
            schema.fields().stream().filter(f -> ("rows." + TESTS).equals(f.field().anchor())).forEach(columns::add);
        }
        var cells = new LinkedHashMap<String, List<Object>>();
        for (var f : columns) cells.put(f.field().code(), new ArrayList<>());
        for (var record : records) {
            // 待转任务也应输出单头，无项目时只输出一行。
            var tests = record.getTests();
            for (int i = 0; i < (tests == null || tests.isEmpty() ? 1 : tests.size()); i++) {
                var line = tests == null || tests.isEmpty() ? null : tests.get(i);
                var row = new PhysicalExcelVO();
                row.setNumber(record.getNumber());
                row.setSourceType(Source.valueOf(record.getSourceType()).title);
                row.setSourceNumber(record.getSourceNumber());
                row.setRemark(record.getRemark());
                if (record.getStatus() != null) row.setStatus(State.valueOf(record.getStatus()).title);
                if (line != null) {
                    row.setTestName(line.testName());
                    row.setLowerLimit(Objects.toString(line.lowerLimit(), null));
                    row.setUpperLimit(Objects.toString(line.upperLimit(), null));
                    row.setMeasured(Objects.toString(line.measured(), null));
                    if (line.passed() != null) row.setPassed(line.passed() ? "合格" : "不合格");
                }
                rows.add(row);
                for (var f : columns) {
                    // 仅在所在行读取动态扩展，禁止按序号关联其他报告。
                    var values = f.field().detail() ? line == null ? null : line.rowExtensions() : record.getExtensions();
                    cells.get(f.field().code()).add(PageWorkbook.reportText(f, values == null ? null : values.get(f.field().code())));
                }
            }
        }
        return new ExportData(rows, columns.stream().map(f -> new ExcelUtil.DynamicColumn(f.field().name()
                + " [" + f.field().code() + "]", cells.get(f.field().code()))).toList());
    }

    /** 复核当前记录 -> 读取本单最近一百条成功动作，不显示原始变更值。 */
    @Transactional(readOnly = true)
    public List<PhysicalVO.History> history(Long id) {
        require(granted(PREFIX + "history") && view("status"));
        read(id, false);
        var query = new DataChangeLogQueryDTO();
        query.setBusinessType(DataChangeLogBusinessTypeEnum.QUALITY_PHYSICAL_VALUE);
        query.setTargetDataId(id);
        return logs.queryByTarget(new Page<>(1, 100, false), query).stream()
                .map(row -> new PhysicalVO.History(row.getOccurTime(), row.getOperation())).toList();
    }

    /** 送检操作复核 -> 锁定真实来源 -> 建立唯一占用与动态值。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String create(PhysicalAddDTO input) {
        require(granted(PREFIX + "query") && granted(PREFIX + "add") && view("status"));
        write("sourceType", true);
        write("sourceId", true);
        if (input.remark() != null) write("remark", true);
        // 锁内再次核验状态，来源摘要只从原单取得。
        var ref = lockSource(input.sourceType(), input.sourceId(), input.sourceVersion());
        var doc = new PhysicalEntity();
        doc.setSourceType(input.sourceType().name());
        doc.setSourceId(ref.sourceId());
        doc.setSourceVersion(ref.sourceVersion());
        doc.setSourceNumber(ref.sourceNumber());
        doc.setRemark(StringUtils.trimToEmpty(input.remark()));
        doc.setDepartmentId(RequestUtil.getRequestUser().getDepartmentId());
        check(doc.getDepartmentId() != null, "请核对当前用户建档部门");
        require(canCreate(resolver.resolve(QUALITY_PHYSICAL), doc.getDepartmentId(), RequestUtil.getRequestUserId()));
        doc.setTests(List.of());
        doc.setStatus(WAIT.name());
        doc.setVersion(0);
        design.validateRequired(RESOURCE, doc, null);
        doc.setNumber(numbers.generateOrderNo(BizOrderTypeEnum.QUALITY_PHYSICAL));
        RequestUtil.verifyCurrentSession();
        try {
            // 库内唯一键处理并发转入和跨部门重复送检。
            check(dao.insert(doc) == 1, STALE);
        } catch (DuplicateKeyException conflict) {
            log.error("理化物测 - 重复送检, sourceId: {}", ref.sourceId());
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "来源已有未作废理化单或单号重复，请刷新后核对");
        }
        design.save(RESOURCE, doc.getId(), input.extensions(), true);
        audit(doc, OperationType.ADD, null);
        return doc.getId().toString();
    }

    /** 物测值解析，拒绝浮点指数和静默舍入；未提交则沿用原值。 */
    static BigDecimal decimal(String value, BigDecimal previous) {
        if (value == null) return previous;
        if (value.isBlank()) return null;
        check(value.matches("-?\\d{1,12}(\\.\\d{1,6})?"), "实测和上下限最多十二位整数、六位小数");
        return new BigDecimal(value);
    }

    /** 至少一个界限 -> 校验区间 -> 按含端点的数值判定。 */
    static Boolean evaluate(Test line) {
        var low = line.getLowerLimit();
        var high = line.getUpperLimit();
        var value = line.getMeasured();
        check(low != null || high != null, "请至少填写一个检测上下限");
        check(low == null || high == null || low.compareTo(high) <= 0, "检测下限不能高于上限");
        if (value == null) return null;
        return (low == null || low.compareTo(value) <= 0) && (high == null || high.compareTo(value) >= 0);
    }

    /** 未完成不能审核 -> 任一越界判不合格 -> 全部在限内才合格。 */
    static Boolean result(List<Test> tests) {
        if (tests.isEmpty()) return null;
        boolean passed = true;
        boolean complete = true;
        for (var line : tests) {
            var outcome = evaluate(line);
            if (outcome == null) complete = false;
            else passed &= outcome;
        }
        return complete ? passed : null;
    }

    /** 检查公共文件夹及支持的预览格式。 */
    private static boolean image(FileVO file) {
        return FileFolderTypeEnum.COMMON.equalsValue(file.getFolderType())
                && StringUtils.equalsAnyIgnoreCase(file.getFileType(), "jpg", "jpeg", "png", "webp");
    }

    /** 文件键去重 -> 仅新增文件核对上传权限及所有者 -> 本行原图仅允许保留或移除。 */
    private void images(List<Long> submitted, List<Long> stored) {
        check(new HashSet<>(submitted).size() == submitted.size(), "报告图片不能重复");
        var added = new ArrayList<>(submitted);
        added.removeAll(stored);
        if (added.isEmpty()) return;
        require(granted("support:file:upload"));
        var found = files.getFileListByIds(added);
        check(found.size() == added.size() && found.stream().allMatch(file -> image(file)
                && (granted("support:file:query") || Objects.equals(file.getCreateBy(), RequestUtil.getRequestUserId()))),
                "请选择本人上传或有权管理的 JPG、PNG、WebP 图片");
    }

    /** 按真实行主键合并授权改动 -> 保护原行未提交值 -> 核验项目完整性。 */
    private Test merge(Line patch, Test original) {
        boolean create = patch.rowKey() == null;
        check(create || original != null, "检测项目不存在、重复或不属于本单");
        var row = new Test();
        if (create) {
            // 新行先分配稳定键，以便同一事务保存动态列。
            write(TESTS, true);
            row.setRowKey(ids.nextLongId());
            row.setReportImages(List.of());
        } else BeanUtils.copyProperties(original, row);
        if (patch.testName() != null) {
            write("testName", create);
            row.setTestName(patch.testName().strip());
        }
        check(StringUtils.isNotBlank(row.getTestName()), "请填写检测项目名称");
        if (patch.lowerLimit() != null) {
            write("lowerLimit", create);
            row.setLowerLimit(decimal(patch.lowerLimit(), row.getLowerLimit()));
        }
        if (patch.upperLimit() != null) {
            write("upperLimit", create);
            row.setUpperLimit(decimal(patch.upperLimit(), row.getUpperLimit()));
        }
        if (patch.measured() != null) {
            write("measured", create);
            row.setMeasured(decimal(patch.measured(), row.getMeasured()));
        }
        if (patch.reportImages() != null) {
            write("reportImages", create);
            images(patch.reportImages(), row.getReportImages());
            row.setReportImages(patch.reportImages());
        }
        row.setRowExtensions(patch.rowExtensions());
        return row;
    }

    /** 草稿锁定 -> 逐行核对修改与删除 -> 保存判定、主从扩展与审计。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String update(Edit input) {
        require(granted(PREFIX + "update") && view("status"));
        var doc = read(input.id(), true);
        check(DRAFT.name().equals(doc.getStatus()) && doc.getVersion().equals(input.version()), STALE);
        var old = new PhysicalEntity();
        BeanUtils.copyProperties(doc, old);
        if (input.remark() != null) {
            write("remark", false);
            doc.setRemark(input.remark().strip());
        }
        if (input.tests() != null) {
            write(TESTS, false);
            // 行主键一经消费即移除，不能通过重复键覆盖另一行。
            var remaining = doc.getTests().stream().collect(Collectors.toMap(Test::getRowKey, Function.identity()));
            var merged = input.tests().stream().map(patch -> merge(patch, remaining.remove(patch.rowKey()))).toList();
            if (!remaining.isEmpty()) {
                // 删除整行同时清空其受控值，不能用组权限跳过列权限。
                for (var key : List.of("testName", "lowerLimit", "upperLimit", "measured", "reportImages")) write(key, false);
            }
            check(merged.stream().map(Test::getTestName).distinct().count() == merged.size(), "同一送检来源的检测项目不能重名");
            doc.setTests(merged);
            doc.setPassed(result(merged));
        }
        design.validateRequired(RESOURCE, doc, old);
        persist(doc, DRAFT);
        boolean dynamic = design.save(RESOURCE, doc.getId(), input.extensions(), false);
        if (input.tests() != null) {
            dynamic |= design.saveRows(RESOURCE, doc.getId(), TESTS, doc.getTests(),
                    input.tests().stream().map(Line::rowKey).toList(),
                    doc.getTests().stream().map(Test::getRowKey).toList(), false);
        }
        check(dynamic || !Objects.equals(old.getRemark(), doc.getRemark()) || !old.getTests().equals(doc.getTests()),
                "没有可保存的变更");
        audit(doc, OperationType.UPDATE, DRAFT);
        return doc.getId().toString();
    }

    /** 核对前置状态、版本和建档范围 -> 条件更新一行，冲突整单回滚。 */
    private void persist(PhysicalEntity doc, State previous) {
        var update = Wrappers.lambdaUpdate(PhysicalEntity.class).eq(PhysicalEntity::getId, doc.getId())
                .eq(PhysicalEntity::getStatus, previous.name());
        // 由框架维护版本和更新人，不覆盖创建人。
        doc.setUpdateBy(null);
        doc.setUpdateTime(null);
        RequestUtil.verifyCurrentSession();
        check(dao.update(doc, scopes.update(update, QUALITY_PHYSICAL, PhysicalEntity::getDepartmentId,
                PhysicalEntity::getCreateBy)) == 1, STALE);
    }

    /** 状态转换白名单。审核可直接处理草稿，仅在公司要求时先提交。 */
    static State next(State previous, OperationType action, boolean submitRequired) {
        var target = switch (action) {
            case GENERATE -> previous == WAIT ? DRAFT : null;
            case CLOSE -> previous == WAIT ? CLOSED : null;
            case REOPEN -> previous == CLOSED ? WAIT : null;
            case REJECT -> previous == WAIT ? RETURNED : null;
            case RESTORE -> previous == RETURNED ? WAIT : null;
            case SUBMIT -> previous == DRAFT ? SUBMITTED : null;
            case WITHDRAW -> previous == SUBMITTED ? DRAFT : null;
            case APPROVE -> previous == SUBMITTED || previous == DRAFT && !submitRequired ? APPROVED : null;
            case UNAPPROVE -> previous == APPROVED ? DRAFT : null;
            case COUNT, CANCELCOUNT -> previous == APPROVED ? APPROVED : null;
            case VOID -> previous == WAIT || previous == CLOSED || previous == RETURNED || previous == DRAFT ? VOID : null;
            default -> null;
        };
        check(target != null, action == OperationType.APPROVE && submitRequired ? "请先提交物测报告" : "当前状态不允许执行此操作");
        return target;
    }

    /** 检查状态动作 -> 复算结果 -> 盘点联动 -> 按原版本更新单据，任一失败整笔回滚。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String transition(Action input, OperationType action) {
        require(granted(PREFIX + action.key) && view("status"));
        check(action == OperationType.COUNT || input.barcode() == null && input.actualQty() == null, "该动作不接受盘点信息");
        var doc = read(input.id(), true, switch (action) {
            case VOID, UNAPPROVE, CANCELCOUNT, WITHDRAW -> true;
            default -> false;
        });
        check(doc.getVersion().equals(input.version()), STALE);
        var old = State.valueOf(doc.getStatus());
        var target = next(old, action, action == OperationType.APPROVE && automation.get(PhysicalPolicies.SUBMIT));
        // 仅首次转物测匹配默认项目。反审、撤交不能覆盖已录的实测或更换当时使用的界限。
        if (action == OperationType.GENERATE && automation.get(PhysicalPolicies.DEFAULT_TESTS)) {
            generateDefaults(doc);
        }
        if (action == OperationType.SUBMIT || action == OperationType.APPROVE) {
            require(resultVisible());
            var current = result(doc.getTests());
            check(current != null && current.equals(doc.getPassed()), "请补齐所有检测项目、上下限和实测值");
            if (doc.getTests().stream().anyMatch(t -> !t.getReportImages().isEmpty())) {
                require(view("reportImages"));
                var available = pictures(doc.getTests());
                check(doc.getTests().stream().allMatch(t -> available.keySet().containsAll(t.getReportImages())),
                        "请重新核对报告图片");
            }
        }
        if (action == OperationType.COUNT) createCount(doc, input);
        if (action == OperationType.CANCELCOUNT) cancelCount(doc);
        if (action == OperationType.UNAPPROVE) check(doc.getCountId() == null, "请先解除预缩盘点");
        // 审核状态就是送货结果的生效条件，反审即撤下。
        doc.setStatus(target.name());
        persist(doc, old);
        audit(doc, action, old);
        return doc.getId().toString();
    }

    /** 查询建档部门和本人范围，拒绝无权、仓库或仅关联查看。 */
    static boolean canCreate(ResolvedDataScope scope, Long department, Long user) {
        return switch (scope.kind()) {
            case ALL -> true;
            case SELF -> Objects.equals(scope.userId(), user)
                    && (scope.departmentId() == null || Objects.equals(scope.departmentId(), department));
            case DEPARTMENTS -> scope.departmentIds().contains(department);
            case SELF_OR_DEPARTMENTS -> Objects.equals(scope.userId(), user) || scope.departmentIds().contains(department);
            default -> false;
        };
    }

    /** 固定检测组 -> 核验原单来源、版本和权限 -> 只将动态列与稳定主键交给通用工作簿。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public PhysicalEntity rowWorkbook(Long id, String section, boolean writing) {
        require(TESTS.equals(section) && view(TESTS, "status", "number")
                && granted(PREFIX + (writing ? "import" : "export")));
        var doc = read(id, writing);
        if (writing) {
            require(granted(PREFIX + "update") && DRAFT.name().equals(doc.getStatus()));
            write(TESTS, false);
        }
        design.fillRows(RESOURCE, id, TESTS, doc.getTests(), Test::getRowKey);
        // 行标签不能间接带出隐藏数据。
        for (var test : doc.getTests()) {
            if (!view("testName")) test.setTestName(null);
            test.setMeasured(null);
            test.setLowerLimit(null);
            test.setUpperLimit(null);
            test.setReportImages(List.of());
        }
        return doc;
    }

    /** 盘点号查看权、仓库范围、盘点记录范围三者取交集。 */
    private Map<Long, String> countNumbers(List<Long> keys) {
        if (keys.isEmpty() || !view("countId") || !granted(StockKind.count.permission + "query")
                || !stock.authorized(StockKind.count, "number") || !stock.authorized(StockKind.count, "warehouseId")) {
            return Map.of();
        }
        var query = Wrappers.lambdaQuery(StockDocument.class).select(StockDocument::getId, StockDocument::getNumber)
                .in(StockDocument::getId, keys).eq(StockDocument::getKind, StockKind.count.name());
        var scope = resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY);
        if (scope.kind() != ResolvedDataScope.Kind.ALL) {
            if (scope.warehouseIds().isEmpty()) return Map.of();
            query.in(StockDocument::getWarehouseId, scope.warehouseIds());
        }
        return stockDocs.selectList(scopes.query(query, StockKind.count.scope,
                StockDocument::getDepartmentId, StockDocument::getCreateBy)).stream()
                .collect(Collectors.toMap(StockDocument::getId, StockDocument::getNumber));
    }

    /** 仅按盘点范围和仓库读取关联，解除时同时锁定原单。 */
    private StockDocument lockCount(Long id) {
        require(countNumbers(List.of(id)).containsKey(id));
        var query = Wrappers.lambdaQuery(StockDocument.class).eq(StockDocument::getId, id)
                .eq(StockDocument::getKind, StockKind.count.name());
        var scope = resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE);
        if (scope.kind() != ResolvedDataScope.Kind.ALL) {
            if (scope.warehouseIds().isEmpty()) return null;
            query.in(StockDocument::getWarehouseId, scope.warehouseIds());
        }
        // 在仓库条件和盘点单写入范围均已生效后再锁定原盘点。
        return stockDocs.selectOne(scopes.query(query, StockKind.count.scope,
                StockDocument::getDepartmentId, StockDocument::getCreateBy).last("FOR UPDATE"));
    }

    /** 入库条码精确匹配 -> 复核库存批次及流水标记 -> 只生成盘点草稿，审核和过账由库存入口独立授权。 */
    private void createCount(PhysicalEntity doc, Action input) {
        require(view("countId") && fields.canView(SupplyKind.Inbound.resource, "materialBarcode"));
        check(doc.getCountId() == null && Source.Inbound.name().equals(doc.getSourceType()),
                "仅未关联盘点的已审入库物测单可生成盘点");
        check(StringUtils.isNotBlank(input.barcode()) && input.actualQty() != null, "请扫描入库卷码并填写实盘数");
        stock.require(StockKind.count, "query");
        stock.require(StockKind.count, "scan");
        stock.require(StockKind.count, "add");
        RequestUtil.requireOpenRoute("GET /openapi/stock/count/scan");
        RequestUtil.requireOpenRoute("POST /openapi/stock/count");
        // 入库物料使用收货继承的供应商卷码，禁止把其它批次、款码或模糊搜索结果当作本次来源。
        var lot = supplies.selectById(doc.getSourceId());
        require(supply.canUseLot(lot, null, true));
        check(input.barcode().strip().equals(lot.materialBarcode), "扫描条码与入库来源不符");
        var options = stock.options(StockKind.count, "lotId", lot.batch, null, lot.warehouseId);
        var selected = options.stream().filter(row -> lot.id.toString().equals(row.get("value"))).toList();
        check(selected.size() == 1 && selected.getFirst().get("eventMark") != null, "请核对原批次及库存盘点权限");
        // 必填数据交原盘点入口重新查仓、核批及校验流水。
        var draft = new StockUpdateDTO();
        draft.put("date", DateUtil.now().toLocalDate().toString());
        draft.put("warehouseId", lot.warehouseId.toString());
        var line = new StockUpdateDTO.Item();
        line.put("lotId", lot.id.toString());
        line.put("quantity", input.actualQty().toPlainString());
        line.put("eventMark", selected.getFirst().get("eventMark").toString());
        draft.setLines(List.of(line));
        doc.setCountId(Long.valueOf(stock.save(StockKind.count, draft, true)));
    }

    /** 核对盘点单版本和状态 -> 仅撤销原始草稿，已处理的盘点须先在库存模块冲销或作废。 */
    private void cancelCount(PhysicalEntity doc) {
        require(view("countId") && stock.authorized(StockKind.count, "status"));
        stock.require(StockKind.count, "query");
        stock.require(StockKind.count, "void");
        RequestUtil.requireOpenRoute("POST /openapi/stock/count/transitions/void");
        check(doc.getCountId() != null, "当前单据未关联预缩盘点");
        var related = lockCount(doc.getCountId());
        check(related != null, "盘点单已失效或无权查看");
        if (!VOID.name().equals(related.status)) {
            check(DRAFT.name().equals(related.status) && related.version == 0,
                    "请先在库存盘点撤交、反审或冲销并作废已处理的盘点单");
            stock.transition(StockKind.count, "void", new StockUpdateDTO.Transition(related.id, related.version));
        }
        doc.setCountId(null);
    }

    /** 业务提交前冻结身份和版本 -> 成功提交后投递审计摘要，不记录图片、原始测量值或用户输入。 */
    private void audit(PhysicalEntity doc, OperationType action, State previous) {
        var changes = new ArrayList<AuditFieldChange>();
        if (previous == null || !previous.name().equals(doc.getStatus())) {
            changes.add(AuditFieldChange.builder().field("status").label("报告状态")
                    .before(previous == null ? null : previous.name()).after(doc.getStatus()).build());
        }
        changes.add(AuditFieldChange.builder().field("version").label("单据版本")
                .before(previous == null ? null : Integer.toString(doc.getVersion() - 1))
                .after(doc.getVersion().toString()).build());
        var source = RequestUtil.getOpenAccount() == null ? AuditChangeSourceTypeEnum.HUMAN : AuditChangeSourceTypeEnum.THIRD_PARTY;
        var change = previous == null ? DataChangeLogActionEnum.INSERT : DataChangeLogActionEnum.UPDATE;
        var title = "理化单" + action.title;
        var event = new DataChangeAuditEventCommand(AuditContextHolder.get(), doc.getId(),
                DataChangeLogBusinessTypeEnum.QUALITY_PHYSICAL_VALUE, change.getValue(), source.getValue(), null,
                title, null, null, null, null, title, changes);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            /** 确认总事务成功 -> 交付审计队列。 */
            @Override
            public void afterCommit() {
                // 回滚时不会执行。
                publisher.publish(event);
            }
        });
    }

    /**
     * 登记理化物测单的只读扩展来源。
     * 执行流程：选定本服务拥有的主档 -> 返回固定来源集合。
     * @return 可复用现有范围校验的来源
     */
    @Override
    public Set<PageModule> referenceModules() {
        // 仅声明业务归属，注册阶段不读取用户、设计或业务资料。
        return Set.of(PageModule.qualityPhysical);
    }

    /**
     * 验证理化物测单主键所属的可见记录。
     * 执行流程：核验物测单及来源字段权限 -> 空请求只校验授权 -> 有键时按物测单真实来源类型和主键分批复核可见性。
     * @param module 固定的本地业务资源
     * @param ids 公共入口已去重、限量的来源主键
     * @return 授权范围内仍存在的本地记录键
     * @throws BusinessException 入口不匹配或缺少原业务读取权限时拒绝
     */
    @Override
    public Collection<Long> referenceIds(PageModule module, List<Long> ids) {
        // 无来源查看权时连空列表的扩展列也不能提供。
        require(module == PageModule.qualityPhysical && granted(PREFIX + "query") && view("sourceId", "sourceType"));
        if (ids.isEmpty()) return List.of();
        // 来源读取和最终投影都限定于这批物测单，与列表采用相同的类型、权限及仓库条件。
        var query = visible(new PhysicalQueryDTO(), ids, true).select(PhysicalEntity::getId);
        // 仅将真实物测单键交还给扩展字段服务，不提供送检来源号或明细。
        return dao.selectList(query).stream().map(PhysicalEntity::getId).toList();
    }
}
