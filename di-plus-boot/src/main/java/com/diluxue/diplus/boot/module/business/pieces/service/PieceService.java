package com.diluxue.diplus.boot.module.business.pieces.service;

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
import com.diluxue.diplus.base.common.util.*;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.audit.context.AuditContext;
import com.diluxue.diplus.base.module.support.audit.context.AuditContextHolder;
import com.diluxue.diplus.base.module.support.audit.event.*;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.basic.warehouse.constant.WarehouseTypeEnum;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.entity.BasicWarehouseEntity;
import com.diluxue.diplus.boot.module.business.cutting.service.CuttingService;
import com.diluxue.diplus.boot.module.business.mps.dao.MpsLineDao;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsLine;
import com.diluxue.diplus.boot.module.business.mps.service.MpsService;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.pieces.constant.*;
import com.diluxue.diplus.boot.module.business.pieces.dao.*;
import com.diluxue.diplus.boot.module.business.pieces.domain.dto.*;
import com.diluxue.diplus.boot.module.business.pieces.domain.entity.*;
import com.diluxue.diplus.boot.module.business.pieces.domain.vo.*;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import static com.diluxue.diplus.boot.module.business.pieces.constant.PieceStatus.*;
import static com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum.PIECE_STOCK;

/**
 * 裁片与半成品专账，单张工票为收发与追溯的最小单位。
 * @author DiPlus
 * @since 2026/12/29
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PieceService {
    /** 公司布局、动态值及查看和修改权。 */
    private static final String RESOURCE = "pieceStock";
    /** 新增填写权。 */
    private static final String CREATE = "pieceStockCreate";
    /** 所有端点均须查询权限。 */
    private static final String PREFIX = "pieces:stock:";
    /** 失效提示不泄露其他部门单据信息。 */
    private static final String STALE = "单据、来源或版本已变化，请刷新核对";
    private final PieceDao documents;
    private final PieceFlowDao flows;
    private final CuttingService cutting;
    private final MpsService mps;
    private final MpsLineDao lines;
    private final TradeOrderDao orders;
    private final BasicWarehouseDao warehouses;
    private final PartnerArchiveService partners;
    private final DataScopeResolver resolver;
    private final DataScopeOperations scopes;
    private final FieldAccess fields;
    private final PageDesignService design;
    private final BizNoUtil numbers;
    private final UserService users;
    private final AuditEventPublisher publisher;

    /** 先检查登录角色及个人有效授权，再检查具体动作。 */
    private static boolean granted(String key) {
        // 网关代办使用实际登录上下文。
        var user = RequestUtil.getRequestUser();
        var permissions = RequestUtil.getUserPermission();
        return user != null && Boolean.TRUE.equals(user.getAdministratorFlag())
                || permissions != null && permissions.getPermissionList() != null && permissions.getPermissionList().contains(key);
    }

    /** 汇总仓库与工票依赖，阻止通过单号或统计间接枚举。 */
    private void access(String action) {
        // 来源仓库按档案编码、名称及业务类型选择。
        require(granted(PREFIX + "query") && granted(PREFIX + action) && granted("basic:warehouse:query")
                && fields.canView("basicWarehouse", "name") && fields.canView("basicWarehouse", "code")
                && fields.canView("basicWarehouse", "type") && granted("cutting:plan:query"));
        // 开放请求不能跳过下游操作白名单。
        RequestUtil.requireOpenRoute("GET /openapi/basic/warehouse/tree");
        RequestUtil.requireOpenRoute("GET /openapi/cutting/plan/tickets");
    }

    /** 每个字段都必须有查看权。 */
    private void visible(String... keys) {
        // 不按整页授权推断任意字段可见性。
        for (String key : keys) require(fields.canView(RESOURCE, key));
    }

    /** 新增和编辑分别授权，编辑不允许重绑工票或仓库。 */
    private void writable(boolean adding, String key) {
        visible(key);
        require(fields.canEdit(adding ? CREATE : RESOURCE, key));
    }

    /** 根据当前查询或操作授权校验实际仓库。 */
    static boolean allowed(ResolvedDataScope scope, Long id) {
        return scope.kind() == ResolvedDataScope.Kind.ALL || scope.kind() == ResolvedDataScope.Kind.WAREHOUSES
                && scope.warehouseIds().contains(id);
    }

    /** 解析查询仓库 -> 取调入调出交集 -> 限定可见工票。 */
    private LambdaQueryWrapper<PieceEntity> criteria() {
        return criteria(null);
    }

    /** 先复核票号筛选权限，再限制可返回的来源主键。 */
    private LambdaQueryWrapper<PieceEntity> criteria(String ticketNo) {
        access("query");
        // 缺少真实工票范围时不能退化到全量查询。
        if (ticketNo != null && !ticketNo.isBlank()) visible("ticketId");
        var ids = cutting.ticketIds(ticketNo);
        var query = Wrappers.lambdaQuery(PieceEntity.class);
        if (ids.isEmpty()) return query.isNull(PieceEntity::getId);
        query.in(PieceEntity::getTicketId, ids);
        // 未授权工厂参考时隐藏委外领取。
        if (!partners.canReference(PartnerArchiveEnum.FACTORY)) query.isNull(PieceEntity::getFactoryId);
        // 同时核验来源和调入仓。
        var scope = resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY);
        if (scope.kind() == ResolvedDataScope.Kind.ALL) return query;
        if (scope.kind() != ResolvedDataScope.Kind.WAREHOUSES || scope.warehouseIds().isEmpty())
            return query.isNull(PieceEntity::getId);
        return query.in(PieceEntity::getWarehouseId, scope.warehouseIds())
                .and(w -> w.isNull(PieceEntity::getTargetWarehouseId).or()
                        .in(PieceEntity::getTargetWarehouseId, scope.warehouseIds()));
    }

    /** 查看允许本人关联，编辑和引用只认业务数据范围。 */
    private LambdaQueryWrapper<PieceEntity> scoped(LambdaQueryWrapper<PieceEntity> query, boolean display) {
        return display ? scopes.read(query, PIECE_STOCK, PieceEntity::getDepartmentId)
                : scopes.query(query, PIECE_STOCK, PieceEntity::getDepartmentId);
    }

    /** 先校验筛选权 -> 处理表头与动态过滤 -> 叠加记录范围。 */
    private LambdaQueryWrapper<PieceEntity> filtered(PieceQueryDTO input) {
        var q = criteria(input.getTicketNo());
        if (input.getKeyword() != null && !input.getKeyword().isBlank()) {
            visible("number");
            q.like(PieceEntity::getNumber, input.getKeyword().strip());
        }
        if (input.getKind() != null) {
            visible("kind");
            q.eq(PieceEntity::getKind, input.getKind());
        }
        if (input.getStatus() != null) {
            visible("status");
            q.eq(PieceEntity::getStatus, input.getStatus());
        }
        // 只允许使用服务端白名单排序。
        var headers = Map.<String, SFunction<PieceEntity, ?>>of("number", PieceEntity::getNumber,
                "kind", PieceEntity::getKind, "status", PieceEntity::getStatus, "quantity", PieceEntity::getQuantity,
                "createTime", PieceEntity::getCreateTime);
        PageUtil.applyHeaders(input, q, headers).orderByDesc(PieceEntity::getCreateTime, PieceEntity::getId);
        return scoped(design.restrict(q, RESOURCE, input.getExtensionFilter()), true);
    }

    /** 按单据范围读取与列表同口径的详情，失权和失效返回一致。 */
    private PieceEntity read(Long id, boolean display) {
        var row = documents.selectOne(scoped(criteria().eq(PieceEntity::getId, id), display));
        require(row != null);
        return row;
    }

    /** 公司设计和扩展功能反查可见记录。 */
    public List<Long> visibleIds(List<Long> subset) {
        if (subset != null && subset.isEmpty()) return List.of();
        // 复核工票和仓库，保留本人关联的查看权限。
        return documents.selectList(scoped(criteria().select(PieceEntity::getId)
                .in(subset != null, PieceEntity::getId, subset), true)).stream().map(PieceEntity::getId).toList();
    }

    /** 公司布局批量保存前复核原单草稿、仓库、工票及员工权限。 */
    public void verifyExtensionUpdate(Long id) {
        access("update");
        var row = read(id, false);
        check(DRAFT.name().equals(row.getStatus()), STALE);
        lockSources(row);
    }

    /** 查询列表 -> 复核来源显示值 -> 投影动态列。 */
    @Transactional(readOnly = true)
    public PageResult<PieceVO> page(PieceQueryDTO input) {
        Page<PieceEntity> page = documents.selectPage(PageUtil.convert2PageQuery(input), filtered(input));
        return PageUtil.convert2PageResult(page, project(page.getRecords()));
    }

    /** 详情和导出都复用列表的来源投影。 */
    @Transactional(readOnly = true)
    public PieceVO detail(Long id) {
        return project(List.of(read(id, true))).getFirst();
    }

    /** 查询两仓权限交集内的启用业务仓，禁止选择根节点。 */
    public List<PieceVO> warehouses(boolean semi) {
        access("query");
        visible("warehouseId");
        // 只取对应仓型，避免把通用成品仓纳入专账。
        var query = resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY);
        var operate = resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE);
        return warehouses.selectList(Wrappers.lambdaQuery(BasicWarehouseEntity.class)
                .select(BasicWarehouseEntity::getId, BasicWarehouseEntity::getCode, BasicWarehouseEntity::getName)
                .isNotNull(BasicWarehouseEntity::getParentId).eq(BasicWarehouseEntity::getEnabled, true)
                .eq(BasicWarehouseEntity::getType, warehouseType(semi)).orderByAsc(BasicWarehouseEntity::getCode))
                .stream().filter(row -> allowed(query, row.getId()) && allowed(operate, row.getId())).map(row -> {
                    // 只返回业务仓键和标签。
                    var value = new PieceVO();
                    value.setWarehouseId(row.getId());
                    value.setWarehouseName(label(row));
                    return value;
                }).toList();
    }

    /** 根据专账选择仓库档案的真实类型。 */
    private static Integer warehouseType(boolean semi) {
        return (semi ? WarehouseTypeEnum.SEMI_FINISHED : WarehouseTypeEnum.CUT).getValue();
    }

    /** 仓库同名时按编码区分。 */
    private static String label(BasicWarehouseEntity row) {
        return row.getCode() + " · " + row.getName();
    }

    /** 批量解析来源，不把无权或已移除的来源键留作显示值。 */
    private List<PieceVO> project(List<PieceEntity> rows) {
        if (rows.isEmpty()) return List.of();
        // 工票服务复核制单和扫码来源。
        var tickets = cutting.ticketNumbers(rows.stream().map(PieceEntity::getTicketId).distinct().toList());
        var keys = rows.stream().flatMap(r -> Stream.of(r.getWarehouseId(), r.getTargetWarehouseId()))
                .filter(Objects::nonNull).distinct().toList();
        var storage = warehouses.selectList(Wrappers.lambdaQuery(BasicWarehouseEntity.class)
                .select(BasicWarehouseEntity::getId, BasicWarehouseEntity::getCode, BasicWarehouseEntity::getName)
                .in(BasicWarehouseEntity::getId, keys)).stream().collect(Collectors.toMap(BasicWarehouseEntity::getId, PieceService::label));
        // 历史委外显示仍取实时工厂，不用客户端名称。
        var factoryIds = rows.stream().map(PieceEntity::getFactoryId).filter(Objects::nonNull).distinct().toList();
        Map<Long, String> factories = new HashMap<>();
        if (!factoryIds.isEmpty() && fields.canView(RESOURCE, "factoryId")) {
            RequestUtil.requireOpenRoute("GET /openapi/partner/factory/page");
            require(partners.canReference(PartnerArchiveEnum.FACTORY));
            partners.lambdaQuery().select(PartnerArchiveEntity::getId, PartnerArchiveEntity::getName)
                    .in(PartnerArchiveEntity::getId, factoryIds).eq(PartnerArchiveEntity::getArchiveType, PartnerArchiveEnum.FACTORY.getValue())
                    .list().forEach(item -> factories.put(item.getId(), item.getName()));
        }
        // 红单来源按原入库范围重新取号，不可用时隐藏。
        var refs = rows.stream().map(PieceEntity::getSourceId).filter(Objects::nonNull).distinct().toList();
        Map<Long, String> sources = new HashMap<>();
        if (!refs.isEmpty() && fields.canView(RESOURCE, "number") && fields.canView(RESOURCE, "sourceId")) {
            documents.selectList(scoped(criteria().select(PieceEntity::getId, PieceEntity::getNumber)
                    .in(PieceEntity::getId, refs), false)).forEach(r -> sources.put(r.getId(), r.getNumber()));
        }
        var result = new ArrayList<PieceVO>();
        for (var row : rows) {
            // 不接受来源权限改变后的缓存标签。
            require(tickets.containsKey(row.getTicketId()) && storage.containsKey(row.getWarehouseId())
                    && (row.getTargetWarehouseId() == null || storage.containsKey(row.getTargetWarehouseId())));
            var view = new PieceVO();
            BeanUtils.copyProperties(row, view);
            view.setTicketNo(tickets.get(row.getTicketId()));
            view.setWarehouseName(storage.get(row.getWarehouseId()));
            view.setTargetWarehouseName(storage.get(row.getTargetWarehouseId()));
            view.setFactoryName(factories.get(row.getFactoryId()));
            if (view.getFactoryName() == null) view.setFactoryId(null);
            view.setSourceNo(sources.get(row.getSourceId()));
            if (view.getSourceNo() == null) view.setSourceId(null);
            // 防止无数量查看权时通过库存变动倒算业务数量。
            if (!fields.canView(RESOURCE, "quantity")) {
                view.setDeltaQty(null);
                view.setBookQty(null);
            }
            result.add(view);
        }
        users.fillAuditNames(result, RESOURCE, false);
        design.fill(RESOURCE, result);
        return result;
    }

    /** 固定列和动态列由同一次授权查询生成。 */
    public record ExportData(List<PieceExcelVO> rows, List<ExcelUtil.DynamicColumn> columns) {}

    /** 全筛选导出，不从浏览器当前页取数。 */
    @Transactional(readOnly = true)
    public ExportData exportRows(PieceQueryDTO input) {
        access("export");
        var rows = project(documents.selectList(filtered(input)));
        check(!rows.isEmpty(), "当前筛选没有可导出记录");
        // ExcelUtil 校验固定列权限，来源字段使用真实名称。
        var fixed = rows.stream().map(row -> {
            var value = new PieceExcelVO();
            BeanUtils.copyProperties(row, value);
            value.setKind(PieceKind.valueOf(row.getKind()).getTitle());
            value.setStatus(PieceStatus.valueOf(row.getStatus()).getTitle());
            return value;
        }).toList();
        // 自定义列同样使用已发布的查看范围。
        var columns = PageWorkbook.reportColumns(design.schema(RESOURCE)).stream()
                .map(f -> new ExcelUtil.DynamicColumn(f.field().name() + " [" + f.field().code() + "]",
                        rows.stream().<Object>map(row -> PageWorkbook.reportText(f, row.getExtensions() == null
                                ? null : row.getExtensions().get(f.field().code()))).toList())).toList();
        return new ExportData(fixed, columns);
    }

    /** 撤销工票前在原工票锁内执行，不得因为调用者的库存范围而漏掉占用。 */
    public void requireUnused(Collection<Long> cardIds) {
        if (cardIds.isEmpty()) return;
        // 已作废、已冲销无余额，保留历史引用。
        check(documents.locked(cardIds).stream().noneMatch(PieceService::live), "工票已有专账占用，请先冲销或作废有关单据");
    }

    /** 仅有效收发单参与工票额度。 */
    private static boolean live(PieceEntity row) {
        return !VOID.name().equals(row.getStatus()) && !REVERSED.name().equals(row.getStatus());
    }

    /** 草稿与审核中均预占，过账后由流水接管。 */
    private static boolean pending(PieceEntity row) {
        return DRAFT.name().equals(row.getStatus()) || APPROVED.name().equals(row.getStatus());
    }

    /** 核对权属 -> 锁定已扫码工票 -> 仓库升序共享锁 -> 实时加工厂。 */
    private CuttingService.Ticket lockSources(PieceEntity doc) {
        visible("ticketId", "quantity", "warehouseId", "status", "kind");
        var kind = PieceKind.valueOf(doc.getKind());
        var ticket = cutting.ticket(doc.getTicketId(), true);
        // 已受工票引用保护，原版本变更后拒绝继续写入。
        check(ticket.version().equals(doc.getTicketVersion()), STALE);
        if (doc.getMpsLineId() != null) check(doc.getMpsLineId().equals(ticket.mpsLineId()), STALE);
        doc.setMpsLineId(ticket.mpsLineId());
        // 由已验证的工票确定账本归属。
        var keys = Stream.of(doc.getWarehouseId(), doc.getTargetWarehouseId()).filter(Objects::nonNull).distinct().sorted().toList();
        check(keys.size() == (kind.transfer() ? 2 : 1), "调入仓和调出仓必须不同");
        if (kind.transfer()) visible("targetWarehouseId");
        var query = resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY);
        var operate = resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE);
        var storage = warehouses.shareByIds(keys);
        require(storage.size() == keys.size());
        for (var warehouse : storage) {
            require(allowed(query, warehouse.getId()) && allowed(operate, warehouse.getId()));
            check(warehouse.getParentId() != null && Boolean.TRUE.equals(warehouse.getEnabled())
                    && warehouseType(kind.semi()).equals(warehouse.getType()), "仓库已停用或仓型不符");
        }
        // 不允许多次入库的业务仓，已有同工票有效入库时不得再建第二单。
        if (kind.receipt() && doc.getId() == null && !Boolean.TRUE.equals(storage.getFirst().getCardAgainIn())) {
            var prior = documents.locked(List.of(ticket.id())).stream().filter(PieceService::live)
                    .anyMatch(row -> kind.name().equals(row.getKind()) && doc.getWarehouseId().equals(row.getWarehouseId()));
            check(!prior, "该仓不允许同一工票多次入库");
        }
        // 委外必须指向经过授权的有效加工厂。
        if (doc.getFactoryId() != null) {
            visible("factoryId");
            RequestUtil.requireOpenRoute("GET /openapi/partner/factory/page");
            partners.referenceName(PartnerArchiveEnum.FACTORY, doc.getFactoryId());
        }
        // 红单只允许引用可操作范围内原入库单。
        if (doc.getSourceId() != null) {
            visible("sourceId", "number");
            RequestUtil.requireOpenRoute("GET /openapi/pieces/stock/{id}");
            read(doc.getSourceId(), false);
        }
        return ticket;
    }

    /** 建单 -> 固化工票及仓库 -> 锁内核量 -> 保存与审计，任何步骤失败均回滚。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public Long create(PieceKind kind, PieceAddDTO input) {
        access(kind.name());
        writable(true, "ticketId");
        writable(true, "warehouseId");
        writable(true, "quantity");
        // 不允许普通出库夹带加工厂或其他类型单据借红单释放额度。
        check(kind.transfer() == (input.getTargetWarehouseId() != null)
                && (kind == PieceKind.cutIssue) == (input.getFactoryId() != null)
                && (kind == PieceKind.cutReturn) == (input.getSourceId() != null), "请核对调入仓、原入库单或委外加工厂");
        if (input.getTargetWarehouseId() != null) writable(true, "targetWarehouseId");
        if (input.getFactoryId() != null) writable(true, "factoryId");
        if (input.getSourceId() != null) writable(true, "sourceId");
        if (input.getRemark() != null) writable(true, "remark");
        // 新增归属仅取当前登录用户。
        var doc = new PieceEntity();
        BeanUtils.copyProperties(input, doc);
        doc.setKind(kind.name());
        doc.setDepartmentId(RequestUtil.getRequestUser().getDepartmentId());
        check(doc.getDepartmentId() != null, "请先配置建档部门");
        var scope = resolver.resolve(PIECE_STOCK);
        require(switch (scope.kind()) {
            case ALL, SELF_OR_DEPARTMENTS -> true;
            case SELF -> scope.departmentId() == null || Objects.equals(scope.departmentId(), doc.getDepartmentId());
            case DEPARTMENTS -> scope.departmentIds().contains(doc.getDepartmentId());
            default -> false;
        });
        doc.setQuantity(input.getQuantity().intValueExact());
        doc.setStatus(DRAFT.name());
        doc.setVersion(0);
        doc.setDeleted(false);
        // 生产订单入口先按配码核实转单权限并锁定生产订单和制单，再取裁剪计划锁。
        if (input.getProductionLineId() != null) {
            require(kind == PieceKind.semiOut && granted("order:productionorder:query")
                    && granted("order:productionorder:transfer") && fields.canView("productionOrder", "status")
                    && fields.canView("productionOrder", "lines") && List.of("itemId", "itemCode", "po", "color", "sizeName")
                    .stream().allMatch(key -> fields.canView("productionOrderLine", key)));
            RequestUtil.requireOpenRoute("GET /openapi/order/production-order/{id}");
            RequestUtil.requireOpenRoute("GET /openapi/mps/order/{id}");
            // 工票正式加锁后再次核验配码键，拒绝无效跳转或改绑。
            var origin = cutting.ticket(doc.getTicketId(), false);
            mps.executionLine(origin.mpsLineId(), input.getProductionLineId(), true);
            doc.setMpsLineId(origin.mpsLineId());
        }
        var ticket = lockSources(doc);
        // 工票锁内全量检查其他部门预占。
        verify(doc, ticket, false);
        design.validateRequired(RESOURCE, doc, null);
        doc.setNumber(numbers.generateOrderNo(BizOrderTypeEnum.PIECE_STOCK));
        RequestUtil.verifyCurrentSession();
        check(documents.insert(doc) == 1, STALE);
        design.save(RESOURCE, doc.getId(), input.getExtensions(), true);
        audit(doc, null, "新增");
        return doc.getId();
    }

    /** 仅编辑草稿，修改数量排除原单预占，修改动态列同受版本保护。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public Long update(PieceUpdateDTO input) {
        access("update");
        var doc = read(input.getId(), false);
        check(DRAFT.name().equals(doc.getStatus()) && input.getVersion().equals(doc.getVersion()), STALE);
        var ticket = lockSources(doc);
        var previous = new PieceEntity();
        BeanUtils.copyProperties(doc, previous);
        // 未提交保留，空字符串允许清空备注。
        if (input.getQuantity() != null) {
            writable(false, "quantity");
            doc.setQuantity(input.getQuantity().intValueExact());
        }
        if (input.getRemark() != null) {
            writable(false, "remark");
            doc.setRemark(input.getRemark());
        }
        verify(doc, ticket, false);
        design.validateRequired(RESOURCE, doc, previous);
        boolean dynamic = design.save(RESOURCE, doc.getId(), input.getExtensions(), false);
        check(dynamic || !Objects.equals(previous.getQuantity(), doc.getQuantity())
                || !Objects.equals(previous.getRemark(), doc.getRemark()), "请提交实际修改");
        persist(doc, DRAFT.name());
        audit(doc, DRAFT.name(), "修改");
        return doc.getId();
    }

    /** 业务状态机。冲销为终态，避免同单重复记账。 */
    static PieceStatus next(PieceStatus from, PieceAction action) {
        var target = switch (action) {
            case approve -> from == DRAFT ? APPROVED : null;
            case unapprove -> from == APPROVED ? DRAFT : null;
            case post -> from == APPROVED ? POSTED : null;
            case reverse -> from == POSTED ? REVERSED : null;
            case cancel -> from == DRAFT || from == APPROVED ? VOID : null;
        };
        check(target != null, "当前状态不允许此操作");
        return target;
    }

    /** 锁内核验前态 -> 条件推进版本 -> 追加原向或反向流水 -> 提交后审计。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public Long transition(PieceAction action, PieceAddDTO.Action input) {
        access(action == PieceAction.cancel ? "void" : action.name());
        var doc = read(input.getId(), false);
        var old = doc.getStatus();
        var target = next(PieceStatus.valueOf(old), action);
        check(input.getVersion().equals(doc.getVersion()), STALE);
        var ticket = lockSources(doc);
        // 作废和撤审不生成库存副作用，旧盘点允许作废后重盘。
        boolean reverse = action == PieceAction.reverse;
        if (action != PieceAction.cancel && action != PieceAction.unapprove) verify(doc, ticket, reverse);
        recordTransition(doc, target);
        audit(doc, old, action.getTitle());
        return doc.getId();
    }

    /** 先确认原状态、版本和授权更新命中，再追加库存事件。调用方必须持有当前工票锁。 */
    void recordTransition(PieceEntity doc, PieceStatus target) {
        String old = doc.getStatus();
        doc.setStatus(target.name());
        persist(doc, old);
        boolean reverse = target == REVERSED;
        if (target == POSTED || reverse) {
            // 调拨两腿方向相反，失败随状态整单回滚。
            int movement = reverse ? -doc.getDeltaQty() : doc.getDeltaQty();
            append(doc, doc.getWarehouseId(), movement, reverse);
            if (doc.getTargetWarehouseId() != null) append(doc, doc.getTargetWarehouseId(), -movement, reverse);
        }
    }

    /** 原状态、版本、操作范围同时参与条件更新。 */
    private void persist(PieceEntity doc, String old) {
        RequestUtil.verifyCurrentSession();
        var q = Wrappers.lambdaUpdate(PieceEntity.class).eq(PieceEntity::getId, doc.getId()).eq(PieceEntity::getStatus, old);
        doc.setUpdateBy(null);
        doc.setUpdateTime(null);
        check(documents.update(doc, scopes.update(q, PIECE_STOCK, PieceEntity::getDepartmentId)) == 1, STALE);
    }

    /** 单据、仓库与方向唯一，保留每次记账事件。 */
    private void append(PieceEntity doc, Long warehouseId, int qty, boolean reverse) {
        var row = new PieceFlowEntity();
        row.setDocumentId(doc.getId());
        row.setTicketId(doc.getTicketId());
        row.setWarehouseId(warehouseId);
        row.setDeltaQty(qty);
        row.setReversal(reverse);
        row.setVersion(0);
        row.setDeleted(false);
        check(flows.insert(row) == 1, "库存流水写入失败");
    }

    /** 按原业务方向计算净变动。红单按入库负向冲减，调整允许有符号数量。 */
    static int movement(PieceKind kind, int qty, int book) {
        check(kind == PieceKind.semiCount ? qty >= 0 : kind == PieceKind.semiAdjust ? qty != 0 : qty > 0,
                "数量必须为正整数，盘点允许零，调整可填负数但不能为零");
        return switch (kind) {
            case semiCount -> Math.subtractExact(qty, book);
            case semiAdjust, semiIn, cutIn -> qty;
            default -> -qty;
        };
    }

    /** 只统计当前仓、当前工票的其他有效草稿，不能借待入库量提前出库。 */
    static int reserved(List<PieceEntity> other, Long warehouseId) {
        return other.stream().filter(row -> pending(row) && warehouseId.equals(row.getWarehouseId()))
                .mapToInt(row -> Math.max(0, -row.getDeltaQty())).reduce(0, Math::addExact);
    }

    /** 锁定工票的所有专账记录 -> 计算当前仓及对仓余额 -> 复核原单占用。 */
    private void verify(PieceEntity doc, CuttingService.Ticket ticket, boolean reverse) {
        var kind = PieceKind.valueOf(doc.getKind());
        // 当前读包含本人无权查看的预占，只用于否决操作。
        var locked = documents.locked(List.of(ticket.id()));
        // 仓型改变不能令同仓历史裁片被当作半成品，反之亦然。
        check(locked.stream().filter(PieceService::live).filter(row -> PieceKind.valueOf(row.getKind()).semi() != kind.semi())
                .noneMatch(row -> doc.getWarehouseId().equals(row.getWarehouseId()) || doc.getWarehouseId().equals(row.getTargetWarehouseId())
                        || doc.getTargetWarehouseId() != null && (doc.getTargetWarehouseId().equals(row.getWarehouseId())
                        || doc.getTargetWarehouseId().equals(row.getTargetWarehouseId()))), "仓库原账本仍有有效单据，请先核对仓型");
        var others = locked.stream().filter(row -> !row.getId().equals(doc.getId()))
                .filter(PieceService::live).filter(row -> PieceKind.valueOf(row.getKind()).semi() == kind.semi()).toList();
        var history = flows.locked(List.of(ticket.id()));
        var here = history.stream().filter(row -> doc.getWarehouseId().equals(row.getWarehouseId())).toList();
        int balance = here.stream().mapToInt(PieceFlowEntity::getDeltaQty).reduce(0, Math::addExact);
        // 一次盘点冻结原账面和流水次数，避免先出再入净额相同时错误通过。
        if (doc.getId() == null) {
            doc.setFlowCount(here.size());
            doc.setBookQty(balance);
        }
        if (kind == PieceKind.semiCount && !reverse) {
            check(!here.isEmpty() && doc.getFlowCount() == here.size() && doc.getBookQty() == balance, "库存发生变化或无在账批次，请重新盘点");
        }
        if (kind == PieceKind.semiAdjust) {
            check(!here.isEmpty() && doc.getRemark() != null && !doc.getRemark().isBlank(), "调整须选择在账批次并在备注填写原因");
        }
        // 盘点正负差异和调整均不允许突破工票总量。
        int delta = movement(kind, doc.getQuantity(), doc.getBookQty());
        doc.setDeltaQty(delta);
        if (reverse) {
            // 已发生后续未冲销动作时不能撤掉其来源。
            requireReversible(doc, history, others);
        }
        int effective = reverse ? -delta : delta;
        check(Math.addExact(balance, effective) >= reserved(others, doc.getWarehouseId()), "工票可用库存不足或已被其他单据占用");
        if (kind.transfer() && reverse) {
            int target = history.stream().filter(row -> doc.getTargetWarehouseId().equals(row.getWarehouseId()))
                    .mapToInt(PieceFlowEntity::getDeltaQty).reduce(0, Math::addExact);
            check(target - effective >= reserved(others, doc.getTargetWarehouseId()), "调入批次已被使用，无法冲销");
        }
        verifyCapacity(doc, others, ticket.quantity().intValueExact(), reverse);
    }

    /** 不得超过本工票本账本额度，原入库红单按有效单据逐笔限退。 */
    static void verifyCapacity(PieceEntity doc, List<PieceEntity> others, int limit, boolean reverse) {
        var kind = PieceKind.valueOf(doc.getKind());
        // 已过账红单释放入库额度，草稿红单不能提前抵消入库额度。
        long received = others.stream().filter(row -> PieceKind.valueOf(row.getKind()).receipt()
                        || PieceKind.cutReturn.name().equals(row.getKind()) && POSTED.name().equals(row.getStatus()))
                .mapToLong(PieceEntity::getDeltaQty).sum();
        check(received + (!reverse && kind.receipt() ? doc.getQuantity() : 0) <= limit, "超过工票可入库件数");
        // 全仓调拨净变动为零，草稿只计正向占量。
        long physical = others.stream().filter(row -> !PieceKind.valueOf(row.getKind()).transfer())
                .mapToLong(row -> pending(row) ? Math.max(0, row.getDeltaQty()) : row.getDeltaQty()).sum();
        check(physical + (!reverse && !kind.transfer() ? doc.getDeltaQty() : 0) <= limit, "专账件数不能超过工票总量");
        if (kind != PieceKind.cutReturn || reverse) return;
        // 红单原单必须为同一工票、同仓、有效过账的裁片入库。
        var source = others.stream().filter(row -> row.getId().equals(doc.getSourceId())
                && PieceKind.cutIn.name().equals(row.getKind()) && POSTED.name().equals(row.getStatus())
                && row.getWarehouseId().equals(doc.getWarehouseId())).findFirst();
        long returned = others.stream().filter(row -> doc.getSourceId().equals(row.getSourceId()))
                .mapToLong(PieceEntity::getQuantity).sum();
        check(source.isPresent() && returned + doc.getQuantity() <= source.orElseThrow().getQuantity(), "原裁片入库不可退或超过可退件数");
    }

    /** 冲销保留原流水，存在直接引用或同仓后续有效流水时要求先处理下游。 */
    static void requireReversible(PieceEntity doc, List<PieceFlowEntity> history, List<PieceEntity> others) {
        check(others.stream().noneMatch(row -> doc.getId().equals(row.getSourceId())), "请先处理原入库对应的退仓单");
        var posted = others.stream().filter(row -> POSTED.name().equals(row.getStatus()))
                .map(PieceEntity::getId).collect(Collectors.toSet());
        // 调拨必须存在两条原向记录，不能补猜缺失事件。
        var original = history.stream().filter(row -> doc.getId().equals(row.getDocumentId())).toList();
        check(original.size() == (doc.getTargetWarehouseId() == null ? 1 : 2), "原流水不完整，请核对");
        for (var leg : original) {
            int expected = leg.getWarehouseId().equals(doc.getWarehouseId()) ? doc.getDeltaQty() : -doc.getDeltaQty();
            check(!leg.getReversal() && leg.getDeltaQty() == expected && (leg.getWarehouseId().equals(doc.getWarehouseId())
                    || leg.getWarehouseId().equals(doc.getTargetWarehouseId())), "原流水不匹配");
            check(history.stream().noneMatch(row -> row.getWarehouseId().equals(leg.getWarehouseId())
                    && row.getId() > leg.getId() && posted.contains(row.getDocumentId())), "请先冲销同仓后续业务");
        }
    }

    /** 只返回整张工票均可见的余额和流水，不把部分明细伪装成实存。 */
    @Transactional(readOnly = true)
    public List<PieceVO> stock(Long ticketId) {
        access("stock");
        visible("ticketId", "warehouseId", "quantity", "kind", "status", "balance", "reserved", "available", "deltaQty");
        // 先裁剪查询权限，再检查完整性，跨范围时拒绝给出误导性余额。
        var rows = documents.selectList(scoped(criteria().eq(PieceEntity::getTicketId, ticketId)
                .orderByDesc(PieceEntity::getCreateTime, PieceEntity::getId), true));
        require(!rows.isEmpty() && documents.selectCount(Wrappers.lambdaQuery(PieceEntity.class)
                .eq(PieceEntity::getTicketId, ticketId)) == rows.size());
        if (rows.stream().anyMatch(r -> r.getTargetWarehouseId() != null)) visible("targetWarehouseId");
        var docs = project(rows).stream().collect(Collectors.toMap(PieceVO::getId, x -> x));
        // 既展示每笔原始动作，也展示每仓的净余额，流水不使用当前单据日期代替实际发生日。
        var history = flows.selectList(Wrappers.lambdaQuery(PieceFlowEntity.class)
                .eq(PieceFlowEntity::getTicketId, ticketId).orderByDesc(PieceFlowEntity::getCreateTime, PieceFlowEntity::getId));
        var result = new ArrayList<PieceVO>();
        var locations = new LinkedHashMap<Long, String>();
        for (var doc : docs.values()) {
            locations.put(doc.getWarehouseId(), doc.getWarehouseName());
            if (doc.getTargetWarehouseId() != null) locations.put(doc.getTargetWarehouseId(), doc.getTargetWarehouseName());
        }
        locations.forEach((key, label) -> {
            var summary = new PieceVO();
            summary.setWarehouseId(key);
            summary.setWarehouseName(label);
            int balance = history.stream().filter(f -> key.equals(f.getWarehouseId())).mapToInt(PieceFlowEntity::getDeltaQty)
                    .reduce(0, Math::addExact);
            summary.setBalance(balance);
            summary.setReserved(reserved(rows, key));
            summary.setAvailable(balance - summary.getReserved());
            result.add(summary);
        });
        for (var event : history) {
            // 原向和反向保留独立事件主键。
            var doc = docs.get(event.getDocumentId());
            require(doc != null);
            var row = new PieceVO();
            row.setId(event.getId());
            row.setNumber(doc.getNumber());
            row.setKind(doc.getKind());
            row.setStatus(event.getReversal() ? REVERSED.name() : POSTED.name());
            row.setWarehouseName(locations.get(event.getWarehouseId()));
            row.setWarehouseId(event.getWarehouseId());
            row.setCreateTime(event.getCreateTime());
            row.setDeltaQty(event.getDeltaQty());
            result.add(row);
        }
        return result;
    }

    /** 使用订单冻结套装组成，逐件核量后按最缺子件向下取整。 */
    @Transactional(readOnly = true)
    public List<PieceVO> kits(Long ticketId) {
        access("kits");
        visible("ticketId", "kind", "status", "warehouseId", "targetWarehouseId", "quantity", "deltaQty",
                "itemCode", "color", "sizeName", "balance", "reserved", "available", "perSet", "kitQty");
        RequestUtil.requireOpenRoute("GET /openapi/mps/order/{id}");
        RequestUtil.requireOpenRoute("GET /openapi/order/production-order/{id}");
        require(mps.authorized("itemCode") && mps.authorized("color") && mps.authorized("sizeName") && mps.authorized("quantity")
                && fields.canView("productItem", "parts") && fields.canView("productItem", "mappings")
                && fields.canView("productionOrder", "productionBom") && fields.canView("productionOrderBom", "itemId")
                && fields.canView("productionOrderBom", "childItemId"));
        var ticket = cutting.ticket(ticketId, false);
        var anchor = lines.selectOne(Wrappers.lambdaQuery(MpsLine.class)
                .select(MpsLine::getProductionLineId, MpsLine::getSetItemId).eq(MpsLine::getId, ticket.mpsLineId()));
        check(anchor != null && anchor.getSetItemId() != null, "请选择套装拆单的工票");
        // 同一生产配码的子件按制单快照聚合，拒绝任一子件来源失权。
        var parts = lines.selectList(Wrappers.lambdaQuery(MpsLine.class)
                .select(MpsLine::getId, MpsLine::getItemCode, MpsLine::getItemId, MpsLine::getPiecesPerSet,
                        MpsLine::getColor, MpsLine::getSizeName)
                .eq(MpsLine::getProductionLineId, anchor.getProductionLineId())
                .eq(MpsLine::getSetItemId, anchor.getSetItemId()).orderByDesc(MpsLine::getCreateTime, MpsLine::getId));
        var ids = parts.stream().map(MpsLine::getId).collect(Collectors.toSet());
        var sources = mps.historyLines(ids);
        require(!ids.isEmpty() && sources.keySet().containsAll(ids));
        var orderId = sources.get(ticket.mpsLineId()).productionId();
        // 复核全部子件的制单、订单状态、款式范围和套装规格权限，不能只凭同一生产行读取其他子款。
        for (Long mpsId : sources.values().stream().map(MpsService.Source::id).distinct().toList()) {
            mps.execution(mpsId, orderId, false);
        }
        var order = orders.selectOne(Wrappers.lambdaQuery(TradeOrderEntity.class)
                .select(TradeOrderEntity::getSuitData).eq(TradeOrderEntity::getId, orderId));
        check(order != null && order.getSuitData() != null, "订单无套装快照，不能推算齐套");
        var expected = order.getSuitData().parts().stream().filter(p -> anchor.getSetItemId().equals(p.setItemId())).toList();
        // 缺少组成不能静默少算分母。
        check(!expected.isEmpty() && expected.size() == parts.size()
                && expected.stream().allMatch(p -> parts.stream().filter(row -> row.getItemId().equals(p.childItemId())
                        && p.quantity().equals(row.getPiecesPerSet())).count() == 1), "订单配码仍有未下达或不一致的套装子件");
        var kinds = Arrays.stream(PieceKind.values()).filter(PieceKind::semi).map(Enum::name).toList();
        var rows = documents.selectList(scoped(criteria().in(PieceEntity::getMpsLineId, ids).in(PieceEntity::getKind, kinds), true));
        require(documents.selectCount(Wrappers.lambdaQuery(PieceEntity.class)
                .in(PieceEntity::getMpsLineId, ids).in(PieceEntity::getKind, kinds)) == rows.size());
        var result = new ArrayList<PieceVO>();
        for (var part : parts) {
            var item = new PieceVO();
            item.setItemCode(part.getItemCode());
            item.setColor(part.getColor());
            item.setSizeName(part.getSizeName());
            item.setPerSet(part.getPiecesPerSet());
            // 已过账调拨在全仓相抵，待调拨仍扣减发出仓可用量。
            var related = rows.stream().filter(r -> part.getId().equals(r.getMpsLineId())).toList();
            int balance = related.stream().filter(r -> POSTED.name().equals(r.getStatus()) && r.getTargetWarehouseId() == null)
                    .mapToInt(PieceEntity::getDeltaQty).reduce(0, Math::addExact);
            int held = related.stream().filter(PieceService::pending).mapToInt(r -> Math.max(0, -r.getDeltaQty()))
                    .reduce(0, Math::addExact);
            item.setBalance(balance);
            item.setReserved(held);
            item.setAvailable(balance - held);
            result.add(item);
        }
        int count = kitsAvailable(result);
        result.forEach(r -> r.setKitQty(count));
        return result;
    }

    /** 每件独立折算套数，最少的子件决定齐套上限。 */
    static int kitsAvailable(List<PieceVO> parts) {
        check(!parts.isEmpty() && parts.stream().allMatch(row -> row.getPerSet() != null && row.getPerSet() > 0
                && row.getAvailable() != null && row.getAvailable() >= 0), "套装用量或库存无效");
        return parts.stream().mapToInt(row -> row.getAvailable() / row.getPerSet()).min().orElseThrow();
    }

    /** 在业务事务内冻结实际来源、状态及版本，提交后再入审计队列。 */
    private void audit(PieceEntity doc, String before, String verb) {
        var context = AuditContextHolder.get();
        if (context == null) {
            // 内部调用补齐登录身份，不保存业务内容。
            var user = RequestUtil.getRequestUser();
            context = AuditContext.builder().requestId(UUID.randomUUID().toString()).occurTime(DateUtil.now())
                    .userId(user.getUserId()).userName(user.getUserName()).userType(user.getUserType().getValue()).build();
        }
        var action = before == null ? DataChangeLogActionEnum.INSERT : DataChangeLogActionEnum.UPDATE;
        var source = RequestUtil.getOpenAccount() == null ? AuditChangeSourceTypeEnum.HUMAN : AuditChangeSourceTypeEnum.THIRD_PARTY;
        var title = verb + PieceKind.valueOf(doc.getKind()).getTitle();
        var changes = new ArrayList<AuditFieldChange>();
        if (!Objects.equals(before, doc.getStatus()))
            changes.add(AuditFieldChange.builder().field("status").label("状态").before(before).after(doc.getStatus()).build());
        changes.add(AuditFieldChange.builder().field("version").label("版本")
                .before(before == null ? null : Integer.toString(doc.getVersion() - 1)).after(doc.getVersion().toString()).build());
        var event = new DataChangeAuditEventCommand(context, doc.getId(), DataChangeLogBusinessTypeEnum.PIECE_STOCK_VALUE,
                action.getValue(), source.getValue(), null, title, null, null, null, null, title, changes);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            /** 仅提交成功后发送一次业务摘要。 */
            @Override
            public void afterCommit() {
                publisher.publish(event);
                log.info("裁片与半成品专账 - {}, id: {}", title, doc.getId());
            }
        });
    }

    /** 权限错误隐藏原始业务数据。 */
    private static void require(boolean permitted) {
        if (!permitted) {
            log.error("裁片与半成品专账 - 权限不足, userId: {}", RequestUtil.getRequestUserId());
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对专账、工票、来源、仓库和字段权限");
        }
    }

    /** 业务错误以安全文案回滚当前事务。 */
    private static void check(boolean ok, String reason) {
        if (!ok) {
            log.error("裁片与半成品专账 - 校验失败, 原因: {}", reason);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, reason);
        }
    }
}
