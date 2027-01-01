package com.diluxue.diplus.boot.module.business.cost.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.ExcelUtil.DynamicColumn;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationDocumentDao;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationDocument;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind;
import com.diluxue.diplus.boot.module.business.cost.dao.MpsCostDao;
import com.diluxue.diplus.boot.module.business.cost.domain.bo.CostResultBO;
import com.diluxue.diplus.boot.module.business.cost.domain.bo.CostSourceBO;
import com.diluxue.diplus.boot.module.business.cost.domain.dto.MpsCostQueryDTO;
import com.diluxue.diplus.boot.module.business.cost.domain.dto.MpsCostUpdateDTO;
import com.diluxue.diplus.boot.module.business.cost.domain.entity.MpsCostEntity;
import com.diluxue.diplus.boot.module.business.cost.domain.vo.MpsCostExcelVO;
import com.diluxue.diplus.boot.module.business.cost.domain.vo.MpsCostLineVO;
import com.diluxue.diplus.boot.module.business.cost.domain.vo.MpsCostVO;
import com.diluxue.diplus.boot.module.business.cost.share.service.CostShareService;
import org.springframework.beans.factory.ObjectProvider;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.mps.dao.MpsOrderDao;
import com.diluxue.diplus.boot.module.business.mps.dao.MpsStepDao;
import com.diluxue.diplus.boot.module.business.mps.dao.MpsLineDao;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsLine;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsOrder;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsStep;
import com.diluxue.diplus.boot.module.business.mps.service.MpsService;
import com.diluxue.diplus.boot.module.business.order.dao.TradeOrderDao;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.stock.dao.StockDocumentDao;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyKind;
import com.diluxue.diplus.boot.module.business.supply.service.SupplyService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import com.diluxue.diplus.boot.module.business.reportnote.domain.dto.ReportNoteDTO;
import com.diluxue.diplus.boot.module.business.reportnote.service.ReportNotes;
import com.diluxue.diplus.boot.module.system.user.dao.UserDao;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;

import static java.math.BigDecimal.ZERO;

