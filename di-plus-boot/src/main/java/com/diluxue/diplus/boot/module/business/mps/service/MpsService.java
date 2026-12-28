package com.diluxue.diplus.boot.module.business.mps.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.boot.module.business.cooperation.dao.CooperationDocumentDao;
import com.diluxue.diplus.boot.module.business.cost.dao.MpsCostDao;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.mps.controller.admin.MpsController.Query;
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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import java.math.BigDecimal;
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
@RequiredArgsConstructor
public class MpsService {
    public static final List<String> TRANSITIONS = List.of("approve","unapprove","void","delete");
    public static final String DRAFT = "DRAFT", APPROVED = "APPROVED", VOID = "VOID";
    private static final String RESOURCE = "mpsOrder", ORDER = "productionOrder", LINE = "productionOrderLine";
    private static final String BOM = "productionOrderBom", ITEM = "productItem", OP = "processOperation";
    private static final String EXPIRED = "单据已变化，请刷新后重试";
    /** 下游选择器最多同时提供的制单数，继续检索时可指定生产单或制单号。 */
    private static final int EXECUTION_LIMIT = 50;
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
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final FieldAccess fields;
    private final SnowflakeIdGenerator ids;
    private final BizNoUtil numbers;
    private final PageDesignService design;
    private final MpsAudit audit;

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

    private boolean granted(String key) {
        var user = RequestUtil.getRequestUser();
        var rights = RequestUtil.getUserPermission();
        return user != null && Boolean.TRUE.equals(user.getAdministratorFlag())
                || rights != null && rights.getPermissionList() != null && rights.getPermissionList().contains(key);
    }

    private boolean view(String resource, String... keys) {
        return Arrays.stream(keys).allMatch(key -> fields.canView(resource, key));
    }

