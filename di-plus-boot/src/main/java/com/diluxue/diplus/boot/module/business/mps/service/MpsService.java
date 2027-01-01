package com.diluxue.diplus.boot.module.business.mps.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.cutting.service.CuttingPolicies;
import com.diluxue.diplus.boot.module.business.cutting.service.CuttingService;
import jakarta.annotation.Resource;
import org.springframework.context.annotation.Lazy;
import com.diluxue.diplus.boot.module.business.customer.dao.CustomerArchiveDao;
import com.diluxue.diplus.boot.module.business.customer.domain.entity.CustomerArchiveEntity;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationDocumentDao;
import com.diluxue.diplus.boot.module.business.cost.dao.MpsCostDao;
import com.diluxue.diplus.boot.module.business.cost.service.MpsCostPolicies;
import com.diluxue.diplus.boot.module.business.cost.service.MpsCostService;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.ObjectProvider;
import com.diluxue.diplus.boot.module.business.finished.dao.FinishedInspectionDao;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.mps.domain.dto.MpsQueryDTO;
import com.diluxue.diplus.boot.module.business.mps.dao.*;
import com.diluxue.diplus.boot.module.business.mps.domain.dto.MpsUpdateDTO;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.*;
import com.diluxue.diplus.boot.module.business.mps.domain.vo.MpsExcelVO;
import com.diluxue.diplus.boot.module.business.mps.domain.vo.MpsVO;
import com.diluxue.diplus.boot.module.business.notice.dao.NoticeDao;
import com.diluxue.diplus.boot.module.business.order.dao.*;
import com.diluxue.diplus.boot.module.business.order.domain.entity.*;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.order.service.OrderRules;
import com.diluxue.diplus.boot.module.business.order.service.impl.ProductionSourceBinding;
import com.diluxue.diplus.boot.module.business.process.operation.dao.ProcessOperationDao;
import com.diluxue.diplus.boot.module.business.process.operation.domain.entity.ProcessOperationEntity;
import com.diluxue.diplus.boot.module.business.product.item.dao.*;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.*;
import com.diluxue.diplus.boot.module.business.product.route.dao.*;
import com.diluxue.diplus.boot.module.business.product.route.domain.entity.*;
import com.diluxue.diplus.boot.module.business.stock.dao.StockLineDao;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import static com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum.MPS_ORDER;
import static java.math.BigDecimal.ZERO;

