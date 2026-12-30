package com.diluxue.diplus.boot.module.business.stock.packing.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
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
import com.diluxue.diplus.boot.module.business.basic.pallet.dao.PalletLineDao;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockUpdateDTO;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockLine;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockVO;
import com.diluxue.diplus.boot.module.business.stock.packing.dao.PackingBoxDao;
import com.diluxue.diplus.boot.module.business.stock.packing.dao.PackingDao;
import com.diluxue.diplus.boot.module.business.stock.packing.dao.PackingPieceDao;
import com.diluxue.diplus.boot.module.business.stock.packing.domain.dto.PackingAddDTO;
import com.diluxue.diplus.boot.module.business.stock.packing.domain.dto.PackingQueryDTO;
import com.diluxue.diplus.boot.module.business.stock.packing.domain.dto.PackingUpdateDTO;
import com.diluxue.diplus.boot.module.business.stock.packing.domain.dto.PackingUpdateDTO.Action;
import com.diluxue.diplus.boot.module.business.stock.packing.domain.entity.PackingBoxEntity;
import com.diluxue.diplus.boot.module.business.stock.packing.domain.entity.PackingEntity;
import com.diluxue.diplus.boot.module.business.stock.packing.domain.entity.PackingPieceEntity;
import com.diluxue.diplus.boot.module.business.stock.packing.domain.vo.PackingVO;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import com.diluxue.diplus.boot.module.business.stock.service.StockReferences;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import com.diluxue.diplus.boot.module.business.stock.transport.service.TransportService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 成品单件码、箱贴与稽查。所有写入按库存仓库、来源单据、计划顺序锁定，
 * 单件和箱贴必须从同一计划读取，过账与冲销只通过库存引擎。
 * @author DiPlus
 * @since 2026/12/29
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PackingService implements PageRecords.ReferenceSource {
    private final PackingDao plans;
    private final PackingBoxDao boxes;
    private final PackingPieceDao pieces;
    private final StockService stocks;
    private final StockReferences references;
    private final PalletLineDao pallets;
    private final ObjectProvider<TransportService> transport;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final PageDesignService design;
    private final BizNoUtil numbers;
    private final FieldAccess fields;
    private final AuditEventPublisher publisher;
    private final DataChangeLogDao logs;

    /** 动态列与原生字段共用的授权资源。 */
    private static final String RESOURCE = "stockPacking";
    /** 单个交互式作业的件数上限，避免生成无界的条码集合。 */
    private static final int MAX_PIECES = 5000;
    /** 装箱计划独立的部门和创建人范围。 */
    private static final DataScopeTypeEnum SCOPE = DataScopeTypeEnum.STOCK_PACKING;
    /** 每次分页核对的最大来源单数。 */
    private static final int BATCH = 100;
    /** 成品装箱与来源库存单据使用的业务状态。 */
    private enum Stage { DRAFT, HELD, POSTED, CANCELLED }
    /** 箱贴稽查状态，开箱必须使称重和稽查失效。 */
    private enum Seal { OPEN, SEALED, CHECKED }
    /** 装箱操作与审计用语，禁止把用户输入当作审计摘要。 */
    @RequiredArgsConstructor
    public enum Operation {
        query("查询"),
        add("生成装箱计划及单件码"),
        update("修改唛头及扩展"),
        suspend("挂起装箱"),
        resume("恢复装箱"),
        stop("停用单件码"),
        start("启用单件码"),
        scan("扫码装箱"),
        unpack("拆件"),
        regroup("拆箱重组"),
        seal("称重封箱"),
        open("开箱"),
        inspect("稽查复核"),
        combine("跨计划合箱过账"),
        uncombine("解除合箱并冲销"),
        post("扫码入库或发货过账"),
        reverse("冲销过账"),
        cancel("撤销计划"),
        print("打印箱单及条码");
        /** 仅用于审计的受信动作名。 */
        private final String title;
    }

    /** 核验业务前提 -> 失败时不输出任何条码、来源或唛头。 */
    private static void check(boolean valid, String reason) {
        if (!valid) {
            log.error("成品装箱 - 校验失败, 原因: {}", reason);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, reason);
        }
    }

    /** 查验来源或字段范围 -> 失败时返回一致的无权提示。 */
    private static void require(boolean valid) {
        if (!valid) {
            log.error("成品装箱 - 权限不足, 操作人: {}", RequestUtil.getRequestUserId());
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对装箱、来源、仓库和字段权限");
        }
    }

    /** 核验当前操作身份 -> 分别检查查询和专用操作。 */
    private void permit(Operation op) {
        // 管理员与代办账号沿用当前权限对象。
        var user = RequestUtil.getRequestUser();
        var permissions = RequestUtil.getUserPermission();
        require(user != null && (Boolean.TRUE.equals(user.getAdministratorFlag()) || permissions != null
                && permissions.getPermissionList() != null && permissions.getPermissionList().contains("stock:packing:query")
                && permissions.getPermissionList().contains("stock:packing:" + op.name())));
    }

    /** 对所有输入或计算所需的字段复核可见权。 */
    private void visible(String... keys) {
        for (String key : keys) require(fields.canView(RESOURCE, key));
    }

    /** 先校验来源页面与字段 -> 再锁定原单据和可操作仓库。 */
    private StockDocument source(StockKind kind, Long id, boolean lock) {
        // 只有整单来源可见时才允许生成、扫描和打印。
        var values = stocks.packingSources(kind, List.of(id), lock);
        require(values.size() == 1);
        // 等待仓库和来源单锁时可能被撤权，写入任何箱贴、件码或计划前重新核验会话代次。
        if (lock) RequestUtil.verifyCurrentSession();
        return values.getFirst();
    }

    /** 二次读取时仍按本人原始操作范围查询，禁止通过关联人员扩展写入范围。 */
    private PackingEntity read(Long id, boolean display) {
        // 不允许通过内部键读取其他建档部门的计划。
        var query = Wrappers.lambdaQuery(PackingEntity.class).eq(PackingEntity::getId, id);
        var plan = plans.selectOne(display ? scopes.read(query, SCOPE, PackingEntity::getDepartmentId, PackingEntity::getCreateBy)
                : scopes.query(query, SCOPE, PackingEntity::getDepartmentId));
        require(plan != null);
        return plan;
    }

    /** 在库存写入的原有锁内检查计划 -> 非装箱入口不得绕过扫码过账和反向校验。 */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public boolean guardStock(Long documentId, String action) {
        // 审核不改变计划，冲销与过账必须先在本次事务中完成反向状态更新。
        if ("approve".equals(action)) return false;
        var plan = plans.selectOne(Wrappers.lambdaQuery(PackingEntity.class).select(PackingEntity::getStatus)
                .eq(PackingEntity::getActiveSource, documentId));
        if (plan == null) return false;
        check(("post".equals(action) && Stage.POSTED.name().equals(plan.status))
                || ("reverse".equals(action) && Stage.DRAFT.name().equals(plan.status)),
                "请先在成品装箱与稽查中扫码过账、冲销或撤销计划");
        return true;
    }

    /**
     * 登记成品装箱计划 -> 只允许计划主键，箱贴、件码和库存来源键不得混入。
     * @return 本服务负责的只读展示来源
     */
    @Override
    public Set<PageModule> referenceModules() {
        // 计划与库存单据分别维护自己的动态值。
        return Set.of(PageModule.stockPacking);
    }

    /**
     * 复核装箱查询权 -> 空键仅校验权限，非空按计划主键及只读人员范围批量查询 ->
     * 逐类复核库存来源 -> 仅返回可见计划主键。
     * @param module 目标装箱资源
     * @param ids 当前页引用的装箱计划主键
     * @return 装箱与来源单据均可查看的计划主键子集
     * @throws BusinessException 模块不符或未授权查询时拒绝
     */
    @Override
    public List<Long> referenceIds(PageModule module, List<Long> ids) {
        // 与原详情使用相同查询动作及只读范围，不获取库存、箱贴或件码写锁。
        require(module == PageModule.stockPacking);
        permit(Operation.query);
        if (ids.isEmpty()) return List.of();
        // 来源类型、来源单据和计划主键均取自实际计划记录。
        var query = Wrappers.lambdaQuery(PackingEntity.class)
                .select(PackingEntity::getId, PackingEntity::getKind, PackingEntity::getDocumentId)
                .in(PackingEntity::getId, ids).orderByDesc(PackingEntity::getCreateTime, PackingEntity::getId);
        // 已撤销记录仍按原列表检查历史来源，不以有效占用键代替计划身份。
        var group = plans.selectList(scopes.read(query, SCOPE, PackingEntity::getDepartmentId, PackingEntity::getCreateBy));
        // 只回传计划主键，原库存单据不外露。
        return visiblePlans(group).stream().map(PackingEntity::getId).toList();
    }

    /**
     * 按计划真实库存类型归组 -> 无此类型时跳过，否则一次核对该类全部来源 ->
     * 仅保留同类型同来源且整单可见的计划，维持原查询顺序。
     * @param group 已通过装箱范围检查的本批主单
     * @return 已复核库存仓库、来源及规格权限的计划
     */
    private List<PackingEntity> visiblePlans(List<PackingEntity> group) {
        // 未登记的库存类型不能通过其他来源的同号记录获得展示权。
        var grouped = group.stream().collect(Collectors.groupingBy(PackingEntity::getKind));
        // 通过权限的身份必须是计划键，禁止在不同类型之间共享来源单据集合。
        var allowed = new HashSet<Long>();
        for (var kind : StockKind.values()) {
            // 每个实际类型最多读取一批库存来源，无此类计划时不查来源表。
            var plansByKind = grouped.get(kind.name());
            if (plansByKind == null) continue;
            // 同一已撤销来源可能生成多张历史计划，来源只需校验一次。
            var documentIds = plansByKind.stream().map(PackingEntity::getDocumentId).distinct().toList();
            // 复用库存来源对操作权、必要列、仓库和行级授权的整单校验。
            var readable = stocks.packingSources(kind, documentIds, false).stream()
                    .map(StockDocument::getId).collect(Collectors.toSet());
            // 仅向当前来源类型对应的计划授予读取权。
            plansByKind.stream().filter(plan -> readable.contains(plan.documentId)).map(PackingEntity::getId).forEach(allowed::add);
        }
        // 导出、列表和引用均不改变计划原始顺序。
        return group.stream().filter(plan -> allowed.contains(plan.id)).toList();
    }

    /** 复核列表权限 -> 逐批求装箱与库存范围的交集 -> 仅为当前页加载扩展。 */
    public PageResult<PackingVO> queryPage(PackingQueryDTO input) {
        return page(input, true);
    }

    /** 以独立来源批量复核仓库和关联记录，在分页总数之前去掉任何失权计划。 */
    private PageResult<PackingVO> page(PackingQueryDTO input, boolean display) {
        permit(Operation.query);
        check(input.getPageNum() > 0 && input.getPageSize() > 0, "页码与条数必须为正数");
        // 主字段与动态筛选分别复核，禁止过滤无权属性。
        var query = Wrappers.lambdaQuery(PackingEntity.class);
        if (input.getNumber() != null && !input.getNumber().isBlank()) {
            visible("number");
            query.like(PackingEntity::getNumber, input.getNumber());
        }
        if (input.getDocumentNumber() != null && !input.getDocumentNumber().isBlank()) {
            visible("documentNumber");
            query.like(PackingEntity::getDocumentNumber, input.getDocumentNumber());
        }
        if (input.getBundleCode() != null && !input.getBundleCode().isBlank()) {
            visible("bundleCode");
            query.eq(PackingEntity::getBundleCode, input.getBundleCode());
        }
        if (input.getStatus() != null && !input.getStatus().isBlank()) {
            visible("status");
            query.eq(PackingEntity::getStatus, input.getStatus());
        }
        design.restrict(query, RESOURCE, input.getExtraFilter());
        // 表头过滤只接受已登记列，状态按页面中文处理。
        PageUtil.applyHeaders(input, query, Map.of("number", PackingEntity::getNumber,
                "bundleCode", PackingEntity::getBundleCode,
                "documentNumber", PackingEntity::getDocumentNumber, "capacity", PackingEntity::getCapacity,
                "quantity", PackingEntity::getQuantity, "createTime", PackingEntity::getCreateTime),
                Map.of("status", "CASE status WHEN 'DRAFT' THEN '装箱中' WHEN 'HELD' THEN '已挂起' "
                        + "WHEN 'POSTED' THEN '已过账' WHEN 'CANCELLED' THEN '已撤销' END"));
        // 主表按创建时间稳定分页。每批只查询命中计划引用的库存来源。
        query.orderByDesc(PackingEntity::getCreateTime, PackingEntity::getId);
        var scoped = display ? scopes.read(query, SCOPE, PackingEntity::getDepartmentId, PackingEntity::getCreateBy)
                : scopes.query(query, SCOPE, PackingEntity::getDepartmentId);
        long total = 0;
        long offset = (input.getPageNum() - 1) * input.getPageSize();
        var rows = new ArrayList<PackingVO>();
        for (int cursor = 1; ; cursor++) {
            // 按来源种类分组，避免单据逐个读取。
            var group = plans.selectPage(new Page<>(cursor, BATCH, false), scoped).getRecords();
            // 未通过来源校验的行不参与计数和返回。
            for (var item : visiblePlans(group)) {
                if (total++ >= offset && rows.size() < input.getPageSize()) rows.add(header(item));
            }
            if (group.size() < BATCH) break;
        }
        // 只加载有权页内记录的动态值。
        design.fill(RESOURCE, rows);
        var result = new PageResult<PackingVO>();
        result.setPageSize(input.getPageSize());
        result.setPageNum(input.getPageNum());
        result.setTotal(total);
        result.setPages((total + input.getPageSize() - 1) / input.getPageSize());
        result.setList(rows);
        result.setEmptyFlag(rows.isEmpty());
        return result;
    }

    /**
     * 仅允许管理端带出已授权的引用键 -> 其他通道及无入口上下文的任务沿用原返回内容。
     * @return 当前请求是否允许附带引用键
     */
    private static boolean adminReferences() {
        return RequestUtil.getInterfaceEntry() == ApiEntryEnum.ADMIN && RequestUtil.getOpenAccount() == null;
    }

    /** 复制仅展示的字段 -> 在下游业务服务直接读 VO 时也保护字段。 */
    private PackingVO header(PackingEntity item) {
        var value = new PackingVO();
        value.id = item.id;
        value.version = item.version;
        if (fields.canView(RESOURCE, "number")) value.number = item.getNumber();
        if (fields.canView(RESOURCE, "status")) value.status = item.getStatus();
        if (fields.canView(RESOURCE, "kind")) value.kind = item.getKind();
        if (fields.canView(RESOURCE, "documentNumber")) value.documentNumber = item.getDocumentNumber();
        // 仅来源类型与库存单号均可见时才允许定位，不能只凭数字猜测库存单种类。
        if (adminReferences() && value.kind != null && value.documentNumber != null && !value.documentNumber.isBlank()) {
            value.documentId = item.getDocumentId();
        }
        if (fields.canView(RESOURCE, "capacity")) value.capacity = item.getCapacity();
        if (fields.canView(RESOURCE, "quantity")) value.quantity = item.getQuantity();
        if (fields.canView(RESOURCE, "mark")) value.mark = item.getMark();
        if (fields.canView(RESOURCE, "bundleCode")) value.bundleCode = item.getBundleCode();
        if (fields.canView(RESOURCE, "createTime")) value.createTime = item.getCreateTime();
        return value;
    }

    /** 已复核计划范围 -> 只查本计划箱贴。 */
    private List<PackingBoxEntity> cartons(Long id) {
        return boxes.selectList(Wrappers.lambdaQuery(PackingBoxEntity.class)
                .eq(PackingBoxEntity::getPlanId, id).orderByAsc(PackingBoxEntity::getId));
    }

    /** 已复核计划范围 -> 按箱或整单读取所属单件。 */
    private List<PackingPieceEntity> contents(Long id, Long boxId) {
        return pieces.selectList(Wrappers.lambdaQuery(PackingPieceEntity.class)
                .eq(PackingPieceEntity::getPlanId, id).eq(boxId != null, PackingPieceEntity::getBoxId, boxId)
                .orderByAsc(PackingPieceEntity::getId));
    }

    /** 查询原单权限 -> 加载可见箱贴及件码 -> 填充公司动态列。 */
    public PackingVO detail(Long id) {
        permit(Operation.query);
        var plan = read(id, true);
        var kind = StockKind.valueOf(plan.kind);
        var doc = source(kind, plan.documentId, false);
        var value = header(plan);
        design.fill(RESOURCE, List.of(value));
        if (!fields.canView(RESOURCE, "boxes")) return value;
        // 明细严格按真实库存行关联，仍不提供报工、批次、库存行号等内部键。
        var lines = doc.lines.stream().collect(Collectors.toMap(StockLine::getId, row -> row));
        // 复用库存整单核验已预载的规格及款号标签，不按单件重复取数。
        boolean showPieces = fields.canView(RESOURCE, "pieces") && fields.canView(RESOURCE, "quantity");
        boolean showSku = showPieces && fields.canView(RESOURCE, "sku");
        boolean includeReferences = showSku && adminReferences();
        var skuNames = new HashMap<Long, String>();
        var referenceLines = new HashSet<Long>();
        if (showSku) {
            // 一行成品可能生成多箱多件，同一款号或规格在本次投影中只读取一次。
            doc.lines.stream().map(StockLine::getSkuId).filter(Objects::nonNull).distinct()
                    .forEach(key -> skuNames.put(key, references.label(kind, "skuId", key)));
            if (includeReferences) {
                // 只取原库存单中已通过批量档案校验的行，配码换款或失权时两种引用均不可用。
                doc.lines.stream().filter(line -> Objects.equals(line.documentId, plan.documentId))
                        .filter(line -> references.packingItemVisible(kind, line.skuId, line.styleId))
                        .map(StockLine::getId).forEach(referenceLines::add);
            }
        }
        var byBox = contents(id, null).stream().collect(Collectors.groupingBy(PackingPieceEntity::getBoxId));
        value.boxes = new ArrayList<>();
        for (var box : cartons(id)) {
            var row = new PackingVO.Box();
            BeanUtils.copyProperties(box, row, "planId");
            var entries = byBox.getOrDefault(box.id, List.of());
            row.quantity = entries.size();
            if (showPieces) {
                row.pieces = new ArrayList<>();
                for (var piece : entries) {
                    var unit = new PackingVO.Piece();
                    BeanUtils.copyProperties(piece, unit);
                    var line = lines.get(piece.lineId);
                    if (line != null && showSku) {
                        unit.sku = skuNames.get(line.skuId);
                        // 单件只取本张库存单已核过的原行，不按规格文字匹配款号或推断配码。
                        if (unit.sku != null && !unit.sku.isBlank() && referenceLines.contains(line.id)) {
                            unit.skuId = line.skuId;
                            unit.itemId = line.styleId;
                        }
                    }
                    row.pieces.add(unit);
                }
            }
            value.boxes.add(row);
        }
        design.fillRows(RESOURCE, id, "boxes", value.boxes, PackingVO.Box::getId);
        return value;
    }

    /** 仓库和来源复核 -> 按原操作范围校验写入 -> 提供当前版本的授权工作簿。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public PackingVO workbook(Long id, boolean writing) {
        visible("boxes");
        if (writing) {
            permit(Operation.update);
            visible("status");
            fields.requireEdit(RESOURCE, "boxes");
            var plan = read(id, false);
            var current = lock(id, plan.version);
            check(Stage.DRAFT.name().equals(current.status), "只有装箱中的计划可导入动态列");
        }
        return detail(id);
    }

    /** 从当前已过账及已授权的计划选择可装运来源。 */
    public List<PackingVO> transportSources(String keyword) {
        visible("number", "status", "quantity");
        var input = new PackingQueryDTO();
        input.setNumber(keyword);
        input.setStatus(Stage.POSTED.name());
        input.setPageNum(1L);
        input.setPageSize(50L);
        return page(input, false).getList();
    }

    /** 预装柜锁定库存来源后重读计划 -> 只接受已扫码过账的装箱量。 */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public PackingVO loadForTransport(Long id) {
        var plan = transportPlan(id);
        check(Stage.POSTED.name().equals(plan.status), "请选择已扫码过账的装箱计划");
        return header(plan);
    }

    /** 仅供已作废柜单按原键回查计划号，冲销后不能作为新柜单的装运来源。 */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public String transportHistoryLabel(Long id) {
        require(id != null && id > 0);
        return transportPlan(id).number;
    }

    /** 历史标签与有效计划均需通过同一操作范围、原库存单和仓库权限。 */
    private PackingEntity transportPlan(Long id) {
        permit(Operation.query);
        visible("number", "status", "quantity");
        var plan = read(id, false);
        source(StockKind.valueOf(plan.kind), plan.documentId, true);
        return read(id, false);
    }

    /** 校验同仓与来源权限 -> 绑定托盘前锁定来源 -> 仅返回已封箱的箱贴。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public PackingVO.Box loadForPallet(String boxCode, Long warehouseId, boolean lock) {
        permit(Operation.query);
        visible("status", "boxes", "boxStatus", "boxCode", "quantity");
        // 箱码只用于定位，经装箱、库存和仓库三层校验后方可投影。
        var box = boxes.selectOne(Wrappers.lambdaQuery(PackingBoxEntity.class).eq(PackingBoxEntity::getBoxCode, boxCode));
        require(box != null);
        var plan = read(box.planId, false);
        var doc = source(StockKind.valueOf(plan.kind), plan.documentId, lock);
        require(Objects.equals(warehouseId, doc.warehouseId));
        if (lock) {
            // 取锁等待期间可能重新开箱。
            plan = read(plan.id, false);
            box = boxes.selectById(box.id);
        }
        // 取锁重读后复核箱贴身份，不把已更换装箱计划的箱贴映射到原计划。
        require(box != null && Objects.equals(box.planId, plan.id) && Objects.equals(box.boxCode, boxCode));
        check(Stage.DRAFT.name().equals(plan.status) && !Seal.OPEN.name().equals(box.boxStatus),
                "托盘仅允许绑定未过账的已封箱箱贴");
        var value = new PackingVO.Box();
        value.id = box.id;
        // 计划键仅传递给托盘服务，原装箱接口和审计中不输出此内部键。
        value.planId = plan.id;
        value.boxCode = box.boxCode;
        value.boxStatus = box.boxStatus;
        value.quantity = contents(plan.id, box.id).size();
        return value;
    }

    /** 复核打印权限 -> 复用授权详情 -> 撤销计划不再出标签。 */
    public PackingVO labels(Long id) {
        permit(Operation.print);
        visible("status", "boxes", "boxCode", "pieces", "pieceCode", "quantity", "stopped");
        var plan = detail(id);
        check(!Stage.CANCELLED.name().equals(plan.status), "已撤销计划不能打印");
        return plan;
    }

    /** 按原单与来源权限查看审计 -> 只投影最近的时间和动作。 */
    public List<StockVO.History> history(Long id) {
        permit(Operation.query);
        visible("status");
        var plan = read(id, true);
        source(StockKind.valueOf(plan.kind), plan.documentId, false);
        var query = new DataChangeLogQueryDTO();
        query.setBusinessType(DataChangeLogBusinessTypeEnum.STOCK_PACKING_VALUE);
        query.setTargetDataId(id);
        return logs.queryByTarget(new Page<>(1, BATCH, false), query).stream()
                .map(row -> new StockVO.History(row.getOccurTime(), row.getOperation())).toList();
    }

    /** 固化事件身份及版本 -> 仅在整单提交成功后写入系统变更审计。 */
    private void record(PackingEntity plan, Operation operation) {
        // 只发布版本与动作，避免日志泄露单件码、箱贴、唛头及来源信息。
        var action = operation == Operation.add ? DataChangeLogActionEnum.INSERT : DataChangeLogActionEnum.UPDATE;
        var source = RequestUtil.getOpenAccount() == null ? AuditChangeSourceTypeEnum.HUMAN : AuditChangeSourceTypeEnum.THIRD_PARTY;
        var change = AuditFieldChange.builder().field("version").label("装箱版本")
                .before(operation == Operation.add ? null : Integer.toString(plan.version - 1)).after(plan.version.toString()).build();
        var event = new DataChangeAuditEventCommand(AuditContextHolder.get(), plan.id,
                DataChangeLogBusinessTypeEnum.STOCK_PACKING_VALUE, action.getValue(), source.getValue(), null,
                operation.title, null, null, null, null, operation.title, List.of(change));
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            /** 业务成功 -> 发布脱敏审计。 */
            @Override
            public void afterCommit() {
                publisher.publish(event);
            }
        });
        log.info("成品装箱 - {}, 计划: {}", operation.title, plan.id);
    }

    /** 复核库存行 -> 仅分配正整数单件数量，防止隐性截断或溢出。 */
    static int count(BigDecimal amount) {
        check(amount != null && amount.signum() > 0 && amount.stripTrailingZeros().scale() <= 0
                && amount.compareTo(BigDecimal.valueOf(MAX_PIECES)) <= 0, "每行必须是 1 至 5000 件的成品");
        return amount.intValueExact();
    }

    /** 查询已有计划 -> 复核原单 -> 按规格生成箱贴与单件码 -> 一次性落库。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String create(PackingAddDTO input) {
        permit(Operation.add);
        visible("kind", "documentNumber", "capacity", "status", "quantity");
        for (String key : List.of("kind", "documentNumber", "capacity")) fields.requireEdit(RESOURCE + "Create", key);
        if (input.mark() != null) {
            visible("mark");
            fields.requireEdit(RESOURCE + "Create", "mark");
        }
        // 建档部门由执行人决定，来源与目标主体不能相互替代。
        var department = RequestUtil.getRequestUser().getDepartmentId();
        var scope = resolver.resolve(SCOPE);
        require(department != null && switch (scope.kind()) {
            case ALL, SELF_OR_DEPARTMENTS -> true;
            case SELF -> scope.departmentId() == null || Objects.equals(department, scope.departmentId());
            case DEPARTMENTS -> scope.departmentIds().contains(department);
            default -> false;
        });
        // 仓库和单头锁阻止重复生成及来源修改，唯一键处理并发冲突。
        var doc = source(input.kind(), input.documentId(), true);
        check(List.of("DRAFT", "APPROVED").contains(doc.status) && Objects.equals(doc.version, input.documentVersion()),
                "请重新选择当前版本的草稿或已审核单据");
        guardStock(doc.id, "create");
        var plan = new PackingEntity();
        plan.departmentId = department;
        plan.documentId = doc.id;
        plan.documentNumber = doc.number;
        plan.kind = doc.kind;
        plan.capacity = input.capacity();
        plan.quantity = doc.lines.stream().mapToInt(line -> count(line.quantity)).sum();
        check(plan.quantity > 0 && plan.quantity <= MAX_PIECES, "单次装箱最多 5000 件");
        plan.mark = input.mark();
        plan.status = Stage.DRAFT.name();
        plan.version = 0;
        plan.number = numbers.generateOrderNo(BizOrderTypeEnum.STOCK_PACKING);
        design.validateRequired(RESOURCE, plan, null);
        check(plans.insert(plan) == 1, "装箱计划保存失败");
        // 每个来源行独立分箱，余数生成尾箱。分配顺序与库存行录入顺序一致。
        int boxCount = doc.lines.stream().mapToInt(line -> (count(line.quantity) + plan.capacity - 1) / plan.capacity).sum();
        var boxCodes = numbers.generateOrderNos(BizOrderTypeEnum.STOCK_CARTON, boxCount).iterator();
        // 原销售行已经预发的件码优先，未预发行继续按统一编号生成。
        var reserved = stocks.packingCodes(doc, doc.lines, true);
        int missing = plan.quantity - reserved.values().stream().mapToInt(List::size).sum();
        var generated = missing == 0 ? Collections.<String>emptyIterator()
                : numbers.generateOrderNos(BizOrderTypeEnum.STOCK_PIECE, missing).iterator();
        var rows = new ArrayList<PackingBoxEntity>();
        var units = new ArrayList<PackingPieceEntity>();
        for (var line : doc.lines) {
            // 单箱归属由数据库主键确定，禁止按画面行号调整归属。
            int left = count(line.quantity);
            var unitCodes = reserved.containsKey(line.id) ? reserved.get(line.id).iterator() : generated;
            while (left > 0) {
                var box = newBox(plan.id, boxCodes.next());
                // 按每箱稳定键独立写入同一批发箱时的默认扩展值。
                box.rowExtensions = input.boxDefaults();
                rows.add(box);
                int batch = Math.min(left, plan.capacity);
                for (int i = 0; i < batch; i++) {
                    var piece = new PackingPieceEntity();
                    piece.boxId = box.id;
                    piece.lineId = line.id;
                    piece.planId = plan.id;
                    piece.pieceCode = unitCodes.next();
                    piece.packed = false;
                    piece.stopped = false;
                    piece.version = 0;
                    units.add(piece);
                }
                left -= batch;
            }
        }
        // 批量写件码及主从扩展，任一失败整单回滚。
        pieces.insert(units);
        design.save(RESOURCE, plan.id, input.extensions(), true);
        design.saveRows(RESOURCE, plan.id, "boxes", rows, Collections.nCopies(rows.size(), null),
                rows.stream().map(PackingBoxEntity::getId).toList(), true);
        record(plan, Operation.add);
        return plan.id.toString();
    }

    /** 分配空箱 -> 插入后取得稳定的单件归属键。 */
    private PackingBoxEntity newBox(Long planId, String code) {
        var box = new PackingBoxEntity();
        box.planId = planId;
        box.boxCode = code;
        box.boxStatus = Seal.OPEN.name();
        box.openCount = 0;
        box.version = 0;
        check(boxes.insert(box) == 1, "生成箱贴失败");
        return box;
    }

    /** 读取原始范围 -> 锁定库存来源 -> 复核计划版本，禁止操作等待前的旧数据。 */
    private PackingEntity lock(Long id, Integer version) {
        visible("status");
        var before = read(id, false);
        source(StockKind.valueOf(before.kind), before.documentId, true);
        var plan = read(id, false);
        check(Objects.equals(plan.version, version), "装箱计划已变化，请刷新后重新核对");
        return plan;
    }

    /** 以旧状态、原操作范围和乐观锁同步持久化 -> 记录本次操作。 */
    private void persist(PackingEntity plan, String previous, Operation operation) {
        // 拆组、动态列和托盘校验也可能等待行锁，若期间失权则连同明细写入一起回滚。
        RequestUtil.verifyCurrentSession();
        var change = new PackingEntity();
        change.status = plan.status;
        change.mark = plan.mark;
        change.version = plan.version;
        var condition = Wrappers.lambdaUpdate(PackingEntity.class).eq(PackingEntity::getId, plan.id)
                .eq(PackingEntity::getStatus, previous);
        // 只有合箱事务可建立或清除外箱关系，原表单和单计划过账均不得修改。
        if (operation == Operation.combine || operation == Operation.uncombine) {
            condition.set(PackingEntity::getBundleCode, plan.bundleCode);
        }
        check(plans.update(change, scopes.update(condition, SCOPE, PackingEntity::getDepartmentId)) == 1,
                "计划已变化，请刷新");
        plan.version = change.version;
        record(plan, operation);
    }

    /** 只更新明确提交的唛头及本单箱贴动态列 -> 重新校验主从字段 -> 同事务保存。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String update(PackingUpdateDTO input) {
        permit(Operation.update);
        var plan = lock(input.id(), input.version());
        check(Stage.DRAFT.name().equals(plan.status), "只有装箱中的计划允许修改");
        var before = new PackingEntity();
        BeanUtils.copyProperties(plan, before);
        if (input.mark() != null) {
            visible("mark");
            fields.requireEdit(RESOURCE, "mark");
            plan.mark = input.mark();
        }
        design.validateRequired(RESOURCE, plan, before);
        design.save(RESOURCE, plan.id, input.extensions(), false);
        if (input.boxes() != null) {
            // 不信任前端下发的行键，拒绝跨单和重复行。
            visible("boxes");
            fields.requireEdit(RESOURCE, "boxes");
            var rows = cartons(plan.id);
            var byId = rows.stream().collect(Collectors.toMap(PackingBoxEntity::getId, value -> value));
            var unique = new HashSet<Long>();
            for (var row : input.boxes()) {
                require(byId.containsKey(row.id()) && unique.add(row.id()));
                byId.get(row.id()).rowExtensions = row.rowExtensions();
            }
            var keys = rows.stream().map(PackingBoxEntity::getId).toList();
            design.saveRows(RESOURCE, plan.id, "boxes", rows, keys, keys, false);
        }
        persist(plan, plan.status, Operation.update);
        return plan.id.toString();
    }

    /** 按已经授权的源单键批量复核查询范围 -> 仅返回存在可见计划的未装件数。 */
    public Map<Long, Integer> remaining(StockKind kind, Collection<Long> sourceIds) {
        permit(Operation.query);
        visible("quantity", "status", "boxes", "pieces", "packed");
        var ids = stocks.packingSources(kind, sourceIds, false).stream().map(StockDocument::getId).toList();
        if (ids.isEmpty()) return Map.of();
        var query = Wrappers.lambdaQuery(PackingEntity.class).select(PackingEntity::getId, PackingEntity::getDocumentId)
                .in(PackingEntity::getActiveSource, ids).eq(PackingEntity::getKind, kind.name());
        var allowed = plans.selectList(scopes.query(query, SCOPE, PackingEntity::getDepartmentId));
        if (allowed.isEmpty()) return Map.of();
        var pending = pieces.selectList(Wrappers.lambdaQuery(PackingPieceEntity.class).select(PackingPieceEntity::getPlanId)
                .in(PackingPieceEntity::getPlanId, allowed.stream().map(PackingEntity::getId).toList())
                .eq(PackingPieceEntity::getPacked, false)).stream()
                .collect(Collectors.groupingBy(PackingPieceEntity::getPlanId, Collectors.summingInt(row -> 1)));
        return allowed.stream().collect(Collectors.toMap(PackingEntity::getDocumentId, plan -> pending.getOrDefault(plan.id, 0)));
    }

    /** 比较整箱或整单条码 -> 拒绝重扫、漏扫及跨单替换。 */
    static void exact(List<String> actual, List<String> expected) {
        check(actual != null && !expected.isEmpty() && actual.size() == expected.size()
                && new HashSet<>(actual).size() == actual.size() && new HashSet<>(actual).containsAll(expected),
                "扫码结果与计划不一致，请核对重复、遗漏和错箱");
    }

    /**
     * 已锁定来源 -> 仅对实际过账或冲销复核库存目标操作，管理端仍由原单服务核验人员权限。
     * @param kind 已按原单范围和仓库校验的库存类别
     * @param operation 当前装箱动作
     * @throws BusinessException 开放应用缺少该来源的对应操作授权时阻止计划更新
     */
    static void verifyStockRoute(StockKind kind, Operation operation) {
        // 实际库存操作是 POST，不能沿用装箱入口的 PUT 或从请求拼接下游路径。
        if (operation == Operation.post || operation == Operation.reverse) {
            RequestUtil.requireOpenRoute("POST /openapi/stock/" + kind.name() + "/transitions/" + operation.name());
        }
    }

    /** 复核每只内箱稽查、上盘和件码状态，返回当前计划的全部应扫箱贴。 */
    private List<String> checkedBoxes(PackingEntity plan) {
        visible("boxes", "boxCode", "boxStatus", "quantity", "pieces", "packed", "stopped", "weight");
        // 已上托盘的箱贴不能重复参与发货。
        var rows = cartons(plan.id);
        check(!rows.isEmpty() && rows.stream().allMatch(box -> Seal.CHECKED.name().equals(box.boxStatus) && box.weight != null),
                "请先完成全部箱贴称重、封箱和稽查");
        pallets.guardBoxes(rows.stream().map(PackingBoxEntity::getId).toList());
        // 仅原计划有效件码可参与过账。
        var units = contents(plan.id, null);
        check(units.size() == plan.quantity && units.stream().allMatch(unit -> unit.packed && !unit.stopped),
                "计划仍有未装或停用的单件码");
        return rows.stream().map(PackingBoxEntity::getBoxCode).toList();
    }

    /** 一个外箱只能采用相同的库存方向、仓库、客户及单位，不能放宽任一内箱计划的上限。 */
    static void checkBundle(List<PackingEntity> group, List<StockDocument> docs) {
        // 装箱来源已由库存服务校验为非空、单一单位的整单明细。
        var first = docs.getFirst();
        check(first.warehouseId != null && (!StockKind.sale.name().equals(first.kind) || first.customerId != null)
                && docs.stream().allMatch(doc -> first.kind.equals(doc.kind) && first.warehouseId.equals(doc.warehouseId)
                && Objects.equals(first.customerId, doc.customerId) && Objects.equals(first.factoryId, doc.factoryId)
                && first.lines.getFirst().unit.equals(doc.lines.getFirst().unit)), "请勾选同类、同仓、同一往来单位和计量单位的计划");
        // 保留计划约定，不能通过合箱绕过每箱限额。
        int quantity = group.stream().mapToInt(PackingEntity::getQuantity).sum();
        check(group.stream().allMatch(plan -> quantity <= plan.capacity), "合箱总件数超过所选计划中最小的每箱上限");
    }

    /** 根据已核验的计划查整组，不能借当前用户只可见一部分计划而拆开外箱。 */
    private List<PackingEntity> members(String code) {
        return plans.selectList(Wrappers.lambdaQuery(PackingEntity.class)
                .select(PackingEntity::getId, PackingEntity::getQuantity)
                .eq(PackingEntity::getBundleCode, code));
    }

    /** 柜单已按销售及计划来源锁定原库存单，返回内部占量互查所需的销售单到计划映射。 */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public Map<Long, Long> transportLinks(Set<Long> planIds, Set<Long> saleIds) {
        if (planIds.isEmpty() && saleIds.isEmpty()) return Map.of();
        // 只返回同一销售出库对应的有效计划键，不向界面及开放应用投影。
        return plans.selectList(Wrappers.lambdaQuery(PackingEntity.class)
                .select(PackingEntity::getId, PackingEntity::getDocumentId)
                .eq(PackingEntity::getKind, StockKind.sale.name()).eq(PackingEntity::getStatus, Stage.POSTED.name())
                .and(q -> q.in(!planIds.isEmpty(), PackingEntity::getId, planIds)
                        .or(!planIds.isEmpty() && !saleIds.isEmpty()).in(!saleIds.isEmpty(), PackingEntity::getActiveSource, saleIds)))
                .stream().collect(Collectors.toMap(PackingEntity::getDocumentId, PackingEntity::getId));
    }

    /** 装运已逐行核验并锁定来源，再校验整箱齐套。不能借销售原单绕开合箱占用。 */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void requireWholeBundles(Map<Long, BigDecimal> quantities, Set<Long> sales) {
        if (!sales.isEmpty()) {
            check(!plans.exists(Wrappers.lambdaQuery(PackingEntity.class).in(PackingEntity::getActiveSource, sales)
                    .isNotNull(PackingEntity::getBundleCode)), "已合箱的销售单请从装箱计划整箱装运");
        }
        if (quantities.isEmpty()) return;
        // 仅处理此次提交的计划，不按可见范围过滤整箱成员。
        var bundled = plans.selectList(Wrappers.lambdaQuery(PackingEntity.class).select(PackingEntity::getBundleCode)
                .in(PackingEntity::getId, quantities.keySet()).isNotNull(PackingEntity::getBundleCode));
        for (var code : bundled.stream().map(PackingEntity::getBundleCode).distinct().toList()) {
            check(members(code).stream().allMatch(plan -> quantities.containsKey(plan.id)
                            && quantities.get(plan.id).compareTo(BigDecimal.valueOf(plan.quantity)) == 0),
                    "同一外箱内所有计划必须整单装入同一预装柜");
        }
    }

    /** 同一仓库先按库存单升序加锁，再复核每份计划版本和完整箱贴，任意原单失败整组回滚。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String bundle(Operation operation, PackingUpdateDTO.Bundle input) {
        check(operation == Operation.combine || operation == Operation.uncombine, "合箱操作无效");
        permit(operation);
        // 合箱权限不替代原有过账和冲销权限。
        boolean combining = operation == Operation.combine;
        var movement = combining ? Operation.post : Operation.reverse;
        permit(movement);
        RequestUtil.requireOpenRoute("PUT /openapi/stock/packing/actions/" + movement.name());
        visible("status", "kind", "quantity", "capacity", "bundleCode", "boxes", "boxCode");
        // 仅接收明确勾选的原计划，不能重复或跨类。
        var ids = input.plans().stream().map(PackingUpdateDTO.Member::id).collect(Collectors.toSet());
        check(ids.size() == input.plans().size(), "合箱计划不能重复");
        var before = ids.stream().map(id -> read(id, false)).toList();
        var kind = StockKind.valueOf(before.getFirst().kind);
        check(before.stream().allMatch(row -> kind.name().equals(row.kind)), "请选择同一来源类别的计划");
        verifyStockRoute(kind, movement);
        // 原库存入口一次锁齐所有仓库和单据，期间撤权则不再写入。
        var docs = stocks.packingSources(kind, before.stream().map(PackingEntity::getDocumentId).sorted().toList(), true);
        require(docs.size() == ids.size());
        RequestUtil.verifyCurrentSession();
        // 取锁后重读计划，不能用旧版选中行覆盖已发生的调整。
        var group = new ArrayList<PackingEntity>();
        for (var member : input.plans()) {
            var plan = read(member.id(), false);
            check(member.version().equals(plan.version) && (combining ? Stage.DRAFT : Stage.POSTED).name().equals(plan.status),
                    "计划版本或状态已变化，请重新选择");
            group.add(plan);
        }
        checkBundle(group, docs);
        // 外箱引用在过账和冲销时与所有原单在一个事务内切换。
        String code;
        if (combining) {
            check(group.stream().allMatch(plan -> plan.bundleCode == null), "计划已合箱");
            exact(input.codes(), group.stream().flatMap(plan -> checkedBoxes(plan).stream()).toList());
            code = numbers.generateOrderNo(BizOrderTypeEnum.STOCK_CARTON);
        } else {
            code = input.codes().getFirst();
            check(input.codes().size() == 1 && group.stream().allMatch(plan -> code.equals(plan.bundleCode))
                    && members(code).size() == ids.size(), "请扫描原外箱码，并勾选该箱下全部计划");
            group.forEach(plan -> transport.getObject().guardPacking(plan.id));
        }
        for (var plan : group) {
            // 必须先完成所有计划状态变更，库存守卫才能核验本次过账方向。
            var previous = plan.status;
            plan.status = (combining ? Stage.POSTED : Stage.DRAFT).name();
            plan.bundleCode = combining ? code : null;
            persist(plan, previous, operation);
        }
        for (var doc : docs) {
            stocks.transition(kind, movement.name(), new StockUpdateDTO.Transition(doc.id, doc.version));
        }
        return code;
    }

    /** 装箱入口 -> 校验授权及计划阶段 -> 执行受控动作 -> 同事务推进原库存单。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String action(Operation op, Action input) {
        permit(op);
        var plan = lock(input.id(), input.version());
        var previous = plan.status;
        var stage = Stage.valueOf(previous);
        // 挂起时只可恢复或撤销，已过账只可冲销，已撤销不可再写。
        check(stage == Stage.DRAFT || stage == Stage.HELD && (op == Operation.resume || op == Operation.cancel)
                || stage == Stage.POSTED && op == Operation.reverse, "计划当前状态不允许此操作");
        // 从已锁定计划取库存种类，写入前按同一目标校验应用白名单。
        var kind = StockKind.valueOf(plan.kind);
        verifyStockRoute(kind, op);
        switch (op) {
            case suspend -> {
                // 托盘读取只接受进行中的计划，先阻止已装盘箱贴挂起，避免失去卸盘入口。
                pallets.guardBoxes(cartons(plan.id).stream().map(PackingBoxEntity::getId).toList());
                plan.status = Stage.HELD.name();
            }
            case resume -> {
                check(stage == Stage.HELD, "计划尚未挂起");
                plan.status = Stage.DRAFT.name();
            }
            case cancel -> {
                // 保留原有条码及审计，只释放有效来源约束。
                var rows = cartons(plan.id);
                pallets.guardBoxes(rows.stream().map(PackingBoxEntity::getId).toList());
                check(rows.stream().allMatch(box -> Seal.OPEN.name().equals(box.boxStatus)), "请先开箱再撤销计划");
                plan.status = Stage.CANCELLED.name();
            }
            case post -> {
                exact(input.codes(), checkedBoxes(plan));
                plan.status = Stage.POSTED.name();
            }
            case reverse -> {
                check(stage == Stage.POSTED, "只有已过账装箱计划可冲销");
                check(plan.bundleCode == null, "该计划已合箱，请勾选同一外箱下全部计划并解除合箱冲销");
                transport.getObject().guardPacking(plan.id);
                plan.status = Stage.DRAFT.name();
            }
            case scan, unpack, stop, start, regroup, seal, open, inspect -> changeBox(plan, op, input);
            default -> check(false, "请使用对应的装箱操作入口");
        }
        // 先更新计划，再调用原单过账或冲销。库存服务的反向守卫只接受本事务内前置状态。
        persist(plan, previous, op);
        if (op == Operation.post || op == Operation.reverse) {
            var doc = source(kind, plan.documentId, false);
            stocks.transition(kind, op.name(), new StockUpdateDTO.Transition(doc.id, doc.version));
        }
        return plan.id.toString();
    }

    /** 先按计划限定箱码 -> 复核每箱封签及托盘占用 -> 处理整箱或单件变更。 */
    private void changeBox(PackingEntity plan, Operation op, Action input) {
        visible("boxes", "boxCode", "boxStatus");
        var current = boxes.selectOne(Wrappers.lambdaQuery(PackingBoxEntity.class)
                .eq(PackingBoxEntity::getPlanId, plan.id).eq(PackingBoxEntity::getBoxCode, input.boxCode()));
        check(current != null, "请扫描当前计划下的箱贴");
        var state = Seal.valueOf(current.boxStatus);
        var units = contents(plan.id, current.id);
        switch (op) {
            case seal -> {
                visible("weight", "quantity", "pieces", "packed", "stopped");
                fields.requireEdit(RESOURCE, "weight");
                check(state == Seal.OPEN && input.weight() != null && !units.isEmpty()
                        && units.stream().allMatch(item -> item.packed && !item.stopped), "请装齐全部有效单件并录入毛重");
                current.boxStatus = Seal.SEALED.name();
                current.weight = input.weight();
            }
            case open -> {
                visible("weight", "openCount");
                check(state != Seal.OPEN, "此箱尚未封箱");
                pallets.guardBoxes(List.of(current.id));
                current.openCount++;
                current.weight = null;
                current.boxStatus = Seal.OPEN.name();
            }
            case inspect -> {
                visible("pieces", "pieceCode", "quantity");
                check(state == Seal.SEALED, "请先称重封箱");
                exact(input.codes(), units.stream().map(PackingPieceEntity::getPieceCode).toList());
                current.boxStatus = Seal.CHECKED.name();
            }
            default -> {
                visible("quantity", "pieces", "pieceCode", "packed", "stopped");
                check(state == Seal.OPEN, "请先开箱");
                if (op == Operation.regroup) regroup(plan, current, units, input);
                else {
                    var piece = units.stream().filter(row -> row.pieceCode.equals(input.pieceCode())).findFirst().orElse(null);
                    check(piece != null, "此件码不属于当前箱贴");
                    move(piece, op);
                    check(pieces.updateById(piece) == 1, "单件已变化，请重新核对");
                }
                return;
            }
        }
        // 同一装箱计划内的箱贴版本与主单同时生效。
        check(boxes.updateById(current) == 1, "箱贴已变化，请重新核对");
    }

    /** 先校验原单件状态 -> 扫码和撤扫只能各推进一步。 */
    static void move(PackingPieceEntity piece, Operation op) {
        switch (op) {
            case scan -> {
                check(!piece.stopped && !piece.packed, "单件已停用或已装箱");
                piece.packed = true;
            }
            case unpack -> {
                check(piece.packed, "单件尚未装箱");
                piece.packed = false;
            }
            case stop, start -> {
                check(!piece.packed && piece.stopped == (op == Operation.start), "请核对停用状态并先拆件");
                piece.stopped = op == Operation.stop;
            }
            default -> check(false, "不支持此单件操作");
        }
    }

    /** 拆出指定单件 -> 另发箱贴或并入已有开箱 -> 重置已扫码状态，不影响其他件码。 */
    private void regroup(PackingEntity plan, PackingBoxEntity original, List<PackingPieceEntity> units, Action input) {
        visible("capacity");
        check(input.codes() != null && !input.codes().isEmpty(), "请扫描需要重组的单件码");
        var requested = new HashSet<>(input.codes());
        var moving = units.stream().filter(piece -> requested.contains(piece.pieceCode)).toList();
        check(moving.size() == input.codes().size() && moving.size() < units.size(),
                "请排除重复、错箱件码，并在原箱保留至少一件");
        PackingBoxEntity target;
        if (input.targetBox() == null || input.targetBox().isBlank()) {
            target = newBox(plan.id, numbers.generateOrderNo(BizOrderTypeEnum.STOCK_CARTON));
            target.rowExtensions = input.boxDefaults();
            design.saveRowChanges(RESOURCE, plan.id, "boxes", List.of(target), Collections.singletonList(null),
                    List.of(target.id), Set.of());
        } else {
            // 目标必须在同计划中，开箱重组时不改变原库存行归属。
            target = boxes.selectOne(Wrappers.lambdaQuery(PackingBoxEntity.class)
                    .eq(PackingBoxEntity::getPlanId, plan.id).eq(PackingBoxEntity::getBoxCode, input.targetBox()));
            check(target != null && !target.id.equals(original.id) && Seal.OPEN.name().equals(target.boxStatus),
                    "请扫描当前计划下另一只未封箱的箱贴");
            check(contents(plan.id, target.id).size() + moving.size() <= plan.capacity, "重组后超过每箱件数上限");
        }
        for (var piece : moving) {
            piece.boxId = target.id;
            piece.packed = false;
            check(pieces.updateById(piece) == 1, "单件已变化，请重新核对");
        }
    }
}