    /** 制单字段必须同时具备当前业务字段权及来源授权。 */
    public boolean authorized(String key) {
        if ("productionNo".equals(key)) return authorized("productionId");
        if ("operationName".equals(key)) return authorized("operationId");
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
            case "steps" -> granted("process:operation:query") && view(OP,"name","status","checkState");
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

    private Set<Long> visibleStyles(Collection<Long> keys) {
        if (keys.isEmpty()) return Set.of();
        var q = Wrappers.lambdaQuery(ProductItemEntity.class).select(ProductItemEntity::getId).in(ProductItemEntity::getId,keys);
        return styles.selectList(scopes.query(q, DataScopeTypeEnum.PRODUCT_ITEM, ProductItemEntity::getDepartmentId))
                .stream().map(ProductItemEntity::getId).collect(Collectors.toSet());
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
        var keys = rows.stream().map(MpsLine::getItemId).collect(Collectors.toSet());
        permit(!keys.isEmpty() && visibleStyles(keys).containsAll(keys));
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

    /** 全范围核量。仅在同源草稿、有修改权限时排除本单；不返回其他制单内容。 */
    private Map<Long,BigDecimal> occupied(Long productionId, Long excludeId) {
        var keys = orders.selectList(Wrappers.lambdaQuery(MpsOrder.class).select(MpsOrder::getId)
                .eq(MpsOrder::getProductionId,productionId).ne(MpsOrder::getStatus,VOID)
                .ne(excludeId!=null,MpsOrder::getId,excludeId)).stream().map(MpsOrder::getId).toList();
        if (keys.isEmpty()) return Map.of();
        return lines.selectList(Wrappers.lambdaQuery(MpsLine.class).select(MpsLine::getProductionLineId,MpsLine::getQuantity)
                .in(MpsLine::getOrderId,keys)).stream()
                .collect(Collectors.toMap(MpsLine::getProductionLineId,MpsLine::getQuantity,BigDecimal::add));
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
        if (original != null) {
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
        result.put("lines",productionLines(id).values().stream().map(row -> line(from(row),row,used)).toList());
        return result;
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

    /** 首次下达固定生产资料。订单 BOM 只取本款，所有组合按分单行动态计算适用量。 */
    private MpsData capture(Long productionId, Long itemId,Collection<OrderLineEntity> originals) {
        var variants = new HashMap<Long,Map<String,Set<String>>>();
        var dimensions = new HashMap<Long,Map<String,Set<String>>>();
        for (var color : colors.selectList(Wrappers.lambdaQuery(ProductItemColorEntity.class)
                .eq(ProductItemColorEntity::getItemId,itemId)))
            ProductionSourceBinding.indexVariant(variants,itemId,color.getCode(),color.getName());
        for (var size : sizes.selectList(Wrappers.lambdaQuery(ProductItemSizeEntity.class)
                .eq(ProductItemSizeEntity::getItemId,itemId)))
            ProductionSourceBinding.indexVariant(dimensions,itemId,size.getCode(),size.getName());
        var items = boms.selectList(Wrappers.lambdaQuery(ProductionBomEntity.class)
                .eq(ProductionBomEntity::getOrderId,productionId).eq(ProductionBomEntity::getItemId,itemId)
                .orderByAsc(ProductionBomEntity::getPositionNo)).stream().map(m ->
                new MpsData.Material(m.getId(),m.getMaterialId(),m.getAccessoryFlag(),m.getMaterialCode(),
                        m.getMaterialName(),m.getSpecName(),m.getUnitName(),m.getUsageName(),m.getColorNumber(),
                        m.getStyleColor(),m.getStyleSize(),m.getPo(),m.getQuantity(),m.getLossRate(),
                        originals.stream().filter(line -> applies(m,line,variants.get(itemId),dimensions.get(itemId)))
                                .map(OrderLineEntity::getId).toList())).toList();
        var sizes = measures.selectList(Wrappers.lambdaQuery(ProductionMeasurementEntity.class)
                .eq(ProductionMeasurementEntity::getOrderId,productionId).eq(ProductionMeasurementEntity::getItemId,itemId)
                .orderByAsc(ProductionMeasurementEntity::getPositionNo)).stream().map(m ->
                new MpsData.Measurement(m.getPosition(),m.getMethod(),m.getSizeCode(),m.getValue(),m.getTolerance())).toList();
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
                        OrderRules.plannedQuantity(row.quantity,material.singleQty(),material.lossRate()))).toList();
    }

    /** 回显和通知均按面、辅料类别分别收敛到档案范围。 */
    private Set<Long> visibleMaterials(List<MpsData.Material> keys) {
        Set<Long> visible = new HashSet<>();
        for (var type : MaterialArchive.values()) {
            if (!granted(type.permission + "query") || !view(type.resource,"name","code")) continue;
            var group = keys.stream().filter(m -> Objects.equals(m.accessoryFlag(),type.accessory()))
                    .map(MpsData.Material::materialId).filter(Objects::nonNull).distinct().toList();
            if (group.isEmpty()) continue;
            var q = Wrappers.lambdaQuery(MaterialItemEntity.class).select(MaterialItemEntity::getId)
                    .in(MaterialItemEntity::getId,group).eq(MaterialItemEntity::getAccessoryFlag,type.accessory());
            materials.selectList(scopes.query(q,type.scope,MaterialItemEntity::getDepartmentId))
                    .forEach(m -> visible.add(m.getId()));
        }
        return visible;
    }

    private Map<String,Object> material(MpsData.Material m,List<MpsLine> rows) {
        Map<String,Object> out = new LinkedHashMap<>();
        put(out,"bomId",m.bomId());
        var type = MaterialArchive.of(m.accessoryFlag());
        show(out,"materialCode",m.materialCode());
        show(out,"materialName",m.materialName());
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

    private void technical(Map<String,Object> result,MpsData data,List<MpsLine> lines) {
        if (data == null) return;
        if (authorized("materials")) {
            var visible = visibleMaterials(rows(data.materials()));
            result.put("materials",rows(data.materials()).stream().filter(m -> visible.contains(m.materialId()))
                    .map(m -> material(m,lines)).toList());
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

    private Map<String,Object> output(MpsOrder doc, TradeOrderEntity owner, boolean detail) {
        Map<String,Object> values = new LinkedHashMap<>();
        put(values,"id",doc.id);
        values.put("version",doc.version);
        values.put("productionVersion",owner.getVersion());
        values.put("extensions",doc.extensions);
        show(values,"productionId",doc.productionId);
        show(values,"productionNo",owner.getOrderNo());
        show(values,"number",doc.number);
        show(values,"status",doc.status);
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
            if (authorized("steps")) values.put("steps",processes(doc.id).stream().map(this::step).toList());
            technical(values,doc.productionData,items);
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
            var byOrder = lines.selectList(Wrappers.lambdaQuery(MpsLine.class).select(MpsLine::getItemId,MpsLine::getOrderId)
                    .in(MpsLine::getOrderId,ids)).stream().collect(Collectors.groupingBy(MpsLine::getOrderId));
            var styles = visibleStyles(byOrder.values().stream().flatMap(Collection::stream).map(MpsLine::getItemId).distinct().toList());
            byOrder.forEach((id,items) -> {
                if (items.stream().allMatch(l -> styles.contains(l.itemId))) allowed.add(id);
            });
        }
        return allowed.isEmpty() ? q.eq(MpsOrder::getId,0L) : q.in(MpsOrder::getId,allowed);
    }

    private Page<MpsOrder> search(Query input,boolean export) {
        var q = scope(!export);
        if (input.keyword()!=null && !input.keyword().isBlank()) {
            permit(authorized("number"));
            q.like(MpsOrder::getNumber,input.keyword().strip());
        }
        if (input.productionId()!=null) q.eq(MpsOrder::getProductionId,input.productionId());
        if (input.status()!=null && !input.status().isBlank()) {
            permit(authorized("status"));
            q.eq(MpsOrder::getStatus,input.status());
        }
        if (input.startDate()!=null || input.endDate()!=null) {
            permit(authorized("date"));
            q.ge(input.startDate()!=null,MpsOrder::getDate,input.startDate())
                    .le(input.endDate()!=null,MpsOrder::getDate,input.endDate());
        }
        if (input.extensionFilter()!=null && !input.extensionFilter().isBlank()) design.restrict(q,RESOURCE,input.extensionFilter());
        return orders.selectPage(new Page<>(export?1:input.pageNum(),export?1001:input.pageSize()),
                visible(q).orderByDesc(MpsOrder::getCreateTime,MpsOrder::getId));
    }

    private List<Map<String,Object>> render(List<MpsOrder> docs,boolean detail) {
        if (docs.isEmpty()) return List.of();
        design.fill(RESOURCE,docs);
        var parents = production.selectList(productionScope(false).select(TradeOrderEntity::getId,
                TradeOrderEntity::getOrderNo,TradeOrderEntity::getVersion)
                .in(TradeOrderEntity::getId,docs.stream().map(MpsOrder::getProductionId).distinct().toList()))
                .stream().collect(Collectors.toMap(TradeOrderEntity::getId, Function.identity()));
        return docs.stream().filter(d -> parents.containsKey(d.productionId))
                .map(d -> output(d,parents.get(d.productionId),detail)).toList();
    }

    /** 已授权头行投影。 */
    public MpsVO.Listing page(Query input) {
        var page = search(input,false);
        return new MpsVO.Listing(page.getTotal(), render(page.getRecords(),false).stream().map(MpsVO::new).toList());
    }

    /** 详情及外部应用访问相同授权结果。 */
    public Map<String,Object> detail(Long id) {
        var result = render(List.of(get(id,false)),true);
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
        return detail(id);
    }

    /** 动态字段批改入口与后端锁定前使用同一权限条件。 */
    public boolean extensionWritable() {
        return granted("mps:order:query") && granted("mps:order:update")
                && authorized("status") && authorized("productionId") && authorized("lines");
    }

    /** 导出保留订单配码及工序，不穿透来源权限。 */
    public List<Map<String,Object>> export(Query query) {
        require("export");
        var page = search(query,true);
        check(page.getTotal()<=1000,"单次最多导出 1000 张制单，请缩小筛选条件");
        return render(page.getRecords(),true);
    }

    /** 共用 Excel 动态列组装。 */
    public MpsExcelVO workbook(Query query) {
        return MpsExcelVO.assemble(export(query),design.schema(RESOURCE).fields(),this::authorized);
    }

    /** 变更记录仅返回时间和受控动作摘要。 */
    public List<MpsVO.History> history(Long id) {
        require("history");
        permit(authorized("status"));
        return audit.history(get(id,false).id);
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

    private void writeSteps(Long id,List<MpsStep> old,List<MpsStep> rows) {
        var keep = rows.stream().map(MpsStep::getId).collect(Collectors.toSet());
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
    }

    /** 草稿占用。锁订单后复核可见生产行、原有制单与其他草稿，审批前可以继续拆分。 */
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public String save(MpsUpdateDTO input,boolean add) {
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
        var rows = mergeLines(input.lines(),old,available,add);
        doc.totalQuantity = validate(rows,available,occupied(doc.productionId,doc.id));
        var previous = add ? List.<MpsStep>of() : processes(doc.id);
        var work = mergeSteps(input.steps(),previous,add);
        if (add) {
            doc.productionData = capture(doc.productionId,rows.getFirst().itemId,available.values());
            doc.number = numbers.generateOrderNo(BizOrderTypeEnum.MPS_ORDER);
        }
        design.validateRequired(RESOURCE,doc,add?null:before);
        persist(doc,add?null:DRAFT);
        if (input.lines()!=null) writeLines(doc.id,old,rows,add);
        if (input.steps()!=null) writeSteps(doc.id,previous,work);
        design.save(RESOURCE,doc.id,input.extensions(),add);
        audit.record(doc,add?"add":"update",add?null:DRAFT);
        return doc.id.toString();
    }

    static String next(String previous, String action) {
        var target = switch (action) {
            case "approve" -> DRAFT.equals(previous) ? APPROVED : null;
            case "unapprove" -> APPROVED.equals(previous) ? DRAFT : null;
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
        // 引用检查不能按操作人范围过滤，否则会遗漏其他部门已保存的草稿和已审核单。
        check(!notices.inUseByMps(id, deleting) && !supplies.inUseByMps(id, deleting)
                        && !cooperation.inUseByMps(id, deleting) && !stock.inUseByMps(id, deleting)
                        && !costs.inUseByMps(id, deleting),
                deleting ? "已有后续单据引用此制单，请保留历史记录" : "此制单已被使用，请先处理后续业务");
    }

    /** 审核不重复占用，反审、作废或删除前先复核下游引用。 */
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public String transition(String action,MpsUpdateDTO.Transition input) {
        check(TRANSITIONS.contains(action),"不支持该操作");
        require(action);
        permit(authorized("status"));
        var doc = get(input.id(),true);
        check(Objects.equals(input.version(),doc.version),EXPIRED);
        var previous = doc.status;
        doc.status = next(previous,action);
        if ("approve".equals(action)) {
            permit(authorized("quantity") && authorized("productionLineId"));
            parent(doc.productionId,true,true);
            validate(children(doc.id),productionLines(doc.productionId),occupied(doc.productionId,doc.id));
        } else {
            // 同一把制单锁串行化下游新增和本次来源失效操作。
            requireUnused(doc.id, "delete".equals(action));
        }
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
                        MpsLine::getSizeName, MpsLine::getQuantity)
                .in(MpsLine::getOrderId, docs.stream().filter(d -> parents.containsKey(d.productionId)).map(MpsOrder::getId).toList())
                .orderByAsc(MpsLine::getSeq).orderByDesc(MpsLine::getCreateTime));
        // 所有款号均须可见，单头与配码不得分开授权来源范围。
        var visible = visibleStyles(rows.stream().map(MpsLine::getItemId).distinct().toList());
        // 保留数据库中的行顺序，通过单头主键匹配。
        var grouped = rows.stream().collect(Collectors.groupingBy(MpsLine::getOrderId));
        // 一次请求中的来源字段权限相同，避免逐行重复鉴权。
        var keys = List.of("itemId", "itemCode", "itemName", "po", "color", "sizeName").stream()
                .filter(this::authorized).collect(Collectors.toSet());
        for (var doc : docs) {
            // 当前单未获得生产单、行或款号范围时，整张候选不输出。
            var items = grouped.get(doc.id);
            if (items == null || items.stream().anyMatch(row -> !visible.contains(row.itemId))) continue;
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
                .select(MpsLine::getId, MpsLine::getOrderId, MpsLine::getProductionLineId, MpsLine::getItemId, MpsLine::getQuantity)
                .eq(MpsLine::getOrderId, mpsId).orderByAsc(MpsLine::getSeq).orderByDesc(MpsLine::getCreateTime);
        // 在可重复读事务中也必须按最新审核的配码量校验，不沿用选单瞬间的快照。
        if (lock) query.last("FOR UPDATE");
        // 锁定明细后再检查款号范围。
        var rows = lines.selectList(query);
        // 跨范围或已移除的款号不能继续转单。
        var styles = rows.stream().map(MpsLine::getItemId).collect(Collectors.toSet());
        permit(!styles.isEmpty() && visibleStyles(styles).containsAll(styles));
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
                    var styles = rows.stream().map(MpsLine::getItemId).distinct().toList();
                    return visibleStyles(styles).size()==styles.size() ? project(doc,rows) : null;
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

    /** 原范围且来源可见才能读写配码扩展工作簿。 */
    public MpsOrder rowWorkbook(Long id, boolean writing) {
        require(writing?"import":"export");
        find(id,false,false);
        var doc = get(id,false);
        if (writing) {
            require("update");
            permit(authorized("status") && fields.canEdit(RESOURCE,"lines"));
            check(DRAFT.equals(doc.status),"仅草稿可导入配码字段");
            parent(doc.productionId,true,false);
        }
        doc.lines = children(id);
        design.fillRows(RESOURCE,id,"lines",doc.lines,MpsLine::getId);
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