/**
 * 制单是成本读取、确认和撤销的最小边界。任何一笔来源失权时整份核算金额不可用。
 * @author DiPlus
 * @since 2026/12/29
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class MpsCostService {
    /** 主表成本授权与制单字段分开配置。 */
    private static final String COST = "mpsCost";
    /** 费用明细不能借用主表金额权限。 */
    private static final String LINE = "mpsCostLine";
    /** 只读设计投影来自制单。 */
    private static final String MPS = "mpsOrder";
    /** 结案不撤销原审核及实际成本。 */
    private static final Set<String> COST_STATES = Set.of(MpsService.APPROVED, MpsService.CLOSED);
    /** 已结案采购保留既有入库的计价依据，草稿和作废单均不可用于核算。 */
    private static final Set<String> PURCHASE_STATES = Set.of("APPROVED", "FINANCED", "CLOSED");
    /** 对确认动作必需的全部可复核信息。 */
    private static final List<String> REQUIRED = List.of("totalQuantity", "confirmed", "changed", "issues", "lines",
            "fabricAmount", "accessoryAmount", "laborAmount", "cooperationAmount", "otherAmount", "totalAmount", "unitCost");
    /** 先裁剪再匹配、排序，不能从金额排名推断未知值。 */
    private static final Map<String, Function<MpsCostVO, String>> COLUMNS = Map.ofEntries(
            Map.entry("number", MpsCostVO::getNumber),
            Map.entry("date", r -> Objects.toString(r.getDate(), "").replace('T', ' ')),
            Map.entry("totalQuantity", MpsCostVO::getTotalQuantity),
            Map.entry("operatorName", MpsCostVO::getOperatorName),
            Map.entry("operationTime", r -> Objects.toString(r.getOperationTime(), "").replace('T', ' ')),
            Map.entry("fabricAmount", MpsCostVO::getFabricAmount),
            Map.entry("accessoryAmount", MpsCostVO::getAccessoryAmount),
            Map.entry("laborAmount", MpsCostVO::getLaborAmount),
            Map.entry("cooperationAmount", MpsCostVO::getCooperationAmount),
            Map.entry("otherAmount", MpsCostVO::getOtherAmount),
            Map.entry("totalAmount", MpsCostVO::getTotalAmount),
            Map.entry("unitCost", MpsCostVO::getUnitCost));
    private final MpsService mps;
    private final MpsOrderDao orders;
    private final MpsStepDao steps;
    private final MpsLineDao mpsLines;
    private final MpsCostDao costs;
    private final ObjectProvider<CostShareService> shares;
    private final UserDao users;
    private final MaterialItemDao materials;
    private final SupplyDao supply;
    private final StockDocumentDao stock;
    private final TradeOrderDao purchases;
    private final CooperationDocumentDao cooperation;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final FieldAccess fields;
    private final PageDesignService design;
    /** 备注使用单独的资源与版本，不得更新制单。 */
    private static final String NOTE = "mpsCostNote";
    private final ReportNotes notes;

    /** 静态列和制单动态列共用一份可见结果。 */
    public record Sheet(List<MpsCostExcelVO> rows, List<DynamicColumn> columns) {}

    /** 业务前置失败时只记录固定提示 -> 中止核算，不泄露来源。 */
    private static void check(boolean valid, String reason) {
        if (!valid) {
            // 不允许在异常中携带内部金额和人员主键
            log.error("制单成本 - 校验失败, reason: {}", reason);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, reason);
        }
    }

    /** 未授权、来源不可见等情况统一响应 -> 防止单据探测。 */
    private static void require(boolean valid) {
        if (!valid) {
            // 不暴露具体缺失权限对应的单号
            log.error("制单成本 - 访问受限, resource: {}", COST);
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对成本、制单及各来源的字段、记录和仓库权限");
        }
    }

    /** 当前请求的业务权限已经过应用与执行身份交集裁剪。 */
    static boolean allowed(String key) {
        // 同一登录态的用户身份和权限集合
        var actor = RequestUtil.getRequestUser();
        var grants = RequestUtil.getUserPermission();
        return actor != null && Boolean.TRUE.equals(actor.getAdministratorFlag())
                || grants != null && grants.getPermissionList() != null && grants.getPermissionList().contains(key);
    }

    /** 查询前先验证本入口及制单的已审状态字段。 */
    private void authorize() {
        // 只有可见制单状态的账号才能查已审核集合
        require(allowed("mps:cost:query") && mps.authorized("status"));
    }

    /** 多个依赖字段必须同时可见。 */
    private boolean see(String resource, String... keys) {
        // 逐列读取当前字段目录，不使用客户端授权结果
        return Arrays.stream(keys).allMatch(key -> fields.canView(resource, key));
    }

    /** 根据核算依据归并实际访问的各来源单据主键，供批量校验。 */
    private static void include(Map<String, Set<Long>> keys, String kind, Long id) {
        // 内部批次使用仓库和其原入库单的权限
        if (id != null && kind != null && !SupplyRecord.internalLot(kind)) {
            keys.computeIfAbsent(kind, ignored -> new HashSet<>()).add(id);
        }
    }

    /** 按入口批量复查当前记录范围 -> 即使读取旧版本，也不使用历史建档部门代替当前授权。 */
    private Map<String, Set<Long>> accessible(Collection<CostSourceBO> rows) {
        // 汇集所有真实来源，包含验收的工价单和退料的初始入库批次
        var keys = new HashMap<String, Set<Long>>();
        for (var r : rows) {
            // 原料按实际面辅类别鉴权，不能只核对共同的物料表主键
            include(keys, r.getKind(), r.getId());
            include(keys, r.getOriginKind(), r.getOriginId());
            include(keys, r.getRootKind(), r.getRootId());
            include(keys, r.getLotKind(), r.getLotId());
            include(keys, r.getLotDocumentKind(), r.getLotDocumentId());
            if (r.getTransferIds() != null) {
                // 经多级调拨后的退厂必须覆盖整条传递路径
                r.getTransferIds().forEach(id -> include(keys, StockKind.transfer.name(), id));
            }
            include(keys, r.getPurchaseKind(), r.getPurchaseOrderId());
            include(keys, SupplyKind.Rate.name(), r.getRateId());
            include(keys, MaterialArchive.of(r.getAccessoryFlag()).resource, r.getMaterialId());
            if (r.getRequiredMaterialIds() != null) {
                // 外协待核销项可能还没有领料行，仍要按物料档案实际类别及原范围校验。
                for (var archive : MaterialArchive.values()) {
                    r.getRequiredMaterialIds().forEach(id -> include(keys, archive.resource, id));
                }
            }
        }
        // 每次查询只需解析一次可见仓库
        var warehouses = resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY);
        // 各文档按类别和主键独立校验，避免跨表同号碰撞
        keys.replaceAll((kind, ids) -> visibleIds(kind, ids, warehouses));
        return keys;
    }

    /** 数据库范围条件与仓库授权取交集 -> 保留真正可用的来源。 */
    private Set<Long> visibleIds(String kind, Set<Long> ids, ResolvedDataScope warehouses) {
        // 物料需要检查实际类别，避免同一主键迁移分类后泄露
        for (var a : MaterialArchive.values()) {
            if (!a.resource.equals(kind)) continue;
            if (!allowed(a.permission + "query") || !see(a.resource, "code", "name")) return Set.of();
            // 只查主键，保留真实删除条件
            var q = Wrappers.lambdaQuery(MaterialItemEntity.class).select(MaterialItemEntity::getId)
                    .in(MaterialItemEntity::getId, ids).eq(MaterialItemEntity::getAccessoryFlag, a.accessory());
            return materials.selectList(scopes.query(q, a.scope, MaterialItemEntity::getDepartmentId))
                    .stream().map(MaterialItemEntity::getId).collect(Collectors.toSet());
        }
        // 原料批次采购单独立校验单价及汇率
        for (var o : List.of(OrderKind.FABRIC_PURCHASE, OrderKind.ACCESSORY_PURCHASE)) {
            if (!o.name().equals(kind)) continue;
            // 采购明细本身不可读时，不能通过试算、历史和导出间接获得单价。
            if (!SupplyService.canReadPurchase(o, fields) || !see(o.resource + "Line", "price")) return Set.of();
            // 只认审核生效过且当前仍有效的原采购类型，结案不影响历史入库。
            var q = Wrappers.lambdaQuery(TradeOrderEntity.class).select(TradeOrderEntity::getId)
                    .in(TradeOrderEntity::getId, ids).eq(TradeOrderEntity::getKind, kind)
                    .in(TradeOrderEntity::getStatus, PURCHASE_STATES);
            // 在同一次查询中限定该类采购的建档部门范围。
            return purchases.selectList(scopes.query(q, o.scope, TradeOrderEntity::getDepartmentId))
                    .stream().map(TradeOrderEntity::getId).collect(Collectors.toSet());
        }
        // 每个供应链来源独立校验
        for (var s : SupplyKind.values()) {
            if (!s.name().equals(kind) || s.scope == null) continue;
            if (!allowed(s.permission + "query") || !see(s.resource, "number", "status")) return Set.of();
            // 包括采购入库批次与生产领补退
            var q = Wrappers.lambdaQuery(SupplyRecord.class).select(SupplyRecord::getId, SupplyRecord::getWarehouseId)
                    .in(SupplyRecord::getId, ids).eq(SupplyRecord::getKind, kind);
            return supply.selectList(scopes.query(q, s.scope, SupplyRecord::getDepartmentId, SupplyRecord::getCreateBy))
                    .stream().filter(r -> warehouse(warehouses, r.warehouseId))
                    .map(SupplyRecord::getId).collect(Collectors.toSet());
        }
        // 外协收退、用料及加工单
        for (var c : CooperationKind.values()) {
            if (!c.name().equals(kind)) continue;
            if (!allowed(c.permission + "query") || !see(c.resource, "number", "status", "lines", "lineType")) return Set.of();
            // 收退货和领料仓库分别检查
            var q = Wrappers.lambdaQuery(CooperationDocument.class).select(CooperationDocument::getId, CooperationDocument::getWarehouseId)
                    .in(CooperationDocument::getId, ids).eq(CooperationDocument::getKind, kind);
            return cooperation.selectList(scopes.query(q, c.scope, CooperationDocument::getDepartmentId, CooperationDocument::getCreateBy))
                    .stream().filter(r -> r.warehouseId == null || see(c.resource, "warehouseId") && warehouse(warehouses, r.warehouseId))
                    .map(CooperationDocument::getId).collect(Collectors.toSet());
        }
        // 其他入库和次品退厂走库存单据
        for (var k : StockKind.values()) {
            if (!k.name().equals(kind)) continue;
            if (!allowed(k.permission + "query") || !see(k.resource, "number", "status", "lines", "quantity", "warehouseId")) return Set.of();
            // 调拨单需要同时具备出入仓范围
            var q = Wrappers.lambdaQuery(StockDocument.class).select(StockDocument::getId,
                    StockDocument::getWarehouseId, StockDocument::getTargetWarehouseId)
                    .in(StockDocument::getId, ids).eq(StockDocument::getKind, kind);
            return stock.selectList(scopes.query(q, k.scope, StockDocument::getDepartmentId, StockDocument::getCreateBy))
                    .stream().filter(r -> warehouse(warehouses, r.warehouseId) && warehouse(warehouses, r.targetWarehouseId))
                    .map(StockDocument::getId).collect(Collectors.toSet());
        }
        // 未登记的来源一律不开放
        return Set.of();
    }

    /** 无仓业务仅校验原单，带仓业务再查档案及实际仓范围。 */
    private boolean warehouse(ResolvedDataScope scope, Long warehouseId) {
        return warehouseId == null || allowed("basic:warehouse:query") && see("basicWarehouse", "code", "name")
                && (scope.kind() == ResolvedDataScope.Kind.ALL || scope.warehouseIds().contains(warehouseId));
    }

    /** 校验本批预先加载的有效主键集。 */
    private static boolean includes(Map<String, Set<Long>> keys, String kind, Long id) {
        return id != null && kind != null && keys.getOrDefault(kind, Set.of()).contains(id);
    }

    /** 只有整条来源链具备权限时，才允许参与单价和总金额展示。 */
    boolean readable(CostSourceBO r, Map<String, Set<Long>> keys) {
        // 单头和直接来源身份不可被同号其他单据替代
        if (!includes(keys, r.getKind(), r.getId())) return false;
        if (Set.of("process", "processin", "processreturn", "factoryreject", "consume").contains(r.getKind())
                && (r.getRootId() == null || !CooperationKind.process.name().equals(r.getRootKind())
                || r.getSourceId() == null && !CooperationKind.process.name().equals(r.getKind()))) return false;
        if (r.getTransferIds() != null && !r.getTransferIds().isEmpty()
                && (!see(StockKind.transfer.resource, "warehouseId", "targetWarehouseId", "lotId", "mpsLineId")
                || !see(StockKind.transfer.resource, "styleId", "skuId")
                || !keys.getOrDefault(StockKind.transfer.name(), Set.of()).containsAll(r.getTransferIds()))) return false;
        if (r.getSourceId() != null && !SupplyRecord.internalLot(r.getOriginKind())
                && !includes(keys, r.getOriginKind(), r.getOriginId())) return false;
        if (r.getRootId() != null && (!includes(keys, r.getRootKind(), r.getRootId())
                || !see(CooperationKind.process.resource, "mpsId", "productionId", "quantity", "price", "extraFee", "materialId"))) return false;
        if (r.getRequiredMaterialIds() != null && r.getRequiredMaterialIds().stream().anyMatch(id ->
                !includes(keys, MaterialArchive.FABRIC.resource, id)
                        && !includes(keys, MaterialArchive.ACCESSORY.resource, id))) return false;
        // 物料批次、原采购价和外币成本分别复核
        if (r.getMaterialId() != null && !materialVisible(r, keys)) return false;
        // 单价、实耗、损耗、不合格数均可能由小计反推出，不能省略基础列权限
        return switch (r.getKind()) {
            case "Progress" -> see(SupplyKind.Progress.resource, "quantity", "rejected", "mpsLineId", "sourceId")
                    && see(SupplyKind.Schedule.resource, "mpsLineId", "productionId") && mps.authorized("price");
            case "Accept" -> see(SupplyKind.Accept.resource, "quantity", "rejected", "price", "amount", "mpsLineId", "sourceId")
                    && see(SupplyKind.Outsource.resource, "mpsLineId", "productionId", "price", "sourceId")
                    && includes(keys, SupplyKind.Rate.name(), r.getRateId()) && see(SupplyKind.Rate.resource, "price");
            case "Issue", "Extra", "Refund" -> see(SupplyKind.valueOf(r.getKind()).resource,
                    "quantity", "sourceId", "warehouseId", "materialId", "mpsId");
            case "consume" -> see(CooperationKind.consume.resource, "sourceId", "sourceLineId", "quantity", "lossQuantity", "materialId")
                    && see(CooperationKind.valueOf(r.getOriginKind()).resource, "sourceId", "stockId", "materialId");
            case "process" -> true;
            case "processin", "processreturn" -> see(CooperationKind.valueOf(r.getKind()).resource, "sourceId", "sourceLineId", "quantity", "price")
                    && see(CooperationKind.processin.resource, "sourceId", "sourceLineId", "price");
            case "factoryreject" -> see(StockKind.factoryreject.resource, "warehouseId", "lotId", "mpsLineId", "styleId", "skuId")
                    && see(CooperationKind.processin.resource, "sourceId", "sourceLineId", "price");
            default -> false;
        };
    }

    /** 依据实际库存批次类型检查其原单及价格字段。 */
    private boolean materialVisible(CostSourceBO r, Map<String, Set<Long>> keys) {
        if (!includes(keys, MaterialArchive.of(r.getAccessoryFlag()).resource, r.getMaterialId())
                || !allowed(SupplyKind.Inbound.permission + "inventory")
                || !see(SupplyKind.Inbound.resource, "materialId", "warehouseId", "batch")) return false;
        if (SupplyRecord.internalLot(r.getLotKind())) {
            // 调拨和卷匹无独立成本价，试算提示缺价，禁止臆取其他来源
            if (!includes(keys, r.getLotDocumentKind(), r.getLotDocumentId())) return false;
            return switch (r.getLotDocumentKind()) {
                case "otherin" -> see(StockKind.otherin.resource, "price");
                case "fabricin", "accessoryin" -> see(CooperationKind.valueOf(r.getLotDocumentKind()).resource, "price");
                case "transfer", "roll" -> r.getPrice() == null;
                default -> false;
            };
        }
        // 只有同入口原单及批次均合法的采购价才能折成本币
        if (!includes(keys, r.getLotKind(), r.getLotId()) || !includes(keys, r.getPurchaseKind(), r.getPurchaseOrderId())) return false;
        return r.getCurrencyId() == null || see(OrderKind.valueOf(r.getPurchaseKind()).resource, "currencyId", "exchangeRate");
    }

    /** 提取制单工价与实际供货、加工成本依据。 */
    private CostResultBO collect(MpsOrder doc) {
        // 未维护工序或任一工序未定价时，不能用零或其他工序合计代替
        var rates = steps.selectList(Wrappers.lambdaQuery(MpsStep.class).eq(MpsStep::getOrderId, doc.id));
        var rate = rates.isEmpty() || rates.stream().anyMatch(step -> step.price == null || step.price.signum() < 0)
                ? null : rates.stream().map(MpsStep::getPrice).reduce(ZERO, BigDecimal::add);
        // 只读取已审核或已过账的真实来源，禁止按生产订单号摊到其他制单
        var rows = new ArrayList<>(supply.costSources(doc.id));
        rows.addAll(cooperation.costSources(doc.id));
        // 来源稳定排序，防止显示次序变化导致误报
        rows.sort(Comparator.comparing(CostSourceBO::getKind).thenComparing(CostSourceBO::getId)
                .thenComparing(CostSourceBO::getLineId, Comparator.nullsLast(Long::compareTo)));
        return new CostResultBO(plain(doc.totalQuantity), plain(rate), rows);
    }

    /** 生成本次已排序的版本和费用依据标识 -> 仅用于复算一致性比较。 */
    static String fingerprint(CostResultBO result) {
        try {
            // 服务端重取，指纹本身不替代权限和来源校验
            var digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(result.toString().getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException error) {
            // 不可在无法核对来源时继续
            log.error("制单成本 - 无法生成核算标记, resource: {}", COST, error);
            throw new IllegalStateException("无法核对核算依据", error);
        }
    }

    /** 业务金额统一输出十进制文本，缺失值独立于零。 */
    private static String plain(BigDecimal value) {
        return value == null ? null : value.stripTrailingZeros().toPlainString();
    }

    /** 确定冲销方向与合格实耗口径，返回带正负的实际计价数。 */
    static BigDecimal net(CostSourceBO r) {
        // 加工单额外费用只计一次，不乘制单件数
        if (CooperationKind.process.name().equals(r.getKind())) return BigDecimal.ONE;
        if (r.getQuantity() == null) return null;
        return switch (r.getKind()) {
            case "Refund", "processreturn", "factoryreject" -> r.getQuantity().negate();
            case "Progress", "Accept" -> r.getQuantity().subtract(Objects.requireNonNullElse(r.getRejected(), ZERO));
            case "consume" -> r.getQuantity().add(Objects.requireNonNullElse(r.getLossQuantity(), ZERO));
            default -> r.getQuantity();
        };
    }

    /** 分别应用制单工价、来源加工费和采购时本币汇率，禁止用最新汇率改历史。 */
    static BigDecimal basePrice(CostSourceBO r, String laborPrice) {
        if (SupplyKind.Progress.name().equals(r.getKind())) return laborPrice == null ? null : new BigDecimal(laborPrice);
        if (CooperationKind.process.name().equals(r.getKind())) return r.getExtraFee();
        if (r.getCurrencyId() == null || r.getPrice() == null) return r.getPrice();
        return r.getExchangeRate() == null || r.getExchangeRate().signum() <= 0
                ? null : r.getPrice().multiply(r.getExchangeRate());
    }

    /** 按报工、加工验收、核销、退料或单头费用划分，不重复计结算和付款。 */
    private static String category(CostSourceBO r) {
        return switch (r.getKind()) {
            case "Issue", "Extra", "Refund", "consume" -> Boolean.TRUE.equals(r.getAccessoryFlag()) ? "辅料" : "面料";
            case "Progress" -> "报工";
            case "process" -> "其他";
            case "Accept", "processin", "processreturn", "factoryreject" -> "外协";
            default -> throw new IllegalStateException("未登记的成本来源");
        };
    }

    /** 生成可追溯项目名称，不能以业务主键替代名称。 */
    private static String project(CostSourceBO r) {
        return switch (r.getKind()) {
            case "Issue", "Extra", "Refund" -> SupplyKind.valueOf(r.getKind()).title + " · " + r.getName();
            case "consume" -> "外协实耗及损耗 · " + r.getName();
            case "Progress" -> "合格报工 × 制单工价";
            case "Accept" -> "外发合格验收";
            case "process" -> "加工单附加费用";
            case "factoryreject" -> StockKind.factoryreject.title;
            default -> CooperationKind.valueOf(r.getKind()).title;
        };
    }

    /** 先校验实耗数量，再给出缺费、缺价或缺少汇率的具体原因。 */
    private static String issue(CostSourceBO r, BigDecimal quantity, BigDecimal price) {
        if (quantity == null) return "缺少实际数量";
        if (r.getCurrencyId() != null && (r.getExchangeRate() == null || r.getExchangeRate().signum() <= 0)) return "缺少有效入库汇率";
        if (price == null) return switch (r.getKind()) {
            case "Progress" -> "制单尚未维护完整工价";
            case "process" -> "未登记其他费用，无费用请明确填零";
            default -> "缺少有效来源单价";
        };
        return price.signum() < 0 ? "来源单价异常" : null;
    }

    /** 逐行计算 -> 按净数量与本币金额汇总 -> 检查缺项 -> 仅完整时生成总成本和单件成本。 */
    static void calculate(CostResultBO result, MpsCostVO target, Set<Long> requiredMaterials) {
        // 保持提示顺序，避免同一缺项重复提示
        var issues = new LinkedHashSet<String>();
        var lines = new ArrayList<MpsCostLineVO>();
        // 分类别汇总，缺少单价的类别始终留空
        var amounts = new HashMap<String, BigDecimal>();
        var missing = new HashSet<String>();
        // 按加工单分别核对实际收退净量和应核销用料
        var received = new HashMap<Long, BigDecimal>();
        var consumed = new HashMap<Long, Set<Long>>();
        // 全单净耗与完成量用于辨别无实际来源的空制单
        var materialNet = new HashMap<Long, BigDecimal>();
        var completed = ZERO;
        for (var r : result.sources()) {
            // 计价数量、价格、分类都由服务器确定
            var quantity = net(r);
            var price = basePrice(r, result.laborPrice());
            var kind = category(r);
            var problem = issue(r, quantity, price);
            // 金额按本币保留八位小数，先逐笔再归并
            var amount = problem == null ? quantity.multiply(price).setScale(8, RoundingMode.HALF_UP) : null;
            if (problem == null) amounts.merge(kind, amount, BigDecimal::add);
            else {
                missing.add(kind);
                issues.add(problem);
            }
            // 已核销才计入外协用料，发料本身不进入实耗
            if (quantity != null) {
                switch (r.getKind()) {
                    case "Issue", "Extra", "Refund", "consume" -> {
                        materialNet.merge(r.getMaterialId(), quantity, BigDecimal::add);
                        if (CooperationKind.consume.name().equals(r.getKind()) && quantity.signum() > 0) {
                            // 每张外协加工单的核销互不借用
                            consumed.computeIfAbsent(r.getRootId(), key -> new HashSet<>()).add(r.getMaterialId());
                        }
                    }
                    case "Progress", "Accept" -> completed = completed.add(quantity);
                    case "processin", "processreturn", "factoryreject" -> {
                        received.merge(r.getRootId(), quantity, BigDecimal::add);
                        completed = completed.add(quantity);
                    }
                    default -> { /* 单头费用不形成实物。 */ }
                }
            }
            // 保留原始单据标识供跳转，单价、数量按十进制文本显示
            var line = new MpsCostLineVO();
            line.setSourceId(r.getId());
            line.setKind(kind);
            line.setKindCode(r.getKind());
            line.setSourceNo(r.getNumber());
            line.setName(project(r));
            line.setQuantity(plain(quantity));
            line.setPrice(plain(price));
            line.setAmount(plain(amount));
            line.setIssue(problem);
            lines.add(line);
        }
        // 避免把未入库或未核销误判为零成本
        for (var r : result.sources()) {
            if (!CooperationKind.process.name().equals(r.getKind())) continue;
            if (received.getOrDefault(r.getId(), ZERO).signum() <= 0) issues.add("外协加工单尚无有效净入库");
            if (Boolean.TRUE.equals(r.getHasMaterials()) && (r.getRequiredMaterialIds() == null
                    || r.getRequiredMaterialIds().isEmpty()
                    || !consumed.getOrDefault(r.getId(), Set.of()).containsAll(r.getRequiredMaterialIds()))) {
                issues.add("外协加工单缺少用料核销");
            }
        }
        if (requiredMaterials.stream().anyMatch(id -> materialNet.getOrDefault(id, ZERO).signum() <= 0)) {
            issues.add("制单用料中有物料尚无实际净耗，请逐项核对领退料与外协核销");
        }
        if (materialNet.values().stream().anyMatch(v -> v.signum() < 0)) issues.add("退料超过领料，请核对来源");
        if (completed.signum() <= 0) issues.add("无合格报工、验收或外协净入库");
        // 制单总数是单位成本口径，同一件不能因有多次加工而多次计为产出
        var pieces = new BigDecimal(result.quantity());
        if (pieces.signum() <= 0) issues.add("制单数量无效");
        // 明细授权在结果返回前统一裁剪
        target.setTotalQuantity(result.quantity());
        target.setLines(lines);
        target.setIssues(List.copyOf(issues));
        target.setFabricAmount(missing.contains("面料") ? null : plain(amounts.getOrDefault("面料", ZERO)));
        target.setAccessoryAmount(missing.contains("辅料") ? null : plain(amounts.getOrDefault("辅料", ZERO)));
        target.setLaborAmount(missing.contains("报工") ? null : plain(amounts.getOrDefault("报工", ZERO)));
        target.setCooperationAmount(missing.contains("外协") ? null : plain(amounts.getOrDefault("外协", ZERO)));
        target.setOtherAmount(missing.contains("其他") ? null : plain(amounts.getOrDefault("其他", ZERO)));
        if (issues.isEmpty()) {
            // 所有来源完整才计算合计
            var total = amounts.values().stream().reduce(ZERO, BigDecimal::add);
            target.setTotalAmount(plain(total));
            target.setUnitCost(plain(total.divide(pieces, 8, RoundingMode.HALF_UP)));
        }
    }

    /** 判断能否查看所有确认依据 -> 缺少任何明细字段时仅可阅读有权列。 */
    private boolean completeAccess() {
        return REQUIRED.stream().allMatch(key -> see(COST, key)) && mps.authorized("totalQuantity")
                && see(LINE, "kind", "kindCode", "sourceNo", "name", "quantity", "price", "amount", "issue");
    }

    /** 主键或单号不放行时不提供来源跳转，明细金额与计价基础联动。 */
    void protect(MpsCostVO row, boolean detail) {
        // 成本明细和总计均不能用来反算未授权的数量、单价
        boolean amount = see(LINE, "quantity", "price", "amount");
        boolean total = amount && see(COST, "fabricAmount", "accessoryAmount", "laborAmount", "cooperationAmount", "otherAmount");
        if (!see(COST, "totalQuantity") || !mps.authorized("totalQuantity")) row.setTotalQuantity(null);
        if (!amount || !see(COST, "fabricAmount")) row.setFabricAmount(null);
        if (!amount || !see(COST, "accessoryAmount")) row.setAccessoryAmount(null);
        if (!amount || !see(COST, "laborAmount")) row.setLaborAmount(null);
        if (!amount || !see(COST, "cooperationAmount")) row.setCooperationAmount(null);
        if (!amount || !see(COST, "otherAmount")) row.setOtherAmount(null);
        if (!total || !see(COST, "totalAmount")) row.setTotalAmount(null);
        if (row.getTotalAmount() == null || row.getTotalQuantity() == null || !see(COST, "unitCost")) row.setUnitCost(null);
        if (!detail || !see(COST, "issues") || !see(LINE, "issue")) row.setIssues(null);
        if (!detail || !see(COST, "changed") || !completeAccess()) row.setChanged(null);
        if (!detail || !see(COST, "lines") || row.getLines() == null) {
            row.setLines(null);
            return;
        }
        // 未授权项目不通过明细金额、单价或缺项提示泄露
        for (var line : row.getLines()) {
            // 按实际项目类别联动单头金额查看权
            boolean categoryAllowed = switch (line.getKind()) {
                case "面料" -> see(COST, "fabricAmount");
                case "辅料" -> see(COST, "accessoryAmount");
                case "报工" -> see(COST, "laborAmount");
                case "外协" -> see(COST, "cooperationAmount");
                case "其他" -> see(COST, "otherAmount");
                default -> false;
            };
            if (!see(LINE, "kind")) line.setKind(null);
            if (!see(LINE, "sourceNo", "kindCode")) line.setSourceId(null);
            if (!see(LINE, "sourceNo")) line.setSourceNo(null);
            if (!see(LINE, "kindCode")) line.setKindCode(null);
            if (!see(LINE, "name")) line.setName(null);
            if (!see(LINE, "quantity")) line.setQuantity(null);
            if (!categoryAllowed || !see(LINE, "price")) line.setPrice(null);
            if (!categoryAllowed || !amount) line.setAmount(null);
            if (!see(LINE, "issue")) line.setIssue(null);
        }
    }

    /** 按审计名字段权限批量取当前姓名，始终不向表格传人员 ID。 */
    private Map<Long, String> names(Collection<MpsCostEntity> events) {
        if (!see(COST, "confirmed", "operatorName") || events.isEmpty()) return Map.of();
        // 读取本批事件的操作人
        var ids = events.stream().map(MpsCostEntity::getCreateBy).filter(Objects::nonNull).distinct().toList();
        var names = new HashMap<Long, String>();
        if (!ids.isEmpty()) {
            // 审计姓名不借用员工名册权限
            users.selectList(Wrappers.lambdaQuery(UserEntity.class).select(UserEntity::getId, UserEntity::getRealName)
                    .in(UserEntity::getId, ids)).forEach(user -> names.put(user.getId(), user.getRealName()));
        }
        return names;
    }

    /** 组装已授权的制单与末次事件信息，未确认时版本为零。 */
    MpsCostVO header(MpsOrder doc, MpsCostEntity event, Map<Long, String> names) {
        // 主键和版本供详情及并发检查使用
        var row = new MpsCostVO();
        row.setId(doc.id);
        row.setVersion(doc.version);
        // 未授权核算状态时不返回核算修订和动作
        if (see(COST, "confirmed")) row.setRevision(event == null ? 0 : event.getRevision());
        if (see(COST, "number") && mps.authorized("number")) row.setNumber(doc.number);
        if (see(COST, "date") && mps.authorized("date")) row.setDate(doc.date);
        if (see(COST, "totalQuantity") && mps.authorized("totalQuantity")) row.setTotalQuantity(plain(doc.totalQuantity));
        if (see(COST, "confirmed")) row.setConfirmed(event != null && event.getConfirmed());
        if (event != null && see(COST, "confirmed")) row.setCollected(event.getCollected());
        if (event != null && see(COST, "confirmed", "operatorName")) row.setOperatorName(names.get(event.getCreateBy()));
        if (event != null && see(COST, "confirmed", "operationTime")) row.setOperationTime(event.getCreateTime());
        return row;
    }

    /** 加载当前事件，不依赖同一秒的时间排序。 */
    private MpsCostEntity latest(Long id) {
        // 版本唯一索引支持倒序首条
        return costs.selectOne(Wrappers.lambdaQuery(MpsCostEntity.class).eq(MpsCostEntity::getMpsId, id)
                .orderByDesc(MpsCostEntity::getRevision).last("LIMIT 1"));
    }

    /** 根据制单实际选择的生产行、PO 和配色分码限制过滤 BOM -> 逐档核验原料范围。 */
    private Set<Long> requiredMaterials(MpsOrder doc) {
        if (doc.productionData == null || doc.productionData.materials() == null || doc.productionData.materials().isEmpty()) {
            return Set.of();
        }
        // 不允许从缺项提示探测未获授权的制单用料
        require(mps.authorized("requiredQty"));
        var rows = mpsLines.selectList(Wrappers.lambdaQuery(MpsLine.class).eq(MpsLine::getOrderId, doc.id));
        var ids = new HashSet<Long>();
        for (var archive : MaterialArchive.values()) {
            // 分单时只计入适用于本制单行且有用量的材料
            var applicable = doc.productionData.materials().stream()
                    .filter(m -> MaterialArchive.of(m.accessoryFlag()) == archive)
                    .filter(m -> !MpsService.allocate(m, rows).isEmpty())
                    .map(m -> m.materialId()).collect(Collectors.toSet());
            if (!applicable.isEmpty()) {
                require(visibleIds(archive.resource, applicable, null).containsAll(applicable));
                ids.addAll(applicable);
            }
        }
        return ids;
    }

    /** 复核当前权限 -> 识别真实核算来源 -> 输出实时试算和已确认依据的变动提示。 */
    @Transactional(readOnly = true)
    public MpsCostVO queryDetail(Long id) {
        // 查询前核验制单来源及审核状态
        authorize();
        var doc = mps.get(id, false);
        require(COST_STATES.contains(doc.status));
        // 读取最新版本与可见操作人姓名
        var last = latest(id);
        var row = header(doc, last, names(last == null ? List.of() : List.of(last)));
        // 核验全部实际来源，拒绝对部分来源试算
        var result = collect(doc);
        var refs = new ArrayList<>(result.sources());
        if (last != null && last.getConfirmed()) refs.addAll(last.getResult().sources());
        var access = accessible(refs);
        require(refs.stream().allMatch(r -> readable(r, access)));
        // 试算依据不作为权限凭证，关联只读用户没有操作入口
        calculate(result, row, requiredMaterials(doc));
        var fingerprint = fingerprint(result);
        row.setChanged(last != null && last.getConfirmed() && !last.getFingerprint().equals(fingerprint));
        row.setCanOperate(completeAccess() && mps.visibleOrderIds(false).contains(id));
        if (row.getCanOperate()) row.setFingerprint(fingerprint);
        // 列与动态值均按当前权限裁剪
        protect(row, true);
        design.fill(MPS, List.of(row));
        log.info("制单成本 - 试算, mpsId: {}", id);
        return row;
    }

    /** 查询版本历史 -> 复查往期来源的当前授权 -> 仅回放该次确认使用的值。 */
    @Transactional(readOnly = true)
    public List<MpsCostVO> queryHistory(Long id) {
        // 已撤销后即使原单退回草稿也可查历史
        authorize();
        require(allowed("mps:cost:history") && see(COST, "confirmed"));
        var doc = mps.get(id, false);
        // 历史版本与操作人一次加载
        var events = costs.selectList(Wrappers.lambdaQuery(MpsCostEntity.class)
                .eq(MpsCostEntity::getMpsId, id).orderByDesc(MpsCostEntity::getRevision));
        var names = names(events);
        var access = accessible(events.stream().flatMap(e -> e.getResult().sources().stream()).toList());
        var rows = new ArrayList<MpsCostVO>();
        for (var event : events) {
            // 未获授权的旧来源不再输出费用信息
            var row = header(doc, event, names);
            if (event.getResult().sources().stream().allMatch(r -> readable(r, access))) {
                calculate(event.getResult(), row, Set.of());
            }
            protect(row, true);
            rows.add(row);
        }
        return rows;
    }

    /**
     * 在制单结案事务内归集。重验来源与授权 -> 保留已确认版本或锁内试算 -> 追加未确认版本。
     * @param id 正在结案的制单主键
     * @param version 结案前的制单版本
     * @throws BusinessException 无权限、数据过期或依据缺失时整笔结案失败
     */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void collectOnClose(Long id, Integer version) {
        // 自动归集不借用制单结案权读取成本资料。
        RequestUtil.requireOpenRoute("GET /openapi/mps/cost/{id}");
        authorize();
        require(allowed("mps:order:close") && allowed("mps:cost:collect") && completeAccess());
        // 沿用人工确认的生产订单、制单和款号写入范围。
        var doc = mps.get(id, true);
        check(MpsService.APPROVED.equals(doc.status) && doc.version.equals(version), "制单已变化，请刷新后重试");
        var last = latest(id);
        boolean confirmed = last != null && last.getConfirmed();
        // 已确认时仅核实既有来源的访问权，不覆盖原核算口径。
        var result = confirmed ? last.getResult() : collect(doc);
        var access = accessible(result.sources());
        require(result.sources().stream().allMatch(r -> readable(r, access)));
        if (confirmed) return;
        // 不写入缺项或仅部分来源可见的成本快照。
        var trial = new MpsCostVO();
        calculate(result, trial, requiredMaterials(doc));
        check(trial.getIssues().isEmpty(), "无法归集成本，请先核对制单成本试算中的缺项");
        saveEvent(doc.id, last == null ? 1 : last.getRevision() + 1, false, true, result, fingerprint(result));
    }

    /** 检查来源与事件版本 -> 确认时重新试算并比对指纹，撤销时沿用原值 -> 锁内追加一次事件。 */
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public void append(MpsCostUpdateDTO input, boolean confirm) {
        // 写操作不扩大到只读关联范围
        authorize();
        require(allowed(confirm ? "mps:cost:confirm" : "mps:cost:revoke") && completeAccess());
        var doc = mps.get(input.getId(), true);
        require(COST_STATES.contains(doc.status));
        // 持有制单排他锁后重新读取事件状态，防止并发双写
        var last = latest(doc.id);
        validate(input, doc.version, last, confirm);
        // 与分摊建单共用制单锁，释放有效分摊前禁止撤销核算。
        if (!confirm) {
            requireOpenCost(doc.id, last.getRevision());
            shares.getObject().assertMpsFree(doc.id);
        }
        // 历史撤销不能把冲销后的新成本记成旧版本
        var result = confirm ? collect(doc) : last.getResult();
        var access = accessible(result.sources());
        require(result.sources().stream().allMatch(r -> readable(r, access)));
        if (confirm) {
            // 后端重新计算并拒绝缺项或旧的试算结果
            var trial = new MpsCostVO();
            calculate(result, trial, requiredMaterials(doc));
            check(trial.getIssues().isEmpty(), "核算依据不完整，请查看试算提示");
            check(fingerprint(result).equals(input.getFingerprint()), "核算依据已变化，请重新试算");
        }
        // 人工操作和结案归集使用同一修订序列。
        saveEvent(doc.id, input.getRevision() + 1, confirm, false, result,
                confirm ? input.getFingerprint() : last.getFingerprint());
    }

    /**
     * 在分摊审核、撤审、冲销及原确认撤销前检查当前制单核算结案。调用方已锁定制单。
     * @param id 制单
     * @param revision 对应确认修订
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void requireOpenCost(Long id, Integer revision) {
        // 无归集历史或已解结均沿用原业务规则，不能通过审批路径改变已结案的成本金额。
        check(!costs.closureActive(id, revision), "制单成本已结案，请先办理核算解结");
    }

    /** 无记录时同样核实制单、生产订单、款号及普通范围，不能以附加查看权读取归集金额。 */
    MpsOrder requireClosureScope(Long id, boolean lock) {
        authorize();
        require(completeAccess() && see(COST, "number") && mps.authorized("number"));
        var doc = mps.get(id, lock);
        if (!lock) {
            // 写入已经走普通范围并取得制单锁，读时额外验证这一张，不扫描其他制单。
            var byId = Wrappers.lambdaQuery(MpsOrder.class).select(MpsOrder::getId).eq(MpsOrder::getId, id);
            require(orders.selectOne(scopes.query(byId, DataScopeTypeEnum.MPS_ORDER,
                    MpsOrder::getDepartmentId, MpsOrder::getCreateBy)) != null);
        }
        return doc;
    }

    /**
     * 读取已确认成本的原始依据，独立核验费用来源、普通制单范围和跨档案授权。
     * @param id 已确认制单
     * @param lock 写入时先取得制单锁，再读最新确认修订
     * @param revision 仅历史回读指定修订，其余场景取末次有效确认
     * @return 原确认成本及其当前可用性，不使用实时试算金额替换
     */
    MpsCostVO closureBasis(Long id, boolean lock, Integer revision) {
        // 所有归集金额与明细必须同时可见，原确认版本也需核实全部实际来源。
        var doc = requireClosureScope(id, lock);
        if (revision == null) require(COST_STATES.contains(doc.status));
        var event = revision == null ? latest(id) : costs.selectOne(Wrappers.lambdaQuery(MpsCostEntity.class)
                .eq(MpsCostEntity::getMpsId, id).eq(MpsCostEntity::getRevision, revision));
        check(event != null && Boolean.TRUE.equals(event.getConfirmed()), "请先确认制单成本或刷新核算记录");
        var result = event.getResult();
        var access = accessible(result.sources());
        require(result.sources().stream().allMatch(row -> readable(row, access)));
        var basis = header(doc, event, Map.of());
        calculate(result, basis, Set.of());
        check(basis.getTotalAmount() != null && basis.getTotalQuantity() != null, "原核算依据不完整");
        // 历史和解结可保留旧依据。正向重新采集或结案时必须拒绝已变化的来源。
        if (revision == null && !costs.closureActive(id, event.getRevision())) {
            var actual = collect(doc);
            var current = accessible(actual.sources());
            require(actual.sources().stream().allMatch(row -> readable(row, current)));
            basis.setChanged(!event.getFingerprint().equals(fingerprint(actual)));
        }
        return basis;
    }

    /** 持有制单锁 -> 写入归集、确认或撤销的结果 -> 由制单修订唯一键防重。 */
    private void saveEvent(Long id, int revision, boolean confirmed, boolean collected, CostResultBO result, String digest) {
        // 插入新版本而非覆盖旧结果，数据库唯一键兜底
        var event = new MpsCostEntity();
        event.setMpsId(id);
        event.setConfirmed(confirmed);
        event.setCollected(collected);
        event.setRevision(revision);
        event.setFingerprint(digest);
        event.setResult(result);
        // 认领前校验实时会话，避免撤权窗口继续操作
        RequestUtil.verifyCurrentSession();
        check(costs.insert(event) == 1, "核算版本写入失败");
        log.info("制单成本 - 记录核算版本, mpsId: {}, revision: {}, collected: {}", id, revision, collected);
    }

    /** 核验制单和修订号 -> 验证当前状态允许目标动作。 */
    static void validate(MpsCostUpdateDTO input, Integer version, MpsCostEntity last, boolean confirm) {
        check(version.equals(input.getVersion()) && input.getRevision() == (last == null ? 0 : last.getRevision().intValue()),
                "制单或成本已变化，请刷新后重试");
        check((last != null && last.getConfirmed()) != confirm, confirm ? "已经确认，请先撤销" : "当前没有有效确认");
    }

    /** 标准条件及表头使用同一可见值，按实际十进制排序。 */
    static boolean matches(MpsCostQueryDTO query, MpsCostVO row) {
        if (query.getConfirmed() != null && !query.getConfirmed().equals(row.getConfirmed())) return false;
        if (query.getHeaderFilters() == null) return true;
        for (var f : query.getHeaderFilters()) {
            // 只从已裁剪的对象取值，拒绝空白列匹配
            if (!StringUtils.containsIgnoreCase(COLUMNS.get(f.getField()).apply(row), f.getTerm())) return false;
        }
        return true;
    }

    /** 复核筛选列的制单来源授权 -> 按受控主键分批查询 -> 对可见结果排序。 */
    private List<MpsCostVO> find(MpsCostQueryDTO query, boolean export) {
        // 过滤条件不能间接探测隐藏字段
        authorize();
        PageUtil.validateHeaders(query);
        check(query.getNoteSort() == null || query.getHeaderSort() == null && query.getSourceSort() == null, "只能指定一种排序");
        check(query.getSourceSort() == null && query.getSourceAsc() == null
                || StringUtils.isNotBlank(query.getSourceSort()) && query.getSourceAsc() != null
                && query.getHeaderSort() == null, "请选择一种排序并指定方向");
        if (StringUtils.isNotBlank(query.getKeyword())) require(see(COST, "number") && mps.authorized("number"));
        if (query.getConfirmed() != null) require(see(COST, "confirmed"));
        if (query.getStartDate() != null || query.getEndDate() != null) require(see(COST, "date") && mps.authorized("date"));
        check(query.getStartDate() == null || query.getEndDate() == null || !query.getEndDate().isBefore(query.getStartDate()),
                "开单日期范围不合法");
        // 导出不使用本人关联的扩展范围
        var ids = mps.visibleOrderIds(!export);
        var rows = new ArrayList<MpsCostVO>();
        for (int from = 0; from < ids.size(); from += 500) {
            // 每批限定 500 个已通过生产单和款号范围校验的制单
            var batch = ids.subList(from, Math.min(ids.size(), from + 500));
            var q = Wrappers.lambdaQuery(MpsOrder.class)
                    .select(MpsOrder::getId, MpsOrder::getVersion, MpsOrder::getNumber, MpsOrder::getDate, MpsOrder::getTotalQuantity)
                    .in(MpsOrder::getId, batch).in(MpsOrder::getStatus, COST_STATES)
                    .eq(query.getMpsId() != null, MpsOrder::getId, query.getMpsId())
                    .like(StringUtils.isNotBlank(query.getKeyword()), MpsOrder::getNumber, StringUtils.trim(query.getKeyword()))
                    .ge(query.getStartDate() != null, MpsOrder::getDate, query.getStartDate())
                    .le(query.getEndDate() != null, MpsOrder::getDate, query.getEndDate());
            if (StringUtils.isNotBlank(query.getExtensionFilter())) design.restrict(q, MPS, query.getExtensionFilter());
            // 读末次事件和其来源，不对未确认单逐个发起试算
            var docs = orders.selectList(q);
            if (docs.isEmpty()) continue;
            var eventIds = costs.latestIds(docs.stream().map(MpsOrder::getId).toList());
            List<MpsCostEntity> events = eventIds.isEmpty() ? List.of() : costs.selectByIds(eventIds);
            var latest = events.stream().collect(Collectors.toMap(MpsCostEntity::getMpsId, Function.identity()));
            var names = names(events);
            var access = accessible(events.stream().filter(MpsCostEntity::getConfirmed)
                    .flatMap(e -> e.getResult().sources().stream()).toList());
            for (var doc : docs) {
                // 未确认、已撤销或来源失权的制单不展示任何成本值
                var event = latest.get(doc.id);
                var row = header(doc, event, names);
                if (event != null && event.getConfirmed() && see(COST, "confirmed")
                        && event.getResult().sources().stream().allMatch(r -> readable(r, access))) {
                    calculate(event.getResult(), row, Set.of());
                }
                protect(row, false);
                if (matches(query, row)) rows.add(row);
            }
        }
        // 默认倒序，以主键作为同值稳定排序依据
        rows.sort(Comparator.comparing(MpsCostVO::getId).reversed());
        if (export || noteQuery(query)) attachNotes(rows);
        if (noteQuery(query)) {
            notes.restrict(NOTE, rows, MpsCostVO::getNote, query.getNoteFilter(), query.getNoteSort(), query.getNoteAsc());
        }
        // 只在导出或按来源排序时读取全部制单动态值，排序必须先于分页。
        if (export || query.getSourceSort() != null) {
            for (int start = 0; start < rows.size(); start += 500) {
                design.fill(MPS, rows.subList(start, Math.min(start + 500, rows.size())));
            }
        }
        if (query.getSourceSort() != null) {
            PageWorkbook.sortRows(rows, design.schema(MPS), query.getSourceSort(), query.getSourceAsc(), MpsCostVO::getExtensions);
        }
        var order = query.getHeaderSort();
        if (order != null) {
            // 金额和数量按精确小数比较，日期和文本按页面格式
            String key = order.getField();
            Comparator<String> comparator = key.endsWith("Amount") || key.equals("unitCost") || key.equals("totalQuantity")
                    ? Comparator.comparing(BigDecimal::new) : String.CASE_INSENSITIVE_ORDER;
            rows.sort(Comparator.comparing(COLUMNS.get(key), Comparator.nullsLast(order.getAsc() ? comparator : comparator.reversed())));
        }
        return rows;
    }

    /** 仅备注条件需要在分页前读取全部备注。 */
    private static boolean noteQuery(MpsCostQueryDTO query) {
        return StringUtils.isNotBlank(query.getNoteFilter()) || query.getNoteSort() != null || query.getNoteAsc() != null;
    }

    /** 不依赖末次核算事件，确认和撤销均保留制单行备注。 */
    private void attachNotes(List<MpsCostVO> rows) {
        var values = notes.read(NOTE, rows.stream().map(row -> row.getId().toString()).toList());
        rows.forEach(row -> row.setNote(values.get(row.getId().toString())));
    }

    /** 校验制单正式范围、款号及生产订单 -> 保存备注，不写核算版本。 */
    @Transactional(rollbackFor = Exception.class)
    public void saveNote(ReportNoteDTO input) {
        authorize();
        var doc = mps.get(input.getId(), true);
        require(COST_STATES.contains(doc.status));
        notes.save(NOTE, doc.id.toString(), input.getVersion(), input.getExtensions());
    }

    /** 核验分页边界 -> 截取匹配项 -> 补齐制单动态值。 */
    @Transactional(readOnly = true)
    public PageResult<MpsCostVO> queryPage(MpsCostQueryDTO query) {
        check(query.getPageNum() > 0 && query.getPageNum() <= 1000000 && query.getPageSize() > 0, "分页范围无效");
        var page = PageUtil.subListPage(query.getPageNum().intValue(), query.getPageSize().intValue(), find(query, false));
        page.setPageSize(query.getPageSize());
        page.setEmptyFlag(page.getList().isEmpty());
        if (query.getSourceSort() == null) design.fill(MPS, page.getList());
        if (!noteQuery(query)) attachNotes(page.getList());
        return page;
    }

    /** 核验导出权限 -> 读取全部匹配的可见核算结果 -> 按制单设计映射动态列。 */
    @Transactional(readOnly = true)
    public Sheet export(MpsCostQueryDTO query) {
        require(allowed("mps:cost:export") && allowed("mps:order:export"));
        var rows = find(query, true);
        check(!rows.isEmpty(), "没有符合条件的制单");
        // 按最终导出顺序读取已授权的制单头字段。
        var columns = new ArrayList<DynamicColumn>();
        for (var column : PageWorkbook.reportColumns(design.schema(MPS))) {
            // 同名扩展列用稳定编码区分
            var code = column.field().code();
            var values = new ArrayList<Object>(rows.size());
            for (var row : rows) {
                values.add(PageWorkbook.reportText(column, row.getExtensions() == null ? null : row.getExtensions().get(code)));
            }
            columns.add(new DynamicColumn(column.field().name() + " [" + code + "]", values));
        }
        columns.addAll(notes.columns(NOTE, rows.stream().map(MpsCostVO::getNote).toList()));
        return new Sheet(rows.stream().map(MpsCostExcelVO::from).toList(), columns);
    }
}
