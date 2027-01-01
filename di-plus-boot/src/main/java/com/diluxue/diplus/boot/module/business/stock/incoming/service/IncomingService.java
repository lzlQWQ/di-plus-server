package com.diluxue.diplus.boot.module.business.stock.incoming.service;

import com.diluxue.diplus.boot.module.business.stock.incoming.domain.entity.IncomingProcessLink;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.*;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.*;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.audit.context.AuditContext;
import com.diluxue.diplus.base.module.support.audit.context.AuditContextHolder;
import com.diluxue.diplus.base.module.support.audit.event.AuditChangeSourceTypeEnum;
import com.diluxue.diplus.base.module.support.audit.event.AuditFieldChange;
import com.diluxue.diplus.base.module.support.audit.event.DataChangeAuditEventCommand;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.basic.warehouse.constant.WarehouseTypeEnum;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.entity.BasicWarehouseEntity;
import com.diluxue.diplus.boot.module.business.customer.dao.CustomerArchiveDao;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerArchiveEntity;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import com.diluxue.diplus.boot.module.business.process.outsource.dao.ProcessOutsourceDao;
import com.diluxue.diplus.boot.module.business.process.outsource.domain.entity.ProcessOutsourceEntity;
import com.diluxue.diplus.boot.module.business.stock.incoming.constant.*;
import com.diluxue.diplus.boot.module.business.stock.incoming.dao.*;
import com.diluxue.diplus.boot.module.business.stock.incoming.domain.dto.*;
import com.diluxue.diplus.boot.module.business.stock.incoming.domain.entity.*;
import com.diluxue.diplus.boot.module.business.stock.incoming.domain.vo.*;
import com.diluxue.diplus.boot.module.business.stock.service.StockPeriodGuard;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import com.diluxue.diplus.base.common.util.ExcelUtil.DynamicColumn;
import java.math.BigDecimal;
import java.util.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static com.diluxue.diplus.boot.module.business.stock.incoming.constant.IncomingKind.*;
import static com.diluxue.diplus.boot.module.business.stock.incoming.constant.IncomingStatus.*;
import static java.math.BigDecimal.ZERO;