/**
 * 生产制单的下达、核量和技术资料。生产订单是分单互斥锁，按生产行核算，不占库存。
 * 下游先锁生产单，再锁制单，最后锁自己的单据。所有数量均从来源反查。
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class MpsService {
    public static final List<String> TRANSITIONS = List.of("approve","unapprove","allowCut","cancelCut",
            "close","reopen","void","delete");
    public static final String DRAFT = "DRAFT", APPROVED = "APPROVED", CLOSED = "CLOSED", VOID = "VOID";
    private static final String RESOURCE = "mpsOrder", ORDER = "productionOrder", LINE = "productionOrderLine";
    /** 全单下达、反向制单及工作簿整单建档均需填写的字段。 */
    private static final List<String> ISSUE_FIELDS = List.of("productionId", "date", "dueDate", "lines", "productionLineId", "quantity");
    private static final String BOM = "productionOrderBom", ITEM = "productItem", OP = "processOperation";
    private static final String EXPIRED = "单据已变化，请刷新后重试";
    /** 下游选择器最多同时提供的制单数，继续检索时可指定生产单或制单号。 */
    private static final int EXECUTION_LIMIT = 50;
    /** 单张制单配码行数与手工新增 DTO 保持一致。 */
    private static final int MAX_ISSUE_LINES = 500;
    /** 每批制单数量与按主单发送通知的上限一致。 */
    private static final int MAX_BATCH = 100;
    private final MpsOrderDao orders;
    private final MpsLineDao lines;
    private final MpsStepDao steps;
    private final TradeOrderDao production;
    private final OrderLineDao sourceLines;
    private final ProductionBomDao boms;
    private final ProductionMeasurementDao measures;
    private final ProductItemDao styles;
    private final ProductItemColorDao colors;
    private final ProductItemSizeDao sizes;
    private final MaterialItemDao materials;
    private final ProductItemTechDao tech;
    private final ProductItemTechVersionDao techVersions;
    private final ProductItemTechLineDao techLines;
    private final ProductItemRouteDao routes;
    private final ProductItemRouteHeaderDao headers;
    private final ProcessOperationDao operations;
    private final NoticeDao notices;
    private final SupplyDao supplies;
    private final CooperationDocumentDao cooperation;
    private final StockLineDao stock;
    private final MpsCostDao costs;
    /** 成本试算依赖制单范围校验，延迟取服务以避免构造循环。 */
    private final ObjectProvider<MpsCostService> costService;
    @Resource
    @Lazy
    private CuttingService cutting;
    private final FinishedInspectionDao inspections;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final FieldAccess fields;
    private final SnowflakeIdGenerator ids;
    private final BizNoUtil numbers;
    private final PageDesignService design;
    private final MpsAudit audit;
    /** 公司自动化开关和编号模式。 */
    private final AutomationService automation;
    /** 客户按子款下达开关。 */
    private final CustomerArchiveDao customers;
    /** 套装组成和配码换算。 */
    private final MpsSuitService suits;

    /** 领料通知引用已审制单时按生产行与 BOM 组合核算用量。 */
    public record Bom(Long bomId, Long styleLineId, BigDecimal quantity) {}
    /** 下游所需最少信息，不提供工价及技术资料。 */
    public record Source(Long id, String number, Long productionId, List<Bom> materials) {}

    static void check(boolean valid, String message) {
        if (!valid) throw new BusinessException(UserErrorCode.PARAM_ERROR, message);
    }

    private static void permit(boolean allowed) {
        if (!allowed) throw new BusinessException(UserErrorCode.NO_PERMISSION, "请检查制单、生产来源及字段授权");
    }

    private static boolean granted(String key) {
        var user = RequestUtil.getRequestUser();
        var rights = RequestUtil.getUserPermission();
        return user != null && Boolean.TRUE.equals(user.getAdministratorFlag())
                || rights != null && rights.getPermissionList() != null && rights.getPermissionList().contains(key);
    }

    private boolean view(String resource, String... keys) {
        return Arrays.stream(keys).allMatch(key -> fields.canView(resource, key));
    }

    /** 工序动态筛选和明细投影共用工序组及来源档案的查看条件。 */
    public static boolean canViewSteps(FieldAccess access) {
        return access.canView(RESOURCE,"steps") && granted("process:operation:query")
                && access.canView(OP,"name") && access.canView(OP,"status") && access.canView(OP,"checkState");
    }

    /** 制单字段必须同时具备当前业务字段权及来源授权。 */
    public boolean authorized(String key) {
        if ("productionNo".equals(key)) return authorized("productionId");
        if ("operationName".equals(key)) return authorized("operationId");
        if ("steps".equals(key)) return canViewSteps(fields);
        if (!view(RESOURCE,key)) return false;
        return switch (key) {
            case "productionId" -> granted("order:productionorder:query") && view(ORDER,"orderNo","status","adjustmentStatus");
            case "lines" -> view(ORDER,"lines") && granted("product:item:query") && view(ITEM,"code") && view(LINE,"itemId");
            case "productionLineId","itemId","lineRemark" -> authorized("lines");
            case "itemCode" -> authorized("lines") && view(LINE,"itemCode");
            case "itemName" -> authorized("lines") && view(ITEM,"name") && view(LINE,"itemName");
            case "color","sizeName" -> authorized("lines") && view(LINE,key) && view(ITEM,key.equals("color")?"colors":"sizes");
            case "po" -> authorized("lines") && view(LINE,key);
            case "quantity","orderQuantity" -> authorized("lines") && view(LINE,"quantity");
            case "totalQuantity" -> authorized("quantity");
            case "used" -> authorized("quantity") && authorized("orderQuantity");
            case "available" -> authorized("used");
            case "productionRemark","packingRemark" -> view(ORDER,key);
            case "operationId","stepRemark" -> authorized("steps");
            case "operationCode" -> authorized("steps") && view(OP,"code");
            case "workHours","price" -> authorized("steps") && view(OP,key);
            case "materials" -> authorized("lines") && view(ORDER,"productionBom") && view(BOM,"materialId","itemId");
            case "materialCode","materialName","specName","unitName","usageName","colorNumber","styleColor",
                    "styleSize","lossRate" -> authorized("materials") && view(BOM,key)
                    && (!"styleColor".equals(key) || authorized("color"))
                    && (!"styleSize".equals(key) || authorized("sizeName"));
            case "singleQty" -> authorized("materials") && view(BOM,"quantity");
            case "requiredQty" -> authorized("singleQty") && authorized("quantity") && authorized("lossRate")
                    && authorized("styleColor") && authorized("styleSize") && authorized("po") && view(BOM,"po");
            case "measurements" -> authorized("lines") && view(ORDER,key) && view("productionOrderMeasurement","itemId");
            case "position" -> authorized("measurements") && view("productionOrderMeasurement",key) || authorized("crafts");
            case "method","sizeCode","value","tolerance" -> authorized("measurements") && view("productionOrderMeasurement",key);
            case "crafts","instruction" -> authorized("lines") && view(ITEM,"crafts");
            case "routes" -> authorized("lines") && granted("product:route:query") && view("productItemRoute","checkState");
            case "patternCode","patternName","craftRemark","routePrice" -> authorized("routes")
                    && view("productItemRoute","routePrice".equals(key)?"price":key);
            case "packs" -> authorized("lines") && granted("product:item:techQuery") && view("productItemTechBox","approvedFlag");
            case "packName","pieces","boxLength","boxWidth","boxHeight","boxWeight" -> authorized("packs")
                    && view("productItemTechBox","packName".equals(key)?"name":key);
            default -> true;
        };
    }

    private void require(String action) {
        permit(granted("mps:order:query") && granted("mps:order:" + action) && authorized("productionId") && authorized("lines"));
    }

    private void transfer() {
        require("add");
        require("transfer");
        permit(granted("order:productionorder:transfer"));
    }

    private void writable(String key, boolean add) {
        permit(authorized(key) && fields.canEdit(add ? RESOURCE + "Create" : RESOURCE,key));
    }

    private LambdaQueryWrapper<MpsOrder> scope(boolean read) {
        require("query");
        var q = Wrappers.lambdaQuery(MpsOrder.class);
        return read ? scopes.read(q,MPS_ORDER,MpsOrder::getDepartmentId,MpsOrder::getCreateBy)
                : scopes.query(q,MPS_ORDER,MpsOrder::getDepartmentId,MpsOrder::getCreateBy);
    }

    private LambdaQueryWrapper<TradeOrderEntity> productionScope(boolean active) {
        var q = Wrappers.lambdaQuery(TradeOrderEntity.class).eq(TradeOrderEntity::getKind, OrderKind.PRODUCTION_ORDER.name());
        if (active) q.in(TradeOrderEntity::getStatus,APPROVED,"FINANCED")
                .and(c -> c.isNull(TradeOrderEntity::getAdjustmentStatus).or().ne(TradeOrderEntity::getAdjustmentStatus,"PENDING"));
        return scopes.query(q,OrderKind.PRODUCTION_ORDER.scope, TradeOrderEntity::getDepartmentId);
    }

    private TradeOrderEntity parent(Long id, boolean active, boolean lock) {
        check(id != null,"请选择生产订单");
        var q = productionScope(active).eq(TradeOrderEntity::getId,id);
        if (lock) q.last("FOR UPDATE");
        var row = production.selectOne(q);
        check(row != null, active ? "生产订单不可用，请核对范围、审核和调整状态" : "生产订单不可见");
        return row;
    }

    /** 只读候选或历史回显按当前授权查找，不取来源锁。 */
    private Set<Long> visibleStyles(Collection<Long> keys) {
        return visibleStyles(keys, false);
    }

    /**
     * 执行流程：空集合短路 -> 解析款号原始范围及阶段 -> 写入时按主键顺序当前读。
     * @param keys 从实际生产行或制单配码取得的主键
     * @param lock 是否在当前事务持有来源共享锁
     * @return 可见集合，写入方须核验所有实际来源都在集合内
     */
    private Set<Long> visibleStyles(Collection<Long> keys, boolean lock) {
        if (keys.isEmpty()) return Set.of();
        // 防止预览与实际下达之间已转为无权款类，避免携带旧快照越权转单。
        var q = Wrappers.lambdaQuery(ProductItemEntity.class).select(ProductItemEntity::getId)
                .in(ProductItemEntity::getId, keys).orderByAsc(lock, ProductItemEntity::getId);
        // 款号只取操作范围，不引入只读关联。
        return styles.selectList(scopes.query(q, DataScopeTypeEnum.PRODUCT_ITEM, ProductItemEntity::getDepartmentId)
                .last(lock, "FOR SHARE")).stream().map(ProductItemEntity::getId).collect(Collectors.toSet());
    }

    private List<MpsLine> children(Long id) {
        return lines.selectList(Wrappers.lambdaQuery(MpsLine.class).eq(MpsLine::getOrderId,id).orderByAsc(MpsLine::getSeq));
    }

    private List<MpsStep> processes(Long id) {
        return steps.selectList(Wrappers.lambdaQuery(MpsStep.class).eq(MpsStep::getOrderId,id).orderByAsc(MpsStep::getSeq));
    }

    private MpsOrder find(Long id, boolean read, boolean lock) {
        var q = scope(read).eq(MpsOrder::getId,id);
        if (lock) q.last("FOR UPDATE");
        var doc = orders.selectOne(q);
        check(doc != null,"生产制单不存在或不可见");
        return doc;
    }

    /** 来源范围收窄后，历史单据及批量操作也必须复核来源。 */
    public MpsOrder get(Long id, boolean lock) {
        var doc = find(id,!lock,false);
        parent(doc.productionId,false,lock);
        if (lock) doc = find(id,false,true);
        var rows = children(id);
        var keys = styleKeys(rows);
        if (doc.splitItemId != null) permit(suitVisible());
        permit(!keys.isEmpty() && visibleStyles(keys, lock).containsAll(keys));
        return doc;
    }

    private static void put(Map<String,Object> result, String key, Object value) {
        if (value != null) result.put(key,value instanceof BigDecimal decimal ? decimal.stripTrailingZeros().toPlainString()
                : value instanceof java.time.LocalDateTime time ? time.toString().replace('T',' ') : value.toString());
    }

    private void show(Map<String,Object> result, String key, Object value) {
        if (authorized(key)) put(result,key,value);
    }

    private Map<String,Object> option(TradeOrderEntity row) {
        Map<String,Object> result = new LinkedHashMap<>();
        put(result,"id",row.getId());
        put(result,"value",row.getId());
        put(result,"orderNo",row.getOrderNo());
        put(result,"label",row.getOrderNo());
        result.put("version",row.getVersion());
        if (view(ORDER,"deliveryDate") && authorized("dueDate")) put(result,"deliveryDate",row.getDeliveryDate());
        return result;
    }

    /** 来源候选仅显示有权生产订单。 */
    public List<Map<String,Object>> options(String keyword,Long id) {
        transfer();
        var q = productionScope(true).select(TradeOrderEntity::getId,TradeOrderEntity::getVersion,
                TradeOrderEntity::getOrderNo,TradeOrderEntity::getDeliveryDate)
                .eq(id != null,TradeOrderEntity::getId,id)
                .like(keyword != null && !keyword.isBlank(),TradeOrderEntity::getOrderNo,keyword)
                .orderByDesc(TradeOrderEntity::getId).last("LIMIT 100");
        return production.selectList(q).stream().map(this::option).toList();
    }

    private Map<Long,OrderLineEntity> productionLines(Long id) {
        var rows = sourceLines.selectList(Wrappers.lambdaQuery(OrderLineEntity.class)
                .eq(OrderLineEntity::getOrderId,id).orderByAsc(OrderLineEntity::getPositionNo));
        var visible = visibleStyles(rows.stream().map(OrderLineEntity::getItemId).filter(Objects::nonNull).distinct().toList());
        Map<Long,OrderLineEntity> byId = new LinkedHashMap<>();
        for (var row : rows) if (row.getItemId() != null && visible.contains(row.getItemId())) byId.put(row.getId(),row);
        return byId;
    }

    /** 同时复核原套装和实际子款，任一款号越权时拒绝整张制单。 */
    private static Set<Long> styleKeys(Collection<MpsLine> rows) {
        // 普通制单仅有实际生产款号。
        var keys = rows.stream().map(MpsLine::getItemId).collect(Collectors.toSet());
        rows.stream().map(MpsLine::getSetItemId).filter(Objects::nonNull).forEach(keys::add);
        return keys;
    }

    /** 全范围核量。仅在同源草稿、有修改权限时排除本单；不返回其他制单内容。 */
    private Map<Long,BigDecimal> occupied(Long productionId, Long excludeId) {
        var keys = orders.selectList(Wrappers.lambdaQuery(MpsOrder.class).select(MpsOrder::getId)
                .eq(MpsOrder::getProductionId,productionId).ne(MpsOrder::getStatus,VOID)
                .ne(excludeId!=null,MpsOrder::getId,excludeId)).stream().map(MpsOrder::getId).toList();
        if (keys.isEmpty()) return Map.of();
        return occupiedSets(lines.selectList(Wrappers.lambdaQuery(MpsLine.class)
                .select(MpsLine::getProductionLineId,MpsLine::getQuantity,MpsLine::getPiecesPerSet)
                .in(MpsLine::getOrderId,keys)));
    }

    /**
     * 按原套装计量。普通行沿用下达件数 → 子款按下达时用量折回套数。
     * @param row 制单配码
     * @return 用于生产订单和套装物料的数量
     */
    private static BigDecimal setQuantity(MpsLine row) {
        return row.piecesPerSet == null ? row.quantity : row.quantity.divide(BigDecimal.valueOf(row.piecesPerSet));
    }

    /**
     * 计算普通制单可用余额。普通分批累加 → 同一来源的不同子款共用一次整套占用。
     * @param rows 生效的制单配码
     * @return 按生产行归集的套数
     */
    public static Map<Long, BigDecimal> occupiedSets(List<MpsLine> rows) {
        // 即使不完整拆单，也不可再从普通入口重复下达整套。
        var split = new HashMap<Long, BigDecimal>();
        var whole = new HashMap<Long, BigDecimal>();
        for (var row : rows) {
            if (row.piecesPerSet == null) whole.merge(row.productionLineId, row.quantity, BigDecimal::add);
            else split.merge(row.productionLineId, setQuantity(row), BigDecimal::max);
        }
        split.forEach((key, qty) -> whole.merge(key, qty, BigDecimal::add));
        return whole;
    }

    /**
     * 下游整套执行排除已拆单的生产行。按调用方已核权的行主键 → 全范围检查有效子单 → 只回传输入主键的子集。
     * @param productionLineIds 已验证范围的生产行，写入场景须先锁定生产单
     * @return 存在有效子单的生产行
     */
    public Set<Long> splitProductionLines(Set<Long> productionLineIds) {
        if (productionLineIds.isEmpty()) return Set.of();
        // 跨部门占用同样生效，禁止把制单详情或实际数量暴露给调用方。
        var matched = lines.selectList(Wrappers.lambdaQuery(MpsLine.class)
                .select(MpsLine::getProductionLineId, MpsLine::getOrderId)
                .in(MpsLine::getProductionLineId, productionLineIds).isNotNull(MpsLine::getSetItemId));
        if (matched.isEmpty()) return Set.of();
        // 作废和逻辑删除后释放。已结案制单仍保留来源占用。
        var active = orders.selectList(Wrappers.lambdaQuery(MpsOrder.class).select(MpsOrder::getId)
                .in(MpsOrder::getId, matched.stream().map(MpsLine::getOrderId).distinct().toList())
                .ne(MpsOrder::getStatus, VOID)).stream().map(MpsOrder::getId).collect(Collectors.toSet());
        return matched.stream().filter(row -> active.contains(row.orderId))
                .map(MpsLine::getProductionLineId).collect(Collectors.toSet());
    }

    /**
     * 已拆子款的配码与折算件数不可手工改写。核对行主键、件数 → 允许备注与动态列继续编辑。
     * @param patches 调用方提供的行修改，可为空
     * @param rows 已保存的子件配码
     */
    static void checkSplitPatch(List<MpsUpdateDTO.Line> patches, List<MpsLine> rows) {
        if (patches == null) return;
        // 拒绝移除、增加、替换、重复提交或篡改拆出的配码。
        var quantities = rows.stream().collect(Collectors.toMap(MpsLine::getId, MpsLine::getQuantity));
        for (var patch : patches) {
            var previous = quantities.remove(patch.id());
            check(previous != null && (patch.quantity() == null || previous.compareTo(patch.quantity()) == 0),
                    "子款配码和件数由套装组成确定，不能直接更改");
        }
        check(quantities.isEmpty(), "不可删除已拆出的子款配码");
    }

    /**
     * 复核独立子件额度。核对来源套装 → 冻结用量换算 → 按制单子款核实逐行件数。
     * @param doc 本次下达或审批的制单
     * @param rows 制单配码
     * @param available 可见生产行
     * @return 以最终生产款号为单位的件数
     */
    private BigDecimal validateDocument(MpsOrder doc, List<MpsLine> rows, Map<Long, OrderLineEntity> available) {
        if (doc.splitItemId == null) return validate(rows, available, occupied(doc.productionId, doc.id));
        // 普通制单占用整套，其他独立子款不消耗当前子款额度。
        var used = allocations(doc.productionId, doc.id);
        var expected = new LinkedHashMap<Long, OrderLineEntity>();
        for (var row : rows) {
            // 必须仍属于同一生产款号和同一生产行。档案后来调整不回写历史配码。
            var source = available.get(row.productionLineId);
            check(source != null && doc.splitItemId.equals(row.itemId) && source.getItemId().equals(row.setItemId)
                    && row.piecesPerSet != null && row.piecesPerSet > 0 && row.setSkuId != null && row.childSkuId != null
                    && setQuantity(row).compareTo(source.getQuantity()) == 0, "生产行或套装用量已变化，请重新下达");
            check(!occupiedBy(used.get(row.productionLineId), row.itemId), "该生产行已下达整套或本子款");
            // 使用原校验器继续复核正整数、同一款号、来源唯一和总量上限。
            var converted = new OrderLineEntity();
            converted.setItemId(doc.splitItemId);
            converted.setQuantity(row.quantity);
            expected.put(source.getId(), converted);
        }
        return validate(rows, expected, Map.of());
    }

    /** 同一生产行已有整套制单或相同子款时不可再下达。 */
    static boolean occupiedBy(List<MpsLine> rows, Long childId) {
        return rows != null && rows.stream().anyMatch(row -> row.setItemId == null || childId.equals(row.itemId));
    }

    /**
     * 全范围读取占用键，不返回其他制单详情。锁定订单后执行 → 排除本张草稿 → 按实际生产行分组。
     * @param productionId 生产订单
     * @param excludeId 审批或编辑时排除的本单
     * @return 生产行到占用款号的对应关系
     */
    private Map<Long, List<MpsLine>> allocations(Long productionId, Long excludeId) {
        // 其他部门的已审单、草稿和已结案单同样消耗本来源额度。
        var keys = orders.selectList(Wrappers.lambdaQuery(MpsOrder.class).select(MpsOrder::getId)
                .eq(MpsOrder::getProductionId, productionId).ne(MpsOrder::getStatus, VOID)
                .ne(excludeId != null, MpsOrder::getId, excludeId)).stream().map(MpsOrder::getId).toList();
        if (keys.isEmpty()) return Map.of();
        return lines.selectList(Wrappers.lambdaQuery(MpsLine.class)
                .select(MpsLine::getProductionLineId, MpsLine::getItemId, MpsLine::getSetItemId)
                .in(MpsLine::getOrderId, keys)).stream().collect(Collectors.groupingBy(MpsLine::getProductionLineId));
    }

    private Map<String,Object> line(MpsLine row, OrderLineEntity original, Map<Long,BigDecimal> used) {
        Map<String,Object> out = new LinkedHashMap<>();
        put(out,"id",row.id);
        show(out,"productionLineId",row.productionLineId);
        show(out,"itemId",row.itemId);
        show(out,"itemCode",row.itemCode);
        show(out,"itemName",row.itemName);
        show(out,"po",row.po);
        show(out,"color",row.color);
        show(out,"sizeName",row.sizeName);
        show(out,"quantity",row.quantity);
        show(out,"lineRemark",row.lineRemark);
        if (row.rowExtensions != null) out.put("rowExtensions",row.rowExtensions);
        if (original != null && row.setItemId != null) {
            // 子款按件展示；其他子件的件数不影响本组成的独立额度。
            show(out,"orderQuantity",row.quantity);
            show(out,"used",ZERO);
            show(out,"available",row.quantity);
        } else if (original != null) {
            var taken = used.getOrDefault(original.getId(),ZERO);
            show(out,"orderQuantity",original.getQuantity());
            show(out,"used",taken);
            show(out,"available",original.getQuantity().subtract(taken).max(ZERO));
        }
        return out;
    }

    static MpsLine from(OrderLineEntity original) {
        var row = new MpsLine();
        row.productionLineId = original.getId();
        row.itemId = original.getItemId();
        row.itemCode = original.getItemCode();
        row.itemName = original.getItemName();
        row.color = original.getColor();
        row.sizeName = original.getSizeName();
        row.po = original.getPo();
        return row;
    }

    /**
     * 生产订单保存时冻结套装组成和规格对照，验证订单用料子款。
     * @param row 本次保存的生产订单
     * @param old 历史状态，新增时为空
     * @param source 已核验生产行
     */
    public void freezeSuit(TradeOrderEntity row, TradeOrderEntity old, List<OrderLineEntity> source) {
        // 只有新增、首次补齐或重选来源款号时更新，普通备注改动保留历史用量。
        var keys = source.stream().map(OrderLineEntity::getItemId).collect(Collectors.toSet());
        var prior = old == null ? null : old.getSuitData();
        // 只对新加入的套装取新档案；订单原有组成不随档案用量和排序变化。
        var existing = prior == null ? List.<TradeOrderEntity.SuitPart>of() : prior.parts().stream()
                .filter(part -> keys.contains(part.setItemId())).toList();
        var latest = suits.freeze(keys).parts();
        var parts = retainSuit(existing, latest);
        // 只锁新组成或新增规格关系，旧快照不按当前档案重绑。
        suits.lockChangedParts(existing, parts);
        var data = new TradeOrderEntity.SuitData(parts);
        row.setSuitData(data);
        // 客户端不可把其他套装的子款用作本单物料归属。
        var children = new HashSet<Long>();
        for (var bom : rows(row.getProductionBom())) {
            if (bom.getChildItemId() == null) continue;
            permit(granted("product:item:query") && view(ITEM, "parts", "code") && view(BOM, "childItemId", "itemId"));
            check(data.parts().stream().anyMatch(part -> part.setItemId().equals(bom.getItemId())
                    && part.childItemId().equals(bom.getChildItemId())), "用料所属子款必须来自本行套装组成");
            children.add(bom.getChildItemId());
        }
        // 使用当前读整批复核指定子款，防止按行读取时越过来源转款。
        if (!children.isEmpty()) permit(visibleStyles(children, true).containsAll(children));
    }

    /**
     * 保留原订单用量和已有规格。仅补未冻结的规格 → 新加入的套装取当前有效组成。
     * @param existing 订单仍包含的套装
     * @param latest 当前全部来源款号的档案组成
     * @return 冻结后的组成，档案改绑已有规格不改变历史对照
     */
    static List<TradeOrderEntity.SuitPart> retainSuit(List<TradeOrderEntity.SuitPart> existing,
                                                      List<TradeOrderEntity.SuitPart> latest) {
        var result = new ArrayList<TradeOrderEntity.SuitPart>();
        var priorSets = existing.stream().map(TradeOrderEntity.SuitPart::setItemId).collect(Collectors.toSet());
        var byId = latest.stream().collect(Collectors.toMap(TradeOrderEntity.SuitPart::id, Function.identity()));
        for (var part : existing) {
            var current = byId.get(part.id());
            if (current == null || !current.childItemId().equals(part.childItemId())) {
                result.add(part);
                continue;
            }
            var mapped = part.mappings().stream().map(TradeOrderEntity.SuitPair::setSkuId).collect(Collectors.toSet());
            var pairs = new ArrayList<>(part.mappings());
            current.mappings().stream().filter(pair -> !mapped.contains(pair.setSkuId())).forEach(pairs::add);
            result.add(new TradeOrderEntity.SuitPart(part.id(), part.setItemId(), part.childItemId(),
                    part.quantity(), part.primaryFlag(), part.sortOrder(), pairs));
        }
        latest.stream().filter(part -> !priorSets.contains(part.setItemId())).forEach(result::add);
        return result;
    }

    /** 拆单必须可识别子件、用量来源与配码，不能借下游选择器读取受限款色码。 */
    private boolean suitVisible() {
        return view(ITEM, "setFlag", "parts", "mappings", "skus", "colors", "sizes")
                && view("productSku", "disabledFlag")
                && authorized("itemId") && authorized("itemCode") && authorized("itemName")
                && authorized("color") && authorized("sizeName") && authorized("quantity");
    }

    /**
     * 读取完整生产单。校验转单、字段与范围 → 读取全部生产行 → 拒绝遗漏不可见来源。
     * @param owner 已锁定或已核验的生产订单
     * @param lock 下达时锁定所有关联生产行
     * @return 生产订单的全部配码，保留 PO 及行的原始顺序
     */
    private List<OrderLineEntity> fullSource(TradeOrderEntity owner, boolean lock) {
        transfer();
        permit(authorized("status") && authorized("productionLineId") && authorized("available")
                && authorized("quantity") && view(ORDER, "deliveryDate"));
        // 套装组成和普通下达均需复核创建该单及关联明细的字段权限。
        for (var key : ISSUE_FIELDS) {
            writable(key, true);
        }
        return checkedSourceLines(owner, lock);
    }

    /** 下达和调量均核对完整生产配码及所有款号的操作范围，修改已有制单不借用新增权限。 */
    private List<OrderLineEntity> checkedSourceLines(TradeOrderEntity owner, boolean lock) {
        var query = Wrappers.lambdaQuery(OrderLineEntity.class).eq(OrderLineEntity::getOrderId, owner.getId())
                .orderByAsc(OrderLineEntity::getPositionNo, OrderLineEntity::getId);
        if (lock) query.last("FOR UPDATE");
        var source = sourceLines.selectList(query);
        check(!source.isEmpty() && source.stream().allMatch(r -> r.getItemId() != null && r.getQuantity() != null
                && r.getQuantity().signum() > 0 && r.getQuantity().stripTrailingZeros().scale() <= 0),
                "生产订单缺少有效配码，套数必须为正整数");
        var keys = source.stream().map(OrderLineEntity::getItemId).collect(Collectors.toSet());
        permit(visibleStyles(keys, lock).containsAll(keys));
        return source;
    }

    /**
     * 预览可手动选择的组成。逐字段核权 → 按套装分组 → 核对其他部门下达和整套执行。
     * @param productionId 生产订单主键
     * @return 包含已占用标识的子款候选，不公开已占用的单号、人员和数量
     */
    public List<MpsVO.SuitOption> querySuitCandidates(Long productionId) {
        require("suit");
        transfer();
        permit(suitVisible());
        var owner = parent(productionId, true, false);
        var parts = suits.parts(fullSource(owner, false), owner.getSuitData(), false);
        var used = allocations(productionId, null);
        // suitVisible 已复核子款字段、来源关系及款号范围。开放应用仍按原有选项读取。
        boolean showKey = RequestUtil.getInterfaceEntry() == ApiEntryEnum.ADMIN && RequestUtil.getOpenAccount() == null;
        // 组成行和子款身份分离，提交仍使用原关系主键。
        return parts.stream().map(part -> {
            // 同一套装的每个组成只能按全量下达一次。
            var occupied = part.rows().stream().anyMatch(row -> occupiedBy(used.get(row.getId()), part.child().getId()));
            return new MpsVO.SuitOption(part.relation().getId().toString(), part.rows().getFirst().getItemCode(),
                    part.child().getCode(), part.child().getName(), part.quantity().stripTrailingZeros().toPlainString(),
                    occupied, showKey ? part.child().getId().toString() : null);
        }).toList();
    }

    /**
     * 手动勾选套装组成下达。锁定生产单 → 核验来源版本 → 按用户选项生成并按需审核。
     * @param input 订单、版本、组成主键、后缀方式及审核选项
     * @return 制单主键，失败整批回滚
     */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public List<String> createSuitOrders(MpsUpdateDTO.Suit input) {
        require("suit");
        transfer();
        permit(suitVisible());
        var owner = parent(input.productionId(), true, true);
        check(Objects.equals(input.productionVersion(), owner.getVersion()), "生产订单已变化，请重新选择");
        var source = fullSource(owner, true);
        return dispatch(owner, source, input, false, true);
    }

    /**
     * 生产单列表的下达入口。校验来源和审核权 -> 固定加锁顺序 -> 按单、款、色下达 -> 原事务通知。
     * @param input 已审核的生产单和预览时版本，单个来源可限定颜色组
     * @return 制单主键，任一组占用、越权或超量均回滚整个请求
     */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public List<String> createBatch(MpsUpdateDTO.Batch input) {
        // 勾选和批量执行使用独立授权，不允许借批量接口绕过原目标的创建权。
        require("batch");
        transfer();
        // 校验来源去重与选色范围，避免同一单据重复执行或跨单混用行键。
        var selected = input.orders().stream().sorted(Comparator.comparing(MpsUpdateDTO.Transition::id)).toList();
        check(selected.stream().map(MpsUpdateDTO.Transition::id).distinct().count() == selected.size(), "生产订单重复，请重新选择");
        check(input.lineIds() == null || selected.size() == 1 && input.byColor(), "仅单张生产订单分色下达时可指定颜色");
        if (input.autoApprove()) {
            // 审核指令不隐含在批量下达权中。
            require("approve");
            RequestUtil.requireOpenRoute("POST /openapi/mps/order/transitions/approve");
        }
        // 各生产单独立分组，只有完整成功才交给动作通知和前端。
        var result = new ArrayList<String>();
        for (var item : selected) {
            // 先锁来源后读配码，任何过期版本都不自动改用新单执行。
            var owner = parent(item.id(), true, true);
            check(Objects.equals(item.version(), owner.getVersion()), "生产订单已变化，请重新选择");
            // 只从原生产单取得款号、颜色、数量和交期，严禁客户端改写配码。
            result.addAll(issueRegular(owner, fullSource(owner, true), input.byColor(), input.lineIds(), input.autoApprove()));
            check(result.size() <= MAX_BATCH, "一次最多下达 100 张制单，请分批选择生产订单或颜色");
        }
        // 批量创建不经过单张制单控制器，逐张记录业务动作后只通知一次。
        var generated = result.stream().map(Long::valueOf).toList();
        design.notifySuccess(RESOURCE, "create", generated);
        if (input.autoApprove()) design.notifySuccess(RESOURCE, "approve", generated);
        // 只记录数量，避免在日志披露单号和配码。
        log.info("生产制单 - 批量下达, count: {}", result.size());
        return result;
    }

    /**
     * 分组按来源款号隔离，分色再用色号和颜色精确区分。按原顺序归组 -> 校验勾选完整性 -> 返回选中组。
     * @param source 同一生产订单的授权配码
     * @param byColor 是否按款色拆单
     * @param lineIds 选中颜色所含全部行键，空引用表示全部
     * @return 不跨款、不拆散同一色码的分组，选中行无效或不完整时拒绝
     */
    static List<List<OrderLineEntity>> issueGroups(List<OrderLineEntity> source, boolean byColor, List<Long> lineIds) {
        // 来源款号已在 fullSource 核实，使用独立维度避免分隔符碰撞。
        var groups = new LinkedHashMap<List<?>, List<OrderLineEntity>>();
        for (var row : source) {
            // 无色配码不能与真正颜色合并，通过普通下达保留原处理方式。
            if (byColor) check(row.getColor() != null && !row.getColor().isBlank(), "生产订单缺少颜色，无法按色下达");
            // 色号与色名分别参与判断，同名异码不会被合并。
            var key = byColor ? List.of(row.getItemId(), Objects.toString(row.getColorCode(), ""), row.getColor())
                    : List.of(row.getItemId());
            groups.computeIfAbsent(key, ignored -> new ArrayList<>()).add(row);
        }
        // 自动下达和不指定颜色时按完整组处理。
        if (lineIds == null) return List.copyOf(groups.values());
        // 显式选色只接受一组中的全部行，重复键、越界键、半组配码均不能静默忽略。
        var requested = new HashSet<>(lineIds);
        check(!requested.isEmpty() && requested.size() == lineIds.size(), "选中颜色的配码重复或为空");
        var selected = groups.values().stream().filter(group -> group.stream().allMatch(row -> requested.contains(row.getId()))).toList();
        check(selected.stream().mapToInt(List::size).sum() == requested.size(), "选中颜色的配码已变化或不完整，请重新选择");
        return selected;
    }

    /**
     * 普通款下达。复核字段和开放路由 -> 按款色分组 -> 使用原制单事务保存、占用和审核。
     * @param owner 已锁定生产订单
     * @param source 已核权的普通配码
     * @param byColor 是否按款色生成
     * @param lineIds 限定的完整颜色行键
     * @param approve 是否执行独立审核
     * @return 新制单主键，失败抛出原业务异常
     */
    private List<String> issueRegular(TradeOrderEntity owner, List<OrderLineEntity> source, boolean byColor,
                                      List<Long> lineIds, boolean approve) {
        // 目标操作权与分色字段权均独立复核。
        RequestUtil.requireOpenRoute("POST /openapi/mps/order");
        if (byColor) {
            // 开放接口通过非分色入口间接触发时同样要求对应操作和路由。
            require("color");
            permit(authorized("color") && authorized("itemCode") && view(LINE, "colorCode"));
            RequestUtil.requireOpenRoute("POST /openapi/mps/order/batches");
        }
        // 生成前校验分组数量和全局占用，已有草稿、结案及子件均视为已下达。
        var groups = issueGroups(source, byColor, lineIds);
        check(!groups.isEmpty() && groups.size() <= MAX_BATCH, "可下达制单须在 1 至 100 张内，请核对分组");
        var used = occupied(owner.getId(), null);
        check(groups.stream().flatMap(List::stream).noneMatch(row -> used.containsKey(row.getId())),
                "所选配码已有制单占用，请核对后按剩余数量手工下达");
        // 用同一个业务日期开单，交期以本次锁定的订单为准。
        var date = DateUtil.today();
        var result = new ArrayList<String>();
        for (var group : groups) {
            // 按来源行号保留原 PO 和尺码，创建流程还会重新核量。
            var rows = group.stream().map(row -> new MpsUpdateDTO.Line(null, row.getId(), row.getQuantity(), null, null)).toList();
            check(rows.size() <= MAX_ISSUE_LINES, "单张制单配码超过 500 行，请改为手动分批下达");
            var id = save(new MpsUpdateDTO(null, null, owner.getId(), owner.getVersion(), date,
                    owner.getDeliveryDate(), null, null, rows, null), true);
            // 新建草稿从版本零进入原审核流程，失败随整批回滚。
            if (approve) transition("approve", new MpsUpdateDTO.Transition(Long.valueOf(id), 0));
            result.add(id);
        }
        return result;
    }

    /** 反向制单须同时能建单和审批两种单据。列表展示和提交共用同一组来源及必填字段权限。 */
    private boolean reverseAllowed() {
        return granted("mps:order:reverseOrder") && granted("mps:order:query") && granted("mps:order:add")
                && granted("mps:order:approve") && granted("mps:order:transfer") && granted("order:productionorder:transfer")
                && granted("order:productionorder:add") && granted("order:productionorder:approve")
                && granted("customer:archive:query") && view("customer", "name", "status")
                && view(ITEM, "name") && (view(LINE, "itemCode") || view(LINE, "itemName"))
                && authorized("status") && authorized("available")
                && ISSUE_FIELDS.stream().allMatch(key -> authorized(key) && fields.canEdit(RESOURCE + "Create", key))
                && List.of("externalNo", "partyId", "orderDate", "deliveryDate", "lines").stream()
                .allMatch(key -> view(ORDER, key) && fields.canEdit(ORDER + "Create", key))
                && List.of("itemId", "quantity").stream()
                .allMatch(key -> view(LINE, key) && fields.canEdit(LINE + "Create", key));
    }

    /** 列表只读取当前用户可用操作对应的开关，不执行下游鉴权或更改当前请求的数据范围。 */
    Boolean reverseOrderEnabled() {
        if (!reverseAllowed()) return null;
        return automation.get(MpsPolicies.REVERSE);
    }

    /**
     * 独立制单前校验。双向授权 → 公司开关 → 复核客户原始凭据未转过生产订单。
     * @param customerId 客户主键
     * @param externalNo 客户外部单号
     */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void prepareReverse(Long customerId, String externalNo) {
        permit(reverseAllowed());
        RequestUtil.requireOpenRoute("POST /openapi/order/production-order");
        RequestUtil.requireOpenRoute("PUT /openapi/order/production-order/approve");
        RequestUtil.requireOpenRoute("POST /openapi/mps/order");
        RequestUtil.requireOpenRoute("POST /openapi/mps/order/transitions/approve");
        // 开放应用核准最后一条审批路由后可能进一步收窄代办字段，须在查询开关或外部单号前复核。
        permit(reverseAllowed());
        check(automation.get(MpsPolicies.REVERSE), "公司未开启制单并生成生产订单");
        check(customerId != null && externalNo != null && !externalNo.isBlank(), "独立制单必须填写客户和外部单号");
        // 防重覆盖其他部门，但只返回冲突，不回显该单号、所属部门或关联明细。
        check(production.selectCount(Wrappers.lambdaQuery(TradeOrderEntity.class)
                .eq(TradeOrderEntity::getKind, OrderKind.PRODUCTION_ORDER.name())
                .eq(TradeOrderEntity::getPartyId, customerId)
                .eq(TradeOrderEntity::getExternalNo, externalNo.strip())) == 0, "请核对客户和外部单号，已有订单请直接下达");
    }

    /**
     * 独立制单专用回调。复读本事务新审核的订单 → 按原配码下达唯一制单 → 核准并通知。
     * @param row 仅由生产订单服务独立制单分支提供，禁止从外部指定已有单据
     */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void generateReverse(TradeOrderEntity row) {
        require("reverseOrder");
        require("approve");
        var owner = parent(row.getId(), true, true);
        check(APPROVED.equals(owner.getStatus()) && owner.getPartyId() != null && owner.getExternalNo() != null
                && !owner.getExternalNo().isBlank(), "客户、外部单号或审核状态异常");
        var source = fullSource(owner, true);
        check(source.size() <= MAX_ISSUE_LINES && source.stream().map(OrderLineEntity::getItemId).distinct().count() == 1,
                "独立制单须为同一款号且配码不超过 500 行");
        // 来源和制单在同一事务内形成，独立制单不再次触发订单正向自动下达。
        var rows = source.stream().map(line -> new MpsUpdateDTO.Line(null, line.getId(), line.getQuantity(), null, null)).toList();
        var id = Long.valueOf(writeDraft(new MpsUpdateDTO(null, null, owner.getId(), owner.getVersion(), owner.getOrderDate(),
                owner.getDeliveryDate(), null, null, rows, null), true, false, owner));
        transition("approve", new MpsUpdateDTO.Transition(id, 0));
        design.notifySuccess(RESOURCE, "create", List.of(id));
        design.notifySuccess(RESOURCE, "approve", List.of(id));
    }

    /**
     * 审核生产订单联动。读取公司策略 → 复核客户开关 → 原事务内下达全部款号。
     * @param row 已更新为审核通过状态的生产单
     * @throws BusinessException 来源失效、权限不足、配码或下达失败时回滚原单审核
     */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void generateOnApproval(TradeOrderEntity row) {
        // 关闭时原审核不额外要求转单和制单权限。
        if (!automation.get(MpsPolicies.ENABLED)) return;
        require("autoGenerate");
        transfer();
        permit(granted("customer:archive:query") && view(ORDER, "partyId")
                && view("customer", "name", "status", "isSubGenMps"));
        var owner = parent(row.getId(), true, true);
        check(APPROVED.equals(owner.getStatus()) && owner.getPartyId() != null, "请先审核有效的客户生产订单");
        // 客户为公司共享档案，仅取启用状态和下达开关；锁定后再读取避免切换时混用口径。
        var customer = customers.selectOne(Wrappers.lambdaQuery(CustomerArchiveEntity.class)
                .select(CustomerArchiveEntity::getIsSubGenMps).eq(CustomerArchiveEntity::getId, owner.getPartyId())
                .eq(CustomerArchiveEntity::getStatus, 1).last("FOR SHARE"));
        check(customer != null, "关联客户已停用或不存在");
        var split = Integer.valueOf(1).equals(customer.getIsSubGenMps());
        var mode = "4".equals(automation.get(MpsPolicies.MODE)) ? 1 : 3;
        var input = new MpsUpdateDTO.Suit(owner.getId(), owner.getVersion(), mode, automation.get(MpsPolicies.APPROVE), null);
        dispatch(owner, fullSource(owner, true), input, true, split);
    }

    /**
     * 自动和手动共用下达计划。按客户开关选组成 → 复核整套执行与子件占用 → 按款生成制单。
     * @param owner 已锁定生产单
     * @param source 已核权的全部来源行
     * @param input 下达设置
     * @param automatic 是否同时处理普通款
     * @param split 是否从套装取出子款
     * @return 该批下达的制单主键
     */
    private List<String> dispatch(TradeOrderEntity owner, List<OrderLineEntity> source, MpsUpdateDTO.Suit input,
                                  boolean automatic, boolean split) {
        if (input.autoApprove()) {
            require("approve");
            RequestUtil.requireOpenRoute("POST /openapi/mps/order/transitions/approve");
        }
        // 自动化不绕过来源与配码的读取授权。
        if (split) permit(suitVisible() && view(LINE, "colorCode") && view(ORDER, "brandId"));
        if (split && owner.getSuitData() == null) {
            // 旧单第一次下达时锁定规格关系，同批失败会回滚这次补齐。
            var data = suits.freeze(source.stream().map(OrderLineEntity::getItemId).distinct().toList());
            // 只写套装资料，不能用空实体局部更新，订单其他列允许显式置空。
            var condition = Wrappers.lambdaUpdate(TradeOrderEntity.class).eq(TradeOrderEntity::getId, owner.getId())
                    .eq(TradeOrderEntity::getVersion, owner.getVersion()).isNull(TradeOrderEntity::getSuitData)
                    .set(TradeOrderEntity::getSuitData, data, "typeHandler=" + JacksonTypeHandler.class.getName());
            RequestUtil.verifyCurrentSession();
            check(production.update(null, scopes.update(condition, OrderKind.PRODUCTION_ORDER.scope,
                    TradeOrderEntity::getDepartmentId)) == 1, EXPIRED);
            owner.setSuitData(data);
        }
        var all = split ? suits.parts(source, owner.getSuitData(), true) : List.<MpsSuitService.Part>of();
        var selected = input.partIds() == null ? all : all.stream()
                .filter(part -> input.partIds().contains(part.relation().getId())).toList();
        check(input.partIds() == null || selected.size() == input.partIds().size(), "存在重复、失效或不属于当前订单的套装组成");
        check(automatic || !selected.isEmpty(), "请选择生产订单内可下达的套装子款");
        // 在同一生产单锁内排除没有制单的整套排产、外协和已下达过的子件。
        var result = new ArrayList<String>();
        if (!selected.isEmpty()) {
            require("suit");
            RequestUtil.requireOpenRoute("POST /openapi/mps/order/suit");
            var keys = selected.stream().flatMap(p -> p.rows().stream()).map(OrderLineEntity::getId).collect(Collectors.toSet());
            check(!supplies.inUseWithoutMps(keys) && !cooperation.inUseWithoutMps(keys),
                    "套装已有整套排产或外协，请先处理对应执行单");
            // 保留来源生产行身份，禁止将权限内不同订单的同款配码混入本次下达。
            var originals = source.stream().collect(Collectors.toMap(OrderLineEntity::getId, Function.identity()));
            var expanded = suits.expand(selected, owner.getBrandId());
            var saved = owner.getSuitData().parts().stream().collect(Collectors.toMap(TradeOrderEntity.SuitPart::id, Function.identity()));
            for (var part : selected) {
                var rows = expanded.get(part.relation().getId());
                checkMappings(saved.get(part.relation().getId()), rows);
                var doc = init(owner.getId());
                doc.splitItemId = part.child().getId();
                doc.splitPartId = part.relation().getId();
                doc.totalQuantity = validateDocument(doc, rows, originals);
                doc.number = numbers.generateOrderNo(BizOrderTypeEnum.MPS_ORDER) + "-" + part.suffix(input.billGenType());
                // 子款承接工艺路线、工艺说明和箱规。套装级物料由主件按套数申领一次。
                var child = capture(owner.getId(), doc.splitItemId, part.rows());
                var parent = capture(owner.getId(), part.relation().getSetItemId(), part.rows(), part.relation());
                doc.productionData = new MpsData(parent.materials(), parent.measurements(),
                        child.crafts(), child.routes(), child.packs());
                result.add(createSplit(owner, doc, rows, input.autoApprove()));
            }
        }
        // 自动下达时，客户关闭拆分则全部款号走原流程，否则仅处理未参与拆分的普通款。
        if (automatic) {
            var sets = all.stream().map(p -> p.relation().getSetItemId()).collect(Collectors.toSet());
            var regular = source.stream().filter(row -> !sets.contains(row.getItemId())).toList();
            if (!regular.isEmpty()) {
                // 已拆套装不再参加按色下达，普通款仅按本次审批读取的公司配置分色。
                result.addAll(issueRegular(owner, regular, automation.get(MpsPolicies.BY_COLOR), null, input.autoApprove()));
            }
        }
        // 批量拆单和服务内联动不经过单张控制器。统一使用已发布、已授权的页面动作，事件随业务事务提交。
        var generated = result.stream().map(Long::valueOf).toList();
        design.notifySuccess(RESOURCE, "create", generated);
        if (input.autoApprove()) design.notifySuccess(RESOURCE, "approve", generated);
        return result;
    }

    /**
     * 写入子件制单。验证交期和必填字段 → 保存单头、明细及动态列 → 记录创建与独立审核事件。
     * @param owner 来源生产单
     * @param doc 已完成校验的制单
     * @param rows 已转换子款配码
     * @param approve 是否审核
     * @return 新建的制单主键
     */
    private String createSplit(TradeOrderEntity owner, MpsOrder doc, List<MpsLine> rows, boolean approve) {
        check(rows.size() <= 500, "子款配码超过 500 行，无法一次下达");
        doc.productionVersion = owner.getVersion();
        doc.date = DateUtil.today();
        doc.dueDate = owner.getDeliveryDate();
        check(doc.dueDate != null && !doc.dueDate.isBefore(doc.date), "请调整生产订单交期，不能早于制单日期");
        doc.productionRemark = owner.getProductionRemark();
        doc.packingRemark = owner.getPackingRemark();
        design.validateRequired(RESOURCE, doc, null);
        persist(doc, null);
        writeLines(doc.id, List.of(), rows, true);
        design.save(RESOURCE, doc.id, null, true);
        audit.record(doc, "add", null);
        if (approve) transition("approve", new MpsUpdateDTO.Transition(doc.id, doc.version));
        return doc.id.toString();
    }

    /** 下达选行和草稿编辑共用余额口径。 */
    public Map<String,Object> preview(Long id, Long excludeId) {
        if (excludeId == null) transfer();
        else {
            require("update");
            var doc = find(excludeId,false,false);
            permit(DRAFT.equals(doc.status) && Objects.equals(doc.productionId,id));
        }
        permit(authorized("productionLineId") && authorized("available"));
        var result = option(parent(id,true,false));
        var used = occupied(id,excludeId);
        result.put("lines", previewLines(productionLines(id).values(), used, excludeId));
        return result;
    }

    /**
     * 按色预览沿用来源配码的色号查看权。编辑现有草稿不追加来源色号。
     * @param rows 已校验订单和款号范围的配码
     * @param used 其他有效制单已占用数量
     * @param excludeId 编辑时排除的草稿
     * @return 可见的配码和余量
     */
    List<Map<String,Object>> previewLines(Collection<OrderLineEntity> rows, Map<Long,BigDecimal> used, Long excludeId) {
        boolean includeCode = excludeId == null && granted("mps:order:batch") && granted("mps:order:color")
                && authorized("itemId") && authorized("itemCode") && authorized("color") && view(LINE,"colorCode");
        return rows.stream().map(row -> {
            var result = line(from(row), row, used);
            // 与 issueGroups 一致，无色号为同一空值组。未获授权则整个属性缺席。
            if (includeCode) result.put("colorCode", Objects.toString(row.getColorCode(), ""));
            return result;
        }).toList();
    }

    private LambdaQueryWrapper<ProcessOperationEntity> operationScope() {
        return Wrappers.lambdaQuery(ProcessOperationEntity.class).eq(ProcessOperationEntity::getStatus,1)
                .eq(ProcessOperationEntity::getCheckState,1);
    }

    private Map<String,Object> step(MpsStep row) {
        Map<String,Object> out = new LinkedHashMap<>();
        put(out,"id",row.id);
        show(out,"operationId",row.operationId);
        show(out,"operationCode",row.operationCode);
        show(out,"operationName",row.operationName);
        show(out,"workHours",row.workHours);
        show(out,"price",row.price);
        show(out,"stepRemark",row.stepRemark);
        if (row.rowExtensions != null) out.put("rowExtensions",row.rowExtensions);
        return out;
    }

    private static MpsStep copy(ProcessOperationEntity source) {
        var item = new MpsStep();
        item.operationId = source.getId();
        item.operationName = source.getName();
        item.operationCode = source.getCode();
        item.price = source.getPrice();
        item.workHours = source.getWorkHours();
        return item;
    }

    /** 仅列启用并已审核的工序，未授权编码不能用于候选搜索。 */
    public List<Map<String,Object>> operations(String keyword) {
        require("query");
        permit(authorized("operationId") && (granted("mps:order:update") || granted("mps:order:add")));
        var q = operationScope();
        if (keyword != null && !keyword.isBlank()) q.and(w -> {
            w.like(ProcessOperationEntity::getName,keyword);
            if (authorized("operationCode")) w.or().like(ProcessOperationEntity::getCode,keyword);
        });
        return operations.selectList(q.orderByAsc(ProcessOperationEntity::getSortOrder)
                .orderByDesc(ProcessOperationEntity::getId).last("LIMIT 100")).stream().map(source -> {
            var row = step(copy(source));
            put(row,"id",source.getId());
            put(row,"value",source.getId());
            put(row,"label",source.getName());
            return row;
        }).toList();
    }

    /**
     * 复核子件审批前的货品身份。按订单行逐一匹配 → 校验对照、件数和归属。
     * @param saved 已下达配码
     * @param active 当前生效配码
     */
    static void verifySplitRows(List<MpsLine> saved, List<MpsLine> active) {
        var byLine = active.stream().collect(Collectors.toMap(MpsLine::getProductionLineId, Function.identity()));
        check(saved.size() == byLine.size(), "生产配码已变化，不能审核");
        for (var row : saved) {
            var current = byLine.get(row.productionLineId);
            check(current != null && Objects.equals(current.setItemId, row.setItemId)
                    && Objects.equals(current.itemId, row.itemId) && Objects.equals(current.setSkuId, row.setSkuId)
                    && Objects.equals(current.childSkuId, row.childSkuId)
                    && current.quantity.compareTo(row.quantity) == 0, "子款规格或配码发生变化，不能审核");
        }
    }

    /** 只允许订单已冻结且当前仍有效的配码，不把档案中后来改绑的规格写入历史订单。 */
    static void checkMappings(TradeOrderEntity.SuitPart saved, List<MpsLine> rows) {
        var pairs = new HashSet<>(saved.mappings());
        for (var row : rows) {
            check(pairs.contains(new TradeOrderEntity.SuitPair(row.setSkuId, row.childSkuId)),
                    "套装规格对照与订单不一致，请核对订单及档案");
        }
    }

    /** 单耗以套数计量。指定归属只发给对应子款，未归属用料由唯一主件承接。 */
    static boolean belongsToPart(Long childItemId, ProductSetPartEntity part) {
        return part == null || (childItemId == null ? Boolean.TRUE.equals(part.getPrimaryFlag())
                : childItemId.equals(part.getChildItemId()));
    }

    /** 普通款按原物料、尺寸、工艺规则下达。 */
    private MpsData capture(Long productionId, Long itemId,Collection<OrderLineEntity> originals) {
        return capture(productionId, itemId, originals, null);
    }

    /** 下达和用料刷新共用订单款码索引。 */
    private Map<String, Set<String>> sizeIndex(Long itemId) {
        var dimensions = new HashMap<Long,Map<String,Set<String>>>();
        for (var size : sizes.selectList(Wrappers.lambdaQuery(ProductItemSizeEntity.class)
                .eq(ProductItemSizeEntity::getItemId,itemId)))
            ProductionSourceBinding.indexVariant(dimensions,itemId,size.getCode(),size.getName());
        return dimensions.get(itemId);
    }

    /** 只读取本款或指定子件承担的订单用料，不读取或覆盖其他技术资料。 */
    private List<MpsData.Material> captureMaterials(Long productionId, Long itemId, Collection<OrderLineEntity> originals,
            ProductSetPartEntity part, Map<String,Set<String>> dimensions) {
        var variants = new HashMap<Long,Map<String,Set<String>>>();
        for (var color : colors.selectList(Wrappers.lambdaQuery(ProductItemColorEntity.class)
                .eq(ProductItemColorEntity::getItemId,itemId)))
            ProductionSourceBinding.indexVariant(variants,itemId,color.getCode(),color.getName());
        return boms.selectList(Wrappers.lambdaQuery(ProductionBomEntity.class)
                .eq(ProductionBomEntity::getOrderId,productionId).eq(ProductionBomEntity::getItemId,itemId)
                .orderByAsc(ProductionBomEntity::getPositionNo)).stream()
                .filter(m -> {
                    if (part != null && m.getChildItemId() != null) permit(view(BOM, "childItemId") && view(ORDER, "productionBom"));
                    return belongsToPart(m.getChildItemId(), part);
                }).map(m ->
                new MpsData.Material(m.getId(),m.getMaterialId(),m.getAccessoryFlag(),m.getMaterialCode(),
                        m.getMaterialName(),m.getSpecName(),m.getUnitName(),m.getUsageName(),m.getColorNumber(),
                        m.getStyleColor(),m.getStyleSize(),m.getPo(),m.getQuantity(),m.getLossRate(),
                        originals.stream().filter(line -> applies(m,line,variants.get(itemId),dimensions))
                                .map(OrderLineEntity::getId).toList())).toList();
    }

    /** 首次下达固定生产资料。订单 BOM 只取本款，所有组合按分单行动态计算适用量。 */
    private MpsData capture(Long productionId, Long itemId, Collection<OrderLineEntity> originals, ProductSetPartEntity part) {
        var dimensions = sizeIndex(itemId);
        var items = captureMaterials(productionId, itemId, originals, part, dimensions);
        var sizes = measures.selectList(Wrappers.lambdaQuery(ProductionMeasurementEntity.class)
                .eq(ProductionMeasurementEntity::getOrderId,productionId).eq(ProductionMeasurementEntity::getItemId,itemId)
                .orderByAsc(ProductionMeasurementEntity::getPositionNo)).stream().map(m ->
                new MpsData.Measurement(m.getPosition(),m.getMethod(),m.getSizeCode(),m.getValue(),m.getTolerance(),
                        part == null ? null : originals.stream().filter(line -> ProductionSourceBinding.variant(
                                m.getSizeCode(), line.getSizeName(), dimensions)).map(OrderLineEntity::getId).toList())).toList();
        var sheet = tech.selectById(itemId);
        List<MpsData.Craft> crafts = sheet == null || sheet.getCrafts() == null ? List.of()
                : sheet.getCrafts().stream().map(c -> new MpsData.Craft(c.getPosition(),c.getInstruction())).toList();
        var route = headers.selectOne(Wrappers.lambdaQuery(ProductItemRouteHeaderEntity.class)
                .eq(ProductItemRouteHeaderEntity::getItemId,itemId).last("FOR UPDATE"));
        List<MpsData.Route> instructions = route == null || !Integer.valueOf(1).equals(route.getCheckState()) ? List.of()
                : routes.selectByItemId(itemId).stream().map(r ->
                new MpsData.Route(r.getPatternCode(),r.getPatternName(),r.getCraftRemark(),r.getPrice())).toList();
        var version = techVersions.selectOne(Wrappers.lambdaQuery(ProductItemTechVersionEntity.class)
                .eq(ProductItemTechVersionEntity::getItemId,itemId).eq(ProductItemTechVersionEntity::getGroupCode,"box")
                .last("FOR UPDATE"));
        List<MpsData.Pack> packs = version == null || !Boolean.TRUE.equals(version.getApprovedFlag()) ? List.of()
                : techLines.rows(itemId,"box").stream().map(box -> new MpsData.Pack(box.getName(),box.getPieces(),
                box.getBoxLength(),box.getBoxWidth(),box.getBoxHeight(),box.getBoxWeight())).toList();
        return new MpsData(items,sizes,crafts,instructions,packs);
    }

    /**
     * 在订单事务内同步用料。锁定全部有效制单，逐张复核范围和下游占用，只改有变化的草稿。
     * @param owner 已锁定并通过版本检查的生产订单
     * @return 实际更新的制单数
     */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public int refreshMaterials(TradeOrderEntity owner) {
        require("refreshBom");
        require("update");
        permit(authorized("status") && authorized("productionLineId") && authorized("requiredQty")
                && authorized("materialCode") && authorized("materialName") && authorized("unitName")
                && authorized("specName") && authorized("usageName") && authorized("colorNumber"));
        // 未按权限裁剪的总数仅用于防止漏选其他部门制单，不传给客户端。
        var total = orders.selectCount(Wrappers.lambdaQuery(MpsOrder.class)
                .eq(MpsOrder::getProductionId, owner.getId()).ne(MpsOrder::getStatus, VOID));
        if (total == 0) return 0;
        var docs = orders.selectList(scope(false).eq(MpsOrder::getProductionId, owner.getId())
                .ne(MpsOrder::getStatus, VOID).orderByAsc(MpsOrder::getId).last("FOR UPDATE"));
        permit(total == docs.size());
        // 同款分色制单共用订单行和用料，以免逐单读取不同版本。
        var source = productionLines(owner.getId());
        var cache = new HashMap<Long, List<MpsData.Material>>();
        var updated = new ArrayList<Long>();
        for (var doc : docs) {
            var detail = children(doc.id);
            // 刷新用料重新采集真实来源，本次使用的父款、子款都必须仍在操作范围内。
            var keys = styleKeys(detail);
            permit(!detail.isEmpty() && visibleStyles(keys, true).containsAll(keys)
                    && detail.stream().allMatch(line -> source.containsKey(line.productionLineId)));
            check(doc.productionData != null, "制单缺少原始技术资料，请核对来源");
            var item = detail.getFirst().itemId;
            var latest = doc.splitItemId == null
                    ? cache.computeIfAbsent(item, id -> captureMaterials(owner.getId(), id, source.values(), null, sizeIndex(id)))
                    : splitMaterials(owner, source, doc, detail);
            // 新旧物料均需可见，不能借刷新移除超出当前授权的旧档。
            var all = new ArrayList<>(rows(doc.productionData.materials()));
            all.addAll(latest);
            verifyMaterialAccess(all);
            if (!replaceMaterials(doc, latest)) continue;
            requireUnused(doc.id, false);
            doc.productionVersion = owner.getVersion();
            persist(doc, DRAFT);
            audit.record(doc, "refreshBom", DRAFT);
            updated.add(doc.id);
        }
        if (!updated.isEmpty()) design.notifySuccess(RESOURCE, "update", updated);
        return updated.size();
    }

    /** 新旧用料逐行核对档案范围和来源展示字段，防止同步覆盖未获授权的历史内容。 */
    private void verifyMaterialAccess(List<MpsData.Material> all) {
        var visible = visibleMaterials(all);
        for (var line : all) {
            permit(visible.contains(line.materialId()));
            // 不能利用是否发生变化来判断被档案授权隐藏的规格、色号和单位。
            var resource = MaterialArchive.of(line.accessoryFlag()).resource;
            permit((line.specName() == null || view(resource, "specifications"))
                    && (line.colorNumber() == null || view(resource, "colors"))
                    && (line.unitName() == null || view(resource, "processUnitId")));
        }
    }

    /**
     * 销售调量只同步唯一整单制单草稿。复核生产与制单版本、操作范围、配码、物料及下游后，更新一条配码和制单总量。
     * @param owner 当前事务刚完成数量调整的生产订单
     * @param previousVersion 生产订单调整前的锁内版本
     * @param linked 在全部部门中唯一有效的制单主键与锁内版本
     * @param prior 销售转产关联的原生产配码
     * @param quantity 销售调整后已写入生产单的数量
     * @throws BusinessException 任何一端失权、来源变化或存在执行占用，原事务全部回滚
     */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void synchronizeSaleQuantity(TradeOrderEntity owner, Integer previousVersion, MpsOrder linked,
                                        OrderLineEntity prior, BigDecimal quantity) {
        // 与普通制单编辑相同的菜单、操作范围及修改字段授权。重算数量不重新下达制单或替换工序。
        require("update");
        writable("lines", false);
        writable("quantity", false);
        permit(authorized("status") && authorized("productionLineId") && authorized("orderQuantity")
                && authorized("totalQuantity") && authorized("itemId") && authorized("color")
                && authorized("sizeName") && authorized("po") && view(ORDER, "productionBom"));
        var current = parent(owner.getId(), true, true);
        check(previousVersion != null && owner.getVersion() != null && previousVersion >= 0
                && owner.getVersion() == previousVersion + 1 && Objects.equals(current.getVersion(), owner.getVersion())
                && APPROVED.equals(current.getStatus()) && !current.planLocked()
                && (current.getProductionReviews() == null || !current.getProductionReviews().contains("released")),
                "关联生产订单状态或版本已变化，请刷新核对");
        // 下达时冻结的套装明细必须明确为空。缺少原始依据的历史单不按普通单猜测。
        check(current.getSuitData() != null && current.getSuitData().parts() != null
                && current.getSuitData().parts().isEmpty(), "仅支持配码完整的普通款制单调量");
        var doc = get(linked.id, true);
        check(DRAFT.equals(doc.status) && doc.productionId.equals(current.getId())
                && Objects.equals(doc.version, linked.version) && previousVersion.equals(doc.productionVersion)
                && doc.splitItemId == null && doc.splitPartId == null && doc.reverseCustomerId == null
                && doc.reverseSourceNo == null && !Boolean.TRUE.equals(doc.cutAllowedFlag)
                && !Boolean.TRUE.equals(doc.closedByProduction), "制单已变化、已拆分或不是可编辑的普通草稿");
        check(doc.date != null && doc.dueDate != null && !doc.dueDate.isBefore(doc.date),
                "请先核对制单开单日期和交期");
        requireUnused(doc.id, false);
        var source = checkedSourceLines(current, true);
        var available = source.stream().collect(Collectors.toMap(OrderLineEntity::getId, Function.identity()));
        var detail = children(doc.id);
        var target = saleQuantityLine(doc, detail, available, prior, quantity);
        verifySaleMaterials(doc, source, target.itemId);
        // 保留原技术资料及行键。制单用量按原配码关联、单耗、损耗和新件数由 allocate 逐行计算。
        var before = new MpsOrder();
        BeanUtils.copyProperties(doc, before);
        target.quantity = quantity;
        doc.totalQuantity = validateDocument(doc, detail, available);
        check(current.getTotalQty() != null && current.getTotalQty().compareTo(doc.totalQuantity) == 0,
                "制单合计与生产数量不一致");
        doc.productionVersion = current.getVersion();
        design.validateRequired(RESOURCE, doc, before);
        persist(doc, DRAFT);
        // 只推进本次配码版本，行号、备注、其他配码和工序均保留。
        var update = Wrappers.lambdaUpdate(MpsLine.class).eq(MpsLine::getId, target.id)
                .eq(MpsLine::getOrderId, doc.id).eq(MpsLine::getProductionLineId, prior.getId())
                .eq(MpsLine::getQuantity, prior.getQuantity());
        target.setUpdateBy(null);
        target.setUpdateTime(null);
        check(lines.update(target, update) == 1, EXPIRED);
        var ids = detail.stream().map(MpsLine::getId).toList();
        design.saveRows(RESOURCE, doc.id, "lines", detail, ids, ids, false);
        design.save(RESOURCE, doc.id, null, false);
        audit.record(doc, "syncQuantity", DRAFT);
        design.notifySuccess(RESOURCE, "update", List.of(doc.id));
    }

    /**
     * 核对整单一一对应的真实生产行键和调整前件数。部分下达、错配色码或合计不符时拒绝。
     * @param doc 制单草稿
     * @param detail 原配码明细
     * @param source 当前生产单完整配码
     * @param prior 目标行修改前的生产配码
     * @param quantity 目标行修改后的件数
     * @return 唯一对应的原制单配码
     */
    static MpsLine saleQuantityLine(MpsOrder doc, List<MpsLine> detail, Map<Long, OrderLineEntity> source,
                                    OrderLineEntity prior, BigDecimal quantity) {
        check(!detail.isEmpty() && detail.size() == source.size() && prior.getId() != null
                && Objects.equals(prior.getOrderId(), doc.productionId) && prior.getQuantity() != null
                && quantity != null && quantity.signum() > 0 && quantity.stripTrailingZeros().scale() <= 0
                && quantity.compareTo(prior.getQuantity()) != 0, "请核对原生产单件数和制单配码");
        var seen = new HashSet<Long>();
        MpsLine matched = null;
        BigDecimal total = ZERO;
        for (var line : detail) {
            var actual = source.get(line.productionLineId);
            check(line.id != null && line.version != null && doc.id.equals(line.orderId) && actual != null
                    && doc.productionId.equals(actual.getOrderId()) && seen.add(line.productionLineId)
                    && line.setItemId == null && line.setSkuId == null && line.childSkuId == null && line.piecesPerSet == null
                    && actual.getItemId().equals(line.itemId) && Objects.equals(actual.getPo(), line.po)
                    && Objects.equals(actual.getColor(), line.color) && Objects.equals(actual.getSizeName(), line.sizeName),
                    "制单款号、颜色、尺码或 PO 与生产来源不符");
            boolean selected = prior.getId().equals(line.productionLineId);
            var original = selected ? prior.getQuantity() : actual.getQuantity();
            check(line.quantity != null && line.quantity.signum() > 0 && line.quantity.stripTrailingZeros().scale() <= 0
                    && original != null && line.quantity.compareTo(original) == 0, "仅支持整单整量下达的制单草稿");
            total = total.add(line.quantity);
            if (selected) {
                check(quantity.compareTo(actual.getQuantity()) == 0 && actual.getItemId().equals(prior.getItemId())
                        && Objects.equals(actual.getColor(), prior.getColor()) && Objects.equals(actual.getSizeName(), prior.getSizeName())
                        && Objects.equals(actual.getPo(), prior.getPo()), "生产配码已变更，请重新核对");
                matched = line;
            }
        }
        check(matched != null && doc.totalQuantity != null && total.compareTo(doc.totalQuantity) == 0,
                "制单原件数或对应关系已变化");
        return matched;
    }

    /** 只允许冻结用料完全匹配原生产单。用量刷新、重新配码或历史快照不完整时须先单独核对。 */
    private void verifySaleMaterials(MpsOrder doc, List<OrderLineEntity> source, Long itemId) {
        check(doc.productionData != null && doc.productionData.materials() != null, "制单缺少下达时的用料快照");
        var previous = doc.productionData.materials();
        var latest = captureMaterials(doc.productionId, itemId, source, null, sizeIndex(itemId));
        if (previous.isEmpty() && latest.isEmpty()) return;
        permit(authorized("requiredQty") && authorized("materialCode") && authorized("materialName")
                && authorized("unitName") && authorized("specName") && authorized("usageName") && authorized("colorNumber"));
        var all = new ArrayList<>(previous);
        all.addAll(latest);
        verifyMaterialAccess(all);
        check(previous.stream().allMatch(m -> m.bomId() != null && m.productionLines() != null
                        && m.singleQty() != null && m.singleQty().signum() > 0)
                && previous.stream().map(MpsService::normalized).toList().equals(latest.stream().map(MpsService::normalized).toList()),
                "制单用料或适用配码已变化，请先单独核对用料");
    }

    /** 核对下达时的套装组成与实物身份，仍由主件承担未指明所属子款的用料。 */
    private List<MpsData.Material> splitMaterials(TradeOrderEntity owner, Map<Long, OrderLineEntity> source,
            MpsOrder doc, List<MpsLine> detail) {
        permit(suitVisible() && view(LINE, "colorCode") && view(ORDER, "brandId"));
        var selected = suits.parts(new ArrayList<>(source.values()), owner.getSuitData(), true).stream()
                .filter(part -> Objects.equals(doc.splitPartId, part.relation().getId())
                        && doc.splitItemId.equals(part.child().getId())).toList();
        check(selected.size() == 1, "原订单子款组成已变化，不能刷新用料");
        verifySplitRows(detail, suits.expand(selected, owner.getBrandId()).get(doc.splitPartId));
        var part = selected.getFirst();
        var itemId = part.relation().getSetItemId();
        return captureMaterials(owner.getId(), itemId, part.rows(), part.relation(), sizeIndex(itemId));
    }

    /** 比较数值、来源和适用配码，忽略数据库小数精度及 JSON 往返产生的尾零。 */
    static boolean replaceMaterials(MpsOrder doc, List<MpsData.Material> latest) {
        var old = doc.productionData;
        if (rows(old.materials()).stream().map(MpsService::normalized).toList()
                .equals(latest.stream().map(MpsService::normalized).toList())) return false;
        check(DRAFT.equals(doc.status), "有用料变化的制单已审核或结案，请先核对执行单据并撤审");
        doc.productionData = new MpsData(latest, old.measurements(), old.crafts(), old.routes(), old.packs());
        return true;
    }

    /** 只用于比较，不舍入也不改变落库的小数。 */
    private static MpsData.Material normalized(MpsData.Material line) {
        return new MpsData.Material(line.bomId(), line.materialId(), line.accessoryFlag(), line.materialCode(),
                line.materialName(), line.specName(), line.unitName(), line.usageName(), line.colorNumber(),
                line.styleColor(), line.styleSize(), line.po(),
                line.singleQty() == null ? null : line.singleQty().stripTrailingZeros(),
                line.lossRate() == null ? null : line.lossRate().stripTrailingZeros(), line.productionLines());
    }

    private static <T> List<T> rows(List<T> values) {
        return values == null ? List.of() : values;
    }

    private static boolean match(String filter,String actual) {
        return filter == null || filter.isBlank() || filter.equals(actual);
    }

    /** 复用物料计划编码匹配规则，在下达时固定适用生产行，后续档案改名不改变用量。 */
    static boolean applies(ProductionBomEntity bom, OrderLineEntity line,
                           Map<String,Set<String>> colors,Map<String,Set<String>> sizes) {
        var color = line.getColor()==null || line.getColor().isEmpty() ? line.getColorCode() : line.getColor();
        return Objects.equals(bom.getItemId(),line.getItemId()) && match(bom.getPo(),line.getPo())
                && ProductionSourceBinding.variant(bom.getStyleColor(),color,colors)
                && ProductionSourceBinding.variant(bom.getStyleSize(),line.getSizeName(),sizes);
    }

    /** 配色、分码、PO 有限制时逐行匹配。每行用量沿用物料计划的小数精度。 */
    public static List<Bom> allocate(MpsData.Material material, List<MpsLine> rows) {
        if (material.singleQty() == null || material.singleQty().signum() <= 0) return List.of();
        return rows.stream().filter(row -> material.productionLines()!=null
                        ? material.productionLines().contains(row.productionLineId)
                        : match(material.po(),row.po) && match(material.styleColor(),row.color)
                        && match(material.styleSize(),row.sizeName))
                .map(row -> new Bom(material.bomId(),row.productionLineId,
                        OrderRules.plannedQuantity(setQuantity(row),material.singleQty(),material.lossRate()))).toList();
    }

    /** 复用面辅料授权查询 -> 仅交付原操作所需可见物料集合。 */
    private Set<Long> visibleMaterials(List<MpsData.Material> keys) {
        // 原操作只使用真实物料键，不增加回调载荷。
        return visibleMaterialTypes(keys).keySet();
    }

    /**
     * 按快照类别分组 -> 分别核验原档查询、编码、名称和业务范围 -> 保留实际命中的档案类别。
     * @param keys 当前制单的历史用料
     * @return 已授权物料主键到原档类别的映射
     */
    private Map<Long,Boolean> visibleMaterialTypes(List<MpsData.Material> keys) {
        // 保留实际类别，防止同键历史记录的类别不一致时补到错误来源。
        Map<Long,Boolean> visible = new HashMap<>();
        for (var type : MaterialArchive.values()) {
            if (!granted(type.permission + "query") || !view(type.resource,"name","code")) continue;
            var group = keys.stream().filter(m -> Objects.equals(m.accessoryFlag(),type.accessory()))
                    .map(MpsData.Material::materialId).filter(Objects::nonNull).distinct().toList();
            if (group.isEmpty()) continue;
            var q = Wrappers.lambdaQuery(MaterialItemEntity.class).select(MaterialItemEntity::getId)
                    .in(MaterialItemEntity::getId,group).eq(MaterialItemEntity::getAccessoryFlag,type.accessory());
            materials.selectList(scopes.query(q,type.scope,MaterialItemEntity::getDepartmentId))
                    .forEach(m -> visible.put(m.getId(), type.accessory()));
        }
        return visible;
    }

    /** 按快照投影原有材料列 -> 仅在管理端详情且匹配真实档案时补充定位键 -> 沿用原行计算用量。 */
    private Map<String,Object> material(MpsData.Material m,List<MpsLine> rows, boolean reference) {
        Map<String,Object> out = new LinkedHashMap<>();
        put(out,"bomId",m.bomId());
        var type = MaterialArchive.of(m.accessoryFlag());
        show(out,"materialCode",m.materialCode());
        show(out,"materialName",m.materialName());
        // 原档编码或名称至少有一项可见才附带真实主键。类别保留布尔类型，禁止使用文本猜测。
        if (reference && (out.containsKey("materialCode") || out.containsKey("materialName"))) {
            // 仍按原 BOM 行保存，不把只读物料键用作换料依据。
            put(out, "materialId", m.materialId());
            out.put("accessoryFlag", m.accessoryFlag());
        }
        if (view(type.resource,"specifications")) show(out,"specName",m.specName());
        if (view(type.resource,"colors")) show(out,"colorNumber",m.colorNumber());
        if (view(type.resource,"processUnitId")) show(out,"unitName",m.unitName());
        show(out,"usageName",m.usageName());
        show(out,"styleColor",m.styleColor());
        show(out,"styleSize",m.styleSize());
        if (view(BOM,"po")) show(out,"po",m.po());
        show(out,"singleQty",m.singleQty());
        show(out,"lossRate",m.lossRate());
        show(out,"requiredQty",allocate(m,rows).stream().map(Bom::quantity).reduce(ZERO, BigDecimal::add));
        return out;
    }

    /** 检查技术资料访问权 -> 复核实际面辅料及其类别 -> 按授权投影制单技术快照。 */
    private void technical(Map<String,Object> result,MpsData data,List<MpsLine> lines, boolean references) {
        if (data == null) return;
        if (authorized("materials")) {
            // 原有材料字段与引用采用同一次范围核验，不按行重复查询原档。
            var visible = visibleMaterialTypes(rows(data.materials()));
            // 只有原档实际类别与快照一致时才允许在管理端取用该键。
            result.put("materials",rows(data.materials()).stream().filter(m -> visible.containsKey(m.materialId()))
                    .map(m -> material(m, lines, references && Objects.equals(m.accessoryFlag(), visible.get(m.materialId()))))
                    .toList());
        }
        if (authorized("measurements")) result.put("measurements",rows(data.measurements()).stream().map(m -> {
            Map<String,Object> out = new LinkedHashMap<>();
            if (view("productionOrderMeasurement","position")) show(out,"position",m.position());
            show(out,"method",m.method());
            show(out,"sizeCode",m.sizeCode());
            show(out,"value",m.value());
            show(out,"tolerance",m.tolerance());
            return out;
        }).toList());
        if (authorized("crafts")) result.put("crafts",rows(data.crafts()).stream().map(c -> {
            Map<String,Object> out = new LinkedHashMap<>();
            show(out,"position",c.position());
            show(out,"instruction",c.instruction());
            return out;
        }).toList());
        if (authorized("routes")) result.put("routes",rows(data.routes()).stream().map(r -> {
            Map<String,Object> out = new LinkedHashMap<>();
            show(out,"patternCode",r.patternCode());
            show(out,"patternName",r.patternName());
            show(out,"craftRemark",r.craftRemark());
            show(out,"routePrice",r.routePrice());
            return out;
        }).toList());
        if (authorized("packs")) result.put("packs",rows(data.packs()).stream().map(p -> {
            Map<String,Object> out = new LinkedHashMap<>();
            show(out,"packName",p.packName());
            show(out,"pieces",p.pieces());
            show(out,"boxLength",p.boxLength());
            show(out,"boxWidth",p.boxWidth());
            show(out,"boxHeight",p.boxHeight());
            show(out,"boxWeight",p.boxWeight());
            return out;
        }).toList());
    }

    /** 以核验后的生产单投影制单 -> 详情补配码、工序和技术资料 -> 按调用场景收窄只读关联键。 */
    private Map<String,Object> output(MpsOrder doc, TradeOrderEntity owner, boolean detail, boolean references) {
        Map<String,Object> values = new LinkedHashMap<>();
        put(values,"id",doc.id);
        values.put("version",doc.version);
        values.put("productionVersion",owner.getVersion());
        values.put("extensions",doc.extensions);
        show(values,"productionId",doc.productionId);
        show(values,"productionNo",owner.getOrderNo());
        if (authorized("itemId") && doc.splitItemId != null) put(values,"splitItemId",doc.splitItemId);
        show(values,"number",doc.number);
        show(values,"status",doc.status);
        // 许可始终使用布尔值，字段撤权后列表、详情、导出和通知都不生成此键。
        if (authorized("cutAllowedFlag") && doc.cutAllowedFlag != null) values.put("cutAllowedFlag", doc.cutAllowedFlag);
        show(values,"date",doc.date);
        show(values,"dueDate",doc.dueDate);
        show(values,"remark",doc.remark);
        show(values,"totalQuantity",doc.totalQuantity);
        show(values,"createTime",doc.getCreateTime());
        show(values,"updateTime",doc.getUpdateTime());
        if (detail) {
            show(values,"productionRemark",doc.productionRemark);
            show(values,"packingRemark",doc.packingRemark);
            var items = children(doc.id);
            var original = productionLines(doc.productionId);
            var used = occupied(doc.productionId,doc.id);
            design.fillRows(RESOURCE,doc.id,"lines",items,MpsLine::getId);
            values.put("lines",items.stream().map(l -> line(l,original.get(l.productionLineId),used)).toList());
            if (authorized("steps")) {
                var work = processes(doc.id);
                design.fillRows(RESOURCE,doc.id,"steps",work,MpsStep::getId);
                values.put("steps",work.stream().map(this::step).toList());
            }
            // 导出与通知不携带详情新增的管理端物料定位键。
            technical(values,doc.productionData,items,references);
        }
        return values;
    }

    /** 数据范围、关联可见与动态列条件均在分页之前完成。 */
    private LambdaQueryWrapper<MpsOrder> visible(LambdaQueryWrapper<MpsOrder> q) {
        var heads = orders.selectList(q.clone().select(MpsOrder::getId,MpsOrder::getProductionId));
        List<Long> allowed = new ArrayList<>();
        for (int i=0; i<heads.size(); i+=500) {
            var batch = heads.subList(i,Math.min(i+500,heads.size()));
            var parents = production.selectList(productionScope(false).select(TradeOrderEntity::getId)
                    .in(TradeOrderEntity::getId,batch.stream().map(MpsOrder::getProductionId).distinct().toList()))
                    .stream().map(TradeOrderEntity::getId).collect(Collectors.toSet());
            var ids = batch.stream().filter(d -> parents.contains(d.productionId)).map(MpsOrder::getId).toList();
            if (ids.isEmpty()) continue;
            var byOrder = lines.selectList(Wrappers.lambdaQuery(MpsLine.class).select(MpsLine::getItemId,MpsLine::getSetItemId,MpsLine::getOrderId)
                    .in(MpsLine::getOrderId,ids)).stream().collect(Collectors.groupingBy(MpsLine::getOrderId));
            var styles = visibleStyles(styleKeys(byOrder.values().stream().flatMap(Collection::stream).toList()));
            byOrder.forEach((id,items) -> {
                if (styles.containsAll(styleKeys(items)) && (items.getFirst().setItemId == null || suitVisible())) allowed.add(id);
            });
        }
        return allowed.isEmpty() ? q.eq(MpsOrder::getId,0L) : q.in(MpsOrder::getId,allowed);
    }

    private Page<MpsOrder> search(MpsQueryDTO input,boolean export) {
        var q = scope(!export);
        if (input.getKeyword()!=null && !input.getKeyword().isBlank()) {
            permit(authorized("number"));
            q.like(MpsOrder::getNumber,input.getKeyword().strip());
        }
        if (input.getProductionId()!=null) q.eq(MpsOrder::getProductionId,input.getProductionId());
        if (input.getStatus()!=null && !input.getStatus().isBlank()) {
            permit(authorized("status"));
            q.eq(MpsOrder::getStatus,input.getStatus());
        }
        if (input.getStartDate()!=null || input.getEndDate()!=null) {
            permit(authorized("date"));
            q.ge(input.getStartDate()!=null,MpsOrder::getDate,input.getStartDate())
                    .le(input.getEndDate()!=null,MpsOrder::getDate,input.getEndDate());
        }
        if (input.getExtensionFilter()!=null && !input.getExtensionFilter().isBlank())
            design.restrict(q,RESOURCE,input.getExtensionFilter());
        var scoped = visible(q);
        input.applyHeaders(scoped,this::authorized);
        return orders.selectPage(new Page<>(export?1:input.getPageNum(),export?1001:input.getPageSize()),scoped);
    }

    /** 读取本批制单动态字段 -> 批查可见生产单 -> 仅为允许显示关联信息的管理端详情追加引用键。 */
    private List<Map<String,Object>> render(List<MpsOrder> docs,boolean detail,boolean references) {
        if (docs.isEmpty()) return List.of();
        design.fill(RESOURCE,docs);
        var parents = production.selectList(productionScope(false).select(TradeOrderEntity::getId,
                TradeOrderEntity::getOrderNo,TradeOrderEntity::getVersion)
                .in(TradeOrderEntity::getId,docs.stream().map(MpsOrder::getProductionId).distinct().toList()))
                .stream().collect(Collectors.toMap(TradeOrderEntity::getId, Function.identity()));
        return docs.stream().filter(d -> parents.containsKey(d.productionId))
                .map(d -> output(d,parents.get(d.productionId),detail,references)).toList();
    }

    /**
     * 只向能操作允许开裁的管理端用户提示公司开关。复核入口和字段 -> 每批读取一次 -> 追加到可见记录。
     *
     * @param rows 按当前人范围和字段权限投影后的制单
     */
    void appendCutRequirement(List<Map<String,Object>> rows) {
        // 开放平台、导出、打印及外部通知不需要公司设置，不能由该提示推断许可。
        if (rows.isEmpty() || RequestUtil.getInterfaceEntry() != ApiEntryEnum.ADMIN || RequestUtil.getOpenAccount() != null
                || !granted("mps:order:query") || !granted("mps:order:allowCut") || !authorized("productionId")
                || !authorized("status") || !authorized("cutAllowedFlag")
                || !authorized("totalQuantity")) return;
        // 使用当前设置提示操作，真正执行时在来源锁下重新检查。
        boolean required = automation.get(CuttingPolicies.CUT_REQUIRED);
        for (var row : rows) {
            if (row.containsKey("cutAllowedFlag")) row.put("cutAllowanceRequired", required);
        }
    }

    /** 已授权头行投影。 */
    public MpsVO.Listing page(MpsQueryDTO input) {
        var page = search(input,false);
        // 单页只读取一次与操作有关的公司参数。
        var rows = render(page.getRecords(),false,false);
        appendCutRequirement(rows);
        return new MpsVO.Listing(page.getTotal(), rows.stream().map(MpsVO::new).toList(), reverseOrderEnabled());
    }

    /** 详情及外部应用访问相同授权结果。 */
    public Map<String,Object> detail(Long id) {
        // 管理端详情才显示实际来源键。代理应用和旧开放契约沿用原来的可见列。
        var values = detail(id, RequestUtil.getInterfaceEntry() == ApiEntryEnum.ADMIN && RequestUtil.getOpenAccount() == null);
        // 只对交互详情补充操作提示，外部通知直接调用下方私有投影。
        appendCutRequirement(List.of(values));
        return values;
    }

    /** 按制单主键复核范围 -> 查询单头及明细 -> 根据调用入口追加合法材料引用。 */
    private Map<String,Object> detail(Long id, boolean references) {
        // 明确传递入口，避免从管理端发起的外部通知携带新的档案键。
        var result = render(List.of(get(id,false)),true,references);
        check(!result.isEmpty(),EXPIRED);
        return result.getFirst();
    }

    /** 对外通知不采用本人关联的只读扩展范围，有任一不可见的材料则整单拒发。 */
    public Map<String,Object> webhook(Long id, Set<String> paths) {
        var doc = find(id,false,false);
        if (doc.productionData!=null && paths.stream().anyMatch(path -> path.equals("materials") || path.startsWith("materials."))) {
            var items = rows(doc.productionData.materials());
            var allowed = visibleMaterials(items);
            for (var item : items) {
                permit(allowed.contains(item.materialId()));
                var archive = MaterialArchive.of(item.accessoryFlag()).resource;
                if (paths.contains("materials.specName")) permit(view(archive,"specifications"));
                if (paths.contains("materials.colorNumber")) permit(view(archive,"colors"));
                if (paths.contains("materials.unitName")) permit(view(archive,"processUnitId"));
            }
            if (paths.contains("materials.po")) permit(view(BOM,"po"));
        }
        if (paths.contains("measurements.position")) permit(view("productionOrderMeasurement","position"));
        // Webhook 限定原有授权的快照字段，不能因操作者在管理端登录而扩大载荷。
        return detail(id, false);
    }

    /** 动态字段批改入口与后端锁定前使用同一权限条件。 */
    public boolean extensionWritable() {
        return granted("mps:order:query") && granted("mps:order:update")
                && authorized("status") && authorized("productionId") && authorized("lines");
    }

    /** 导出保留订单配码及工序，不穿透来源权限。 */
    public List<Map<String,Object>> export(MpsQueryDTO query) {
        require("export");
        var page = search(query,true);
        check(page.getTotal()<=1000,"单次最多导出 1000 张制单，请缩小筛选条件");
        return render(page.getRecords(),true,false);
    }

    /** 共用 Excel 动态列组装。 */
    public MpsExcelVO workbook(MpsQueryDTO query) {
        return MpsExcelVO.assemble(export(query),design.schema(RESOURCE).fields(),this::authorized);
    }

    /** 变更记录仅返回时间和受控动作摘要。 */
    public List<MpsVO.History> history(Long id) {
        require("history");
        permit(authorized("status"));
        return audit.history(get(id,false).id, authorized("cutAllowedFlag"));
    }

    private MpsOrder init(Long productionId) {
        var doc = new MpsOrder();
        doc.id = ids.nextLongId();
        doc.productionId = productionId;
        doc.departmentId = RequestUtil.getRequestUser().getDepartmentId();
        check(doc.departmentId != null,"请先设置建档部门");
        var scope = resolver.resolve(MPS_ORDER);
        permit(switch (scope.kind()) {
            case ALL, SELF_OR_DEPARTMENTS -> true;
            case SELF -> scope.departmentId() == null || doc.departmentId.equals(scope.departmentId());
            case DEPARTMENTS -> scope.departmentIds().contains(doc.departmentId);
            default -> false;
        });
        doc.status = DRAFT;
        // 普通下达、批量下达和自动生成均须另行取得许可。
        doc.cutAllowedFlag = false;
        doc.version = 0;
        doc.deleted = false;
        return doc;
    }


    /** 防止把已占用数量叠加两次，或以换来源行绕过限额。 */
    static BigDecimal validate(List<MpsLine> rows,Map<Long,OrderLineEntity> available,Map<Long,BigDecimal> used) {
        check(!rows.isEmpty(),"请填写配码行");
        BigDecimal total = ZERO;
        Set<Long> seen = new HashSet<>();
        for (var line : rows) {
            var source = available.get(line.productionLineId);
            check(source!=null && Objects.equals(source.getItemId(),line.itemId),"来源行不可见或已变更");
            check(Objects.equals(line.itemId,rows.getFirst().itemId),"一份制单只能选择一个款号");
            check(seen.add(line.productionLineId),"同一生产行请合并数量");
            check(line.quantity != null && line.quantity.signum()>0 && line.quantity.stripTrailingZeros().scale()<=0,
                    "下达件数必须为正整数");
            check(line.quantity.add(used.getOrDefault(line.productionLineId,ZERO)).compareTo(source.getQuantity())<=0,
                    "本次件数超过生产行可下达数量，请重新查询");
            total = total.add(line.quantity);
        }
        check(total.precision()-total.scale()<=16,"合计件数过大");
        return total;
    }

    private List<MpsLine> mergeLines(List<MpsUpdateDTO.Line> input, List<MpsLine> previous,
                                    Map<Long,OrderLineEntity> choices,boolean add) {
        if (input == null) return previous;
        var existing = previous.stream().collect(Collectors.toMap(MpsLine::getId,Function.identity()));
        var result = new ArrayList<MpsLine>();
        for (var patch : input) {
            var row = patch.id()==null ? null : existing.remove(patch.id());
            if (row==null) {
                writable("lines",add);
                writable("productionLineId",add);
                writable("quantity",add);
                check(patch.id()==null && patch.productionLineId()!=null && choices.containsKey(patch.productionLineId()),
                        "请选择生产订单内可用的配码行");
                row = from(choices.get(patch.productionLineId()));
            } else {
                check(patch.productionLineId()==null || patch.productionLineId().equals(row.productionLineId),
                        "已有明细不可替换生产行");
                if (row.seq!=result.size()+1) writable("lines",false);
            }
            if (patch.quantity()!=null) {
                writable("lines",add);
                writable("quantity",add);
                row.quantity = patch.quantity();
            }
            if (patch.lineRemark()!=null) {
                writable("lines",add);
                writable("lineRemark",add);
                row.lineRemark = patch.lineRemark().strip();
            }
            row.seq = result.size()+1;
            row.rowExtensions = patch.rowExtensions();
            result.add(row);
        }
        if (!existing.isEmpty()) for (var key : List.of("lines","productionLineId","quantity","lineRemark")) writable(key,false);
        if (!previous.isEmpty()) check(result.stream().allMatch(row -> row.itemId.equals(previous.getFirst().itemId)),
                "制单已固定生产资料，不能更换款号");
        return result;
    }

    private List<MpsStep> mergeSteps(List<MpsUpdateDTO.Step> input,List<MpsStep> old,boolean add) {
        if (input==null) return old;
        // 不允许在工序组或来源档案撤权后通过猜测行主键提交动态值。
        if (!input.isEmpty() || !old.isEmpty()) permit(authorized("steps"));
        var previous = old.stream().collect(Collectors.toMap(MpsStep::getId,Function.identity()));
        var selected = input.stream().filter(p -> p.id()==null).map(MpsUpdateDTO.Step::operationId)
                .filter(Objects::nonNull).distinct().sorted().toList();
        Map<Long,ProcessOperationEntity> choices = Map.of();
        if (!selected.isEmpty()) {
            writable("steps",add);
            writable("operationId",add);
            choices = operations.selectList(operationScope().in(ProcessOperationEntity::getId,selected)
                    .orderByAsc(ProcessOperationEntity::getId).last("FOR UPDATE")).stream()
                    .collect(Collectors.toMap(ProcessOperationEntity::getId,Function.identity()));
        }
        var result = new ArrayList<MpsStep>();
        for (var patch : input) {
            var row = patch.id()==null ? null : previous.remove(patch.id());
            if (row==null) {
                check(patch.id()==null && patch.operationId()!=null && choices.containsKey(patch.operationId()),
                        "请选择已审且启用的工序");
                row = copy(choices.get(patch.operationId()));
            } else {
                check(patch.operationId()==null || patch.operationId().equals(row.operationId),"不可替换已有工序");
                if (row.seq!=result.size()+1) writable("steps",false);
            }
            if (patch.price()!=null) {
                writable("steps",add);
                writable("price",add);
                row.price = patch.price();
            }
            if (patch.stepRemark()!=null) {
                writable("steps",add);
                writable("stepRemark",add);
                row.stepRemark = patch.stepRemark().strip();
            }
            row.seq = result.size()+1;
            row.rowExtensions = patch.rowExtensions();
            result.add(row);
        }
        if (!previous.isEmpty()) for (var key : List.of("steps","operationId","price","stepRemark")) writable(key,false);
        return result;
    }

    private void persist(MpsOrder doc,String previous) {
        RequestUtil.verifyCurrentSession();
        if (previous==null) {
            check(orders.insert(doc)==1,"生产制单创建失败");
            return;
        }
        var q = Wrappers.lambdaUpdate(MpsOrder.class).eq(MpsOrder::getId,doc.id).eq(MpsOrder::getStatus,previous);
        check(orders.update(doc,scopes.update(q,MPS_ORDER,MpsOrder::getDepartmentId,MpsOrder::getCreateBy))==1,EXPIRED);
    }

    private void writeLines(Long id,List<MpsLine> old,List<MpsLine> rows,boolean add) {
        var oldKeys = rows.stream().map(MpsLine::getId).toList();
        var removed = old.stream().map(MpsLine::getId).filter(key -> !oldKeys.contains(key)).toList();
        if (!removed.isEmpty()) {
            // 反审后仍可能被已作废的执行单引用，不能通过删除、重建配码行绕过历史保护。
            requireUnused(id, true);
            // 精确核对实际删除件数，避免变更记录与行数据不一致。
            check(lines.deleteByIds(removed)==removed.size(),EXPIRED);
        }
        for (var row : rows) {
            if (row.id==null) {
                row.id = ids.nextLongId();
                row.orderId = id;
                row.version = 0;
                row.deleted = false;
                check(lines.insert(row)==1,EXPIRED);
            } else check(lines.updateById(row)==1,EXPIRED);
        }
        design.saveRows(RESOURCE,id,"lines",rows,oldKeys,rows.stream().map(MpsLine::getId).toList(),add);
    }

    private void writeSteps(Long id,List<MpsStep> old,List<MpsStep> rows,boolean add) {
        // 记录每个提交位置对应的原行主键，新行留空，不能按序号或工序档案号迁移值。
        var oldKeys = rows.stream().map(MpsStep::getId).toList();
        var keep = new HashSet<>(oldKeys);
        var removed = old.stream().map(MpsStep::getId).filter(key -> !keep.contains(key)).toList();
        if (!removed.isEmpty()) check(steps.deleteByIds(removed)==removed.size(),EXPIRED);
        for (var row : rows) {
            if (row.id==null) {
                row.id = ids.nextLongId();
                row.orderId = id;
                row.version = 0;
                row.deleted = false;
                check(steps.insert(row)==1,EXPIRED);
            } else check(steps.updateById(row)==1,EXPIRED);
        }
        design.saveRows(RESOURCE,id,"steps",rows,oldKeys,rows.stream().map(MpsStep::getId).toList(),add);
    }

    /** 草稿占用。锁订单后复核可见生产行、原有制单与其他草稿，审批前可以继续拆分。 */
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public String save(MpsUpdateDTO input,boolean add) {
        // 手工草稿允许按余量继续拆单，整单导入另在锁内禁止重复引用。
        return writeDraft(input, add, false, null);
    }

    /**
     * 复核整单导入权 -> 复核必填字段及关联配码。模板、文件和修正重传使用同一条件。
     * @throws BusinessException 缺少新增、导入、转单或来源关键信息权限
     */
    void requireImport() {
        // 整单建档和动态字段补丁是不同授权。
        require("importDocument");
        transfer();
        // 输入精确匹配来源的款号、PO、色、码，禁止利用错误探测不可见字段。
        permit(authorized("status") && authorized("available") && authorized("itemCode")
                && authorized("color") && authorized("sizeName") && authorized("po"));
        for (var key : ISSUE_FIELDS) {
            // 创建权限独立于修改权限。
            writable(key, true);
        }
    }

    /**
     * 整批来源校验。按生产订单号查找授权单头 -> 取配码并按可见款号裁剪。
     * @param codes 文件中不重复的订单编号
     * @return 本轮有权使用的已审订单和版本，不含客户资料
     */
    List<TradeOrderEntity> importOrders(Set<String> codes) {
        // 编号保留前导零，查询范围与选择生产单一致。
        if (codes.isEmpty()) return List.of();
        return production.selectList(productionScope(true)
                .select(TradeOrderEntity::getId, TradeOrderEntity::getOrderNo, TradeOrderEntity::getVersion)
                .in(TradeOrderEntity::getOrderNo, codes).orderByAsc(TradeOrderEntity::getId));
    }

    /**
     * 整批加载配码 -> 按款号实际可见范围过滤，仅用于导入匹配。
     * @param orderIds 已通过 importOrders 校验的生产订单
     * @return 授权配码，重复维度由导入器拒绝
     */
    List<OrderLineEntity> importLines(List<Long> orderIds) {
        // 配码继承单头范围，实际款号再独立复查。
        if (orderIds.isEmpty()) return List.of();
        var candidates = sourceLines.selectList(Wrappers.lambdaQuery(OrderLineEntity.class)
                .select(OrderLineEntity::getId, OrderLineEntity::getOrderId, OrderLineEntity::getItemId,
                        OrderLineEntity::getItemCode, OrderLineEntity::getPo, OrderLineEntity::getColor,
                        OrderLineEntity::getSizeName, OrderLineEntity::getQuantity)
                .in(OrderLineEntity::getOrderId, orderIds).orderByAsc(OrderLineEntity::getOrderId, OrderLineEntity::getPositionNo));
        // 不公开无权的来源及其存在性。
        var visible = visibleStyles(candidates.stream().map(OrderLineEntity::getItemId).filter(Objects::nonNull).distinct().toList());
        return candidates.stream().filter(row -> row.getItemId() != null && visible.contains(row.getItemId())).toList();
    }

    /**
     * 工序按精确编码反查 -> 限制为已审启用项，写入时再次加锁复查。
     * @param codes 文件中的工序编码
     * @return 可选档案标识与编码
     */
    List<ProcessOperationEntity> importSteps(Set<String> codes) {
        // 空工序只下达配码，不额外要求工序权限。
        if (codes.isEmpty()) return List.of();
        permit(authorized("operationCode"));
        writable("steps", true);
        writable("operationId", true);
        // 与工序选择器采用相同的审核和停用规则，不允许名称模糊匹配。
        return operations.selectList(operationScope().select(ProcessOperationEntity::getId, ProcessOperationEntity::getCode)
                .in(ProcessOperationEntity::getCode, codes).orderByAsc(ProcessOperationEntity::getId));
    }

    /**
     * 整批导入。重验操作及路由 -> 按来源锁序保存草稿和动态值 -> 记录各单变更并通知。
     * @param drafts 仅由导入器以授权配码匹配的草稿
     * @throws BusinessException 任一单版本、来源、占用或字段失败时全部回滚
     */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void importBatch(List<MpsUpdateDTO> drafts) {
        // 开放导入需显式配置目标建单路由。
        requireImport();
        RequestUtil.requireOpenRoute("POST /openapi/mps/order");
        // 每单先锁生产来源再复核版本、状态、余量以及工序，避免校验和提交之间的并发占用。
        var created = drafts.stream().sorted(Comparator.comparing(MpsUpdateDTO::productionId))
                .map(draft -> Long.valueOf(writeDraft(draft, true, true, null))).toList();
        // 保持主表通知上限，导入成功不自动审核。
        for (int start = 0; start < created.size(); start += MAX_BATCH) {
            // 所有分组使用原页面已配置的通知，不透传模板内容。
            design.notifySuccess(RESOURCE, "create", created.subList(start, Math.min(start + MAX_BATCH, created.size())));
        }
        log.info("生产制单 - 整单导入, count: {}", created.size());
    }

    /**
     * 制单共同持久化。锁来源和版本 -> 复核配码、历史占用与工序 -> 写快照、动态字段与审计。
     * @param input 经过入口校验的可写字段
     * @param add 是否新增
     * @param imported 是否要求来源配码从未被其他有效制单占用
     * @param reverse 独立制单时同事务生成并审核的生产单，常规流程不接收此参数
     * @return 制单主键，发生冲突由调用方回滚
     */
    private String writeDraft(MpsUpdateDTO input, boolean add, boolean imported, TradeOrderEntity reverse) {
        if (add) transfer(); else require("update");
        permit(authorized("status"));
        check(add ? input.id()==null && input.version()==null : input.id()!=null && input.version()!=null,
                "请核对制单主键和版本");
        var doc = add ? init(input.productionId()) : get(input.id(),true);
        check(DRAFT.equals(doc.status) && (add || doc.version.equals(input.version())),EXPIRED);
        check(input.productionId()==null || doc.productionId.equals(input.productionId()),"不能更换来源订单");
        var owner = parent(doc.productionId,true,true);
        if (add || input.productionVersion()!=null) check(Objects.equals(owner.getVersion(),input.productionVersion()),
                "生产订单已变化，请重新选单");
        var before = new MpsOrder();
        if (!add) org.springframework.beans.BeanUtils.copyProperties(doc,before);
        if (add) {
            writable("productionId",true);
            if (reverse != null) {
                // 唯一索引持久保护同一原始凭据，即使网络重传也不能留下第二张生产单。
                doc.reverseCustomerId = reverse.getPartyId();
                doc.reverseSourceNo = reverse.getExternalNo().strip();
            }
            doc.productionVersion = owner.getVersion();
            doc.productionRemark = owner.getProductionRemark();
            doc.packingRemark = owner.getPackingRemark();
        }
        if (input.date()!=null) {
            writable("date",add);
            doc.date = input.date();
        }
        if (input.dueDate()!=null) {
            writable("dueDate",add);
            doc.dueDate = input.dueDate();
        }
        if (input.remark()!=null) {
            writable("remark",add);
            doc.remark = input.remark().strip();
        }
        check(doc.date!=null && doc.dueDate!=null && !doc.dueDate.isBefore(doc.date),"请填写开单日期与交期，交期不能早于开单日期");
        var available = productionLines(doc.productionId);
        var old = add ? List.<MpsLine>of() : children(doc.id);
        if (doc.splitItemId != null) checkSplitPatch(input.lines(), old);
        var rows = mergeLines(input.lines(),old,available,add);
        if (imported) {
            // 即使第一次仅导入了部分数量，重传原文件也不能再次占用同一来源。
            var used = occupied(owner.getId(), null);
            check(rows.stream().noneMatch(row -> used.containsKey(row.productionLineId)),
                    "导入配码已有有效制单，请核对历史单据。剩余件数可使用手工下达");
        }
        doc.totalQuantity = validateDocument(doc, rows, available);
        // 手工选单、文件导入和新增配码均在最终行合并后核验，不能仅依赖候选查询。
        var keys = styleKeys(rows);
        permit(!keys.isEmpty() && visibleStyles(keys, true).containsAll(keys));
        var previous = add ? List.<MpsStep>of() : processes(doc.id);
        var work = mergeSteps(input.steps(),previous,add);
        if (add) {
            doc.productionData = capture(doc.productionId,rows.getFirst().itemId,available.values());
            doc.number = numbers.generateOrderNo(BizOrderTypeEnum.MPS_ORDER);
        }
        design.validateRequired(RESOURCE,doc,add?null:before);
        persist(doc,add?null:DRAFT);
        if (input.lines()!=null) writeLines(doc.id,old,rows,add);
        if (input.steps()!=null) writeSteps(doc.id,previous,work,add);
        design.save(RESOURCE,doc.id,input.extensions(),add);
        audit.record(doc,add?"add":"update",add?null:DRAFT);
        return doc.id.toString();
    }

    static String next(String previous, String action) {
        var target = switch (action) {
            case "approve" -> DRAFT.equals(previous) ? APPROVED : null;
            case "unapprove" -> APPROVED.equals(previous) ? DRAFT : null;
            case "allowCut", "cancelCut" -> APPROVED.equals(previous) ? APPROVED : null;
            case "close" -> APPROVED.equals(previous) ? CLOSED : null;
            case "reopen" -> CLOSED.equals(previous) ? APPROVED : null;
            case "void" -> DRAFT.equals(previous) ? VOID : null;
            case "delete" -> DRAFT.equals(previous) ? DRAFT : null;
            default -> null;
        };
        check(target!=null,"当前状态不能执行该操作");
        return target;
    }

    /**
     * 确保执行单据不会失去制单来源。持有制单锁 -> 逐域检查占用 -> 仅返回统一的业务冲突提示。
     * @param id 已锁定的制单主键
     * @param deleting 删除时保留已作废及撤销的历史引用
     * @throws BusinessException 任一部门存在阻止本次动作的引用
     */
    void requireUnused(Long id, boolean deleting) {
        // 已锁制单。跨部门草稿同样占量，历史裁剪计划仍需保留原制单。
        cutting.requireMpsFree(id, deleting);
        // 方案引用制单工序主键。未作废方案阻止反审或重建工序，历史方案仍阻止删除来源。
        check(orders.workstationUsage(id, deleting) == null, "此制单已有工位方案引用，请先核实后续业务");
        // 引用检查不能按操作人范围过滤，否则会遗漏其他部门已保存的草稿和已审核单。
        check(!notices.inUseByMps(id, deleting) && !supplies.inUseByMps(id, deleting)
                        && !cooperation.inUseByMps(id, deleting) && !stock.inUseByMps(id, deleting)
                        && !costs.inUseByMps(id, deleting) && !inspections.inUseByMps(id, deleting),
                deleting ? "已有后续单据引用此制单，请保留历史记录" : "此制单已被使用，请先处理后续业务");
    }

    /**
     * 在生产订单结案或撤销事务中同步制单。锁定目标集 -> 逐张复核范围及状态 -> 复用结案与成本操作。
     * @param productionId 调用方已锁定的生产订单
     * @param closing 结案时仅处理已审核制单，撤销时仅恢复本订单联动结案的制单
     * @throws BusinessException 任一制单失权、版本变化、成本归集失败时阻止整批流转
     */
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void syncCloseOnOrder(Long productionId, boolean closing) {
        // 上游持有订单锁。完整目标集不得按当前用户可见范围截断，否则会遗漏其他部门制单。
        var affected = orders.selectList(Wrappers.lambdaQuery(MpsOrder.class)
                .select(MpsOrder::getId, MpsOrder::getVersion)
                .eq(MpsOrder::getProductionId, productionId)
                .eq(MpsOrder::getStatus, closing ? APPROVED : CLOSED)
                .eq(!closing, MpsOrder::getClosedByProduction, true)
                .orderByAsc(MpsOrder::getId).last("FOR UPDATE"));
        // 无联动单据时，例如关闭开关后撤销普通订单，不需要额外制单权限。
        if (affected.isEmpty()) return;
        require("syncClose");
        // 手动结案不改变联动标志，反向也必须复核独立动作、路由和制单记录范围。
        var action = closing ? "close" : "reopen";
        RequestUtil.requireOpenRoute("POST /openapi/mps/order/transitions/" + action);
        for (var target : affected) {
            // 各单在原事务中检验版本、生产来源、款号范围，并保留制单自身的审计。
            transition(action, new MpsUpdateDTO.Transition(target.id, target.version), productionId);
        }
        // 只通知本次成功操作的制单，后续失败时不会保留已提交成功的日志。
        design.notifySuccess(RESOURCE, action, affected.stream().map(MpsOrder::getId).toList());
        log.info("生产制单 - 同步订单结案状态, count: {}", affected.size());
    }

    /**
     * 在制单锁下变更许可。已审制单 -> 复核正量与当前开关或检查有效裁剪 -> 仅变更许可标记。
     *
     * @param doc 已锁定并复核状态和版本的制单
     * @param allowing 允许开裁为真，取消开裁为假
     * @throws BusinessException 已重复操作、缺少字段权、来源失效或已有裁剪计划时拒绝
     */
    private void changeCutAllowance(MpsOrder doc, boolean allowing) {
        // 开裁操作使用专权，普通制单修改权不能写入该字段。
        permit(authorized("cutAllowedFlag"));
        if (allowing) {
            // 允许前复核本次有效的公司配置、制单数量和在制生产来源。
            permit(authorized("totalQuantity"));
            check(automation.get(CuttingPolicies.CUT_REQUIRED), "公司未启用制单开裁许可");
            check(Boolean.FALSE.equals(doc.cutAllowedFlag), "开裁许可已变化，请刷新后重试");
            check(doc.totalQuantity != null && doc.totalQuantity.signum() > 0 && doc.totalQuantity.stripTrailingZeros().scale() <= 0,
                    "制单数量必须为正整数才能允许开裁");
            parent(doc.productionId, true, true);
        } else {
            // 即使公司已停用开关也可撤回旧许可。全部部门的未作废计划均会阻止撤回。
            check(Boolean.TRUE.equals(doc.cutAllowedFlag), "开裁许可已变化，请刷新后重试");
            cutting.requireMpsFree(doc.id, false);
        }
        // 统一流转入口负责会话复查、版本更新和成功后的审计。
        doc.cutAllowedFlag = allowing;
    }

    /** 手动动作。禁止指定联动来源 -> 复用制单状态及下游保护校验。 */
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public String transition(String action,MpsUpdateDTO.Transition input) {
        // 只有可信的订单结案流程可以传入实际来源。
        return transition(action, input, null);
    }

    /**
     * 统一状态流转。锁定制单并核验来源 -> 按审核、结案或逆向操作检查关联 -> 按原版本保存并记录动作。
     * @param action 制单动作
     * @param input 目标主键及版本
     * @param syncOrderId 生产订单联动时的可信主键
     * @return 目标制单主键，状态冲突、手工拆除联动或越权则拒绝
     */
    private String transition(String action, MpsUpdateDTO.Transition input, Long syncOrderId) {
        check(TRANSITIONS.contains(action),"不支持该操作");
        require(action);
        permit(authorized("status"));
        var doc = get(input.id(),true);
        // 生产订单与制单必须保持同一实际归属。
        check(syncOrderId == null || syncOrderId.equals(doc.productionId), "制单关联的生产订单已变化");
        check(Objects.equals(input.version(),doc.version),EXPIRED);
        var previous = doc.status;
        var target = next(previous,action);
        if ("allowCut".equals(action) || "cancelCut".equals(action)) {
            // 审核状态不变，许可变化仍按原版本推进并单独记账。
            changeCutAllowance(doc, "allowCut".equals(action));
        } else if ("approve".equals(action)) {
            permit(authorized("quantity") && authorized("productionLineId"));
            var owner = parent(doc.productionId,true,true);
            var current = children(doc.id);
            var source = productionLines(doc.productionId);
            if (doc.splitItemId != null) {
                // 草稿可能在规格停用前生成。审核重新锁定配码并校验实物身份，反审和作废保持可用。
                permit(view(LINE, "colorCode") && view(ORDER, "brandId"));
                var selected = suits.parts(new ArrayList<>(source.values()), owner.getSuitData(), true).stream()
                        .filter(part -> doc.splitPartId.equals(part.relation().getId())).toList();
                check(selected.size() == 1, "原订单子款组成已失效，不能审核");
                var latest = suits.expand(selected, owner.getBrandId()).get(doc.splitPartId);
                verifySplitRows(current, latest);
            }
            validateDocument(doc, current, source);
        } else if ("close".equals(action)) {
            // 标志和制单状态按同一版本提交，撤销时不干预此前已手动结案的制单。
            doc.closedByProduction = syncOrderId != null;
            // 保留原执行单和下达额度，归集异常随制单事务回滚。
            if (automation.get(MpsCostPolicies.COLLECT)) {
                costService.getObject().collectOnClose(doc.id, input.version());
            }
        } else if ("reopen".equals(action)) {
            // 订单仍结案时不得手工恢复联动制单，也不能以撤销订单为由恢复手工结案单。
            check(Boolean.TRUE.equals(doc.closedByProduction) == (syncOrderId != null),
                    "联动结案的制单请从生产订单撤销结案");
            doc.closedByProduction = false;
        } else {
            // 不能通过反审核隐式取消许可，许可撤权用户只看到通用冲突提示。
            if ("unapprove".equals(action)) {
                check(!Boolean.TRUE.equals(doc.cutAllowedFlag), authorized("cutAllowedFlag")
                        ? "请先取消开裁再反审核" : "此制单当前不能反审核，请联系有权限的人员处理");
            }
            // 同一把制单锁串行化下游新增和本次来源失效操作。
            requireUnused(doc.id, "delete".equals(action));
        }
        doc.status = target;
        if ("delete".equals(action)) {
            RequestUtil.verifyCurrentSession();
            check(orders.delete(scope(false).eq(MpsOrder::getId,doc.id).eq(MpsOrder::getStatus,DRAFT)
                    .eq(MpsOrder::getVersion,input.version()))==1,EXPIRED);
            lines.delete(Wrappers.lambdaQuery(MpsLine.class).eq(MpsLine::getOrderId,doc.id));
            steps.delete(Wrappers.lambdaQuery(MpsStep.class).eq(MpsStep::getOrderId,doc.id));
        } else persist(doc,previous);
        audit.record(doc,action,previous);
        return doc.id.toString();
    }

    /**
     * 提供成本等关联报表的受控主键集。校验查询及来源字段 -> 收窄父单和款号范围 -> 仅返回主键。
     * @param read 是否仅用于页面阅读，导出与写入必须为 false
     * @return 可见制单主键，无记录时调用方应拒绝匹配任何制单
     */
    public List<Long> visibleOrderIds(boolean read) {
        // 与查询列表使用完全相同的生产订单及款号归属判断。
        return orders.selectList(visible(scope(read)).select(MpsOrder::getId)).stream()
                .map(MpsOrder::getId).toList();
    }

    /**
     * 生产执行不依赖 BOM。检查查询、来源和明细 -> 检查单号、状态、生产行及下达量。
     * @throws BusinessException 无权识别来源或核验数量
     */
    private void requireExecution() {
        // 所有使用场景都必须能查看来源订单和制单配码。
        require("query");
        // 仅有关联查看时不允许借由其他执行单推断受限数量。
        permit(authorized("number") && authorized("status") && authorized("productionLineId") && authorized("quantity"));
    }

    /**
     * 构建生产执行候选。按制单条件分批读取 -> 批量复核生产单、配码及款号 -> 按权限裁剪标识。
     * @param productionId 可选订单主键
     * @param keyword 可选制单编号片段
     * @param productionLineId 可选订单配码行主键
     * @return 可用配码，仅提供下达数量，不代替执行模块的用途限额
     * @throws BusinessException 缺少制单或必要来源授权
     */
    public List<MpsVO.Execution> executions(Long productionId, String keyword, Long productionLineId) {
        // 候选和写入使用同一授权边界，不能因只读关联本人而额外选单。
        requireExecution();
        // 不加载工价、扩展值及 JSON 技术资料。
        var query = Wrappers.lambdaQuery(MpsOrder.class).select(MpsOrder::getId, MpsOrder::getNumber, MpsOrder::getProductionId)
                .eq(MpsOrder::getStatus, APPROVED)
                .eq(productionId != null, MpsOrder::getProductionId, productionId)
                .like(keyword != null && !keyword.isBlank(), MpsOrder::getNumber, keyword == null ? null : keyword.strip());
        if (productionLineId != null) {
            // 候选按真实生产行缩小范围，避免用 PO/颜色/尺码文本跨订单匹配。
            var ids = lines.selectList(Wrappers.lambdaQuery(MpsLine.class).select(MpsLine::getOrderId)
                    .eq(MpsLine::getProductionLineId, productionLineId)).stream().map(MpsLine::getOrderId).toList();
            if (ids.isEmpty()) return List.of();
            // 这些主键只用于缩小范围，不直接返回。
            query.in(MpsOrder::getId, ids);
        }
        // 在范围收敛前确定稳定翻页顺序；不可见的头行不占选择器条数。
        query.orderByDesc(MpsOrder::getCreateTime, MpsOrder::getId);
        // 下游选单只接受原始部门和创建人范围。
        var allowed = scopes.query(query, MPS_ORDER, MpsOrder::getDepartmentId);
        // 逐页补足有权候选，业务属性只对已授权的行赋值。
        List<MpsVO.Execution> result = new ArrayList<>();
        for (int page = 1; result.size() < EXECUTION_LIMIT; page++) {
            // 每批只取固定数量头记录，不需要未收敛的总条数。
            var docs = orders.selectPage(new Page<>(page, EXECUTION_LIMIT, false), allowed).getRecords();
            if (docs.isEmpty()) break;
            // 按来源、款号范围及明细属性再次裁剪。
            appendExecutions(docs, productionLineId, result);
            if (docs.size() < EXECUTION_LIMIT) break;
        }
        return result;
    }

    /**
     * 批量投影可执行的制单。查询有效订单 -> 取对应行和可见款号 -> 按控制项生成选单。
     * @param docs 原范围内已审制单
     * @param productionLineId 指定时只输出该配码
     * @param result 收集有权制单，达到选择器上限后停止
     */
    private void appendExecutions(List<MpsOrder> docs, Long productionLineId, List<MpsVO.Execution> result) {
        // 已结案、待调整或授权收回的生产单均不能用作新单来源。
        var parents = production.selectList(productionScope(true)
                .select(TradeOrderEntity::getId, TradeOrderEntity::getOrderNo)
                .in(TradeOrderEntity::getId, docs.stream().map(MpsOrder::getProductionId).distinct().toList())).stream()
                .collect(Collectors.toMap(TradeOrderEntity::getId, TradeOrderEntity::getOrderNo));
        if (parents.isEmpty()) return;
        // 制单行按单头继承数据范围，不能只依赖调用方指定的生产行主键。
        var rows = lines.selectList(Wrappers.lambdaQuery(MpsLine.class)
                .select(MpsLine::getId, MpsLine::getOrderId, MpsLine::getProductionLineId, MpsLine::getItemId,
                        MpsLine::getItemCode, MpsLine::getItemName, MpsLine::getPo, MpsLine::getColor,
                        MpsLine::getSizeName, MpsLine::getQuantity, MpsLine::getSetItemId)
                .in(MpsLine::getOrderId, docs.stream().filter(d -> parents.containsKey(d.productionId)).map(MpsOrder::getId).toList())
                .orderByAsc(MpsLine::getSeq).orderByDesc(MpsLine::getCreateTime));
        // 所有款号均须可见，单头与配码不得分开授权来源范围。
        var visible = visibleStyles(styleKeys(rows));
        // 保留数据库中的行顺序，通过单头主键匹配。
        var grouped = rows.stream().collect(Collectors.groupingBy(MpsLine::getOrderId));
        // 一次请求中的来源字段权限相同，避免逐行重复鉴权。
        var keys = List.of("itemId", "itemCode", "itemName", "po", "color", "sizeName").stream()
                .filter(this::authorized).collect(Collectors.toSet());
        for (var doc : docs) {
            // 当前单未获得生产单、行或款号范围时，整张候选不输出。
            var items = grouped.get(doc.id);
            if (items == null || !visible.containsAll(styleKeys(items))
                    || items.getFirst().setItemId != null && !suitVisible()) continue;
            // 必要关联键及数量已在准入时校验，可选字段逐个裁剪。
            var selected = items.stream().filter(row -> productionLineId == null || productionLineId.equals(row.productionLineId))
                    .map(row -> new MpsVO.ExecutionLine(row.id.toString(), row.productionLineId.toString(),
                            keys.contains("itemId") ? row.itemId.toString() : null, keys.contains("itemCode") ? row.itemCode : null,
                            keys.contains("itemName") ? row.itemName : null, keys.contains("po") ? row.po : null,
                            keys.contains("color") ? row.color : null, keys.contains("sizeName") ? row.sizeName : null,
                            row.quantity.stripTrailingZeros().toPlainString())).toList();
            if (selected.isEmpty()) continue;
            // 单据主键一律以字符串返回，避免浏览器转换长整型后失真。
            result.add(new MpsVO.Execution(doc.id.toString(), doc.number, doc.productionId.toString(),
                    parents.get(doc.productionId), selected));
            if (result.size() == EXECUTION_LIMIT) return;
        }
    }

    /**
     * 执行单在自身事务内按生产行取限额。锁生产单 -> 锁制单并核状态 -> 读取生效配码并校验款号范围。
     * @param mpsId 制单主键
     * @param productionId 必须匹配的生产单主键
     * @param lock 保存和状态推进必须传 true
     * @return 只供内部按行校验数量的记录，禁止直接对外返回
     * @throws BusinessException 状态、范围、来源归属或必要权限不符
     */
    public List<MpsLine> execution(Long mpsId, Long productionId, boolean lock) {
        // 制单来源、订单、款号与下达件数必须可见。
        requireExecution();
        // 制单永不能重绑生产单，拒绝跨单套用。
        check(mpsId != null && productionId != null, "请选择有效的生产订单与制单");
        // 从提交的生产单开始建立固定锁顺序，校验订单可执行性。
        parent(productionId, true, lock);
        // 锁定后重读制单，拒绝等待期间反审、作废和切换来源。
        var doc = find(mpsId, false, lock);
        check(APPROVED.equals(doc.status) && productionId.equals(doc.productionId), "请选择当前生产订单下已审核的制单");
        // 执行只需配码身份及件数，不能将工价、备注或附件带入其他领域。
        var query = Wrappers.lambdaQuery(MpsLine.class)
                .select(MpsLine::getId, MpsLine::getOrderId, MpsLine::getProductionLineId, MpsLine::getItemId, MpsLine::getQuantity,
                        MpsLine::getSetItemId, MpsLine::getChildSkuId, MpsLine::getPiecesPerSet, MpsLine::getColor,
                        MpsLine::getSizeName, MpsLine::getItemCode, MpsLine::getItemName, MpsLine::getPo)
                .eq(MpsLine::getOrderId, mpsId).orderByAsc(MpsLine::getSeq).orderByDesc(MpsLine::getCreateTime);
        // 在可重复读事务中也必须按最新审核的配码量校验，不沿用选单瞬间的快照。
        if (lock) query.last("FOR UPDATE");
        // 锁定明细后再检查款号范围。
        var rows = lines.selectList(query);
        // 跨范围或已移除的款号不能继续转单。
        var styles = styleKeys(rows);
        if (doc.splitItemId != null) permit(suitVisible());
        permit(!styles.isEmpty() && visibleStyles(styles, lock).containsAll(styles));
        return rows;
    }

    /**
     * 按稳定行键取本批件数。定位制单 -> 锁定并复核两层单据 -> 检查生产配码匹配。
     * @param mpsLineId 制单行主键
     * @param productionLineId 生产单行主键
     * @param lock 保存及状态推进传 true
     * @return 只供内部限额计算的制单行
     * @throws BusinessException 制单不可见、不可用或行不匹配
     */
    public MpsLine executionLine(Long mpsLineId, Long productionLineId, boolean lock) {
        // 先核权再查行，错误消息不透露其他部门来源内容。
        requireExecution();
        // 限定两个主键，防止把相同款色码的不同生产批次混用。
        var origin = lines.selectOne(Wrappers.lambdaQuery(MpsLine.class).select(MpsLine::getOrderId)
                .eq(MpsLine::getId, mpsLineId).eq(MpsLine::getProductionLineId, productionLineId));
        permit(origin != null);
        // 此处只定位生产单，不提前锁定制单。
        var doc = find(origin.orderId, false, false);
        // 当前读复核选中行，旧行被移除或来源已变化时拒绝保存。
        var row = execution(doc.id, doc.productionId, lock).stream()
                .filter(item -> item.id.equals(mpsLineId) && item.productionLineId.equals(productionLineId))
                .findFirst();
        permit(row.isPresent());
        return row.orElseThrow();
    }

    /**
     * 批量追溯执行行。按制单行反查单头 -> 裁剪单头及来源范围 -> 返回行到可见制单的对应关系。
     * @param lineIds 执行单上已保存的制单行主键
     * @return 仅可见行至单头的映射，不提供数量、工价及用途
     * @throws BusinessException 缺少查询、单号或生产行权限
     */
    public Map<Long, Source> historyLines(Set<Long> lineIds) {
        if (lineIds.isEmpty()) return Map.of();
        // 与转单分开，冲销后的历史追溯不要求仍有数量查看权。
        require("query");
        permit(authorized("productionLineId") && authorized("status") && authorized("number"));
        // 只读取内部主外键，后续必须通过单头、订单及款号范围校验。
        var rows = lines.selectList(Wrappers.lambdaQuery(MpsLine.class)
                .select(MpsLine::getId, MpsLine::getOrderId).in(MpsLine::getId, lineIds));
        // 复用通知历史授权，不能使用仅关联本人的额外范围。
        var heads = historySources(rows.stream().map(MpsLine::getOrderId).collect(Collectors.toSet()));
        // 不输出无权制单的行键，调用方不得自行拼接历史编号。
        return rows.stream().filter(row -> heads.containsKey(row.orderId))
                .collect(Collectors.toMap(MpsLine::getId, row -> heads.get(row.orderId)));
    }

    /** 面辅料分别按档案查询权裁剪，通知必须继续按实际选中行校验。 */
    private Source project(MpsOrder doc,List<MpsLine> children) {
        if (doc.productionData==null || children.isEmpty()) return null;
        var items = rows(doc.productionData.materials());
        var visible = visibleMaterials(items);
        if (visible.isEmpty()) return null;
        return new Source(doc.id,doc.number,doc.productionId,items.stream()
                .filter(item -> visible.contains(item.materialId()))
                .flatMap(item -> allocate(item,children).stream()).toList());
    }

    private void reference() {
        require("query");
        permit(authorized("number") && authorized("status") && authorized("productionLineId") && authorized("requiredQty"));
    }

    /** 下游选单不借用仅关联本人的只读授权。 */
    public List<Source> choices(Long productionId) {
        reference();
        parent(productionId,true,false);
        return orders.selectList(scope(false).eq(MpsOrder::getProductionId,productionId)
                        .eq(MpsOrder::getStatus,APPROVED).orderByDesc(MpsOrder::getId)).stream()
                .map(doc -> {
                    var rows = children(doc.id);
                    var styles = styleKeys(rows);
                    return visibleStyles(styles).containsAll(styles) && (doc.splitItemId == null || suitVisible())
                            ? project(doc,rows) : null;
                }).filter(Objects::nonNull).toList();
    }

    /** 锁定时必须由领料事务调用，禁止使用本次选择以外的生产行核量。 */
    public Source source(Long id,boolean lock) {
        reference();
        var first = find(id,false,false);
        parent(first.productionId,true,lock);
        var doc = get(id,lock);
        check(APPROVED.equals(doc.status),"只能选择已审核制单");
        var result = project(doc,children(doc.id));
        permit(result!=null);
        return result;
    }

    /**
     * 供外协等领域按制单号筛选。核对单号权限 -> 依原范围复核订单和款号 -> 只交付可见主键。
     * @param keyword 制单号片段
     * @return 匹配的历史制单主键，空白或没有匹配均返回空集
     * @throws BusinessException 无权查看来源或制单编号
     */
    public List<Long> historyIdsByNo(String keyword) {
        // 复用历史回显口径，避免按隐藏编号筛选。
        require("query");
        permit(authorized("number") && authorized("status"));
        if (keyword == null || keyword.isBlank()) return List.of();
        // 查询只返回主键，不返回历史记录状态和工艺字段。
        return orders.selectList(visible(scope(false).like(MpsOrder::getNumber, keyword.strip()))
                        .select(MpsOrder::getId)).stream().map(MpsOrder::getId).toList();
    }

    /** 批量查询历史关联，已作废单据也可追溯，不允许返回可占用量。 */
    public Map<Long,Source> historySources(Set<Long> keys) {
        if (keys.isEmpty()) return Map.of();
        require("query");
        permit(authorized("number") && authorized("status"));
        return orders.selectList(visible(scope(false).in(MpsOrder::getId,keys))
                .select(MpsOrder::getId,MpsOrder::getNumber,MpsOrder::getProductionId)).stream()
                .collect(Collectors.toMap(MpsOrder::getId,d -> new Source(d.id,d.number,d.productionId,List.of())));
    }

    /** 历史通知只允许引用原范围可见的制单。 */
    public Source historySource(Long id) {
        var result = historySources(Set.of(id)).get(id);
        permit(result!=null);
        return result;
    }

    /** 限定已登记的明细组，在原范围内复核来源、组授权和导入状态。 */
    public MpsOrder rowWorkbook(Long id, String section, boolean writing) {
        require(writing?"import":"export");
        check("lines".equals(section) || "steps".equals(section),"未知制单明细分组");
        permit(authorized(section));
        find(id,false,false);
        var doc = get(id,false);
        if (writing) {
            require("update");
            permit(authorized("status") && fields.canEdit(RESOURCE,section));
            check(DRAFT.equals(doc.status),"仅草稿可导入明细字段");
            parent(doc.productionId,true,false);
        }
        if ("steps".equals(section)) {
            doc.steps = processes(id);
            design.fillRows(RESOURCE,id,section,doc.steps,MpsStep::getId);
        } else {
            doc.lines = children(id);
            design.fillRows(RESOURCE,id,section,doc.lines,MpsLine::getId);
        }
        return doc;
    }

    /** 动态字段工作簿复用查询范围，包含生产来源和款号。 */
    public List<Long> extensionIds(List<Long> subset) {
        if (subset!=null && subset.isEmpty()) return List.of();
        return orders.selectList(visible(scope(true).in(subset!=null,MpsOrder::getId,subset))
                .select(MpsOrder::getId)).stream().map(MpsOrder::getId).toList();
    }

    /** 单条与工作簿共用锁定校验，工作簿入口额外校验导入权。 */
    @Transactional(propagation=Propagation.MANDATORY)
    public void verifyExtensionUpdate(Long id) {
        require("update");
        permit(authorized("status"));
        var doc = get(id,true);
        check(DRAFT.equals(doc.status),"仅草稿可修改动态字段");
        parent(doc.productionId,true,true);
    }

    /** 记录动态字段批量维护动作。 */
    @Transactional(propagation=Propagation.MANDATORY)
    public void recordExtensionChange(Long id,int version) {
        var doc = get(id,true);
        check(DRAFT.equals(doc.status) && Objects.equals(doc.version,version),EXPIRED);
        audit.record(doc,"update",DRAFT);
    }
}