/**
 * 单板逐批保管。发货及退回分别结算，退回同时恢复原收货批可发量。
 * @author DiPlus
 * @since 2026/12/29
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class IncomingService extends ServiceImpl<IncomingDao, IncomingEntity> implements PageRecords.ReferenceSource {
    /** 单据与动态字段共用业务资源。 */
    private static final String RESOURCE = "stockIncoming";
    /** 导出前限量，查询多取一条以识别溢出。 */
    private static final int EXPORT_LIMIT = 10000;
    /** 仅面料、裁片和通用保管仓可收客供物。 */
    private static final List<Integer> TYPES = List.of(WarehouseTypeEnum.FABRIC.getValue(),
            WarehouseTypeEnum.MATERIAL.getValue(), WarehouseTypeEnum.CUT.getValue(), WarehouseTypeEnum.GENERAL.getValue());
    private final IncomingEventDao events;
    private final BasicWarehouseDao warehouses;
    private final CustomerArchiveDao customers;
    private final ProcessOutsourceDao processes;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final FieldAccess fields;
    private final PageDesignService design;
    private final BizNoUtil numbers;
    private final AuditEventPublisher publisher;
    private final StockPeriodGuard periods;
    private final IncomingProcesses incomingProcesses;

    /** 业务冲突 -> 仅记录固定原因 -> 拒绝整笔交易。 */
    private static void check(boolean ok, String message) {
        if (!ok) {
            log.error("客供来料加工 - 业务校验失败, reason: {}", message);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, message);
        }
    }

    /** 不暴露不可见记录的单号及客户。 */
    private static void require(boolean allowed) {
        if (!allowed) {
            log.error("客供来料加工 - 权限或范围不足, userId: {}", RequestUtil.getRequestUserId());
            throw new BusinessException(UserErrorCode.NO_PERMISSION);
        }
    }

    /**
     * 获取当前执行身份 -> 管理员按原规则授权，其他身份必须持有指定操作。
     * @param permission 客供查询或来源档案的操作编码
     * @return 当前业务身份是否可以执行该操作
     */
    private boolean granted(String permission) {
        // 来源单独授权，不从当前加工单权限推导。
        var user = RequestUtil.getRequestUser();
        // 角色和个人授权由请求上下文统一解析。
        var grants = RequestUtil.getUserPermission();
        return user != null && (Boolean.TRUE.equals(user.getAdministratorFlag()) || grants != null
                && grants.getPermissionList() != null && grants.getPermissionList().contains(permission));
    }

    /** 当前账号 -> 来源档案操作权 -> 来源字段权。 */
    private boolean reference(String permission, String resource) {
        // 来源档案的名称可见权始终单独检查。
        return granted(permission) && fields.canView(resource, "name");
    }

    /** 先校验业务字段，缺权时禁止按隐藏条件筛选和转单。 */
    private void view(String... keys) {
        for (var key : keys) require(fields.canView(RESOURCE, key));
    }

    /** 仓库范围取自当前登录，空集合不可退化为全部。 */
    private ResolvedDataScope warehouseScope(boolean operate) {
        require(reference("basic:warehouse:query", "basicWarehouse"));
        var scope = resolver.resolve(operate ? DataScopeTypeEnum.WAREHOUSE_OPERATE : DataScopeTypeEnum.WAREHOUSE_QUERY);
        require(scope.kind() == ResolvedDataScope.Kind.ALL || scope.kind() == ResolvedDataScope.Kind.WAREHOUSES
                && !scope.warehouseIds().isEmpty());
        return scope;
    }

    /** 核对可选仓操作权 -> 排除分类和停用仓 -> 返回名称。 */
    public List<SelectOptionVO> queryOptions(String keyword) {
        require(fields.canView(RESOURCE, "warehouseId") || fields.canEdit(RESOURCE + "Create", "warehouseId"));
        var scope = warehouseScope(true);
        var query = Wrappers.lambdaQuery(BasicWarehouseEntity.class)
                .select(BasicWarehouseEntity::getId, BasicWarehouseEntity::getName)
                .eq(BasicWarehouseEntity::getEnabled, true).isNotNull(BasicWarehouseEntity::getParentId)
                .in(BasicWarehouseEntity::getType, TYPES)
                .in(scope.kind() == ResolvedDataScope.Kind.WAREHOUSES, BasicWarehouseEntity::getId, scope.warehouseIds())
                .like(StringUtils.isNotBlank(keyword), BasicWarehouseEntity::getName, keyword)
                .orderByAsc(BasicWarehouseEntity::getName, BasicWarehouseEntity::getId);
        return warehouses.selectList(query).stream().map(w -> new SelectOptionVO(w.getId(), w.getName())).toList();
    }

    /**
     * 核对客户档案查看及名称权限 -> 取得查询仓库范围，供客供列表和空引用共用。
     * @return 可读取的实际仓库范围
     * @throws BusinessException 客户或仓库权限不满足时拒绝
     */
    private ResolvedDataScope queryWarehouses() {
        // 客户和仓库均为原详情的强制来源。
        require(reference("customer:archive:query", "customer"));
        return warehouseScope(false);
    }

    /** 查询、编辑和转单先限制仓库及档案，再按做板归属取数。 */
    private LambdaQueryWrapper<IncomingEntity> scoped(LambdaQueryWrapper<IncomingEntity> query) {
        // 直接收货与做板流转使用同一客户及仓库权限。
        var scope = queryWarehouses();
        if (scope.kind() != ResolvedDataScope.Kind.ALL) query.in(IncomingEntity::getWarehouseId, scope.warehouseIds());
        if (!reference("process:outsource:query", "processOutsource")) query.isNull(IncomingEntity::getProcessId);
        // 逐笔收发继承做板归属，创建人独立留痕。
        return scopes.query(query, DataScopeTypeEnum.STOCK_INCOMING, IncomingEntity::getDepartmentId, IncomingEntity::getOwnerId);
    }

    /**
     * 登记客供来料加工 -> 以本单主键独立读取，不使用板号或上游收发主键。
     * @return 本服务负责的来源模块
     */
    @Override
    public Set<PageModule> referenceModules() {
        // 各种来料加工单共享同一资源与主表。
        return Set.of(PageModule.stockIncoming);
    }

    /**
     * 复核查询入口 -> 空键仅校验强制档案权限，否则用原查询叠加客户、仓库、工序和做板归属 ->
     * 仅返回未删除的实际单据主键。
     * @param module 已获查询权的客供资源
     * @param ids 当前页引用的客供单据主键
     * @return 授权范围内的原始单据键
     * @throws BusinessException 模块不匹配或强制来源失权时拒绝
     */
    @Override
    public List<Long> referenceIds(PageModule module, List<Long> ids) {
        // 该入口不经过原加工单 Controller，沿用其查询操作点。
        require(module == PageModule.stockIncoming && granted("stock:incoming:query"));
        if (ids.isEmpty()) {
            // 不为获取列头查询业务行。
            queryWarehouses();
            return List.of();
        }
        // 精确查询被引用单据，禁止从板号、单号或其他关联单猜测本次来源。
        var query = Wrappers.lambdaQuery(IncomingEntity.class).select(IncomingEntity::getId)
                .in(IncomingEntity::getId, ids).orderByDesc(IncomingEntity::getCreateTime, IncomingEntity::getId);
        // 与详情一致，按原单归属人而非最后经办人限定本人范围。
        return super.baseMapper.selectList(scoped(query)).stream().map(IncomingEntity::getId).toList();
    }

    /** 检查基础来源字段 -> 退货另验两项退货数量，结算另验价款 -> 通过后才允许读取来源。 */
    private void sourceFields(IncomingKind requested) {
        // 普通余量仍受原转单权限约束，包括已结清发货。
        view("kind", "status", "number", "quantity", "warehouseId", "customerId", "available");
        // 已退和预占分别影响可退余额，缺任一项均禁止推断。
        if (requested == RETURN) view("returned", "returnReserved");
        // 抵减复用原结算验权。
        if (requested == SETTLEMENT) view("price", "amount");
    }

    /** 验证查询权限 -> 可退额外限定退货操作和操作仓 -> 叠加动态条件及查询范围 -> 列表和导出共用。 */
    private LambdaQueryWrapper<IncomingEntity> filter(IncomingQueryDTO query) {
        query.setSortItemList(null);
        if (query.getKind() != null) view("kind");
        if (query.getBoardId() != null) view("boardNumber", "boardId", "number");
        // 板号和来源单号都复制自原单，表头过滤及排序也必须持有原单号查看权。
        var aliases = Set.of("boardNumber", "sourceNumber");
        if (query.getHeaderSort() != null && aliases.contains(query.getHeaderSort().getField())
                || query.getHeaderFilters() != null && query.getHeaderFilters().stream().anyMatch(f -> aliases.contains(f.getField()))) {
            view("number");
        }
        if (Boolean.TRUE.equals(query.getPending())) view("kind", "available", "status");
        // 仅退货选单需要操作仓，普通列表继续允许查看只读仓的历史。
        ResolvedDataScope operating = null;
        if (Boolean.TRUE.equals(query.getReturnable())) {
            // 导出权和通用查询权均不能代替退货权限。
            require(granted("stock:incoming:query") && granted("stock:incoming:return"));
            // 不能通过分页总数或导出行数探测不可见的退货占用。
            sourceFields(RETURN);
            // 待结、待抵减的普通余量和可退余额是不同条件。
            check(!Boolean.TRUE.equals(query.getPending()) && (query.getKind() == null || query.getKind() == SHIPMENT),
                    "可退发货仅支持发货单，不能同时勾选仅剩余可转");
            // 操作范围为空时直接拒绝，禁止按全部仓返回。
            operating = warehouseScope(true);
        }
        // 先约束查询仓、客户、工序及做板归属，再叠加操作范围，避免以一项授权替代另一项。
        var result = scoped(design.restrict(query.toWrapper(), RESOURCE, query.getExtensionFilter()));
        if (operating != null && operating.kind() != ResolvedDataScope.Kind.ALL) {
            // 查询和操作仓只取交集。
            result.in(IncomingEntity::getWarehouseId, operating.warehouseIds());
        }
        return result;
    }

    /** 读取已授权页 -> 批量匹配主键对应的扩展值。 */
    private List<IncomingVO> views(List<IncomingEntity> rows) {
        var result = BeanUtil.copyList(rows, IncomingVO.class);
        if (!fields.canView(RESOURCE, "number")) {
            // 来源单号不可经下游单或板号旁路查看。
            result.forEach(row -> {
                row.setBoardNumber(null);
                row.setSourceNumber(null);
            });
        }
        // 来料专用工序按当前主单和原档权限批量回读，禁止按本厂工序名称补齐。
        incomingProcesses.fill(result);
        design.fill(RESOURCE, result);
        return result;
    }

    /** 限制分页 -> 统一查询范围 -> 返回授权视图。 */
    public PageResult<IncomingVO> queryPage(IncomingQueryDTO query) {
        log.info("客供来料加工 - 查询, pageNum: {}", query.getPageNum());
        check(query.getPageNum() > 0 && query.getPageSize() > 0, "分页参数错误");
        var wrapper = filter(query);
        Page<IncomingEntity> page = super.page(PageUtil.convert2PageQuery(query), wrapper);
        return PageUtil.convert2PageResult(page, views(page.getRecords()));
    }

    /** 主表工作簿，固定列由字段目录裁剪，动态列严格按同一行序组织。 */
    public record Sheet(List<IncomingExcelVO> rows, List<DynamicColumn> columns) {}

    /** 导出复用完整查询条件 -> 约束行数 -> 批量填充原单动态值及应用当前授权布局。 */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Sheet exportRows(IncomingQueryDTO query) {
        // 不使用客户端页码或每页条数截断导出。
        var rows = super.page(new Page<IncomingEntity>(1, EXPORT_LIMIT + 1, false), filter(query)).getRecords();
        check(!rows.isEmpty() && rows.size() <= EXPORT_LIMIT, "请筛选 1 至 10000 条来料记录再导出");
        // 复用列表来源单号遮蔽及扩展字段映射，绝不通过客户端列名取值。
        return sheet(views(rows), design.schema(RESOURCE));
    }

    /** 翻译固定列 -> 仅取本页授权且已启用的主表列表列 -> 逐行翻译人员、字典等标签。 */
    static Sheet sheet(List<IncomingVO> rows, PageDesignService.Schema schema) {
        // 固定值仅映射到受控导出模型。
        var fixed = rows.stream().map(row -> {
            var out = BeanUtil.copy(row, IncomingExcelVO.class);
            // 工作簿只附加已授权的历史文字，不包含工序主键、版本或隐藏行。
            if (row.getIncomingProcessLabels() != null && !row.getIncomingProcessLabels().isEmpty()) {
                out.setIncomingProcessText(String.join("、", row.getIncomingProcessLabels().values()));
            }
            out.setKind(row.getKind().getDesc());
            out.setStatus(row.getStatus().getDesc());
            out.setDate(DateUtil.format(row.getDate(), DateFormatterEnum.YMD));
            if (row.getCreateTime() != null) out.setCreateTime(DateUtil.format(row.getCreateTime(), DateFormatterEnum.YMD_HMS));
            if (row.getUpdateTime() != null) out.setUpdateTime(DateUtil.format(row.getUpdateTime(), DateFormatterEnum.YMD_HMS));
            return out;
        }).toList();
        // 空值保留对应行的空单元格，避免后续批次数据前移。
        var columns = new ArrayList<DynamicColumn>();
        for (var column : PageWorkbook.reportColumns(schema)) {
            var code = column.field().code();
            var values = rows.stream().map(row -> PageWorkbook.reportText(column,
                    row.getExtensions() == null ? null : row.getExtensions().get(code))).map(Object.class::cast).toList();
            columns.add(new DynamicColumn(column.field().name() + " [" + code + "]", values));
        }
        return new Sheet(fixed, columns);
    }

    /** 按稳定主键限定订单 -> 校验可见范围 -> 返回当前版本。 */
    private IncomingEntity current(Long id, Integer version) {
        var row = super.getOne(scoped(Wrappers.lambdaQuery(IncomingEntity.class).eq(IncomingEntity::getId, id)));
        require(row != null);
        check(version == null || version.equals(row.getVersion()), "单据已变更，请刷新后核对");
        return row;
    }

    /** 仅没有上游的收货单允许维护本批的客户及工价，不以板号显示值判断。 */
    static boolean directReceipt(IncomingEntity row) {
        // 历史转单即使未填写板号也不得放开编辑。
        return row.getKind() == RECEIPT && row.getSourceId() == null && row.getBoardId() == null;
    }

    /** 读取原单 -> 按做板或直接收货分别补充关联进度 -> 按数量和金额分别投影。 */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public IncomingVO queryDetail(Long id) {
        var row = current(id, null);
        var detail = views(List.of(row)).getFirst();
        // 未授权查看来源的用户不能通过汇总值推断收货方式。
        boolean root = row.getKind() == BOARD || directReceipt(row)
                && fields.canView(RESOURCE, "sourceId") && fields.canView(RESOURCE, "boardId");
        if (root && fields.canView(RESOURCE, "kind") && fields.canView(RESOURCE, "status")) {
            var progress = super.baseMapper.progress(row, resolver.resolve(DataScopeTypeEnum.STOCK_INCOMING));
            // 所有计算结果同时受来源字段和各自汇总字段的查看权控制。
            if (fields.canView(RESOURCE, "quantity")) {
                detail.setTotalReceipt(progress.getTotalReceipt());
                detail.setTotalShipment(progress.getTotalShipment());
                detail.setTotalReturn(progress.getTotalReturn());
                detail.setStockBalance(progress.getStockBalance());
            }
            if (fields.canView(RESOURCE, "amount")) detail.setSettledFee(progress.getSettledFee());
        }
        return detail;
    }

    /** 复核操作仓库、客户及本厂工序。仅录入时取显示名，历史名称不随档案改名。 */
    private void verify(IncomingEntity doc, boolean capture) {
        // 同一仓的停用和月结必须等当前事务完成。
        var scope = warehouseScope(true);
        require(scope.kind() == ResolvedDataScope.Kind.ALL || scope.warehouseIds().contains(doc.getWarehouseId()));
        var warehouse = warehouses.selectOne(Wrappers.lambdaQuery(BasicWarehouseEntity.class)
                .select(BasicWarehouseEntity::getName).eq(BasicWarehouseEntity::getId, doc.getWarehouseId())
                .eq(BasicWarehouseEntity::getEnabled, true).isNotNull(BasicWarehouseEntity::getParentId)
                .in(BasicWarehouseEntity::getType, TYPES).last("FOR SHARE"));
        require(warehouse != null && reference("customer:archive:query", "customer"));
        var customer = customers.selectOne(Wrappers.lambdaQuery(CustomerArchiveEntity.class)
                .select(CustomerArchiveEntity::getName).eq(CustomerArchiveEntity::getId, doc.getCustomerId())
                .eq(CustomerArchiveEntity::getStatus, 1).last("FOR SHARE"));
        require(customer != null);
        if (capture) {
            doc.setCustomerName(customer.getName());
            doc.setWarehouseName(warehouse.getName());
            doc.setProcessName(null);
        }
        if (doc.getProcessId() != null) {
            require(reference("process:outsource:query", "processOutsource"));
            var process = processes.selectOne(Wrappers.lambdaQuery(ProcessOutsourceEntity.class)
                    .select(ProcessOutsourceEntity::getName).eq(ProcessOutsourceEntity::getId, doc.getProcessId())
                    .eq(ProcessOutsourceEntity::getStatus, ProcessEnums.EnableStatus.ENABLED.getValue()).last("FOR SHARE"));
            require(process != null);
            if (capture) doc.setProcessName(process.getName());
        }
    }

    /** 做板首建 -> 绑定本部门与创建人 -> 录入客户资料和工价。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String create(IncomingAddDTO input) {
        // 做板入口不生成收货批次。
        return createRoot(input, BOARD);
    }

    /** 无做板直接登记客供批次，复用客户、仓库及本厂工序复核，不占用做板计划量。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String createDirectReceipt(IncomingAddDTO.DirectReceipt input) {
        // 两项工序资料仅直收必填，不能借用普通做板的可选属性跳过授权。
        fields.requireEdit(RESOURCE + "Create", "processId");
        fields.requireEdit(RESOURCE + "Create", "processRemark");
        // 只创建草稿，审核、过账和保管流水仍走原单状态机。
        return createRoot(input, RECEIPT);
    }

    /** 客户提供的货物与本厂自有库存隔离，根单归属为当前操作人及其部门。 */
    private String createRoot(IncomingAddDTO input, IncomingKind kind) {
        // 类别由独立入口确定，去掉条码两端空白后与按板收货共用有效条码唯一约束。
        var doc = BeanUtil.copy(input, IncomingEntity.class);
        doc.setKind(kind);
        if (kind == RECEIPT) doc.setBarcode(doc.getBarcode().strip());
        // 根单及其后续单据使用相同的记录范围。
        doc.setOwnerId(RequestUtil.getRequestUserId());
        doc.setDepartmentId(RequestUtil.getRequestUser().getDepartmentId());
        require(doc.getDepartmentId() != null);
        // 只将有效、授权的客户、仓库和工序写入草稿，失败整笔回滚。
        verify(doc, true);
        // 首建按有序专用工序主键核验，未启用公司必填时兼容无关联的旧请求。
        var selected = incomingProcesses.select(input.getIncomingProcessIds(), List.of(), true);
        return insert(doc, input.getExtensions(), selected);
    }

    /** 生成唯一单号 -> 初始化数量与金额 -> 同时保存公司动态字段与审计。 */
    private String insert(IncomingEntity doc, Map<String, List<String>> extensions, List<IncomingProcessLink> selected) {
        // 新建时未产生下游占用。
        doc.setNumber(numbers.generateOrderNo(BizOrderTypeEnum.STOCK_INCOMING));
        doc.setStatus(DRAFT);
        doc.setVersion(0);
        doc.setReserved(ZERO);
        doc.setUsed(ZERO);
        doc.setReturnReserved(ZERO);
        doc.setReturned(ZERO);
        calculate(doc);
        // 新建根单校验公司专用工序必填。转单按原单传递，旧无关联记录仍可继续流转。
        doc.setIncomingProcessIds(IncomingProcesses.keys(selected));
        design.validateRequired(RESOURCE, doc, null);
        RequestUtil.verifyCurrentSession();
        try {
            // 直收和按板收货都以有效条码唯一索引作最终并发保护。
            check(super.save(doc), "保存来料单据失败");
        } catch (DuplicateKeyException failure) {
            // 继续向事务边界抛出，按板收货时同时回滚来源占用和版本。
            throw writeConflict(doc.getKind(), failure);
        }
        // 采用新生成的当前单主键落明细，任一失败连同上游预占一起回滚。
        incomingProcesses.store(doc.getId(), 0, selected);
        design.save(RESOURCE, doc.getId(), extensions, true);
        audit(doc, null, "新增");
        return doc.getId().toString();
    }

    /** 只翻译收货条码唯一索引冲突。单号、主键等冲突保留原异常，不向用户回显条码和库表信息。 */
    static RuntimeException writeConflict(IncomingKind kind, DuplicateKeyException failure) {
        // 匹配驱动错误末尾的完整索引名，避免条码内容恰好含有索引名而误判。
        String reason = failure.getMostSpecificCause().getMessage();
        if (kind == RECEIPT && reason != null && (reason.endsWith("for key 'stock_incoming.uk_incoming_receipt'")
                || reason.endsWith("for key 'uk_incoming_receipt'"))) {
            // 与主动校验失败一样抛出业务异常，由事务统一回滚。
            log.error("客供来料加工 - 收货条码重复");
            return new BusinessException(UserErrorCode.ALREADY_EXIST, "收货条码已被占用，请核对已有收货单或更换条码");
        }
        return failure;
    }

    /** 计算金额和剩余可转量 -> 负数退货入账 -> 同一批的退货和结算各有上限。 */
    static void calculate(IncomingEntity row) {
        var amount = row.getPrice().multiply(row.getQuantity());
        row.setAmount(row.getKind() == RETURN || row.getKind() == CREDIT ? amount.negate() : amount);
        var available = row.getQuantity().subtract(row.getReserved()).subtract(row.getUsed());
        check(available.signum() >= 0 && row.getReserved().signum() >= 0 && row.getUsed().signum() >= 0,
                "来源剩余量不足或原占用已变动");
        check(row.getReturnReserved().signum() >= 0 && row.getReturned().signum() >= 0
                && row.getReturnReserved().add(row.getReturned()).compareTo(row.getQuantity()) <= 0, "退货超出发货余量");
        row.setAvailable(available);
    }

    /** 判断允许的转单组合，退货待结只能生成负向抵减。 */
    static IncomingKind target(IncomingKind source, IncomingKind requested) {
        if (source == RETURN && requested == SETTLEMENT) return CREDIT;
        check(source == BOARD && requested == RECEIPT || source == RECEIPT && requested == SHIPMENT
                || source == SHIPMENT && (requested == RETURN || requested == SETTLEMENT), "来源单据类别与操作不符");
        return requested;
    }

    /** 原单及来源字段验权 -> 同版本占用 -> 复制业务信息生成独立草稿。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String transfer(IncomingAddDTO.Transfer input, IncomingKind requested) {
        // 和可退发货筛选共用来源字段门槛，保存时仍按当前身份独立复核。
        sourceFields(requested);
        // 来源编号和数量均由服务端读取，客户、仓库及工价不接受调用方改写。
        var source = current(input.getSourceId(), input.getSourceVersion());
        var kind = target(source.getKind(), requested);
        verify(source, false);
        var doc = new IncomingEntity();
        copySource(source, doc);
        doc.setKind(kind);
        doc.setQuantity(input.getQuantity());
        doc.setRemark(input.getRemark());
        doc.setDate(input.getDate());
        if (kind == RECEIPT) {
            fields.requireEdit(RESOURCE + "Create", "barcode");
            check(StringUtils.isNotBlank(input.getBarcode()), "请填写收货条码");
            doc.setBarcode(input.getBarcode().strip());
            doc.setColorCode(input.getColorCode());
            doc.setSizeCode(input.getSizeCode());
        } else {
            check(input.getBarcode() == null && input.getColorCode() == null && input.getSizeCode() == null,
                    "本操作只沿用收货批次的条码、色号和尺码");
        }
        // 占用一经成功便递增来源版本，重复提交旧版本无法生成第二笔。
        var inherited = incomingProcesses.inherit(source.getId());
        reserve(source, doc, doc.getQuantity(), ZERO);
        return insert(doc, input.getExtensions(), inherited);
    }

    /** 做板归属与来源业务字段逐项复制，不携带主键、状态、占用和原经办信息。 */
    private void copySource(IncomingEntity source, IncomingEntity doc) {
        doc.setSourceId(source.getId());
        doc.setSourceNumber(source.getNumber());
        doc.setBoardId(source.getKind() == BOARD ? source.getId() : source.getBoardId());
        doc.setBoardNumber(source.getKind() == BOARD ? source.getNumber() : source.getBoardNumber());
        // 同板子单始终继承原建档部门、原创建人和保管仓。
        doc.setDepartmentId(source.getDepartmentId());
        doc.setOwnerId(source.getOwnerId());
        doc.setCustomerId(source.getCustomerId());
        doc.setCustomerName(source.getCustomerName());
        doc.setWarehouseId(source.getWarehouseId());
        doc.setWarehouseName(source.getWarehouseName());
        doc.setProcessId(source.getProcessId());
        doc.setProcessName(source.getProcessName());
        doc.setCustomerItem(source.getCustomerItem());
        doc.setUnit(source.getUnit());
        doc.setContractNo(source.getContractNo());
        doc.setProcessRemark(source.getProcessRemark());
        doc.setPart(source.getPart());
        doc.setPrice(source.getPrice());
        doc.setBarcode(source.getBarcode());
        doc.setColorCode(source.getColorCode());
        doc.setSizeCode(source.getSizeCode());
    }

    /** 检查来源状态、日期和归属 -> 分开累计结算和退货 -> 原子更新已过账来源。 */
    private void reserve(IncomingEntity source, IncomingEntity doc, BigDecimal hold, BigDecimal used) {
        check(source.getStatus() == POSTED && !doc.getDate().isBefore(source.getDate()), "来源未过账或日期早于来源");
        require(source.getOwnerId().equals(doc.getOwnerId()) && source.getWarehouseId().equals(doc.getWarehouseId())
                && source.getCustomerId().equals(doc.getCustomerId()));
        if (hold.signum() == 0 && used.signum() == 0) return;
        // 退货占用和全额发货结算互不挤占，后续另建负向结算。
        var before = BeanUtil.copy(source, IncomingEntity.class);
        adjust(source, doc.getKind() == RETURN, hold, used);
        persist(source, before, "更新占用");
    }

    /** 数量增量由单据状态决定，超出批次数量立即停止。 */
    static void adjust(IncomingEntity source, boolean returns, BigDecimal hold, BigDecimal used) {
        if (returns) {
            source.setReturnReserved(source.getReturnReserved().add(hold));
            source.setReturned(source.getReturned().add(used));
        } else {
            source.setReserved(source.getReserved().add(hold));
            source.setUsed(source.getUsed().add(used));
        }
        calculate(source);
    }

    /** 事务中复核仓库，更新时校验范围、版本和原状态，可空字段按草稿显式清空。 */
    private void persist(IncomingEntity row, IncomingEntity before, String action) {
        RequestUtil.verifyCurrentSession();
        // 主键、原仓、状态均取自读到的原记录。仅落库差异字段，包含显式清空。
        var query = Wrappers.lambdaUpdate(IncomingEntity.class).eq(IncomingEntity::getId, before.getId())
                .eq(IncomingEntity::getWarehouseId, before.getWarehouseId())
                .eq(IncomingEntity::getStatus, before.getStatus());
        query.set(!Objects.equals(before.getStatus(), row.getStatus()), IncomingEntity::getStatus, row.getStatus());
        query.set(!Objects.equals(before.getCustomerId(), row.getCustomerId()), IncomingEntity::getCustomerId, row.getCustomerId());
        query.set(!Objects.equals(before.getCustomerName(), row.getCustomerName()), IncomingEntity::getCustomerName, row.getCustomerName());
        query.set(!Objects.equals(before.getWarehouseId(), row.getWarehouseId()), IncomingEntity::getWarehouseId, row.getWarehouseId());
        query.set(!Objects.equals(before.getWarehouseName(), row.getWarehouseName()), IncomingEntity::getWarehouseName, row.getWarehouseName());
        query.set(!Objects.equals(before.getProcessId(), row.getProcessId()), IncomingEntity::getProcessId, row.getProcessId());
        query.set(!Objects.equals(before.getProcessName(), row.getProcessName()), IncomingEntity::getProcessName, row.getProcessName());
        query.set(!Objects.equals(before.getDate(), row.getDate()), IncomingEntity::getDate, row.getDate());
        query.set(!Objects.equals(before.getCustomerItem(), row.getCustomerItem()), IncomingEntity::getCustomerItem, row.getCustomerItem());
        query.set(!Objects.equals(before.getUnit(), row.getUnit()), IncomingEntity::getUnit, row.getUnit());
        query.set(!Objects.equals(before.getContractNo(), row.getContractNo()), IncomingEntity::getContractNo, row.getContractNo());
        query.set(!Objects.equals(before.getProcessRemark(), row.getProcessRemark()), IncomingEntity::getProcessRemark, row.getProcessRemark());
        query.set(!Objects.equals(before.getPart(), row.getPart()), IncomingEntity::getPart, row.getPart());
        query.set(!Objects.equals(before.getColorCode(), row.getColorCode()), IncomingEntity::getColorCode, row.getColorCode());
        query.set(!Objects.equals(before.getSizeCode(), row.getSizeCode()), IncomingEntity::getSizeCode, row.getSizeCode());
        query.set(!Objects.equals(before.getBarcode(), row.getBarcode()), IncomingEntity::getBarcode, row.getBarcode());
        query.set(!Objects.equals(before.getQuantity(), row.getQuantity()), IncomingEntity::getQuantity, row.getQuantity());
        query.set(!Objects.equals(before.getPrice(), row.getPrice()), IncomingEntity::getPrice, row.getPrice());
        query.set(!Objects.equals(before.getAmount(), row.getAmount()), IncomingEntity::getAmount, row.getAmount());
        query.set(!Objects.equals(before.getReserved(), row.getReserved()), IncomingEntity::getReserved, row.getReserved());
        query.set(!Objects.equals(before.getUsed(), row.getUsed()), IncomingEntity::getUsed, row.getUsed());
        query.set(!Objects.equals(before.getAvailable(), row.getAvailable()), IncomingEntity::getAvailable, row.getAvailable());
        query.set(!Objects.equals(before.getReturnReserved(), row.getReturnReserved()), IncomingEntity::getReturnReserved, row.getReturnReserved());
        query.set(!Objects.equals(before.getReturned(), row.getReturned()), IncomingEntity::getReturned, row.getReturned());
        query.set(!Objects.equals(before.getRemark(), row.getRemark()), IncomingEntity::getRemark, row.getRemark());
        // 仅传递版本，审计字段和新版本由 MP 填充，防止误写创建人。
        var patch = new IncomingEntity();
        patch.setVersion(before.getVersion());
        try {
            // 先由数据库校验版本、范围和有效条码唯一性，成功后才能记录该次变更。
            check(super.update(patch, scopes.update(query, DataScopeTypeEnum.STOCK_INCOMING, IncomingEntity::getDepartmentId,
                    IncomingEntity::getOwnerId)), "单据或占用已变更，请刷新核对");
        } catch (DuplicateKeyException failure) {
            // 草稿改码冲突也须回滚本次调量和扩展字段。
            throw writeConflict(row.getKind(), failure);
        }
        row.setVersion(patch.getVersion());
        audit(row, before.getStatus(), action);
    }

    /** 仅草稿可编辑，校验转单来源锁定字段 -> 差量重占 -> 同事务保存动态字段和版本。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String updateDraft(IncomingUpdateDTO input) {
        view("kind", "status");
        var row = current(input.getId(), input.getVersion());
        check(row.getStatus() == DRAFT, "只能编辑草稿");
        verify(row, false);
        // 仅根单可换工序。显式提交时先还原原键，省略字段不得更新或清空历史值。
        boolean processEdit = fields.submitted(input, "incomingProcessIds");
        if (processEdit) {
            check(row.getKind() == BOARD || directReceipt(row) && fields.canView(RESOURCE, "sourceId")
                    && fields.canView(RESOURCE, "boardId"), "转单来源字段不可改写");
        }
        // 原单根键只从当前已授权记录读取。
        var previousLinks = processEdit ? incomingProcesses.original(row.getId()) : List.<IncomingProcessLink>of();
        if (processEdit) row.setIncomingProcessIds(IncomingProcesses.keys(previousLinks));
        var old = BeanUtil.copy(row, IncomingUpdateDTO.class);
        var changed = fields.merge(old, input);
        // 即使新旧列表相同也要对明确提交的工序复核原档权限及范围。
        var selected = processEdit ? incomingProcesses.select(changed.getIncomingProcessIds(), previousLinks, false)
                : List.<IncomingProcessLink>of();
        if (processEdit) changed.setIncomingProcessIds(IncomingProcesses.keys(selected));
        // 只按原键及选择顺序判变，其他字段保存不触碰关联。
        boolean replaceProcesses = processEdit && !Objects.equals(old.getIncomingProcessIds(), changed.getIncomingProcessIds());
        // 直收没有做板来源，初次录入的客户、工序、工价允许在草稿期按权限修正。
        boolean direct = directReceipt(row);
        if (direct) {
            // 禁止清空直收时要求的工艺信息。
            check(changed.getProcessId() != null && StringUtils.isNotBlank(changed.getProcessRemark()),
                    "直接收货须填写本厂外发工序和客户工艺说明");
        }
        // 与详情保持一致，来源不可见时仅按普通收货权限维护批次，不允许试写探测关联。
        if (row.getKind() != BOARD && !(direct && fields.canView(RESOURCE, "sourceId") && fields.canView(RESOURCE, "boardId"))) {
            for (var key : List.of("customerId", "warehouseId", "customerItem", "processId", "price", "processRemark",
                    "part", "contractNo", "unit")) check(!fields.submitted(input, key), "转单来源字段不可改写");
        }
        if (row.getKind() != RECEIPT) {
            for (var key : List.of("barcode", "colorCode", "sizeCode")) check(!fields.submitted(input, key), "条码和规格只能在收货时维护");
        } else {
            check(StringUtils.isNotBlank(changed.getBarcode()), "收货条码不可为空");
            changed.setBarcode(changed.getBarcode().strip());
        }
        RequestUtil.verifyCurrentSession();
        boolean extra = design.save(RESOURCE, row.getId(), input.getExtensions(), false);
        changed.setExtensions(null);
        if (old.equals(changed) && !extra) return row.getId().toString();
        // 已过账上游不允许重算价格，仅按本次草稿数量差异占用。
        var previous = BeanUtil.copy(row, IncomingEntity.class);
        applyChanges(changed, row);
        // 空数组是显式清空，按主单旧值和公司规则重新核验。
        if (processEdit) row.setIncomingProcessIds(changed.getIncomingProcessIds());
        design.validateRequired(RESOURCE, row, previous);
        // 直接收货和做板的来源档案均可重选，需再次检查新仓和工序的可用性。
        if (row.getKind() == BOARD || direct) verify(row, true);
        if (row.getSourceId() != null) {
            reserve(current(row.getSourceId(), null), row, row.getQuantity().subtract(previous.getQuantity()), ZERO);
        }
        calculate(row);
        persist(row, previous, "修改草稿");
        // 主单状态与原版本更新成功后才能替换本单明细，失败由当前事务完整回滚。
        if (replaceProcesses) incomingProcesses.store(row.getId(), previousLinks.size(), selected);
        return row.getId().toString();
    }

    /** 只复制通过授权合并的输入属性，保留不可编辑的关联、状态和审计。 */
    private void applyChanges(IncomingUpdateDTO changed, IncomingEntity row) {
        BeanUtil.copyProperties(changed, row);
    }

    /** 严格前置状态 -> 唯一目标状态，拒绝重复过账或重复冲销。 */
    static IncomingStatus next(IncomingStatus status, IncomingAction action) {
        var expected = switch (action) {
            case APPROVE, CANCEL -> DRAFT;
            case UNAPPROVE, POST -> APPROVED;
            case REVERSE -> POSTED;
        };
        check(status == expected, "原单状态已变更，请刷新后核对");
        return switch (action) {
            case APPROVE -> APPROVED;
            case UNAPPROVE -> DRAFT;
            case POST -> POSTED;
            case REVERSE -> REVERSED;
            case CANCEL -> CANCELLED;
        };
    }

    /** 原单权限、状态和期间复核 -> 限定下游 -> 更新原单和上游占用 -> 追加唯一记账事件。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String transition(IncomingUpdateDTO.Transition input, IncomingAction action) {
        view("status", "kind", "quantity", "warehouseId", "customerId");
        var row = current(input.id(), input.version());
        if (row.getKind() == SETTLEMENT || row.getKind() == CREDIT) view("amount", "price");
        var previous = BeanUtil.copy(row, IncomingEntity.class);
        var status = next(previous.getStatus(), action);
        verify(row, false);
        boolean posting = status == POSTED || status == REVERSED;
        if (posting) periods.requireMaterialOpen(row.getWarehouseId(), null, row.getDate());
        if (status == REVERSED) {
            // 全额退回的发货仍是收货的活动下游，不可仅看净量判定。
            var occupied = Wrappers.lambdaQuery(IncomingEntity.class).eq(IncomingEntity::getSourceId, row.getId())
                    .in(IncomingEntity::getStatus, DRAFT, APPROVED, POSTED);
            check(super.count(scoped(occupied)) == 0, "仍有未作废或未冲销的下游单据");
        }
        // CAS 先取得原单版本，任一上游冲突则连同本次变更一起回滚。
        row.setStatus(status);
        persist(row, previous, action.getDesc());
        if (row.getSourceId() != null) {
            var source = current(row.getSourceId(), null);
            var hold = status == POSTED || status == CANCELLED ? row.getQuantity().negate() : ZERO;
            var used = status == POSTED ? row.getQuantity() : status == REVERSED ? row.getQuantity().negate() : ZERO;
            reserve(source, row, hold, used);
            if (row.getKind() == RETURN && posting) {
                // 退货恢复保管量，冲销退货只能扣回尚未再次发货或预占的数量。
                var receipt = current(source.getSourceId(), null);
                check(receipt.getKind() == RECEIPT && receipt.getStatus() == POSTED, "原收货批次失效");
                var original = BeanUtil.copy(receipt, IncomingEntity.class);
                adjust(receipt, false, ZERO, used.negate());
                persist(receipt, original, "调整退回批次");
            }
        }
        if (posting) check(events.insert(event(row, status == REVERSED)) == 1, "客供流水登记失败");
        return row.getId().toString();
    }

    /** 以过账为正向冲销为反向，收退增、发货减，结算与退货抵减互为反向。 */
    static IncomingEventEntity event(IncomingEntity row, boolean reverse) {
        var movement = new IncomingEventEntity();
        movement.setDocumentId(row.getId());
        movement.setReversal(reverse);
        var stock = switch (row.getKind()) {
            case RECEIPT, RETURN -> row.getQuantity();
            case SHIPMENT -> row.getQuantity().negate();
            default -> ZERO;
        };
        movement.setStockDelta(reverse ? stock.negate() : stock);
        var fee = row.getKind() == SETTLEMENT || row.getKind() == CREDIT ? row.getAmount() : ZERO;
        movement.setFeeDelta(reverse ? fee.negate() : fee);
        return movement;
    }

    /** 记录状态和版本的变化，不含原单号、价格、人员、备注或公司字段；仅提交后投递。 */
    private void audit(IncomingEntity row, IncomingStatus before, String operation) {
        log.info("客供来料加工 - " + operation + ", id: {}", row.getId());
        var action = before == null ? DataChangeLogActionEnum.INSERT : DataChangeLogActionEnum.UPDATE;
        var changes = new ArrayList<AuditFieldChange>();
        if (row.getStatus() != before) {
            changes.add(AuditFieldChange.builder().field("status").label("状态")
                    .before(before == null ? null : before.getDesc()).after(row.getStatus().getDesc()).build());
        }
        changes.add(AuditFieldChange.builder().field("version").label("版本")
                .before(before == null ? null : Integer.toString(row.getVersion() - 1)).after(row.getVersion().toString()).build());
        var origin = RequestUtil.getOpenAccount() == null ? AuditChangeSourceTypeEnum.HUMAN : AuditChangeSourceTypeEnum.THIRD_PARTY;
        var title = operation + row.getKind().getDesc();
        var command = new DataChangeAuditEventCommand(context(), row.getId(), DataChangeLogBusinessTypeEnum.STOCK_INCOMING_VALUE,
                action.getValue(), origin.getValue(), null, title, null, null, null, null, title, changes);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            /** 事务提交成功后投递，回滚不进入成功日志。 */
            @Override
            public void afterCommit() {
                publisher.publish(command);
            }
        });
    }

    /** 请求上下文优先，内部动作按当前账户补充审计标识。 */
    private AuditContext context() {
        var context = AuditContextHolder.get();
        if (context != null) return context;
        var user = RequestUtil.getRequestUser();
        return AuditContext.builder().requestId(UUID.randomUUID().toString()).occurTime(DateUtil.now())
                .userId(user.getUserId()).userName(user.getUserName())
                .userType(user.getUserType() == null ? null : user.getUserType().getValue()).build();
    }
}
