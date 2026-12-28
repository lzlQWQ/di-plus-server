package com.diluxue.diplus.boot.module.business.supply.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.util.PageUtil;
import java.util.function.Function;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.finance.service.StatementSources;
import com.diluxue.diplus.boot.module.business.schedule.dao.ScheduleCapacityDao;
import com.diluxue.diplus.boot.module.business.schedule.domain.bo.ScheduleLineBO;
import com.diluxue.diplus.boot.module.business.schedule.domain.entity.ScheduleCapacityEntity;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.dict.dao.DictDataDao;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.material.category.dao.MaterialCategoryDao;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsLine;
import com.diluxue.diplus.boot.module.business.mps.service.MpsService;
import com.diluxue.diplus.boot.module.business.notice.dao.NoticeClaimDao;
import com.diluxue.diplus.boot.module.business.notice.dao.NoticeSourceDao;
import com.diluxue.diplus.boot.module.business.order.dao.*;
import com.diluxue.diplus.boot.module.business.order.domain.dto.query.MaterialPlanQueryDTO;
import com.diluxue.diplus.boot.module.business.order.domain.entity.*;
import com.diluxue.diplus.boot.module.business.order.domain.vo.MaterialPlanLineVO;
import com.diluxue.diplus.boot.module.business.basic.warehouse.service.WarehouseUsage;
import com.diluxue.diplus.boot.module.business.basic.warehouse.service.WarehouseMaterialPolicies;
import com.diluxue.diplus.boot.module.business.order.service.OrderKind;
import com.diluxue.diplus.boot.module.business.order.service.impl.MaterialPlanService;
import com.diluxue.diplus.boot.module.business.order.service.impl.OrderBomPolicies;
import com.diluxue.diplus.boot.module.business.stock.service.StockReferences;
import com.diluxue.diplus.boot.module.business.product.item.dao.*;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.*;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.quality.service.QualityPlanService;
import com.diluxue.diplus.boot.module.business.supply.constant.InspectionType;
import com.diluxue.diplus.boot.module.business.supply.constant.InspectionSource;
import com.diluxue.diplus.boot.module.business.supply.domain.dto.InspectionBatchDTO;
import com.diluxue.diplus.boot.module.business.supply.domain.dto.AqlQueryDTO;
import com.diluxue.diplus.boot.module.business.supply.domain.vo.AqlVO;
import com.diluxue.diplus.boot.module.business.supply.domain.dto.DeliveryBatchDTO;
import com.diluxue.diplus.boot.module.business.supply.domain.dto.InspectionSearchDTO;
import com.diluxue.diplus.boot.module.business.supply.domain.dto.SupplyQueryDTO;
import com.diluxue.diplus.boot.module.business.supply.domain.vo.InspectionLinkVO;
import com.diluxue.diplus.boot.module.business.supply.domain.vo.InspectionStatisticsVO;
import com.diluxue.diplus.boot.module.business.supply.domain.vo.InspectionWorkbookVO;
import com.diluxue.diplus.boot.module.business.supply.domain.vo.InspectionOptionVO;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.base.module.support.file.service.FileService;
import com.diluxue.diplus.boot.module.system.user.dao.UserDao;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.stock.service.StockPeriodGuard;
import com.diluxue.diplus.base.common.util.DateUtil;
import jakarta.annotation.Resource;
import org.springframework.beans.BeanUtils;
import org.apache.commons.lang3.StringUtils;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.*;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.entity.BasicWarehouseEntity;
import com.diluxue.diplus.boot.module.business.basic.location.dao.BasicLocationDao;
import com.diluxue.diplus.boot.module.business.basic.location.domain.entity.BasicLocationEntity;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Stream;
import java.util.stream.Collectors;
import static java.math.BigDecimal.ZERO;
import static com.diluxue.diplus.boot.module.business.supply.service.SupplyKind.*;

/** 分批履约。业务行按来源串联，流程操作只接受版本和动作，不接受计算值。 */
@Service
@RequiredArgsConstructor
public class SupplyService {
    @jakarta.annotation.Resource
    private com.diluxue.diplus.boot.module.system.design.PageDesignService pageFields;
    @Resource
    private UserDao users;
    @Resource
    private FileService files;
    @Resource
    private InspectionDetailService inspectionDetails;
    @Resource
    private AutomationService automation;
    @Resource
    private MaterialCategoryDao materialCategories;
    @Resource
    private DictDataDao dictionaries;
    @Resource
    private QualityPlanService qualityPlans;
    @Resource
    private ScheduleCapacityDao scheduleCapacity;
    /** 只约束新排和改期，日历调整不改写历史排产。 */
    @Resource
    private com.diluxue.diplus.boot.module.business.workday.service.WorkdayService workdays;
    @Resource
    private MpsService mps;
    @Resource
    private NoticeClaimDao noticeClaims;
    /** 订单和制单用量直接复用通知已占量，避免下游再维护一套预留。 */
    @Resource
    private NoticeSourceDao materialClaims;
    /** 与普通应付对账使用同一结算单锁，避免新旧付款入口重复扣款。 */
    @Resource
    private StatementSources statements;

    /** 采购入退、生产领退和补料必须与仓库月结在同一把锁上串行。 */
    @Resource
    private StockPeriodGuard stockPeriods;
    /** 真实采购、生产关联及收发仓均从已锁定来源取得。 */
    @Resource
    private WarehouseMaterialPolicies warehouseMaterialPolicies;
    @Resource
    @org.springframework.context.annotation.Lazy
    private StockReferences transitWarehouses;
    /** 编排送货转收货、质检合格入库并消费既有物料超数控制。 */
    @Resource
    private DeliveryAutomationService deliveryAutomation;

    private final SupplyDao dao;
    private final com.diluxue.diplus.boot.module.business.partner.supplieraddress.dao.PartnerSupplierAddressDao suppliers;
    private final FieldAccess fields;
    private final BizNoUtil numbers;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final TradeOrderDao orders;
    private final OrderLineDao lines;
    private final MaterialPlanService plans;
    private final ProductItemDao styles;
    private final ProductItemMaterialDao materials;
    private final MaterialItemDao items;
    private final BasicWarehouseDao warehouses;
    private final BasicLocationDao locations;
    private final ObjectMapper json;
    private static final List<String> ACTIVE = List.of("DRAFT","APPROVED","POSTED");
    private static final String DRAFT = "DRAFT", APPROVED = "APPROVED", POSTED = "POSTED";
    /** 内部批次仅可用于生产与库存预留，不能作为采购退货、应付结算来源。 */
    private static final Set<SupplyKind> LOT_CONSUMERS = Set.of(Issue, Extra, Hold);

    public record Command(Long id, Integer version, @AuditField(policy = AuditFieldPolicy.IGNORE) Map<String,String> values,
                          @com.diluxue.diplus.base.module.support.audit.security.AuditField(
                                  policy=com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
                          Map<String,List<String>> extensions) {}
    public record Option(String value, String label, String batch, String remaining) {
        /** 普通选项不携带送货批次或数量。 */
        public Option(String value, String label) { this(value, label, null, null); }
    }
    static void check(boolean valid, String message) {
        if (!valid) throw new BusinessException(UserErrorCode.PARAM_ERROR, message);
    }
    private static boolean admin() {
        return Boolean.TRUE.equals(RequestUtil.getRequestUser().getAdministratorFlag());
    }
    static boolean allowed(String code) {
        var grants = RequestUtil.getUserPermission();
        return admin() || grants != null && grants.getPermissionList() != null && grants.getPermissionList().contains(code);
    }
    static void require(boolean ok) {
        if (!ok) throw new BusinessException(UserErrorCode.NO_PERMISSION,"请检查操作权限、可见范围及关联字段权限");
    }
    /** 校验单据字段 -> 对检验单继承的收货属性追加来源权限，列表、详情、转单和外发保持一致。 */
    private boolean view(SupplyKind k, String key) {
        // 与继承值同名的原始输入（例如检验数量）仍由当前检验单独立控制。
        if (!fields.canView(k.resource, key)) return false;
        // 收货带入的批次、仓库和采购属性不得通过检验单重新放行。
        return !k.inspection() || switch (key) {
            case "aqlSample", "aqlAc", "aqlRe", "aqlResult" -> QualityPlanService.canViewAql(fields);
            case "materialId", "unit", "spec", "color", "purchaseId", "batch", "warehouseId", "party" ->
                    fields.canView(Receipt.resource, key);
            default -> true;
        };
    }
    private boolean see(String resource,String... keys) {
        return Arrays.stream(keys).allMatch(key -> fields.canView(resource,key));
    }
    /** 仅向有辅料检验和完整档位查看权限的用户提供抽样预览。 */
    public AqlVO aql(SupplyKind kind, AqlQueryDTO input) {
        require(kind == AccessoryQuality && allowed(kind.permission + "query")
                && QualityPlanService.canViewAql(fields)
                && see(kind.resource, "bizDate", "quantity", "samplingLevel", "qualityLevel", "aqlSample", "aqlAc", "aqlRe"));
        return inspectionDetails.rule(input.getQuantity(), input.getSamplingLevel(), input.getQualityLevel(), input.getBizDate());
    }

    /** 送货直接送检或通过收货送检，均须复核送货单及卷号来源。 */
    private String inspectionRoll(SupplyRecord row) {
        Long id;
        if (InspectionSource.DELIVERY.equalsValue(row.sourceType)) {
            id = row.sourceId;
        } else if (InspectionSource.receipt(row.sourceType)) {
            var receipt = origin(row.sourceId, List.of(Receipt.name()), false);
            if (receipt.sourceId == null) return null;
            require(view(Receipt, "sourceId"));
            id = receipt.sourceId;
        } else return null;
        require(view(FabricDelivery, "rollNumber"));
        return origin(id, List.of(FabricDelivery.name()), false).rollNumber;
    }
    /** 按每行真实来源核对继承字段 -> 收货保持原授权，复检复核入库字段，独立前检不借用收货权限。 */
    private boolean inherited(SupplyKind kind, SupplyRecord row, String key) {
        // 采购与物料本身的可见性在查询和实际标签读取时各自核验。
        if (!kind.inspection() || InspectionSource.receipt(row.sourceType)) return view(kind, key);
        if (InspectionSource.DELIVERY.equalsValue(row.sourceType)) {
            return fields.canView(kind.resource, key) && view(deliveryOf(kind), key);
        }
        // 入库继承维度要再取入库字段权限交集。
        return fields.canView(kind.resource, key)
                && (!InspectionSource.INBOUND.equalsValue(row.sourceType) || fields.canView(Inbound.resource, key));
    }
    private static boolean blank(String s) {return s==null || s.isBlank();}
    private static String txt(Object s) {return s==null ? "" : s.toString();}
    private static BigDecimal num(BigDecimal v) {return v==null ? ZERO : v;}
    private static BigDecimal good(SupplyRecord r) {return r.quantity.subtract(num(r.rejected));}
    private static boolean live(SupplyRecord r) {
        return r != null && (valueOf(r.kind).posting ? POSTED : APPROVED).equals(r.status);
    }
    /** 检验入口或送货入口映射到真实的供货类型。 */
    private static SupplyKind deliveryOf(SupplyKind kind) {
        return kind == AccessoryQuality || kind == AccessoryDelivery ? AccessoryDelivery : FabricDelivery;
    }

    /** 按采购单及物料权限过滤送货记录，调用方另加送货单自身部门及创建人范围。 */
    public List<Long> deliveryIds(SupplyKind kind, List<Long> subset) {
        require(kind.delivery() && allowed(kind.permission + "query"));
        if (subset != null && subset.isEmpty()) return List.of();
        var order = kind == AccessoryDelivery ? OrderKind.ACCESSORY_PURCHASE : OrderKind.FABRIC_PURCHASE;
        var material = MaterialArchive.of(order.accessory());
        if (!canReadPurchase(order, fields) || !allowed(material.permission + "query")
                || !see(material.resource, "name", "code")) return List.of();
        return dao.deliveryReferences(order.accessory(), resolver.resolve(order.scope), resolver.resolve(material.scope), subset);
    }

    /** 按采购行加载送货批次，以所有部门的有效收货计算余额，不泄露其他部门的单号。 */
    private List<Option> deliveryOptions(Long purchase, String search) {
        require(allowed(Receipt.permission + "transfer") && see(Receipt.resource, "batch", "purchaseId", "quantity"));
        if (purchase == null) return List.of();
        var source = orderLines(false, purchase, null, false);
        if (source.isEmpty()) return List.of();
        var line = source.getFirst();
        var kind = Boolean.TRUE.equals(items.accessory(line.getItemId())) ? AccessoryDelivery : FabricDelivery;
        if (!allowed(kind.permission + "query") || !see(kind.resource, "number", "status", "quantity", "materialId", "purchaseId", "batch")) {
            return List.of();
        }
        var query = Wrappers.lambdaQuery(SupplyRecord.class)
                .eq(SupplyRecord::getKind, kind.name()).eq(SupplyRecord::getPurchaseId, purchase)
                .eq(SupplyRecord::getPurchaseOrderId, line.getOrderId()).eq(SupplyRecord::getMaterialId, line.getItemId())
                .eq(SupplyRecord::getStatus, APPROVED).like(!blank(search), SupplyRecord::getNumber, search)
                .orderByDesc(SupplyRecord::getId);
        var visible = dao.selectList(scopes.query(query, kind.scope, SupplyRecord::getDepartmentId, SupplyRecord::getCreateBy));
        if (visible.isEmpty()) return List.of();
        var rows = dao.reservations(purchase).stream()
                .filter(row -> Receipt.name().equals(row.kind) && row.sourceId != null)
                .collect(java.util.stream.Collectors.groupingBy(row -> row.sourceId));
        var result = new ArrayList<Option>();
        for (var delivery : visible) {
            var remaining = DeliveryClaims.remaining(delivery, rows.getOrDefault(delivery.id, List.of()));
            if (remaining.signum() > 0) result.add(new Option(txt(delivery.id), delivery.number, delivery.batch, plain(remaining)));
            if (result.size() >= 100) break;
        }
        return result;
    }

    /** 同一请求允许多个采购行、批次和卷，按采购单锁顺序执行，按原始行序返回主键。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public List<String> deliveries(SupplyKind kind, DeliveryBatchDTO input) {
        require(kind.delivery() && allowed(kind.permission + "query") && allowed(kind.permission + "add")
                && allowed(kind.permission + "transfer") && view(kind, "purchaseId") && canUseDeliverySource(kind, fields));
        check(input.rows() != null && !input.rows().isEmpty() && input.rows().size() <= 100, "每批可新增 1 至 100 张送货单");
        var heads = new TreeSet<Long>();
        for (var command : input.rows()) {
            String key = command.values() == null ? null : command.values().get("purchaseId");
            check(key != null && key.matches("[1-9][0-9]{0,18}") && new java.math.BigInteger(key).bitLength() <= 63,
                    "请选择有效采购明细");
            var purchase = orderLines(false, Long.parseLong(key), null, false,
                    kind == AccessoryDelivery ? OrderKind.ACCESSORY_PURCHASE : OrderKind.FABRIC_PURCHASE);
            check(!purchase.isEmpty(), "请选择可见的已审采购明细");
            heads.add(purchase.getFirst().getOrderId());
        }
        for (var id : heads) check(dao.lockOrder(id) != null, "采购来源已变更");
        return input.rows().stream().map(row -> execute(kind, "add", row)).toList();
    }
    private List<ProductItemEntity> styles(Long id,String search) {
        if (!allowed("product:item:query") || !see("productItem","code","name")) return List.of();
        var q=Wrappers.lambdaQuery(ProductItemEntity.class).eq(id!=null,ProductItemEntity::getId,id)
            .eq(ProductItemEntity::getDisabledFlag,false).isNull(ProductItemEntity::getOwnerSetId)
            .and(!blank(search),t -> t.like(ProductItemEntity::getName,search).or().like(ProductItemEntity::getCode,search))
            .orderByDesc(ProductItemEntity::getId);
        return styles.selectList(scopes.query(q,DataScopeTypeEnum.PRODUCT_ITEM,ProductItemEntity::getDepartmentId));
    }
    private List<MaterialItemEntity> items(Long id,String search) {
        List<MaterialItemEntity> output=new ArrayList<>();
        for (var type:MaterialArchive.values()) {
            if (!allowed(type.permission+"query") || !see(type.resource,"name","code")) continue;
            var q=Wrappers.lambdaQuery(MaterialItemEntity.class).eq(MaterialItemEntity::getAccessoryFlag,type.accessory())
                .eq(id!=null,MaterialItemEntity::getId,id).eq(MaterialItemEntity::getDisabledFlag,false)
                .and(!blank(search),t -> t.like(MaterialItemEntity::getCode,search).or().like(MaterialItemEntity::getName,search))
                .orderByDesc(MaterialItemEntity::getId);
            output.addAll(items.selectPage(new Page<>(1,100,false),scopes.query(q,type.scope,MaterialItemEntity::getDepartmentId)).getRecords());
        }
        return output;
    }

    /**
     * 校验收货、采购、物料三重来源权限 -> 查询可引用的收货主键或对应检验单主键。
     * @param kind 独立的面料或辅料检验入口
     * @param documents 为空引用时取收货，传集合时按检验主键收敛
     * @return 来源可见的主键，缺少来源权限时返回空集合
     */
    private List<Long> inspectionReferences(SupplyKind kind, List<Long> documents) {
        // 采购单和物料必须与当前检验类别逐项匹配。
        boolean accessory = kind == AccessoryQuality;
        // 用路径决定采购单权限与范围。
        var order = accessory ? OrderKind.ACCESSORY_PURCHASE : OrderKind.FABRIC_PURCHASE;
        // 面料、辅料授权隔离，不能采用调用方提交的类别。
        var material = MaterialArchive.of(accessory);
        // 查询、下拉和写入复用相同的来源字段，防止间接看到收货单号或物料。
        if (!canReadInspectionSources(order, fields)) {
            // 上游任一授权缺失，候选与列表都不可发现关联记录。
            return List.of();
        }
        // 来源只能按实际操作范围引用，不使用额外本人关联查看权。
        return dao.inspectionReferences(accessory, resolver.resolve(Receipt.scope), resolver.resolve(order.scope),
                resolver.resolve(material.scope), documents);
    }

    /** 按采购类型 -> 核验收货、采购与物料查看权。订单合格量汇总也须遵守相同规则。 */
    public static boolean canReadInspectionSources(OrderKind order, FieldAccess fields) {
        // 验证物料实际入口和字段，不以采购字段代替档案授权。
        var material = MaterialArchive.of(order.accessory());
        // 仅当所有必要字段均可读时，允许进入具体记录范围核对。
        return allowed(Receipt.permission + "query")
                && Stream.of("number", "status", "quantity", "materialId").allMatch(key -> fields.canView(Receipt.resource, key))
                && canReadPurchase(order, fields)
                && allowed(material.permission + "query") && fields.canView(material.resource, "code")
                && fields.canView(material.resource, "name");
    }

    /**
     * 复核采购查询权 -> 核对单头及明细基础字段，任一缺权即拒绝。各调用方另查记录范围和计价字段。
     * @param order 实际面料或辅料采购入口
     * @param fields 当前请求字段授权
     * @return 是否具备读取采购来源的基础权限
     */
    public static boolean canReadPurchase(OrderKind order, FieldAccess fields) {
        // 采购前检、送货及制单成本共用同一套来源读取约束。
        return allowed("order:" + order.resource.toLowerCase(Locale.ROOT) + ":query")
                && Stream.of("orderNo", "lines", "status").allMatch(key -> fields.canView(order.resource, key))
                && Stream.of("itemId", "itemName", "quantity").allMatch(key -> fields.canView(order.resource + "Line", key));
    }

    /** Excel 模板、采购候选、送货建单和审核须复用相同的来源授权，行级有效性仍在加锁后重验。 */
    static boolean canUseDeliverySource(SupplyKind kind, FieldAccess fields) {
        if (!kind.delivery()) return false;
        var order = kind == AccessoryDelivery ? OrderKind.ACCESSORY_PURCHASE : OrderKind.FABRIC_PURCHASE;
        var material = MaterialArchive.of(order.accessory());
        return canReadPurchase(order, fields) && fields.canView(order.resource, "partyId")
                && Stream.of("unitName", "colorCode", "color", "spec")
                        .allMatch(key -> fields.canView(order.resource + "Line", key))
                && allowed(material.permission + "query") && fields.canView(material.resource, "code")
                && fields.canView(material.resource, "name") && allowed("partner:supplier:query")
                && fields.canView("partnerSupplier", "name");
    }

    /** 识别面辅料 -> 逐项验证上游单据和字段 -> 仅给有权类型构造部门和创建人约束。 */
    private Map<String, ResolvedDataScope> inspectionAccess(SupplyKind kind) {
        // 服务端固定键控制可用的 SQL 分支，缺少范围时按无权处理。
        var access = new HashMap<String, ResolvedDataScope>();
        // 由入口确定类别，不允许通过请求指定反向类型。
        var material = MaterialArchive.of(kind == AccessoryQuality);
        // 所有检验都必须核对物料范围及身份。
        if (!allowed(material.permission + "query") || !see(material.resource, "code", "name")) return access;
        // 独立物料检验仅需要物料可见。
        access.put("material", resolver.resolve(material.scope));
        // 按采购类型校验后再扩展可引用范围。
        var order = kind == AccessoryQuality ? OrderKind.ACCESSORY_PURCHASE : OrderKind.FABRIC_PURCHASE;
        if (!canReadPurchase(order, fields)) return access;
        // 采购行与对应单头共用范围。
        access.put("purchase", resolver.resolve(order.scope));
        var delivery = deliveryOf(kind);
        if (allowed(delivery.permission + "query") && see(delivery.resource, "number", "status", "quantity", "materialId")) {
            access.put("delivery", resolver.resolve(delivery.scope));
        }
        // 收货和入库分别授权，查阅记录与转单候选均按原业务范围裁剪。
        for (var type : List.of(Receipt, Inbound)) {
            if (allowed(type.permission + "query") && see(type.resource, "number", "status", "quantity", "materialId")) {
                // 对应 SQL 中固定的 receipt、inbound 键。
                access.put(type.name().toLowerCase(Locale.ROOT), resolver.resolve(type.scope));
            }
        }
        return access;
    }

    /**
     * 核对入口 -> 按来源权限收敛待查的检验单，目标范围由列表及工作簿各自追加。
     * @param kind 面辅料检验单
     * @param subset 指定检验单集合，空引用表示所有
     * @return 来源有效的主键交集，非检验入口拒绝
     */
    public List<Long> inspectionIds(SupplyKind kind, List<Long> subset) {
        // 仅能由本类及通用动态字段查询调用。
        require(kind.inspection() && allowed(kind.permission + "query"));
        // 保留上层已判定无结果的筛选语义。
        if (subset != null && subset.isEmpty()) return List.of();
        // DAO 使用空集合表示全部历史检验单，空引用另用于收货候选。
        var documents = subset == null ? List.<Long>of() : subset;
        // 收货链保持原有来源授权；其他来源按各自实际权限和范围求并集。
        var result = new ArrayList<>(inspectionReferences(kind, documents));
        // 仅在尚有未命中记录时查询独立来源。
        if (documents.isEmpty() || result.size() < documents.size()) {
            // 通过独立来源可见的记录不影响收货额。
            var access = inspectionAccess(kind);
            if (access.containsKey("material")) {
                // 同一主键的来源类型仅可能命中一种。
                result.addAll(dao.independentInspections(kind == AccessoryQuality, access, documents));
            }
        }
        return result;
    }

    /** 校验免检操作、物料分类和免检字段 -> 只有分类标志可见才能查询或采用免检。 */
    private boolean canExempt(SupplyKind kind) {
        // 分类和档案的授权都不能由检验方式字段替代。
        return allowed(kind.permission + "exempt") && view(kind, "inspectionType")
                && allowed("material:category:query") && see("materialCategory", "inspectionFree", "disabledFlag")
                && see(MaterialArchive.of(kind == AccessoryQuality).resource, "categoryId");
    }

    /** 去掉十进制无效尾零 -> 以普通字符串传输，不经浮点数。 */
    private static String plain(BigDecimal number) {
        // 无数量代表没有上限或不可见。
        return number == null ? null : number.stripTrailingZeros().toPlainString();
    }

    /** 校验选择权限 -> 在各自来源和仓库范围内搜索 -> 按权限附加余额、批次与免检标志。 */
    public List<InspectionOptionVO> inspectionSources(SupplyKind kind, InspectionSearchDTO filter) {
        // 物料筛选与来源选择必须分别有权限。
        require(kind.inspection() && allowed(kind.permission + "query") && allowed(kind.permission + "transfer")
                && view(kind, "sourceId"));
        // 未授权新增字段时保留原有收货选择能力。
        var mode = filter.getSourceType();
        check(mode != null && !(mode == InspectionSource.MATERIAL && filter.getPurchaseId() != null), "检验来源与条件不匹配");
        if (mode != InspectionSource.RECEIPT) require(view(kind, "sourceType"));
        // 防止使用不可见的间接字段试探目标记录。
        if (filter.getMaterialId() != null) require(fields.canView(kind.resource, "materialId"));
        if (filter.getPurchaseId() != null) {
            // 按继承的采购行查询也须核对收货或入库单对应字段。
            require(fields.canView(kind.resource, "purchaseId"));
            if (mode == InspectionSource.RECEIPT) require(view(Receipt, "purchaseId"));
            if (mode == InspectionSource.INBOUND) require(view(Inbound, "purchaseId"));
            if (mode == InspectionSource.DELIVERY) require(view(deliveryOf(kind), "purchaseId"));
        }
        // 物料与采购的单据权限按实际选择类型限制。
        var access = inspectionAccess(kind);
        if (!access.containsKey("material") || !access.containsKey(mode.name().toLowerCase(Locale.ROOT))) return List.of();
        // 批次业务必须同时命中可查及可操作仓库。
        if (mode == InspectionSource.RECEIPT || mode == InspectionSource.INBOUND) {
            if (!canReadWarehouse()) return List.of();
            // 查询时只返回可操作批次，写入时另在事务中重验。
            access.put("warehouse", resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY));
            access.put("operate", resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE));
        }
        // 直送检验和收货后检验都只返回有权的原卷号。缺少授权不影响正常收货候选。
        boolean showRoll = access.get("delivery") != null && view(deliveryOf(kind), "rollNumber")
                && (mode == InspectionSource.DELIVERY || mode == InspectionSource.RECEIPT && view(Receipt, "sourceId"))
                && (kind != FabricQuality || see(kind.resource, "rolls", "rollNo"));
        if (showRoll) access.put("deliveryRoll", access.get("delivery"));
        // 先计算剩余再限制行数。
        boolean showName = mode == InspectionSource.MATERIAL || fields.canView(kind.resource, "materialId");
        var rows = dao.inspectionSources(kind == AccessoryQuality, access, filter, showName);
        if (rows.isEmpty()) return List.of();
        // 只在收货入口且调用方有权时展示免检资格。
        var exempt = mode == InspectionSource.RECEIPT && canExempt(kind)
                ? dao.exemptMaterials(rows.stream().map(row -> row.materialId).distinct().toList(), false) : null;
        // 来源批次字段的可见性与检验单的批次字段各自校验。
        boolean batch = fields.canView(kind.resource, "batch")
                && (mode == InspectionSource.INBOUND ? view(Inbound, "batch") :
                    mode == InspectionSource.DELIVERY ? view(deliveryOf(kind), "batch") : view(Receipt, "batch"));
        // 来源额仅在目标数量可见时返回。
        boolean quantity = view(kind, "quantity");
        return rows.stream().map(row -> new InspectionOptionVO(txt(row.id),
                (row.number == null ? row.name : row.number + (showName ? " · " + row.name : ""))
                        + (batch && !blank(row.batch) ? " · " + row.batch : ""),
                quantity ? plain(row.quantity) : null, exempt == null ? null : exempt.contains(row.materialId),
                showRoll ? row.rollNumber : null)).toList();
    }

    /** 校验整批入口 -> 依提交顺序逐单复用版本、权限、锁和事件 -> 任一失败回滚全部。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public List<String> batch(SupplyKind kind, InspectionBatchDTO request) {
        // 批量权限不替代单据新增和转单，后两者在每次 execute 内复核。
        require(kind.inspection() && allowed(kind.permission + "batch"));
        // 不允许将其他单据混入同一事务。
        check(request.rows() != null && !request.rows().isEmpty() && request.rows().size() <= 50, "每批请提交 1 至 50 张检验单");
        // 当前事务在各单保存后保留来源锁，下一张读取同一收货可见本批先前的占量。
        return request.rows().stream().map(row -> execute(kind, "add", row)).toList();
    }

    /**
     * 筛掉无权来源 -> 按可操作仓与收货范围搜索 -> 批量组装可见物料和批次。
     * @param kind 当前检验单类型
     * @param search 收货单号关键字
     * @return 仍有可检数量的收货批次
     */
    private List<Option> receiptOptions(SupplyKind kind, String search) {
        // 只允许选择已审、未检完的收货行。
        var ids = inspectionReferences(kind, null);
        // 与保存一致，仓库须可查看且可操作。
        if (ids.isEmpty() || !canReadWarehouse()) return List.of();
        // 先在数据库收敛类别和批次，再限制下拉条数。
        var q = Wrappers.lambdaQuery(SupplyRecord.class)
                .select(SupplyRecord::getId, SupplyRecord::getNumber, SupplyRecord::getBatch,
                        SupplyRecord::getMaterialId, SupplyRecord::getQuantity)
                .eq(SupplyRecord::getKind, Receipt.name()).eq(SupplyRecord::getStatus, APPROVED)
                .in(SupplyRecord::getId, ids).like(!blank(search), SupplyRecord::getNumber, search);
        // 分别取交集，查询授权不能代替该仓库的操作授权。
        for (var type : List.of(DataScopeTypeEnum.WAREHOUSE_QUERY, DataScopeTypeEnum.WAREHOUSE_OPERATE)) {
            // 服务端仓库集合来自登录态，空范围不能省略过滤。
            var scope = resolver.resolve(type);
            if (scope.kind() != ResolvedDataScope.Kind.ALL) {
                // 未获得任何仓库时不提供候选。
                if (scope.warehouseIds().isEmpty()) return List.of();
                // 限制当前批次的实际业务仓。
                q.in(SupplyRecord::getWarehouseId, scope.warehouseIds());
            }
        }
        // 默认先展示最新收货批次。
        q.orderByDesc(SupplyRecord::getCreateTime, SupplyRecord::getId);
        // 收货自身范围也在最终取数时复核。
        var rows = dao.selectPage(new Page<>(1, 100, false),
                scopes.query(q, Receipt.scope, SupplyRecord::getDepartmentId)).getRecords();
        // 只加载当前页同一类别且有权的物料。
        var labels = inspectionLabels(kind, rows);
        // 批次和收货量各自受来源和目标字段控制。
        boolean batch = view(kind, "batch");
        // 选单显示的是收货总量，最终限额在写事务内按其他单据重新计算。
        boolean quantity = view(kind, "quantity");
        // 禁止把物料主键作为名称回退显示。
        return rows.stream().map(row -> new Option(txt(row.id), row.number
                + (labels.containsKey(row.materialId) ? " · " + labels.get(row.materialId) : "")
                + (batch && !blank(row.batch) ? " · " + row.batch : "")
                + (quantity ? " · 收货 " + row.quantity.stripTrailingZeros().toPlainString() : ""))).toList();
    }

    /**
     * 校验员工来源 -> 仅选择启用且有姓名的员工，历史回显保留已停用员工 -> 按本人或部门范围限制。
     * @param ids 精确匹配员工，空引用时为候选搜索
     * @param search 姓名关键字
     * @param active 新增与审批须为启用人员
     * @return 可见员工，缺少员工权限时返回空
     */
    private List<UserEntity> inspectors(List<Long> ids, String search, boolean active) {
        // 不能仅凭原单的检验员字段权获取人员姓名。
        if (!allowed("system:user:query") || !see("systemUser", "realName") || ids != null && ids.isEmpty()) return List.of();
        // 系统接口账号不属于业务人员。
        var q = Wrappers.lambdaQuery(UserEntity.class).select(UserEntity::getId, UserEntity::getRealName)
                .eq(UserEntity::getDeleted, 0).eq(active, UserEntity::getDisabledFlag, false)
                .isNotNull(UserEntity::getRealName).ne(UserEntity::getRealName, "")
                .notLikeRight(UserEntity::getUserUid, "open:")
                .like(!blank(search), UserEntity::getRealName, search).in(ids != null, UserEntity::getId, ids)
                .orderByDesc(UserEntity::getCreateTime, UserEntity::getId);
        // 本人定义为账号本身，不能回退为创建账号的人。
        return users.selectPage(new Page<>(1, ids == null ? 100 : ids.size(), false),
                scopes.query(q, DataScopeTypeEnum.USER, UserEntity::getDepartmentId, UserEntity::getId)).getRecords();
    }

    /** 读取本页检验员 -> 排除无权员工 -> 将关联键和姓名同步回填到同序输出。 */
    private void bindInspectors(SupplyKind kind, List<SupplyRecord> rows, List<Map<String, Object>> output) {
        // 其他类型不查人员，检验员隐藏时也不输出其主键。
        if (!kind.inspection() || !view(kind, "inspectorId")) return;
        // 仅按已通过主表授权的记录收集人员主键。
        var ids = rows.stream().map(SupplyRecord::getInspectorId).filter(Objects::nonNull).distinct().toList();
        // 当前员工记录及姓名都在可见范围内才输出关联。
        var names = new HashMap<Long, String>();
        // 员工停用不抹去已保存的业务姓名。
        inspectors(ids, null, false).forEach(user -> names.put(user.getId(), user.getRealName()));
        // 与投影后的行保持一一对应，不依赖查询员工的顺序。
        for (int index = 0; index < rows.size(); index++) {
            // 用同一键回填有权姓名，不向无权人员暴露裸主键。
            var id = rows.get(index).inspectorId;
            // 关联字段未获授权时 link 不写入键和标签。
            link(output.get(index), kind, "inspectorId", id, names.get(id));
        }
    }

    /** 将仓库查询范围追加到单据筛选 -> 保留没有仓库维度的前检等记录。 */
    private void limitWarehouses(LambdaQueryWrapper<SupplyRecord> query) {
        // 仓库和单据两层条件必须同时命中。
        var scope = resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY);
        if (scope.kind() != ResolvedDataScope.Kind.ALL) {
            // 无仓库和有权仓库放在同一对括号中，避免与部门授权产生或关系。
            query.and(q -> q.isNull(SupplyRecord::getWarehouseId)
                    .or(!scope.warehouseIds().isEmpty()).in(!scope.warehouseIds().isEmpty(), SupplyRecord::getWarehouseId, scope.warehouseIds()));
        }
    }

    /** 核实目标单据与来源字段可查 -> 批量复核仓库和来源 -> 返回最新的一百张可见关联记录。 */
    private List<SupplyRecord> linkedRows(SupplyKind kind, LambdaQueryWrapper<SupplyRecord> query) {
        // 禁止通过反查读取无权单据的编号或状态。
        if (!allowed(kind.permission + "query") || !see(kind.resource, "number", "status")) return List.of();
        // 只用服务端给出的类型和仓库范围。
        query.eq(SupplyRecord::getKind, kind.name());
        limitWarehouses(query);
        if (kind.delivery()) {
            var visible = deliveryIds(kind, null);
            if (visible.isEmpty()) return List.of();
            query.in(SupplyRecord::getId, visible);
        }
        if (kind.inspection()) {
            // 新入口的主单可见性还取决于上游来源范围。
            var visible = inspectionIds(kind, null);
            if (visible.isEmpty()) return List.of();
            query.in(SupplyRecord::getId, visible);
        }
        // 本人关联只读规则只用于查阅，所有转单仍在写入口复核。
        query.orderByDesc(SupplyRecord::getCreateTime, SupplyRecord::getId);
        return dao.selectPage(new Page<>(1, 100, false),
                scopes.read(query, kind.scope, SupplyRecord::getDepartmentId, SupplyRecord::getCreateBy)).getRecords();
    }

    /** 按物料或采购行主键反查 -> 收敛可见的检验记录 -> 输出授权摘要。 */
    public List<InspectionLinkVO> inspections(SupplyKind kind, Long materialId, Long purchaseId) {
        // 至少一项来源条件，禁止利用无权字段反向探测。
        require(kind.inspection() && allowed(kind.permission + "query") && see(kind.resource, "number", "status"));
        check(materialId != null || purchaseId != null, "请指定物料或采购明细");
        if (materialId != null) require(fields.canView(kind.resource, "materialId"));
        if (purchaseId != null) require(fields.canView(kind.resource, "purchaseId"));
        // 两项同时提供时取交集。
        var criteria = Wrappers.lambdaQuery(SupplyRecord.class)
                .eq(materialId != null, SupplyRecord::getMaterialId, materialId)
                .eq(purchaseId != null, SupplyRecord::getPurchaseId, purchaseId);
        if (purchaseId != null) {
            // 禁止在无权查看收货或入库的采购关联字段时通过反查推测对应关系。
            if (!view(Receipt, "purchaseId")) criteria.ne(SupplyRecord::getSourceType, InspectionSource.RECEIPT.name());
            if (!view(Inbound, "purchaseId")) criteria.and(q -> q.isNull(SupplyRecord::getSourceType)
                    .or().ne(SupplyRecord::getSourceType, InspectionSource.INBOUND.name()));
            if (!view(deliveryOf(kind), "purchaseId")) criteria.and(q -> q.isNull(SupplyRecord::getSourceType)
                    .or().ne(SupplyRecord::getSourceType, InspectionSource.DELIVERY.name()));
        }
        // 再经业务范围和来源校验，主键不代表授权。
        return linkSummaries(linkedRows(kind, criteria));
    }

    /** 追溯原单 -> 按实际来源类型匹配直接上游 -> 仅追加各自有权的直接下游。 */
    public List<InspectionLinkVO> links(SupplyKind kind, Long id) {
        // 仅检验链开放。原单也必须有权限，不能仅凭别的入口猜主键。
        require((kind.quality() || kind.delivery() || kind == Receipt || kind == Inbound || kind == Reject)
                && allowed(kind.permission + "query") && see(kind.resource, "number", "status"));
        check(id != null, "请选择单据");
        // 本人授权仅用于查询。
        var rows = new ArrayList<>(find(kind, id, null, null, 1, 1, null, true).getRecords());
        check(!rows.isEmpty(), "记录不存在或不可见");
        // 采购和物料前检主键不能等同于供给单据主键。
        var current = rows.getFirst();
        if (current.sourceId != null && view(kind, "sourceId")
                && (InspectionSource.receipt(current.sourceType) || InspectionSource.INBOUND.equalsValue(current.sourceType)
                        || InspectionSource.DELIVERY.equalsValue(current.sourceType))) {
            // 复检指向入库，其他关联只允许原登记的直接来源。
            var parents = InspectionSource.INBOUND.equalsValue(current.sourceType) ? List.of(Inbound.name()) :
                    InspectionSource.DELIVERY.equalsValue(current.sourceType) ? List.of(deliveryOf(kind).name()) :
                    kind == Receipt ? List.of(FabricDelivery.name(), AccessoryDelivery.name()) : kind.sources;
            for (String parent : parents) {
                // 避免未授权的某个入口影响其他类型的结果。
                rows.addAll(linkedRows(valueOf(parent), Wrappers.lambdaQuery(SupplyRecord.class)
                        .eq(SupplyRecord::getId, current.sourceId)));
            }
        }
        // 只追溯直接子单，不透传无权下游的数量和单号。
        if (kind.inspection() && InspectionSource.INBOUND.equalsValue(current.sourceType)
                && current.sourceId != null && view(kind, "sourceId") && view(kind, "sourceType")
                && view(Return, "sourceId") && rows.stream().anyMatch(row -> Inbound.name().equals(row.kind))) {
            // 采购退货的直接来源是入库批次，另以检验关联限定本次生成的单据，不展示同批手工退货。
            rows.addAll(linkedRows(Return, Wrappers.lambdaQuery(SupplyRecord.class)
                    .eq(SupplyRecord::getSourceId, current.sourceId).eq(SupplyRecord::getAutoReturnOf, current.id)));
        }
        List<SupplyKind> next = switch (kind) {
            case FabricDelivery -> List.of(Receipt, FabricQuality);
            case AccessoryDelivery -> List.of(Receipt, AccessoryQuality);
            case Receipt -> List.of(Quality, FabricQuality, AccessoryQuality);
            case Inbound -> List.of(FabricQuality, AccessoryQuality);
            case Quality, FabricQuality, AccessoryQuality -> InspectionSource.receipt(current.sourceType)
                    ? List.of(Inbound, Reject) : List.of();
            default -> List.of();
        };
        for (var child : next) {
            // 从上游反查也要拥有对应子单的来源字段权。
            if (!view(child, "sourceId")) continue;
            var filter = Wrappers.lambdaQuery(SupplyRecord.class).eq(SupplyRecord::getSourceId, id);
            // 限定来源表，避免不同业务表主键碰撞。
            if (kind == Inbound) filter.eq(SupplyRecord::getSourceType, InspectionSource.INBOUND.name());
            else if (kind.delivery() && child.inspection()) filter.eq(SupplyRecord::getSourceType, InspectionSource.DELIVERY.name());
            else filter.and(q -> q.isNull(SupplyRecord::getSourceType).or().eq(SupplyRecord::getSourceType, InspectionSource.RECEIPT.name()));
            rows.addAll(linkedRows(child, filter));
        }
        return linkSummaries(rows);
    }

    /** 查询真实物料类别 -> 仅返回当前用户可查且能识别的检验入口。 */
    private String inspectionKind(SupplyRecord row, SupplyKind kind) {
        if (kind != Receipt && kind != Inbound && !kind.delivery() || row.materialId == null || !view(kind, "materialId")) return null;
        // 仅凭来源 ID 不能得知物料类别。
        var source = items(row.materialId, null);
        if (source.isEmpty()) return null;
        // 从有权物料判断目标类型。
        var target = Boolean.TRUE.equals(source.getFirst().getAccessoryFlag()) ? AccessoryQuality : FabricQuality;
        return allowed(target.permission + "query") ? target.name() : null;
    }

    /** 批量计算当前可转量 -> 仅由有权数量生成摘要，未审核、前检和复检不返回可转数量。 */
    private List<InspectionLinkVO> linkSummaries(List<SupplyRecord> rows) {
        // 草稿占用必须跨部门统计，但不暴露任何未授权的明细。
        var ids = rows.stream().filter(row -> APPROVED.equals(row.status) && InspectionSource.receipt(row.sourceType))
                .map(row -> row.id).toList();
        // 单次读取占用，避免反查时逐单重复查询。
        var used = new HashMap<Long, List<SupplyRecord>>();
        if (!ids.isEmpty()) {
            // 仅收货、入库、不良退货存在可转关系，物料和采购来源主键不参与占用。
            var children = dao.selectList(Wrappers.lambdaQuery(SupplyRecord.class)
                    .select(SupplyRecord::getId, SupplyRecord::getSourceId, SupplyRecord::getKind, SupplyRecord::getQuantity, SupplyRecord::getStatus)
                    .in(SupplyRecord::getSourceId, ids).in(SupplyRecord::getStatus, ACTIVE)
                    .and(q -> q.isNull(SupplyRecord::getSourceType).or().eq(SupplyRecord::getSourceType, InspectionSource.RECEIPT.name())));
            // 每个来源按真实主键分开。
            children.forEach(child -> used.computeIfAbsent(child.sourceId, ignored -> new ArrayList<>()).add(child));
        }
        // 摘要按查询顺序返回，第一项为当前记录。
        var output = new ArrayList<InspectionLinkVO>();
        for (var row : rows) {
            // 每种单据的数量、合格和不良相互独立授权。
            var kind = valueOf(row.kind);
            boolean quantity = view(kind, "quantity");
            boolean rejected = kind.quality() && view(kind, "rejected");
            // 未审批或缺权限时不产生默认零值。
            String available = null;
            String returnable = null;
            if (APPROVED.equals(row.status) && InspectionSource.receipt(row.sourceType) && quantity) {
                // 只取当前来源的占用。
                var claims = used.getOrDefault(row.id, List.of());
                if (kind.delivery()) {
                    available = plain(DeliveryClaims.remaining(row, claims));
                } else if (kind == Receipt) {
                    // 检验额度按所有有效新旧检验合并。
                    available = plain(row.quantity.subtract(inspected(claims, null)).max(ZERO));
                } else if (rejected) {
                    // 入库与不良退货使用不同额度。
                    if (!kind.inspection() || view(kind, "accepted")) {
                        available = plain(good(row).subtract(sum(claims.stream().filter(v -> Inbound.name().equals(v.kind)))).max(ZERO));
                    }
                    returnable = plain(num(row.rejected).subtract(sum(claims.stream().filter(v -> Reject.name().equals(v.kind)))).max(ZERO));
                }
            }
            // 所有主键及精确小数均以字符串输出。
            output.add(new InspectionLinkVO(row.kind, txt(row.id), row.number, row.status,
                    quantity ? plain(row.quantity) : null, rejected ? plain(row.rejected) : null,
                    available, returnable, inspectionKind(row, kind)));
        }
        return output;
    }

    /** 单据记录范围、仓库可见范围和版本的共同判定。 */
    private Page<SupplyRecord> find(SupplyKind k,Long id,String search,String status,long page,long size) {
        return find(k,id,search,status,page,size,null,false);
    }
    private Page<SupplyRecord> find(SupplyKind k,Long id,String search,String status,long page,long size,String extensionFilter,boolean display) {
        // 内部引用仍使用原有字段筛选，客户端只经供应单据 DTO 传入条件。
        var filter = filters(search, status, page, size);
        filter.setExtensionFilter(extensionFilter);
        return find(k, id, filter, display, null);
    }

    /** 来源主键仅由使用记录入口指定，和原可见单据、仓库、上游授权一同在计数前生效。 */
    private Page<SupplyRecord> find(SupplyKind k,Long id,SupplyQueryDTO filter,boolean display,Long archiveId) {
        // 复用既有内部查询和公开分页的相同作用域。
        var search = filter.getKeyword();
        var status = filter.getStatus();
        var page = filter.getPageNum();
        var size = filter.getPageSize();
        var extensionFilter = filter.getExtensionFilter();
        require(allowed(k.permission+"query"));
        var query=Wrappers.lambdaQuery(SupplyRecord.class).eq(SupplyRecord::getKind,k.name())
            .eq(id!=null,SupplyRecord::getId,id)
            .eq(!blank(status),SupplyRecord::getStatus,status);
        if (!blank(status)) require(view(k,"status"));
        if (filter.getStartDate() != null || filter.getEndDate() != null) {
            // 排产及面辅料检验日期分别使用当前业务入口的字段权限。
            require((k == Schedule || k.inspection()) && view(k, "bizDate"));
            check(filter.getStartDate() == null || filter.getEndDate() == null
                    || !filter.getStartDate().isAfter(filter.getEndDate()), "起日不得晚于止日");
            query.ge(filter.getStartDate() != null, SupplyRecord::getBizDate, filter.getStartDate())
                    .le(filter.getEndDate() != null, SupplyRecord::getBizDate, filter.getEndDate());
        }
        if (filter.getScheduleLocked() != null) {
            require(k == Schedule && view(k, "scheduleLocked"));
            query.eq(SupplyRecord::getScheduleLocked, filter.getScheduleLocked());
        }
        // 共享 DTO 不能借用排产授权，字段登记和查看权都按当前入口复核。
        var headers = filter.applyHeaders(query, key -> view(k, key), k.inputs);
        if (!blank(extensionFilter)) pageFields.restrict(query, k.resource, extensionFilter);
        if (filter.getOrderId() != null) {
            // 进度页反查只接收有权生产单，不把上游权限替代单据本身的可读范围。
            require(k == Schedule && view(k, "productionId"));
            var linked = scheduleLines(filter.getOrderId());
            if (linked.isEmpty()) return new Page<>(page, size);
            query.in(SupplyRecord::getProductionId, linked);
        }
        if (filter.getSourceType() != null) {
            // 历史空来源仅在筛选收货时命中。
            require(k.inspection() && view(k, "sourceType"));
            if (filter.getSourceType() == InspectionSource.RECEIPT) {
                query.and(q -> q.isNull(SupplyRecord::getSourceType).or()
                        .eq(SupplyRecord::getSourceType, InspectionSource.RECEIPT.name()));
            } else query.eq(SupplyRecord::getSourceType, filter.getSourceType().name());
        }
        if (filter.getInspectionType() != null) {
            // 不可见字段必须拒绝筛选，不能通过总数探测检验方式。
            require(k.inspection() && view(k, "inspectionType"));
            query.eq(SupplyRecord::getInspectionType, filter.getInspectionType().name());
        }
        if (archiveId != null && k != Bom) {
            // 检验的上游可能是物料、采购、收货或入库，实际来源在 inspectionIds 中逐类复核。
            require(k.inspection() && fields.canView(k.resource,"materialId"));
            query.eq(SupplyRecord::getMaterialId,archiveId);
        }
        if (k.inspection()) {
            // 先复核上游范围再统计，避免撤销采购或物料权限后仍能通过总数推测检验记录。
            var ids = inspectionIds(k, id == null ? null : List.of(id));
            // 空范围不能交给可省略条件的 IN 构造器。
            if (ids.isEmpty()) return new Page<>(page, size);
            // 目标单据的部门、创建人和仓库范围继续由下方公共查询处理。
            query.in(SupplyRecord::getId, ids);
        }
        if (k.delivery()) {
            var ids = deliveryIds(k, id == null ? null : List.of(id));
            if (ids.isEmpty()) return new Page<>(page, size);
            query.in(SupplyRecord::getId, ids);
        }
        if (!blank(search)) {
            require(view(k,"number"));
            query.and(q -> {
                q.like(SupplyRecord::getNumber,search);
                if (k.inputs.contains("name") && view(k,"name")) q.or().like(SupplyRecord::getName,search);
                if (k.delivery() && view(k,"batch")) q.or().like(SupplyRecord::getBatch,search);
                if (k.delivery() && view(k,"rollNumber")) q.or().like(SupplyRecord::getRollNumber,search);
                if (k.delivery() && view(k,"supplierNo")) q.or().like(SupplyRecord::getSupplierNo,search);
            });
        }
        if (!k.archive()) {
            // 未关联仓库的生产类记录仍按各自的单据范围控制。
            limitWarehouses(query);
        }
        if (k==Bom || k==Substitute) {
            var ids=styles(archiveId,null).stream().map(ProductItemEntity::getId).toList();
            if (ids.isEmpty()) return new Page<>(page,size);
            query.in(SupplyRecord::getStyleId,ids);
        }
        query.orderByDesc(SupplyRecord::getCreateTime,SupplyRecord::getId);
        var scoped = k.scope==null ? query :
                display ? scopes.read(query,k.scope,SupplyRecord::getDepartmentId,SupplyRecord::getCreateBy) :
                scopes.query(query,k.scope,SupplyRecord::getDepartmentId,SupplyRecord::getCreateBy);
        return selectPage(scoped, filter, headers, rows -> listRows(k, rows));
    }
    /** 复核生产订单字段和原单范围 -> 仅保留可以查看款号的配码行。 */
    private List<Long> scheduleLines(Long orderId) {
        // 与生产明细选择器相同的字段和记录范围。
        var type = OrderKind.PRODUCTION_ORDER;
        require(allowed("order:productionorder:query") && see(type.resource, "orderNo", "lines", "status")
                && see(type.resource + "Line", "itemId", "quantity", "itemName")
                && allowed("product:item:query") && see("productItem", "code", "name"));
        var header = Wrappers.lambdaQuery(TradeOrderEntity.class).select(TradeOrderEntity::getId)
                .eq(TradeOrderEntity::getId, orderId).eq(TradeOrderEntity::getKind, type.name());
        if (orders.selectOne(scopes.query(header, type.scope, TradeOrderEntity::getDepartmentId)) == null) return List.of();
        // 一张生产订单可能含多个款号，按记录范围批量求交，不因一个可见款号放开整单。
        var rows = lines.selectList(Wrappers.lambdaQuery(OrderLineEntity.class)
                .select(OrderLineEntity::getId, OrderLineEntity::getItemId).eq(OrderLineEntity::getOrderId, orderId));
        if (rows.isEmpty()) return List.of();
        var visible = scheduleStyles(rows);
        return rows.stream().filter(row -> visible.contains(row.getItemId())).map(OrderLineEntity::getId).toList();
    }

    /** 进度反查、列表和导出统一复核款号可见范围及启用状态。 */
    private Set<Long> scheduleStyles(List<OrderLineEntity> rows) {
        var styleQuery = Wrappers.lambdaQuery(ProductItemEntity.class).select(ProductItemEntity::getId)
                .in(ProductItemEntity::getId, rows.stream().map(OrderLineEntity::getItemId).distinct().toList())
                .eq(ProductItemEntity::getDisabledFlag, false).isNull(ProductItemEntity::getOwnerSetId);
        return styles.selectList(scopes.query(styleQuery, DataScopeTypeEnum.PRODUCT_ITEM,
                ProductItemEntity::getDepartmentId)).stream().map(ProductItemEntity::getId).collect(Collectors.toSet());
    }

    /** 先按已通过范围校验的排产查明细，再对生产单、款号分别求交。 */
    private Map<Long, String> scheduleOrders(List<SupplyRecord> rows) {
        var type = OrderKind.PRODUCTION_ORDER;
        if (!view(Schedule, "productionId") || !allowed("order:productionorder:query")
                || !see(type.resource, "orderNo", "lines", "status")
                || !see(type.resource + "Line", "itemId", "quantity", "itemName")
                || !allowed("product:item:query") || !see("productItem", "code", "name")) return Map.of();
        var ids = rows.stream().map(SupplyRecord::getProductionId).filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) return Map.of();
        // 只加载生成来源文案的字段，不读取单价、金额等无关列。
        var children = lines.selectList(Wrappers.lambdaQuery(OrderLineEntity.class)
                .select(OrderLineEntity::getId, OrderLineEntity::getOrderId, OrderLineEntity::getItemId,
                        OrderLineEntity::getPositionNo, OrderLineEntity::getItemName, OrderLineEntity::getQuantity,
                        OrderLineEntity::getPo, OrderLineEntity::getColor, OrderLineEntity::getSizeName)
                .in(OrderLineEntity::getId, ids));
        if (children.isEmpty()) return Map.of();
        var allowedStyles = scheduleStyles(children);
        var query = Wrappers.lambdaQuery(TradeOrderEntity.class)
                .select(TradeOrderEntity::getId, TradeOrderEntity::getOrderNo, TradeOrderEntity::getKind)
                .eq(TradeOrderEntity::getKind, type.name()).in(TradeOrderEntity::getStatus, "APPROVED", "FINANCED")
                .in(TradeOrderEntity::getId, children.stream().map(OrderLineEntity::getOrderId).distinct().toList());
        var heads = orders.selectList(scopes.query(query, type.scope, TradeOrderEntity::getDepartmentId)).stream()
                .collect(Collectors.toMap(TradeOrderEntity::getId, row -> row));
        return children.stream().filter(row -> allowedStyles.contains(row.getItemId()) && heads.containsKey(row.getOrderId()))
                .collect(Collectors.toMap(OrderLineEntity::getId, row -> lineLabel(row, heads.get(row.getOrderId()))));
    }

    /** 列表与导出批量装配生产行、工厂和产线，禁止逐张远程查库。 */
    private void bindScheduleLabels(List<SupplyRecord> rows, List<Map<String, Object>> output) {
        if (rows.isEmpty()) return;
        var production = scheduleOrders(rows);
        boolean factory = allowed("partner:factory:query") && see("partnerFactory", "code", "name");
        boolean line = factory && view(Schedule, "lineId") && allowed("partner:factory:lineQuery")
                && see("partnerFactoryLine", "groupName");
        // 工厂不可见时也禁止泄露生产线归属。
        Map<Long, ScheduleLineBO> pairs = factory && (view(Schedule, "factoryId") || line)
                ? dao.scheduleLabels(rows.stream().map(SupplyRecord::getId).toList()).stream()
                        .collect(Collectors.toMap(ScheduleLineBO::getId, row -> row)) : Map.of();
        for (int index = 0; index < rows.size(); index++) {
            var row = rows.get(index);
            var out = output.get(index);
            if (row.productionId != null) link(out, Schedule, "productionId", row.productionId, production.get(row.productionId));
            // 排产如在读取期间换线，不拼接不同版本的 ID 和显示名称。
            var pair = pairs.get(row.id);
            if (pair == null || !Objects.equals(row.factoryId, pair.getFactoryId())) continue;
            link(out, Schedule, "factoryId", row.factoryId, pair.getFactoryName());
            if (line && Objects.equals(row.lineId, pair.getLineId())) link(out, Schedule, "lineId", row.lineId, pair.getLineName());
        }
    }

    /** 工作簿的导出和预览都按普通查询范围取数，导入预览另复核草稿、来源和仓库。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public InspectionWorkbookVO inspectionWorkbook(SupplyKind kind, Long id, String section, boolean writing) {
        require(kind.inspection() && section != null
                && com.diluxue.diplus.boot.module.system.design.DetailColumn.sections(kind.resource).containsKey(section)
                && view(kind, section)
                && allowed(kind.permission + (writing ? "import" : "export")));
        if (writing) {
            fields.requireEdit(kind.resource, section);
            verifyExtensionUpdate(kind, id);
        }
        var row = read(kind, id, false);
        var book = new InspectionWorkbookVO();
        book.setId(id);
        book.setVersion(row.version);
        book.setStatus(row.status);
        inspectionDetails.fillWorkbook(kind, book, section);
        return book;
    }

    /** 按当前入口复核统计权限，按与分页相同的范围和来源读取已审核单。 */
    @Transactional(readOnly = true)
    public List<InspectionStatisticsVO> statistics(SupplyKind kind, SupplyQueryDTO filter) {
        require(kind.inspection() && allowed(kind.permission + "statistics")
                && see(kind.resource, "bizDate", "status", "inspectionType", "result", "rejected"));
        check(blank(filter.getStatus()) || APPROVED.equals(filter.getStatus()), "统计仅支持已审核检验单");
        filter.setStatus(APPROVED);
        filter.setPageNum(1L);
        filter.setPageSize(2000L);
        // 与列表共用关键字、来源类型、方式和动态筛选。拒绝部分结果。
        var page = find(kind, null, filter, true, null);
        check(page.getTotal() <= 2000 && page.getRecords().size() == page.getTotal(),
                "检验统计最多 2000 单，请缩小筛选范围");
        return inspectionDetails.statistics(kind, page.getRecords());
    }

    /** 按当前筛选及原始可读范围导出排产 -> 复用同一列表投影和制单授权。 */
    List<Map<String, Object>> scheduleRows(SupplyQueryDTO filter) {
        // 只执行一组筛选。超出上限拒绝，不静默截取当前页。
        filter.setPageNum(1L);
        filter.setPageSize(2000L);
        var result = find(Schedule, null, filter, true, null);
        check(result.getTotal() > 0, "当前筛选没有排产记录");
        check(result.getTotal() <= 2000, "单次导出上限 2000 条，请缩小筛选范围");
        // 所有来源标签在业务字段权限与来源字段可见时才会出现。
        var records = result.getRecords().stream().map(row -> project(Schedule, row, false, Map.of())).toList();
        bindScheduleLabels(result.getRecords(), records);
        bindExecutions(Schedule, result.getRecords(), records);
        return records;
    }

    private SupplyRecord read(SupplyKind k,Long id,boolean lock) {
        check(id!=null,"请先选择来源");
        if (lock) check(dao.lock(id)!=null,"来源不存在");
        var rows=find(k,id,null,null,1,1).getRecords();
        check(!rows.isEmpty(),"记录不存在或不可见");
        return rows.getFirst();
    }

    /** 锁定本人可写单据 -> 核对版本、锁定标志及生产行 -> 返回可调整的草稿。 */
    SupplyRecord shiftTarget(Long id, Integer version) {
        // 使用严格写范围，禁用本人关联扩展权限。
        var row = read(Schedule, id, true);
        // 在计算首个可排日期前先校验原数据，避免越权探测。
        check(Objects.equals(row.version, version) && DRAFT.equals(row.status), "请选择最新的排产草稿");
        check(!Boolean.TRUE.equals(row.scheduleLocked), "排产已锁定，请先解锁");
        requireExecutionHistory(Schedule, row);
        // 所有写入遵守订单、制单、生产线的锁顺序。
        order(row, true);
        if (row.mpsLineId != null) mps.executionLine(row.mpsLineId, row.productionId, true);
        return row;
    }

    /** 复用供给来源校验 -> 只核对生产单和制单可安排量，不产生业务占用。 */
    void checkSchedule(SupplyRecord row, boolean lock) {
        // 预览只读，正式拆分先锁生产单，防止同一生产行被多次下达。
        var options = orderLines(true, row.productionId, null, lock);
        check(!options.isEmpty(), "请选择可见的已审生产明细");
        var line = options.getFirst();
        check(!"PENDING".equals(orders.selectById(line.getOrderId()).getAdjustmentStatus()), "请先完成订单调整审批");
        checkExecutionSource(row, line, lock);
    }

    /** 核对加工厂及所属生产线 -> 仅在写入时串行化该线的数量变化。 */
    void checkScheduleLine(Long factory, Long line, boolean lock) {
        // 复用加工厂启用状态、来源查询权和显示字段权限。
        require(!references("lineId", factory, line, null).isEmpty());
        if (lock) check(dao.lockLine(line, factory) != null, "生产线不可用");
    }
    private SupplyRecord origin(Long id,List<String> types,boolean lock) {
        check(id!=null,"请选择来源单据");
        var r=dao.selectById(id);
        check(r!=null && types.contains(r.kind),"所选来源类型不匹配");
        var k=valueOf(r.kind);
        require(see(k.resource,"number","status"));
        r=read(k,id,lock);
        check(live(r),"来源未生效或已失效");
        return r;
    }

    /** 默认仓推荐只允许引用经采购行、来源档案及字段范围核验的物料。 */
    public Long purchaseMaterial(Long purchaseId) {
        if (purchaseId == null) return null;
        return orderLines(false, purchaseId, null, false).stream()
                .map(OrderLineEntity::getItemId).findFirst().orElse(null);
    }

    /** 从可信物料档案确定面辅料属性，不能使用请求中自报的货品种类。 */
    private String warehouseGoods(Long materialId) {
        require(materialId != null);
        var materials = items(materialId, null);
        require(!materials.isEmpty());
        return Boolean.TRUE.equals(materials.getFirst().getAccessoryFlag()) ? "accessory" : "fabric";
    }

    /** 采购行和生产行均须先通过单头范围，关联资料按实际业务类型查询。 */
    private List<OrderLineEntity> orderLines(boolean production,Long id,String search,boolean lock) {
        return orderLines(production, id, search, lock, null);
    }
    /** 送货按面辅采购类别分别限量，防止前一类别占满候选页。 */
    private List<OrderLineEntity> orderLines(boolean production,Long id,String search,boolean lock,OrderKind only) {
        var focus=id==null ? null : lines.selectById(id);
        if (id!=null && focus==null) return List.of();
        if (lock && focus!=null) check(dao.lockOrder(focus.getOrderId())!=null,"来源单已移除");
        var result=new ArrayList<OrderLineEntity>();
        for (var type: OrderKind.values()) {
            if (only != null && type != only) continue;
            if (type.requisition() || production!=(type==OrderKind.PRODUCTION_ORDER)) continue;
            if (!allowed("order:"+type.resource.toLowerCase(Locale.ROOT)+":query") ||
                !see(type.resource,"orderNo","lines","status") || !see(type.resource+"Line","itemId","quantity","itemName")) continue;
            var q=Wrappers.lambdaQuery(TradeOrderEntity.class).eq(TradeOrderEntity::getKind,type.name())
                .eq(id!=null,TradeOrderEntity::getId,focus==null?null:focus.getOrderId())
                .in(TradeOrderEntity::getStatus,"APPROVED","FINANCED")
                .like(!blank(search),TradeOrderEntity::getOrderNo,search).orderByDesc(TradeOrderEntity::getId);
            var heads=orders.selectPage(new Page<>(1,100,false),scopes.query(q,type.scope,TradeOrderEntity::getDepartmentId)).getRecords();
            if (heads.isEmpty()) continue;
            var children=lines.selectList(Wrappers.lambdaQuery(OrderLineEntity.class)
                .in(OrderLineEntity::getOrderId,heads.stream().map(TradeOrderEntity::getId).toList())
                .eq(id!=null,OrderLineEntity::getId,id).orderByAsc(OrderLineEntity::getPositionNo));
            for (var child:children) {
                if (production ? !styles(child.getItemId(),null).isEmpty() : !items(child.getItemId(),null).isEmpty()) result.add(child);
                if (result.size()>=100) return result;
            }
        }
        return result;
    }
    private List<MaterialPlanLineVO> demand(Long order,String search) {
        require(allowed("order:materialplan:query") && see("materialPlanLine","itemId","itemName","sourceOrderNo","plannedQty","remainingQty"));
        var query=new MaterialPlanQueryDTO();
        query.setOrderId(order);
        query.setKeyword(search);
        query.setPageNum(1L);
        query.setPageSize(20L);
        return plans.queryPage(query).getList().stream().flatMap(r->r.getLines().stream())
            .filter(l->l.getPlannedQty()!=null).toList();
    }
    private String demandKey(MaterialPlanLineVO v) {
        return v.getSourceOrderId()+"/"+v.getSourceBomId()+"/"+v.getSourceLineIds().getFirst();
    }
    private String demandKey(SupplyRecord r) {
        return r.bomId==null ? null : r.orderId+"/"+r.bomId+"/"+r.styleLineId;
    }

    static String label(SupplyRecord r) {
        return r.number+(blank(r.name)?"":" · "+r.name);
    }
    /** 同款不同配码要能在选单时区分，逐项核对订单和款号字段后再拼接标签。 */
    private String lineLabel(OrderLineEntity l) {
        // 已由 orderLines 校验业务单号、行名称、数量和单据范围。
        var h = orders.selectById(l.getOrderId());
        return lineLabel(l, h);
    }

    /** 单张和批量展示共享按权限裁剪的来源文案。 */
    private String lineLabel(OrderLineEntity l, TradeOrderEntity h) {
        // 采购行沿用原标签，生产行按可见的 PO、颜色、尺码补充。
        var label = new StringJoiner(" · ").add(h.getOrderNo()).add("第" + l.getPositionNo() + "行").add(l.getItemName());
        if (OrderKind.PRODUCTION_ORDER.name().equals(h.getKind())) {
            if (see("productionOrderLine", "po") && !blank(l.getPo())) label.add(l.getPo());
            if (see("productionOrderLine", "color") && see("productItem", "colors") && !blank(l.getColor())) label.add(l.getColor());
            if (see("productionOrderLine", "sizeName") && see("productItem", "sizes") && !blank(l.getSizeName())) label.add(l.getSizeName());
        }
        return label + " × " + l.getQuantity().stripTrailingZeros().toPlainString();
    }
    private List<Option> references(String field,Long parent,Long id,String search) {
        switch (field) {
            case "lineId" -> require(allowed("partner:factory:lineQuery") && see("partnerFactoryLine","groupName")
                    && !references("factoryId",null,parent,null).isEmpty());
            case "factoryId" -> require(allowed("partner:factory:query") && see("partnerFactory","code","name"));
            case "accountId" -> require(allowed("basic:bankaccount:query") && see("basicBankAccount","name"));
            case "processId" -> require(allowed("process:outsource:query") && see("processOutsource","name"));
            default -> throw new IllegalArgumentException(field);
        }
        return dao.references(field,parent,id,search).stream().map(r->new Option(txt(r.id),r.name)).toList();
    }

    /** 仓库标签和候选都须具备来源查询、编码与名称权限。 */
    private boolean canReadWarehouse() {
        // 单据字段权不能代替被引用档案的查看权限。
        return allowed("basic:warehouse:query") && see("basicWarehouse","code","name");
    }

    /** 校验台账入口 -> 确认批次、仓库、物料可见；缺少任一条件时不提供库存候选。 */
    public boolean canReadLots() {
        // 只提供库存维度，不借用采购单或内部来源单的操作权限。
        return allowed(Inbound.permission+"inventory") && canReadWarehouse()
                && see(Inbound.resource,"warehouseId","materialId","batch");
    }

    /** 检查授权仓库 -> 校验物料档案范围 -> 仅读取已过账的本仓本料批次。 */
    public List<SupplyRecord> cooperationLots(MaterialArchive archive, Long warehouse, Long material, String keyword) {
        // 选项不能跨仓或用另一个档案的主键探测可选库存。
        if (warehouse == null || material == null || !canReadLots()
                || !includes(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY),warehouse)
                || !includes(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE),warehouse)
                || items(material,null).stream().noneMatch(r -> MaterialArchive.of(r.getAccessoryFlag()) == archive)) {
            return List.of();
        }
        // 只读取授权批次选项和服务内重算可用数所需的关联键，不读取采购价格等单据字段。
        var query = Wrappers.lambdaQuery(SupplyRecord.class)
                .select(SupplyRecord::getId, SupplyRecord::getKind, SupplyRecord::getPurchaseId,
                        SupplyRecord::getBatch, SupplyRecord::getSpec, SupplyRecord::getColor, SupplyRecord::getUnit)
                .in(SupplyRecord::getKind, Inbound.name(), SupplyRecord.PROCESSED_LOT, SupplyRecord.STOCK_LOT)
                .eq(SupplyRecord::getStatus, POSTED).eq(SupplyRecord::getWarehouseId, warehouse)
                .eq(SupplyRecord::getMaterialId, material).like(!blank(keyword), SupplyRecord::getBatch, keyword)
                .orderByDesc(SupplyRecord::getCreateTime, SupplyRecord::getId);
        // 与供货来源选项保持相同的数量上限。
        return dao.selectPage(new Page<>(1,100,false),query).getRecords();
    }

    /** 按授权检查批次 -> 验证仓库与物料 -> 写入时还需操作仓库，类别为空时接受面辅料两类。 */
    public boolean canUseLot(SupplyRecord lot, MaterialArchive archive, boolean writing) {
        // 仅允许真实的入库批次，拒绝从其他过账业务记录冒用 lotId。
        return lot != null && canReadLots() && POSTED.equals(lot.status)
                && (Inbound.name().equals(lot.kind) || SupplyRecord.internalLot(lot.kind))
                && lot.id.equals(lot.lotId) && lot.materialId != null && !blank(lot.batch)
                && includes(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY),lot.warehouseId)
                && (!writing || includes(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE),lot.warehouseId))
                && items(lot.materialId,null).stream().anyMatch(i -> archive == null
                    || MaterialArchive.of(i.getAccessoryFlag()) == archive);
    }

    /** 按批次检索内部批次来源 -> 限定可操作仓 -> 查验物料授权后再拼接标签。 */
    private void addInternalLots(List<Option> options, String search) {
        // 采购来源的权限不隐式授予内部批次。
        if (!canReadLots()) return;
        // 仓库范围先参与 SQL 过滤，再决定候选上限。
        var query = Wrappers.lambdaQuery(SupplyRecord.class).in(SupplyRecord::getKind,
                        SupplyRecord.PROCESSED_LOT,SupplyRecord.STOCK_LOT)
                .eq(SupplyRecord::getStatus,POSTED).like(!blank(search),SupplyRecord::getBatch,search)
                .orderByDesc(SupplyRecord::getCreateTime, SupplyRecord::getId);
        for (var type : List.of(DataScopeTypeEnum.WAREHOUSE_QUERY,DataScopeTypeEnum.WAREHOUSE_OPERATE)) {
            // 两种授权须同时满足，缺少任一授权时不补充候选。
            var scope = resolver.resolve(type);
            if (scope.kind() == ResolvedDataScope.Kind.ALL) continue;
            if (scope.warehouseIds().isEmpty()) return;
            // 查询和操作的范围取交集。
            query.in(SupplyRecord::getWarehouseId,scope.warehouseIds());
        }
        // 按物料档案范围复核名称，不显示不可见档案。
        for (var lot : dao.selectPage(new Page<>(1,100,false),query).getRecords()) {
            // 材料编码、名称和档案范围由原选料流程校验。
            var visible = items(lot.materialId,null);
            if (visible.isEmpty()) continue;
            // 仅在有单独可用量查看权时展示已扣预留的数字。
            String title = (SupplyRecord.STOCK_LOT.equals(lot.kind) ? "库存 · " : "加工 · ") + lot.batch + " · " + visible.getFirst().getName();
            if (view(Inbound,"available")) title += " · 可用 " + available(lot).stripTrailingZeros().toPlainString();
            // 选项仅返回批次主键和授权后的标签。
            options.add(new Option(txt(lot.id),title));
        }
    }

    /** 库位标签由库位档案授权，不能用仓库查看权代替。 */
    private boolean canReadLocation() {
        // 按独立的库位字段目录判断。
        return allowed("basic:location:query") && see("basicLocation","code","name");
    }

    /** 指定仓库仅允许命中自身，不能继承上级范围。 */
    static boolean includes(ResolvedDataScope scope, Long warehouseId) {
        // 即使已授权全部，也不允许空主键作为业务仓。
        return warehouseId!=null && (scope.kind()==ResolvedDataScope.Kind.ALL
                || scope.kind()==ResolvedDataScope.Kind.WAREHOUSES && scope.warehouseIds().contains(warehouseId));
    }

    /** 收货可选仓库由仓库操作范围决定；入库库位只取所选质检单的直属仓。 */
    private List<Option> storageOptions(SupplyKind kind, String field, Long parent, String search) {
        // 无权看来源标签的账号不能通过搜索接口反查仓库。
        require(canReadWarehouse());
        // 查询授权只用于历史回显，不允许作为新单据可操作范围。
        var scope=resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE);
        if ("warehouseId".equals(field)) {
            if (parent != null) require(view(kind, "purchaseId"));
            var types = WarehouseUsage.types("receipt", parent == null ? null : warehouseGoods(purchaseMaterial(parent)));
            // 候选先按物料用途收敛，避免无效仓库挤占结果。
            return warehouses.selectTree(scope,search,null).stream()
                    .filter(w->w.getParentId()!=null && Boolean.TRUE.equals(w.getEnabled()))
                    .filter(w -> w.getType() != null && types.contains(w.getType())).limit(100)
                    .map(w->new Option(txt(w.getId()),w.getCode()+" · "+w.getName())).toList();
        }
        // 未选来源时不返回跨仓候选；不得把前端传入的单号直接当作仓库编号。
        if (parent==null) return List.of();
        // 复核来源单与库位查询权限，再从已生效的质检记录取仓库。
        require(canReadLocation() && view(kind,"sourceId"));
        // 按实际质检类型检查仓库权限，不能由旧来料质检权限替代。
        var inspection = origin(parent, kind.sources, false);
        // 独立检验不产生入库来源，不能通过直传其主键获取对应仓库的库位候选。
        check(InspectionSource.receipt(inspection.sourceType), "仅收货检验可转入库");
        // 未授权看该类质检仓库时不返回库位。
        require(view(valueOf(inspection.kind), "warehouseId"));
        // 仓库只能取自已生效的质检记录。
        var warehouseId = inspection.warehouseId;
        // 范围外及停用仓不允许新建入库关联。
        require(includes(scope,warehouseId));
        var warehouse=warehouses.selectById(warehouseId);
        if (warehouse==null || warehouse.getParentId()==null || !Boolean.TRUE.equals(warehouse.getEnabled())) return List.of();
        // 先限制仓库，再在直属启用库位内按编码、名称搜索。
        var query=Wrappers.lambdaQuery(BasicLocationEntity.class)
                .eq(BasicLocationEntity::getWarehouseId,warehouseId).eq(BasicLocationEntity::getEnabled,true)
                .and(!blank(search),q->q.like(BasicLocationEntity::getCode,search).or().like(BasicLocationEntity::getName,search))
                .orderByAsc(BasicLocationEntity::getCode,BasicLocationEntity::getId);
        // 与单据候选接口一致，最多返回一百条。
        return locations.selectPage(new Page<>(1,100,false),query).getRecords().stream()
                .map(l->new Option(txt(l.getId()),l.getCode()+" · "+l.getName())).toList();
    }

    /** 按已通过单据与仓库范围校验的当页记录批量回填标签，停用历史仍可回显。 */
    private void bindStorage(SupplyKind kind,List<SupplyRecord> rows,List<Map<String,Object>> output) {
        // 只从可信的已有记录取主键，单据页和库存页都已先限定本人仓库范围。
        var ids=rows.stream().map(SupplyRecord::getWarehouseId).filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty() || !canReadWarehouse()) return;
        if (fields.canView(kind.resource, "warehouseId")) {
            // 无启停查看权时不在标签中泄露状态。
            boolean status=fields.canView("basicWarehouse","enabled");
            // 仓库代码、名称实时回显，同一页的相同仓库只读取一次。
            var labels=new HashMap<Long,String>();
            for (var w:warehouses.selectByIds(ids)) {
                // 根节点不能作为业务仓。
                if (w.getParentId()!=null) labels.put(w.getId(),w.getCode()+" · "+w.getName()
                        +(status && Boolean.FALSE.equals(w.getEnabled())?"（停用）":""));
            }
            // 结果与本页记录同序，未命中的记录不返回关联键。
            for (int i=0;i<rows.size();i++) {
                // 标签取自已核实的仓库，不能拿内部主键代替。
                var id=rows.get(i).warehouseId;
                if (inherited(kind, rows.get(i), "warehouseId")) putReference(output.get(i), "warehouseId", id, labels.get(id));
            }
        }
        // 未带库位的单据无需查询库位字段目录。
        var bins=rows.stream().map(SupplyRecord::getBinId).filter(Objects::nonNull).distinct().toList();
        if (bins.isEmpty() || !view(kind,"binId") || !canReadLocation()) return;
        // 历史库位必须仍属单据所指仓库，不能跨仓回显。
        var byId=new HashMap<Long,BasicLocationEntity>();
        for (var l:locations.selectByIds(bins)) byId.put(l.getId(),l);
        // 单独检查库位状态字段权限。
        boolean status=fields.canView("basicLocation","enabled");
        for (int i=0;i<rows.size();i++) {
            // 单据中继承的库位按原仓库归属核对。
            var row=rows.get(i);
            var location=byId.get(row.binId);
            if (location==null || !location.getWarehouseId().equals(row.warehouseId)) continue;
            // 关联与标签同时返回。
            link(output.get(i),kind,"binId",row.binId,location.getCode()+" · "+location.getName()
                    +(status && Boolean.FALSE.equals(location.getEnabled())?"（停用）":""));
        }
    }

    /** 锁定实际业务仓和本次入库选择的库位，拦截根、停用和跨仓引用。 */
    private void validateStorage(SupplyRecord row, SupplyKind kind) {
        // 来源继承的仓库也必须可操作，不能借来源单扩大权限。
        require(canReadWarehouse() && includes(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE),row.warehouseId));
        // 当前读保证档案删除、停用与新建引用不会交错通过。
        var owners=warehouses.shareByIds(List.of(row.warehouseId));
        check(!owners.isEmpty() && owners.getFirst().getParentId()!=null && Boolean.TRUE.equals(owners.getFirst().getEnabled()),
                "请重新选择启用的业务仓库");
        // 退回原仓不经推荐重新选仓。收货和入库则在仓库锁内复核真实物料和用途。
        if (kind == Receipt || kind == Inbound) {
            WarehouseUsage.check(owners.getFirst().getType(), "receipt", warehouseGoods(row.materialId));
        }
        if (kind == Inbound) {
            // 只有入库单能自行选库位，其他单据继承已核验的入库批次。
            // 来源仓库字段在继承实际质检单时已按对应入口校验。
            require(canReadLocation());
            // 拦截绕过前端联动直接提交的异仓、停用库位。
            var bins=locations.shareByIds(List.of(row.binId));
            check(!bins.isEmpty() && row.warehouseId.equals(bins.getFirst().getWarehouseId())
                    && Boolean.TRUE.equals(bins.getFirst().getEnabled()),"请选择收货仓库的启用库位");
        }
    }

    /**
     * 收紧查询与操作仓库 -> 核验各质检入口和间接来源 -> 在数据库扣除占用后再取候选。
     * @param target 入库按合格数，退货按不良数
     * @param search 来源检验单号关键字
     * @return 尚有额度的检验单，旧单回显另走详情关联查询
     */
    private List<Option> qualityOptions(SupplyKind target, String search) {
        // 仓库档案不可见时，不借用单据向外展示其来源批次。
        if (!canReadWarehouse()) return List.of();
        // 两种仓库范围都必须在查询中生效。
        var warehouseScopes = List.of(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY),
                resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE));
        // 无可操作仓库时，不必额外查询质检与上游来源。
        if (warehouseScopes.stream().anyMatch(scope -> scope.kind() != ResolvedDataScope.Kind.ALL
                && scope.warehouseIds().isEmpty())) return List.of();
        // 各个质检入口独立核验操作、字段和记录权限。
        var sources = new HashMap<String, ResolvedDataScope>();
        // 仅新面辅料检验单另有收货、采购、物料三重来源范围。
        var documents = new ArrayList<Long>();
        for (var name : target.sources) {
            // 目标单据的允许来源由白名单确定。
            var source = valueOf(name);
            // 与保存时的 inherit 和 origin 使用相同的质检字段授权。
            if (!allowed(source.permission + "query") || !see(source.resource, "number", "status", "quantity", "rejected")
                    || target == Inbound && (!view(source, "warehouseId") || source.inspection() && !view(source, "accepted"))) {
                continue;
            }
            // 分档检验单附加来源范围，旧质检仍沿用原记录范围。
            if (source.inspection()) documents.addAll(inspectionIds(source, null));
            // 不得将仅本人关联可见的单据用作转单来源。
            sources.put(name, resolver.resolve(source.scope));
        }
        // 无权的类别不进入 SQL，避免从数量和搜索反查记录。
        if (sources.isEmpty()) return List.of();
        // 只查询核心候选列，返回的数量是扣除所有部门有效占用后的实余量。
        var rows = dao.qualityOptions(target.name(), search, sources, warehouseScopes, documents);
        // 取本页涉及的有权物料，分别批量查询两类档案，不允许跨档案借权。
        var labels = inspectionLabels(target, rows);
        // 已在 SQL 中按新旧质检统一排序和截断，保持原顺序组装标签。
        var result = new ArrayList<Option>();
        for (var row : rows) {
            // 同一物料可能由不同授权入口引用，按实际记录逐一裁剪标签。
            var source = valueOf(row.kind);
            // 检验单编号是最小可识别标签。
            String title = row.number;
            // 附加物料、批次和余额都须复核来源与目标字段授权。
            if (row.materialId != null && seeMaterial(source)) {
                // 保持原有物料范围过滤，隐藏目标字段时也不能放行无权档案。
                if (!labels.containsKey(row.materialId)) continue;
                // 目标和来源均可见时才向前端提供名称。
                if (seeMaterial(target)) title += " · " + labels.get(row.materialId);
            }
            if (row.batch != null && viewBatch(source) && viewBatch(target)) title += " · " + row.batch;
            // 不再把原合格数或不良数误标为可用量。
            if (view(target, "quantity")) title += (target == Inbound ? " · 可入库 " : " · 可退货 ")
                    + row.quantity.stripTrailingZeros().toPlainString();
            // 使用字符串主键保留精度。
            result.add(new Option(txt(row.id), title));
        }
        return result;
    }

    /** 按本页主键取交集 -> 仅查询有权档案类别 -> 生成收货或检验来源的物料标签。 */
    private Map<Long, String> inspectionLabels(SupplyKind target, List<SupplyRecord> rows) {
        // 收货转检验只涉及一种档案，检验转入退库允许两类供货批次。
        var ids = rows.stream().filter(row -> target.inspection() ? seeMaterial(target) : seeMaterial(valueOf(row.kind)))
                .map(SupplyRecord::getMaterialId).filter(Objects::nonNull).distinct().toList();
        // 空页不得触发无主键限制的查询。
        if (ids.isEmpty()) return Map.of();
        // 单个档案只可能归属一种类别。
        var labels = new HashMap<Long, String>();
        // 按面辅料两种档案的操作权和记录范围分别批量查询。
        for (var archive : MaterialArchive.values()) {
            // 新检验单仅选取同类已审收货批次。
            if (target.inspection() && archive.accessory() != (target == AccessoryQuality)) continue;
            // 档案授权不足时不显示该类别物料名称。
            if (!allowed(archive.permission + "query") || !see(archive.resource, "code", "name")) continue;
            // 限定本页有权物料集合。
            var query = Wrappers.lambdaQuery(MaterialItemEntity.class)
                    .select(MaterialItemEntity::getId, MaterialItemEntity::getCode, MaterialItemEntity::getName)
                    .in(MaterialItemEntity::getId, ids).eq(MaterialItemEntity::getAccessoryFlag, archive.accessory())
                    .eq(MaterialItemEntity::getDisabledFlag, false);
            // 保留现有候选名称展示方式，收货转检验时附带物料编码。
            items.selectList(scopes.query(query, archive.scope, MaterialItemEntity::getDepartmentId))
                    .forEach(item -> labels.put(item.getId(), target.inspection()
                            ? item.getCode() + " · " + item.getName() : item.getName()));
        }
        return labels;
    }

    /** 来源候选区分原订单行量和可新排数量，不能通过余量倒推出其他部门占用。 */
    private List<Option> scheduleOptions(Long parent, String search) {
        var candidates = orderLines(true, parent, search, false);
        if (candidates.isEmpty()) return List.of();
        boolean show = allowed(Schedule.permission + "transfer") && allowed(Schedule.permission + "capacityQuery")
                && see(Schedule.resource, "quantity", "status", "occupied", "available")
                && resolver.resolve(Schedule.scope).kind() == ResolvedDataScope.Kind.ALL;
        // 子件与整套的单位不同。拆分行保留生产来源，用户选具体制单配码后再核实可排件数。
        var ids = candidates.stream().map(OrderLineEntity::getId).collect(Collectors.toCollection(LinkedHashSet::new));
        if (show) ids.removeAll(mps.splitProductionLines(ids));
        Map<Long, BigDecimal> used = show && !ids.isEmpty()
                ? dao.scheduledQuantities(List.copyOf(ids)).stream()
                        .collect(Collectors.toMap(SupplyRecord::getProductionId, SupplyRecord::getQuantity)) : Map.of();
        return candidates.stream().map(line -> {
            var label = lineLabel(line);
            if (!show || !ids.contains(line.getId())) return new Option(txt(line.getId()), label);
            var available = line.getQuantity().subtract(used.getOrDefault(line.getId(), ZERO)).max(ZERO)
                    .stripTrailingZeros().toPlainString();
            return new Option(txt(line.getId()), label + " · 本行可新排 " + available, null, available);
        }).toList();
    }

    /** 依单据可写关联类型取得本人可选项，仓库、库位与来源单据分别检查权限。 */
    public List<Option> options(SupplyKind k,String field,Long parent,String search) {
        return options(k, field, parent, search, null);
    }

    /** 核对候选授权 -> 生产领料额外匹配订单用料行 -> 其余沿用原有来源。 */
    public List<Option> options(SupplyKind k,String field,Long parent,String search,Long bomId) {
        require(allowed(k.permission+"query") && k.inputs.contains(field) && view(k,field));
        if ("mpsId".equals(field)) return materialOrders(k, parent, bomId, search);
        if ("mpsLineId".equals(field)) {
            // parent 为生产明细行，只列出已审核且当前用户可转用的配码行。
            require(allowed(k.permission + "transfer") && view(k, "productionId"));
            if (parent == null || orderLines(true, parent, null, false).isEmpty()) return List.of();
            return mps.executions(null, search, parent).stream().flatMap(order -> order.lines().stream()
                    .filter(line -> txt(parent).equals(line.productionLineId()))
                    .map(line -> new Option(line.id(), order.number()))).toList();
        }
        if (k == Receipt && "sourceId".equals(field)) return deliveryOptions(parent, search);
        if (k.delivery() && "purchaseId".equals(field)) {
            require(allowed(k.permission + "transfer") && canUseDeliverySource(k, fields));
            var expected = k == AccessoryDelivery ? OrderKind.ACCESSORY_PURCHASE : OrderKind.FABRIC_PURCHASE;
            return orderLines(false, parent, search, false, expected).stream()
                    .map(line -> new Option(txt(line.getId()), lineLabel(line))).toList();
        }
        if (k == Inbound || k == Reject) {
            // 来源质检及依赖来源的库位都要求当前目标单据的转单授权。
            require(allowed(k.permission + "transfer"));
            // 仅可选来源使用余额限制，已保存单据关联继续由 bind 按历史主键读取。
            if ("sourceId".equals(field)) return qualityOptions(k, search);
        }
        if (k.inspection()) {
            // 新检验单只有员工和收货两种可选关联，均走独立来源范围。
            require(allowed(k.permission + "transfer"));
            if ("inspectorId".equals(field)) {
                // 员工候选不含专用接口账户和停用人员。
                return inspectors(null, search, true).stream()
                        .map(user -> new Option(txt(user.getId()), user.getRealName())).toList();
            }
            // 只允许从实际匹配类别的已审收货转入。
            check("sourceId".equals(field), "该字段不支持查询关联选项");
            // 搜索在范围收敛后执行，避免另一类物料占满候选页。
            return receiptOptions(k, search);
        }
        // 仓库和库位来自基础档案，不作为供货单据枚举解析。
        if ("warehouseId".equals(field) || "binId".equals(field)) return storageOptions(k,field,parent,search);
        // 凭证科目没有外键，名称候选直接来自可查看的已审核科目。
        if (k==Subject && "name".equals(field)) {
            return find(k,null,search,APPROVED,1,100).getRecords().stream()
                    .map(row -> new Option(txt(row.id),row.name)).toList();
        }
        check(field.endsWith("Id") || field.equals("demand"),"该字段不支持查询关联选项");
        // 从物料计划发起时用生产订单主键锁定范围，再由前端核对完整复合行键。
        if ("demand".equals(field)) return transferableDemand(k, parent, search).stream()
            .map(v->new Option(demandKey(v),v.getSourceOrderNo()+" · "+v.getItemName()+" · "+v.getPlannedQty().stripTrailingZeros().toPlainString()
                +(see("materialPlanLine","po")?" "+txt(v.getPo()):"")
                +(see("materialPlanLine","orderColor","orderSize")?" "+txt(v.getOrderColor())+" "+txt(v.getOrderSize()):""))).toList();
        // 单据直接发起时按原行主键精确取数，仍遵守原单状态、权限与来源范围。
        if (k == Schedule && "productionId".equals(field)) return scheduleOptions(parent, search);
        if ("productionId".equals(field)||"purchaseId".equals(field)) return orderLines("productionId".equals(field),parent,search,false)
            .stream().map(l->new Option(txt(l.getId()),lineLabel(l))).toList();
        if ("styleId".equals(field)) return styles(null,search).stream().limit(100)
            .map(s->new Option(txt(s.getId()),s.getCode()+" · "+s.getName())).toList();
        if ("materialId".equals(field)||"originalId".equals(field)) return items(null,search).stream()
            .map(i->new Option(txt(i.getId()),i.getCode()+" · "+i.getName())).toList();
        List<String> types=switch(field) {
            case "sourceId" -> k.sources;
            case "reservationId" -> List.of("Hold","Transit");
            case "subjectId" -> List.of("Subject");
            default -> List.of();
        };
        if (types.isEmpty()) return references(field,parent,null,search);
        var result=new ArrayList<Option>();
        // 内部批次走台账来源，不冒充采购单据。
        if ("sourceId".equals(field) && LOT_CONSUMERS.contains(k)) addInternalLots(result,search);
        for (var type:types) {
            var source=valueOf(type);
            if (!allowed(source.permission+"query") || !see(source.resource,"number","status")) continue;
            // 报工和验收须能使用上游关联的制单，不能从候选标签泄露无权的制单号。
            var candidates = find(source,null,search,source.posting?POSTED:APPROVED,1,100).getRecords();
            var linked = executionSources(k, candidates);
            for (var r:candidates) {
                String title=view(source,"name") && source.inputs.contains("name") ? label(r) : r.number;
                if ((k == Progress || k == Accept) && r.mpsLineId != null) {
                    if (!linked.containsKey(r.mpsLineId)) continue;
                    title += " · " + linked.get(r.mpsLineId).number();
                }
                if (r.materialId!=null && seeMaterial(source)) {
                    var visible=items(r.materialId,null);
                    if (visible.isEmpty()) continue;
                    title+=" · "+visible.getFirst().getName();
                }
                if (r.batch!=null && viewBatch(source)) title+=" · "+r.batch;
                if (r.quantity!=null && source.inputs.contains("quantity") && view(source,"quantity")) {
                    var shown=r.quantity;
                    String prefix=" × ";
                    if (source==Inbound && view(source,"available") && k!=Settlement) {
                        shown=available(r);
                        prefix=" · 可用 ";
                    }
                    title+=prefix+shown.stripTrailingZeros().toPlainString();
                }
                result.add(new Option(txt(r.id),title));
            }
        }
        return result;
    }
    private boolean viewBatch(SupplyKind k) {
        return k!=Substitute && view(k,"batch");
    }
    private boolean seeMaterial(SupplyKind k) {
        return view(k,"materialId");
    }

    public Map<String,Object> page(SupplyKind k,String search,String status,int page,int size) {
        return page(k,search,status,page,size,null);
    }
    public Map<String,Object> page(SupplyKind k,String search,String status,int page,int size,String extensionFilter) {
        // 保留历史的内部调用签名。
        var filter = filters(search, status, page, size);
        filter.setExtensionFilter(extensionFilter);
        return page(k, filter, null);
    }

    /**
     * 核对当前生产行 -> 补料选同一生产行的制单，领料只选已下达该用料的制单。
     * @param kind 生产领料或补料
     * @param style 生产订单配码行
     * @param bom 领料对应订单用料行
     * @param keyword 制单号片段
     * @return 可见且适用的制单选择项
     */
    private List<Option> materialOrders(SupplyKind kind, Long style, Long bom, String keyword) {
        require(allowed(kind.permission + "transfer") && view(kind, kind == Issue ? "demand" : "productionId"));
        check(style != null && (kind == Extra || bom != null), "请先选择生产明细或订单需求");
        var selected = orderLines(true, style, null, false);
        require(!selected.isEmpty());
        Long order = selected.getFirst().getOrderId();
        if (kind == Extra) {
            // 补料允许新增计划外物料，仍要落在制单对应的款色码行。
            return mps.executions(order, keyword, style).stream()
                    .map(item -> new Option(item.id(), item.number())).toList();
        }
        require(transferableDemand(kind, order, null).stream().anyMatch(line -> bom.equals(line.getSourceBomId())
                && txt(style).equals(line.getSourceLineIds().getFirst())));
        return mps.choices(order).stream().filter(item -> blank(keyword) || StringUtils.containsIgnoreCase(item.number(), keyword))
                .filter(item -> materialLimit(item, bom, style).signum() > 0)
                .map(item -> new Option(txt(item.id()), item.number())).toList();
    }

    /** 仅累计订单用料与生产配码行同时命中的制单用量，没有该行返回零。 */
    static BigDecimal materialLimit(MpsService.Source source,
                                    Long bom, Long style) {
        return source.materials().stream().filter(line -> bom.equals(line.bomId()) && style.equals(line.styleLineId()))
                .map(line -> line.quantity()).reduce(ZERO, BigDecimal::add);
    }

    /** 在内部选择和档案引用入口构造分页条件 -> 与应用接口复用同一查询。 */
    private static SupplyQueryDTO filters(String search, String status, long page, long size) {
        // 不接受客户端附加未登记的来源主键。
        var filter = new SupplyQueryDTO();
        filter.setKeyword(search);
        filter.setStatus(status);
        filter.setPageNum(page);
        filter.setPageSize(size);
        return filter;
    }

    /** 只接受有权的款号或对应类型物料，拒绝跨面辅料档案探测。 */
    public Map<String,Object> archiveUsage(SupplyKind k,Long archiveId,SupplyQueryDTO input) {
        require(archiveId!=null && (k==Bom ? view(k,"styleId") : k.inspection()
                && fields.canView(k.resource,"materialId")));
        return page(k,input,archiveId);
    }

    /** 内部档案反查和工作簿保留原有列表结构。 */
    public Map<String,Object> page(SupplyKind k,SupplyQueryDTO filter,Long archiveId) {
        var result = queryPage(k, filter, archiveId);
        return Map.of("list", result.getList(), "total", result.getTotal());
    }

    /** 核验分页范围 -> 查询授权记录 -> 复用统一分页响应供分页策略拦截器识别。 */
    public PageResult<Map<String,Object>> queryPage(SupplyKind k, SupplyQueryDTO filter, Long archiveId) {
        check(filter.getPageNum()>=1 && filter.getPageSize()>=1 && filter.getPageSize()<=500,"页码或每页数量无效");
        var result = find(k, null, filter, true, archiveId);
        return PageUtil.convert2PageResult(result, listRows(k, result.getRecords()));
    }

    /** 先裁剪单据字段 -> 批量补齐有权的标签，关联筛选和返回值走同一授权链。 */
    private List<Map<String,Object>> listRows(SupplyKind k, List<SupplyRecord> rows) {
        var materialOrders = visibleMaterialOrders(k, rows);
        var records = rows.stream().map(r -> project(k, r, false, materialOrders)).toList();
        if (k == Schedule) bindScheduleLabels(rows, records);
        bindStorage(k, rows, records);
        bindExecutions(k, rows, records);
        bindInspectors(k, rows, records);
        bindSubmissions(k, rows, records);
        return records;
    }

    /** 检查提交字段权限 -> 每批仅读一次公司开关 -> 已提交草稿停用开关后仍保留撤回入口。 */
    private void bindSubmissions(SupplyKind kind, List<SupplyRecord> rows, List<Map<String, Object>> output) {
        if (!kind.inspection() || rows.isEmpty() || !view(kind, "submitted")) return;
        // 未启用且从未提交的历史记录不补造流程。已提交记录不依赖当前配置。
        boolean enabled = rows.stream().anyMatch(row -> DRAFT.equals(row.status) && !Boolean.TRUE.equals(row.submitted))
                && automation.get(InspectionPolicies.SUBMIT);
        for (int i = 0; i < rows.size(); i++) {
            var row = rows.get(i);
            if (Boolean.TRUE.equals(row.submitted)) output.get(i).put("submitted", "已提交");
            else if (enabled && DRAFT.equals(row.status)) output.get(i).put("submitted", "未提交");
        }
    }

    /** 直接列走数据库分页 -> 只有涉及授权投影时才读取候选 -> 完整过滤和排序后计算页码。 */
    private Page<SupplyRecord> selectPage(LambdaQueryWrapper<SupplyRecord> query, SupplyQueryDTO filter,
                                          SupplyQueryDTO headers, Function<List<SupplyRecord>, List<Map<String,Object>>> project) {
        var page = new Page<SupplyRecord>(filter.getPageNum(), filter.getPageSize());
        if (headers == null) return dao.selectPage(page, query);
        // 继承属性、源单标签及可用库存须走原业务授权，超出处理规模明确拒绝，不截断总数。
        var candidates = dao.selectPage(new Page<>(1, 2000), query);
        check(candidates.getTotal() <= 2000 && candidates.getTotal() == candidates.getRecords().size(),
                "关联或计算列表头最多处理 2000 条候选，请先按编号、日期或其他条件缩小范围");
        var rows = candidates.getRecords();
        return displayedPage(page, headers, rows, project.apply(rows));
    }

    /** 只在可见值中查找 -> 比较数字或文字 -> 同值保持数据库原有稳定次序，原始行供检验统计和排产导出复用。 */
    static Page<SupplyRecord> displayedPage(Page<SupplyRecord> page, SupplyQueryDTO headers, List<SupplyRecord> rows,
                                             List<Map<String,Object>> displayed) {
        List<Integer> indexes = new ArrayList<>();
        for (int i = 0; i < displayed.size(); i++) {
            var row = displayed.get(i);
            if (headers.getHeaderFilters().stream().allMatch(f -> {
                var cell = headerValue(row, f.getField());
                return cell != null && cell.contains(f.getValue());
            })) indexes.add(i);
        }
        var sort = headers.getHeaderSort();
        if (sort != null) {
            var field = sort.getField();
            // 输出数值已按页面协议转成十进制字符串，按数值顺序比较，不能按字典序比较 2 和 10。
            boolean numeric = Set.of("quantity", "price", "amount", "balance", "available", "accepted",
                    "aqlSample", "aqlAc", "aqlRe").contains(field);
            Comparator<String> compare = numeric ? Comparator.comparing(BigDecimal::new) : Comparator.naturalOrder();
            if (!sort.getAsc()) compare = compare.reversed();
            indexes.sort(Comparator.comparing(i -> headerValue(displayed.get(i), field), Comparator.nullsLast(compare)));
        }
        page.setTotal(indexes.size());
        page.setRecords(page.getCurrent() > page.getPages() ? List.of() : indexes.stream()
                .skip(page.offset()).limit(page.getSize()).map(rows::get).toList());
        return page;
    }

    /** 关联缺少展示标签时始终视为空，禁止以隐藏主键或物料需求复合键回退。 */
    private static String headerValue(Map<String,Object> row, String field) {
        String key = field.endsWith("Id") || "demand".equals(field) ? field + "Label" : field;
        return Objects.toString(row.get(key), null);
    }
    /** 读取授权记录 -> 沿用列表可见性与历史标签，不因未授权关联影响普通详情。 */
    public Map<String,Object> detail(SupplyKind k,Long id) {
        check(id!=null,"请先选择记录");
        var rows=find(k,id,null,null,1,1,null,true).getRecords();
        check(!rows.isEmpty(),"记录不存在或不可见");
        return detail(k,rows.getFirst());
    }

    /** 核验原单范围 -> 以同一记录组装详情 -> 仅检查模板实际引用的字段是否被裁剪。 */
    public Map<String,Object> webhookSnapshot(SupplyKind k, Long id, Set<String> paths) {
        if (k.inspection()) inspectionDetails.checkSnapshot(k, paths);
        // 原值只作权限裁剪判断，不向外发模块暴露实体或未授权主键。
        var row = read(k, id, false);
        // 完成仓库和库位授权后再比对，防止把未填充的标签认成无权限。
        var output = detail(k, row);
        if (k.inspection()) inspectionDetails.prepareSnapshot(output, paths);
        verifySnapshot(row, output, paths);
        return output;
    }

    /** 按已验证路径检查来源 -> 原记录为空允许留空 -> 非空却不可见、用料缺行或缺列均拒发。 */
    static void verifySnapshot(SupplyRecord row, Map<String,Object> output, Set<String> paths) {
        for (String path : paths) {
            if (("defectImages".equals(path) || "defectFiles".equals(path)) && !blank(row.defectImages)) {
                // 附件被撤权或文件失效时整批拒发，不能用缺图的数组误导下游。
                require(output.containsKey("defectImages") && output.get("defectFiles") instanceof List<?> attachments
                        && attachments.size() == imageIds(row.defectImages).size());
            }
            if (path.equals("revision") || path.startsWith("revision.")) {
                // 保存时 BOM 必须有用料，任一物料超出范围时 visibleRevision 会裁剪成空数组。
                require(output.get("revision") instanceof List<?> rows && !rows.isEmpty());
                if (path.startsWith("revision.")) {
                    // revisionFields 对每一行按面、辅料各自的来源权限移除列。
                    String key = path.substring("revision.".length());
                    for (Object line : (List<?>) output.get("revision")) {
                        require(line instanceof Map<?,?> fields && fields.containsKey(key));
                    }
                }
                continue;
            }
            if (output.containsKey(path)) continue;
            // 仅检查投影中会因关联、价格或仓库权限消失的键，不执行模板提供的属性表达式。
            boolean hasSource = switch (path) {
                case "sourceId" -> row.sourceId != null;
                case "sourceType" -> row.sourceType != null;
                case "defectImages" -> row.defectImages != null;
                case "inspectorId" -> row.inspectorId != null;
                case "qualityCustomerId", "qualityCustomerIdLabel" -> row.qualityCustomerId != null;
                case "aqlSample", "aqlAc", "aqlRe", "aqlResult" -> row.aqlSample != null;
                case "qualityPlanId", "qualityPlanName", "qualityDate", "qualityRequirement", "qualityTolerance" ->
                        row.qualityPlanId != null;
                case "reservationId" -> row.reservationId != null;
                case "subjectId" -> row.subjectId != null;
                case "warehouseId" -> row.warehouseId != null;
                case "binId" -> row.binId != null;
                case "productionId" -> row.productionId != null;
                case "mpsLineId", "mpsLineIdLabel" -> row.mpsLineId != null;
                case "demand" -> row.orderId != null;
                case "mpsId", "mpsIdLabel" -> row.mpsId != null;
                case "processId" -> row.processId != null;
                case "factoryId" -> row.factoryId != null;
                case "lineId" -> row.lineId != null;
                case "accountId" -> row.accountId != null;
                case "styleId" -> row.styleId != null;
                case "originalId" -> row.originalId != null;
                case "materialId" -> row.materialId != null;
                case "purchaseId" -> row.purchaseId != null;
                case "unit" -> row.unit != null;
                case "spec" -> row.spec != null;
                case "color" -> row.color != null;
                case "batch" -> row.batch != null;
                case "price" -> row.price != null;
                case "amount" -> row.amount != null;
                case "currency" -> row.currencyId != null;
                case "party" -> row.partyId != null || row.factoryId != null;
                case "balance", "available" -> true;
                default -> false;
            };
            require(!hasSource);
        }
    }

    /** 按业务字段组装静态值 -> 补全已授权仓库与库位标签。 */
    private Map<String,Object> detail(SupplyKind k, SupplyRecord row) {
        // 列表、详情和外发均通过同一字段裁剪入口。
        var output=project(k,row,true,visibleMaterialOrders(k, List.of(row)));
        bindStorage(k,List.of(row),List.of(output));
        bindExecutions(k, List.of(row), List.of(output));
        // 详情和 Webhook 与列表使用相同的人员范围。
        bindInspectors(k, List.of(row), List.of(output));
        bindSubmissions(k, List.of(row), List.of(output));
        return output;
    }
    /** 先复核当前字段和上游排产或外发字段，再批量查询授权制单。缺少权限时其他业务列仍可用。 */
    private Map<Long, MpsService.Source> executionSources(SupplyKind kind, List<SupplyRecord> rows) {
        if (!kind.mpsExecution() || !view(kind, "mpsLineId")) return Map.of();
        // 报工与验收只有来源可见时才能投影继承的制单键。
        var source = kind == Progress ? Schedule : kind == Accept ? Outsource : kind;
        if (!view(source, "productionId")) return Map.of();
        if (source != kind && (!view(kind, "sourceId") || !allowed(source.permission + "query")
                || !view(source, "mpsLineId"))) return Map.of();
        // 不加载整单及工价，原记录未关联时不触发制单权限检查。
        var keys = new HashSet<Long>();
        for (var row : rows) if (row.mpsLineId != null) keys.add(row.mpsLineId);
        if (keys.isEmpty()) return Map.of();
        try {
            return mps.historyLines(keys);
        } catch (BusinessException unavailable) {
            // 历史单仍可按本单权限打开，无权来源不返回主键与标签。
            return Map.of();
        }
    }

    /** 来源权限裁剪和单据范围裁剪均通过后，成对写入原值与标签。 */
    private void bindExecutions(SupplyKind kind, List<SupplyRecord> rows, List<Map<String, Object>> output) {
        // 与列表或详情的输出行按原顺序对齐。
        var linked = executionSources(kind, rows);
        for (int i = 0; i < rows.size(); i++) {
            // 避免空键交给不可变 Map。
            var row = rows.get(i);
            if (row.mpsLineId == null || !linked.containsKey(row.mpsLineId)) continue;
            if ((kind == Progress || kind == Accept) && !output.get(i).containsKey("sourceId")) continue;
            // 校验当前生产单归属，错误的历史关联不能回显别单编号。
            var ref = linked.get(row.mpsLineId);
            if (Objects.equals(row.orderId, ref.productionId())) putReference(output.get(i), "mpsLineId", row.mpsLineId, ref.number());
        }
    }

    private void text(Map<String,Object> output,SupplyKind k,String key,Object value) {
        if (value!=null && view(k,key)) output.put(key,value instanceof BigDecimal n?n.stripTrailingZeros().toPlainString():txt(value));
    }
    private void link(Map<String,Object> output,SupplyKind k,String key,Object value,String label) {
        if (view(k,key)) putReference(output,key,value,label);
    }
    /** 仅接收已经授权的数据 -> 保留主键十进制精度并同时返回标签。 */
    private static void putReference(Map<String,Object> output,String key,Object value,String label) {
        // 不能将缺失的标签替换为内部主键。
        if (value==null || blank(label)) return;
        // 关联键与显示名始终成对出现。
        output.put(key,txt(value));
        output.put(key+"Label",label);
    }

    /** 继承文字经过实际来源和目标字段授权 -> 有实值时才写入结果。 */
    private void inheritedText(Map<String,Object> out, SupplyRecord row, String key, String value) {
        if (value != null && inherited(valueOf(row.kind), row, key)) out.put(key, value);
    }
    private void bind(Map<String,Object> output,SupplyKind k,String key,Long id,SupplyKind type) {
        if (id==null || !view(k,key) || !allowed(type.permission+"query") || !view(type,"number")) return;
        var list=find(type,id,null,null,1,1).getRecords();
        if (!list.isEmpty()) link(output,k,key,id,type.inputs.contains("name") && view(type,"name")?label(list.getFirst()):list.getFirst().number);
    }

    /** 内部批次的历史单据回显 -> 复核台账来源与物料授权 -> 按字段逐项追加单位、规格和批次。 */
    private void bindInternalLot(Map<String,Object> out, SupplyKind k, SupplyRecord source) {
        // 首次领用和退料都要指向可见批次，原单据范围不替代库存查看权限。
        if (source == null || !SupplyRecord.internalLot(source.kind) || !canUseLot(source,null,false)) return;
        // 生产退料的直接来源是领料单，不能用库存批次替换其来源。
        if (LOT_CONSUMERS.contains(k)) link(out,k,"sourceId",source.id,source.batch);
        // 批次单独授权，单位和规格还需核验物料列授权。
        text(out,k,"batch",source.batch);
        // 使用已复核范围的真实档案类别，不能由供货单据类型猜测面辅料。
        String resource = MaterialArchive.of(items.accessory(source.materialId)).resource;
        if (view(Inbound,"unit") && see(resource,"purchaseUnitId")) text(out,k,"unit",source.unit);
        if (view(Inbound,"spec") && see(resource,"specifications")) text(out,k,"spec",source.spec);
        if (view(Inbound,"color") && see(resource,"colors")) text(out,k,"color",source.color);
    }

    /** 收集当前页制单 -> 复核原生产单、款号及制单授权 -> 关联不可见时仍返回本单其余可见字段。 */
    private Map<Long,MpsService.Source> visibleMaterialOrders(SupplyKind kind, List<SupplyRecord> rows) {
        if ((kind != Issue && kind != Extra && kind != Refund) || !view(kind, "mpsId")) return Map.of();
        var ids = new HashSet<Long>();
        for (var row : rows) if (row.mpsId != null) ids.add(row.mpsId);
        if (ids.isEmpty()) return Map.of();
        try {
            return mps.historySources(ids);
        } catch (BusinessException unavailable) {
            // 生产单或款号撤权不影响查看本单原有信息。
            return Map.of();
        }
    }

    /** 仅返回已授权且仍与本生产单匹配的制单号。 */
    private void materialOrderLabel(Map<String,Object> out, SupplyKind kind, SupplyRecord row,
                                    Map<Long,MpsService.Source> visible) {
        if (row.mpsId == null) return;
        var item = visible.get(row.mpsId);
        if (item != null && item.productionId().equals(row.orderId)) link(out, kind, "mpsId", row.mpsId, item.number());
    }

    private Map<String,Object> project(SupplyKind k,SupplyRecord r,boolean detail,Map<Long,MpsService.Source> materialOrders) {
        var out=new LinkedHashMap<String,Object>();
        out.put("id",txt(r.id));
        out.put("version",r.version);
        text(out,k,"number",r.number);
        text(out,k,"status",r.status);
        text(out,k,"createTime",r.getCreateTime());
        text(out,k,"updateTime",r.getUpdateTime());
        if (k == Schedule && view(k, "scheduleLocked")) out.put("scheduleLocked", Boolean.TRUE.equals(r.scheduleLocked));
        for (String key:k.inputs) {
            if (k.inspection() && ("rolls".equals(key) || "flaws".equals(key) || "tests".equals(key))) continue;
            // 列表和排期导出统一通过 bindScheduleLabels 批量复核，详情仍逐项校验。
            if (k == Schedule && !detail && ("productionId".equals(key) || "factoryId".equals(key) || "lineId".equals(key))) continue;
            if (!view(k,key)) continue;
            Object v=property(r,key);
            if (v==null) continue;
            switch (key) {
                case "mpsLineId" -> { /* bindExecutions 在复核上游范围后统一投影。 */ }
                case "warehouseId","binId","sourceId","reservationId","subjectId","styleId","purchaseId","originalId","materialId","inspectorId","qualityCustomerId" -> {}
                case "mpsId" -> { /* 制单和制单号在原业务来源可见后成对返回。 */ }
                case "amount" -> { if (canPrice(r)) text(out,k,key,v); }
                case "productionId" -> orderLines(true,r.productionId,null,false).stream().findFirst()
                        .ifPresent(l->link(out,k,key,r.productionId,lineLabel(l)));
                case "demand" -> {
                    if (allowed("order:materialplan:query") && see("materialPlanLine","itemName","sourceOrderNo","plannedQty","remainingQty","itemId")) {
                        demand(r.orderId,null).stream().filter(l->demandKey(l).equals(v)).findFirst()
                            .ifPresent(l->link(out,k,key,v,l.getSourceOrderNo()+" · "+l.getItemName()));
                    }
                }
                case "processId","factoryId","lineId","accountId" -> {
                    try {
                        references(key,r.factoryId,(Long)v,null).stream().findFirst().ifPresent(o->link(out,k,key,v,o.label()));
                    } catch (BusinessException denied) { /* 无来源权限不返回主键和名称 */ }
                }
                default -> text(out,k,key,v);
            }
        }
        if (k.inspection() && InspectionSource.MATERIAL.equalsValue(r.sourceType)) {
            // 物料前检使用档案主键，不能把同号供给单误认为来源。
            items(r.materialId, null).stream().findFirst().ifPresent(item ->
                    link(out, k, "sourceId", r.sourceId, item.getCode() + " · " + item.getName()));
        } else if (k.inspection() && InspectionSource.PURCHASE.equalsValue(r.sourceType)) {
            // 采购来源直接指向行，按采购范围复核后回显行名。
            orderLines(false, r.purchaseId, null, false).stream().findFirst().ifPresent(line ->
                    link(out, k, "sourceId", r.sourceId, lineLabel(line)));
        } else if (r.sourceId!=null) {
            // 内部批次仅是内部库存标识，不作为可直接路由的供货单据类型。
            var source = dao.selectById(r.sourceId);
            if (source != null && SupplyRecord.internalLot(source.kind)) {
                // 历史引用在仓库或物料撤权后不再显示批次信息。
                if (LOT_CONSUMERS.contains(k)) bindInternalLot(out,k,source);
            } else if (source != null) {
                // 保留原业务来源的单据和字段授权。
                bind(out,k,"sourceId",source.id,valueOf(source.kind));
                if (k == Refund && out.containsKey("sourceId") && view(valueOf(source.kind), "mpsId")
                        && Objects.equals(r.mpsId, source.mpsId)) {
                    // 退料只有原领补料在本人范围内且制单字段可见时才回显制单。
                    materialOrderLabel(out, k, r, materialOrders);
                }
                // 退料沿原领料批次反查，原领料不可见时不显示来源库存维度。
                if (k == Refund && r.purchaseId == null && r.lotId != null && out.containsKey("sourceId")) {
                    bindInternalLot(out,k,dao.selectById(r.lotId));
                }
            }
        }
        if ((k == Issue && out.containsKey("demand")) || (k == Extra && out.containsKey("productionId"))) {
            materialOrderLabel(out, k, r, materialOrders);
        }
        if (r.reservationId!=null) bind(out,k,"reservationId",r.reservationId,valueOf(dao.selectById(r.reservationId).kind));
        bind(out,k,"subjectId",r.subjectId,Subject);
        if (k==Bom) {
            styles(r.styleId,null).stream().findFirst().ifPresent(s->link(out,k,"styleId",r.styleId,s.getName()));
            if (detail && view(k,"revision") && see("productItem","materials")) out.put("revision",revisionFields(r,null,false));
        }
        if (k==Substitute) items(r.originalId,null).stream().findFirst().ifPresent(i->link(out,k,"originalId",r.originalId,i.getName()));
        if (r.materialId!=null && inherited(k,r,"materialId")) items(r.materialId,null).stream().findFirst()
                .ifPresent(i->putReference(out,"materialId",r.materialId,i.getCode()+" · "+i.getName()));
        // 替代系数依附于目标物料，标签不可见时列表、筛选及详情都不得展示该值。
        if (k == Substitute && !out.containsKey("materialId")) out.remove("quantity");
        if (k.inspection()) {
            if (k == FabricQuality && r.scoreResult != null) text(out, k, "scoreResult", r.scoreResult);
            if (detail) {
                inspectionDetails.project(k, r, out);
                projectQualityPlan(k, r, out);
            }
            if (k == AccessoryQuality && r.aqlSample != null) {
                text(out, k, "aqlSample", r.aqlSample);
                text(out, k, "aqlAc", r.aqlAc);
                text(out, k, "aqlRe", r.aqlRe);
                text(out, k, "aqlResult", InspectionDetailService.result(r));
            }
            // 旧记录没有来源类型，回显收货，与原有额度完全一致。
            if (r.sourceType == null) text(out, k, "sourceType", InspectionSource.RECEIPT.name());
            if (detail && InspectionSource.receipt(r.sourceType) && r.materialId != null && canExempt(k)) {
                // 编辑时原单可能已占完整批次，不应因候选余额为零而无法判断分类免检资格。
                out.put("exempt", dao.exemptMaterials(List.of(r.materialId), false).contains(r.materialId));
            }
            // 仅在详情中签发可预览文件地址，不向无图片权限用户返回文件键或存储元数据。
            if (detail && out.containsKey("defectImages")) {
                // 预览仅包含显示文件所需的最小属性。
                out.put("defectFiles", files.getFileListByIds(imageIds(r.defectImages)).stream()
                        .filter(SupplyService::imageFile).map(SupplyService::preview).toList());
            }
            // 结果与合格数各自受只读字段权限约束；不向调用方暴露计算所需的隐藏原值。
            text(out, k, "accepted", good(r));
            // 只要本批存在不合格量就标记为不合格，仍允许合格部分办理入库。
            text(out, k, "result", InspectionType.EXEMPT.equalsValue(r.inspectionType) ? "免检" :
                    r.rejected.signum() == 0 ? "合格" : "不合格");
        }
        if (r.purchaseId!=null && (k.delivery() || k.quality() || List.of(Receipt,Inbound,Return,Reject,Hold,Transit,Issue,Extra,Refund).contains(k))) {
            var line=orderLines(false,r.purchaseId,null,false);
            if (!line.isEmpty()) {
                if (inherited(k,r,"purchaseId")) putReference(out,"purchaseId",r.purchaseId,lineLabel(line.getFirst()));
                var resource=OrderKind.valueOf(orders.selectById(r.purchaseOrderId).getKind()).resource+"Line";
                if (see(resource,"unitName")) inheritedText(out,r,"unit",r.unit);
                if (see(resource,"spec")) inheritedText(out,r,"spec",r.spec);
                if (see(resource,"colorCode","color")) inheritedText(out,r,"color",r.color);
                inheritedText(out,r,"batch",r.batch);
            }
        }
        if (r.purchaseOrderId!=null && (inherited(k,r,"party") || view(k,"currency"))) {
            var order=orders.selectById(r.purchaseOrderId);
            if (order!=null && !orderLines(false,r.purchaseId,null,false).isEmpty()) {
                String res=OrderKind.valueOf(order.getKind()).resource;
                if (r.partyId!=null && see(res,"partyId") && allowed("partner:supplier:query") && see("partnerSupplier","name")
                        && !suppliers.suppliers(false,false,Set.of(r.partyId)).isEmpty()) inheritedText(out,r,"party",order.getPartyName());
                if (see(res,"currencyId") && allowed("basic:currency:query") && see("basicCurrency","name","code"))
                    text(out,k,"currency",order.getCurrencyName());
            }
        } else if (r.factoryId!=null && view(k,"party") && allowed("partner:factory:query") && see("partnerFactory","name","code")
                && view(Rate,"factoryId") && allowed(Rate.permission+"query")) {
            references("factoryId",null,r.factoryId,null).stream().findFirst().ifPresent(v->text(out,k,"party",v.label()));
        }
        if (k==Inbound && view(k,"quantity")) {
            text(out,k,"balance",dao.balance(r.id));
            text(out,k,"available",available(r));
        }
        if (k==Outsource || k==Accept || k==Settlement || k==Payment) {
            if (canPrice(r)) {
                text(out,k,"price",r.price);
                text(out,k,"amount",r.amount);
            }
        }
        if (detail && view(k,"status")) {
            // 提交状态不可见时，历史也不能暴露提交或撤回记录。
            boolean submissionVisible = !k.inspection() || view(k, "submitted");
            out.put("history", dao.history(r.id, false).stream()
                    .filter(event -> submissionVisible || !Set.of("submit", "unsubmit").contains(event.get("action")))
                    .map(x -> Map.of("time", x.get("time"), "action", x.get("action"))).toList());
            if (k==Inbound && view(k,"balance") && view(k,"quantity")) out.put("movements",dao.history(r.id,true));
        }
        return out;
    }

    /** 先复核检验客户数据范围，再读取已锁定的方案。查看历史不触发重新匹配。 */
    private void projectQualityPlan(SupplyKind kind, SupplyRecord row, Map<String,Object> output) {
        if (row.qualityCustomerId != null) {
            if (!view(kind, "qualityCustomerId") || !allowed("quality:plan:query")
                    || !fields.canView("qualityPlan", "customerId")) return;
            String name = qualityPlans.customerName(row.qualityCustomerId);
            if (blank(name)) return;
            putReference(output, "qualityCustomerId", row.qualityCustomerId, name);
        }
        if (row.qualityPlanId == null) return;
        var plan = qualityPlans.history(row.qualityPlanId);
        if (plan == null) return;
        // 方案服务已按来源字段裁剪，当前单据的只读字段仍须逐项校验。
        text(output, kind, "qualityPlanId", plan.getId());
        text(output, kind, "qualityPlanName", plan.getName());
        text(output, kind, "qualityRequirement", plan.getRequirement());
        text(output, kind, "qualityTolerance", plan.getTolerance());
        text(output, kind, "qualityDate", plan.getEffectiveDate());
    }

    /** 新检验或变更客户、送检日时重新选版。历史单即使尚无方案也不得因修改备注自动换版。 */
    void configureQualityPlan(SupplyKind kind, SupplyRecord row, SupplyRecord previous) {
        if (previous != null) {
            boolean sameCustomer = Objects.equals(previous.qualityCustomerId, row.qualityCustomerId);
            if (sameCustomer && Objects.equals(previous.bizDate, row.bizDate)) return;
            // 先核验原客户，不能通过清空或改写客户绕过已撤销的来源权限。
            if (previous.qualityCustomerId != null) {
                require(view(kind, "qualityCustomerId") && !blank(qualityPlans.customerName(previous.qualityCustomerId)));
            }
        }
        var plan = qualityPlans.match(kind == FabricQuality ? "FABRIC" : "ACCESSORY", row.qualityCustomerId, row.bizDate);
        row.qualityPlanId = plan == null ? null : plan.getId();
    }

    private Object property(SupplyRecord row,String key) {
        if ("demand".equals(key)) return demandKey(row);
        return org.springframework.beans.PropertyAccessorFactory.forBeanPropertyAccess(row).getPropertyValue(key);
    }
    private void patch(SupplyKind k,SupplyRecord r,Map<String,String> values,boolean create) {
        check(values!=null && k.inputs.containsAll(values.keySet()),"存在不允许提交的字段");
        var bean=org.springframework.beans.PropertyAccessorFactory.forBeanPropertyAccess(r);
        for (var entry:values.entrySet()) {
            String key=entry.getKey(), raw=entry.getValue();
            require(view(k,key));
            fields.requireEdit(k.resource+(create?"Create":""),key);
            if (k.inspection() && "qualityCustomerId".equals(key)) {
                // 包括显式清空。不能绕过客户方案和客户档案访问权直接传关联值。
                require(allowed("quality:plan:query") && fields.canView("qualityPlan", "customerId")
                        && qualityPlans.customerAllowed());
            }
            if (k.inspection() && ("rolls".equals(key) || "flaws".equals(key) || "tests".equals(key))) continue;
            String s=blank(raw)?null:raw.strip();
            try {
                if ("demand".equals(key)) {
                    check(s!=null && s.matches("[0-9]+/[0-9]+/[0-9]+"),"请从订单计划选择需求");
                    var parts=s.split("/");
                    r.orderId=Long.valueOf(parts[0]);
                    r.bomId=Long.valueOf(parts[1]);
                    r.styleLineId=Long.valueOf(parts[2]);
                } else if (s==null) bean.setPropertyValue(key,null);
                else if (key.endsWith("Id")) bean.setPropertyValue(key,Long.valueOf(s));
                else if (key.endsWith("Date")) bean.setPropertyValue(key,LocalDate.parse(s));
                else if (bean.getPropertyType(key)==BigDecimal.class) {
                    check(s.matches("[0-9]{1,14}([.][0-9]{1,10})?"),"数值最多 14 位整数、10 位小数");
                    bean.setPropertyValue(key,new BigDecimal(s));
                } else {
                    // 检验项目可逐行记录实测情况，缺陷说明长度与原数据库列一致。
                    int maximum = switch (key) {
                        // 与逐卷检验及缺陷关联卷号保持一致，避免已送货卷号无法转入检验。
                        case "rollNumber" -> 64;
                        case "remark" -> 1000;
                        case "inspectionItems" -> 2000;
                        case "defect" -> 500;
                        default -> 200;
                    };
                    // 在写入前拒绝超长文本，防止数据库截断。
                    check(s.length() <= maximum, "填写内容过长");
                    bean.setPropertyValue(key,s);
                }
            } catch (NumberFormatException | java.time.format.DateTimeParseException ex) {
                throw new BusinessException(UserErrorCode.PARAM_ERROR,"日期、数字或关联选择无效");
            }
        }
        for (var key:k.required) {
            require(view(k,key));
            check(property(r,key)!=null,"请完整填写必填项");
        }
    }

    /**
     * 转换来源时校验数量编辑权 -> 切换全检时仅允许有权清除旧抽检数 -> 校验检验方式和数量。
     * @param kind 新检验入口
     * @param row 合并后的记录
     * @param previous 编辑前的记录，新增时为空
     * @param values 客户端提交的授权字段
     */
    private void validateInspectionPatch(SupplyKind kind, SupplyRecord row, SupplyRecord previous, Map<String, String> values) {
        if (previous != null && InspectionType.EXEMPT.equalsValue(previous.inspectionType)) {
            // 取消历史免检与设置免检使用同一操作权，不能用普通修改绕开。
            require(canExempt(kind));
        }
        // 新建缺省时保留收货；不允许通过显式空值清掉来源类型或暗中切换来源。
        check(!values.containsKey("sourceType") || row.sourceType != null, "请选择检验来源类型");
        if (row.sourceType == null) row.sourceType = InspectionSource.RECEIPT.name();
        // 必须明确采用受支持的来源，不能让未知来源回落到收货。
        check(Arrays.stream(InspectionSource.values()).anyMatch(type -> type.equalsValue(row.sourceType)), "检验来源类型无效");
        // 从物料、采购或复检切回收货，即使主键恰好相同也必须重选来源。
        if (previous != null && (!Objects.equals(previous.sourceId, row.sourceId)
                || !Objects.equals(Objects.requireNonNullElse(previous.sourceType, InspectionSource.RECEIPT.name()), row.sourceType))) {
            // 同时校验原来源和新来源类型的查看权，防止跨类型修改隐藏的主键。
            require(values.containsKey("sourceId") && (InspectionSource.receipt(previous.sourceType)
                    && InspectionSource.receipt(row.sourceType) || view(kind, "sourceType")));
            // 变更收货批次同时重分配合格和不良额度，不能间接改写无权数量。
            fields.requireEdit(kind.resource, "quantity");
            // 不合格数会直接改变下游退货余额。
            fields.requireEdit(kind.resource, "rejected");
            if (previous.qualityCustomerId != null) {
                // 跨批次必须重选或显式清空客户，禁止把不可见的旧客户归到新来源。
                require(values.containsKey("qualityCustomerId"));
            }
            inspectionDetails.checkTransfer(row.id, values);
        }
        if (!InspectionType.SAMPLE.equalsValue(row.inspectionType) && row.sampleQuantity != null) {
            // 全检时不能提交另一份实抽量。
            check(previous != null && !values.containsKey("sampleQuantity")
                    && InspectionType.SAMPLE.equalsValue(previous.inspectionType), "全检无需填写抽检数");
            // 切换检验方式引起实际数据变更，仍须核验原抽检字段权限。
            fields.requireEdit(kind.resource, "sampleQuantity");
            // 不保留失效的抽检数量。
            row.sampleQuantity = null;
        }
        // 数量和不良原因在来源加锁前先快速失败。
        checkInspection(row);
        // 仅校验新增文件，历史图片失效不能阻断其他字段修改或移除。
        if (values.containsKey("defectImages")) verifyImages(row.defectImages, previous == null ? null : previous.defectImages);
    }

    /** 将有序文件主键解析为数值 -> 拒绝空片段、超长、重复及非法主键。 */
    static List<Long> imageIds(String value) {
        if (blank(value)) return List.of();
        // 单个主键仅取正整数，保持主键精度和上传顺序。
        var parts = value.split(",", -1);
        // 一张单最多九张图片，避免一次投递过多预览。
        check(parts.length <= 9, "缺陷图片最多九张");
        // 保留原顺序并拒绝重复主键。
        var ids = new ArrayList<Long>();
        for (String part : parts) {
            // 先检查范围以免 Java 长整型溢出被当作系统异常。
            check(part.matches("[1-9][0-9]{0,18}") && (part.length() < 19
                    || part.compareTo(Long.toString(Long.MAX_VALUE)) <= 0), "图片编号无效");
            // 文件编号必须为互异的真实文件管理键。
            var id = Long.valueOf(part);
            check(!ids.contains(id), "图片重复");
            ids.add(id);
        }
        return ids;
    }

    /** 核实公共文件目录 -> 仅允许可安全预览的图片扩展名。 */
    private static boolean imageFile(FileVO file) {
        // 与采购附件图片保持一致。
        return FileFolderTypeEnum.COMMON.equalsValue(file.getFolderType())
                && StringUtils.equalsAnyIgnoreCase(file.getFileType(), "jpg", "jpeg", "png", "webp");
    }

    /** 复制文件预览字段 -> 丢弃上传人员、存储路径和文件管理元数据。 */
    private static FileVO preview(FileVO file) {
        // 每个引用单独裁剪，不修改文件管理持有的对象。
        var result = new FileVO();
        // 文件身份、类型、原名和短期地址支撑预览及移除。
        result.setId(file.getId());
        result.setFileName(file.getFileName());
        result.setFileType(file.getFileType());
        result.setFileUrl(file.getFileUrl());
        return result;
    }

    /** 按引用差异筛选本次新增文件 -> 查文件管理 -> 校验真实图片类型和归属。 */
    private void verifyImages(String current, String previous) {
        // 历史文件允许保留和移除，新增文件逐个检查。
        var additions = new ArrayList<>(imageIds(current));
        additions.removeAll(imageIds(previous));
        if (additions.isEmpty()) return;
        // 不可通过直接提交文件主键绕过上传和管理权限。
        require(allowed("support:file:upload"));
        // 对应文件必须存在并属于本人，文件管理员可复用他人文件。
        var found = files.getFileListByIds(additions);
        check(found.size() == additions.size() && found.stream().allMatch(file -> imageFile(file)
                && (allowed("support:file:query") || Objects.equals(RequestUtil.getRequestUserId(), file.getCreateBy()))),
                "请选择有权使用的 JPG、PNG 或 WebP 图片");
    }

    /** 核对全检或抽检 -> 约束实抽量、可退数量和缺陷说明，任一不符拒绝整单。 */
    static void checkInspection(SupplyRecord row) {
        // 全检和抽检的批次覆盖量均须为正。
        check(row.quantity != null && row.quantity.signum() > 0, "检验数量必须大于零");
        // 实检量决定本单可登记的最大不合格量。
        BigDecimal inspected = row.quantity;
        if (InspectionType.SAMPLE.equalsValue(row.inspectionType)) {
            // 实抽量独立授权，不允许为零或超过批次量。
            check(row.sampleQuantity != null && row.sampleQuantity.signum() > 0
                    && row.sampleQuantity.compareTo(row.quantity) <= 0, "抽检数必须大于零且不能超过检验数量");
            // 抽检按实抽数量限制不良数。
            inspected = row.sampleQuantity;
        } else if (InspectionType.EXEMPT.equalsValue(row.inspectionType)) {
            // 只有收货可以免检，不得同时填写抽检数或标记不合格。
            check(InspectionSource.receipt(row.sourceType) && row.sampleQuantity == null
                    && row.rejected != null && row.rejected.signum() == 0, "仅收货可免检，免检不能填写抽检数或不合格数量");
        } else {
            // 不允许未知方式或全检附带抽检数。
            check(InspectionType.FULL.equalsValue(row.inspectionType) && row.sampleQuantity == null, "检验方式或抽检数无效");
        }
        // 收货占用按批次计算，不良品必须来自实际检验量。
        check(row.rejected != null && row.rejected.signum() >= 0 && row.rejected.compareTo(inspected) <= 0,
                "不合格数不能为负数或超过实检数");
        // 允许零不良，非零时需能追溯原因。
        check(row.rejected.signum() == 0 || !blank(row.defect), "请说明不合格原因");
    }

    /** 校验来源权限 -> 核对采购和档案实际类别 -> 复核检验员及检验量。 */
    private void verifyInspection(SupplyKind kind, SupplyRecord row) {
        // 按路径决定对应的采购类型。
        var expected = kind == AccessoryQuality ? OrderKind.ACCESSORY_PURCHASE : OrderKind.FABRIC_PURCHASE;
        // 只按真实引用的来源校验，物料直检不依赖收货和采购。
        if (InspectionSource.receipt(row.sourceType)) require(see(Receipt.resource, "number", "status", "quantity", "materialId"));
        if (!InspectionSource.MATERIAL.equalsValue(row.sourceType)) {
            // 锁定的采购头必须与检验入口类别匹配，不能在面、辅之间借权。
            var purchase = orders.selectById(row.purchaseOrderId);
            check(purchase != null && expected.name().equals(purchase.getKind()), "请选择对应类别的采购来源");
        }
        // 同时比较物料表实际分类，避免采购历史异常造成混用。
        check(Boolean.valueOf(expected.accessory()).equals(items.accessory(row.materialId)), "请选择对应类别的物料");
        if (InspectionType.EXEMPT.equalsValue(row.inspectionType)) {
            // 保存和审核均复核免检操作权，在同一事务内锁定分类标记。
            require(canExempt(kind));
            check(dao.exemptMaterials(List.of(row.materialId), true).contains(row.materialId), "物料分类未启用免检");
        }
        // 先核实员工字段权限，不能仅凭检验单授权写入其他人员。
        require(row.inspectorId != null && view(kind, "inspectorId")
                && allowed("system:user:query") && see("systemUser", "realName"));
        // 与员工删除共用同一目标锁，锁定后重新校验真实员工状态及范围。
        var inspector = users.lockTarget(row.inspectorId, resolver.resolve(DataScopeTypeEnum.USER));
        // 开放平台专用账号、停用、删除、缺少姓名和越界的用户都不能作为检验员。
        require(inspector != null && Boolean.FALSE.equals(inspector.getDisabledFlag()) && !blank(inspector.getRealName())
                && inspector.getUserUid() != null && !StringUtils.startsWithIgnoreCase(inspector.getUserUid(), "open:"));
        // 即使没有表单补丁，审核和工作簿也要复核实际保存的数值。
        checkInspection(row);
    }

    /**
     * 工作簿更新前复核操作 -> 锁定本人可写的草稿 -> 按原单校验来源、仓库和人员。
     * @param kind 支持工作簿修改的供应链单据类型
     * @param id 工作簿目标主键
     * @throws BusinessException 来源失效、状态不允许或超出范围时拒绝整批
     */
    public void verifyExtensionUpdate(SupplyKind kind, Long id) {
        // 动态字段不能绕过原单的修改及转单授权。
        require(kind.verifyExtensions()
                && allowed(kind.permission + "update") && allowed(kind.permission + "transfer")
                && view(kind, "status"));
        // 原主单和来源必须按写范围复查，禁止使用本人关联只读范围。
        var row = read(kind, id, true);
        // 仅允许草稿写入。
        if (kind == Schedule) check(!Boolean.TRUE.equals(row.scheduleLocked), "排产已锁定，请先解锁");
        if (kind.inspection()) check(!Boolean.TRUE.equals(row.submitted), "已提交的检验单请先撤回");
        check(DRAFT.equals(row.status), "只有草稿可以编辑");
        // 工作簿和表单编辑必须核对同一张自动退单背后的检验与原始入库。
        if (row.autoReturnOf != null) verifyReturnInspection(kind, row, false);
        if (kind == Receipt || kind == Inbound) requireDeliveryHistory(kind, row);
        if (row.warehouseId != null) require(includes(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE), row.warehouseId));
        // 与普通编辑共用来源和占用校验，但不直接更新主单。
        validate(kind, row, false, true);
    }

    /** 按有效下游列表排除本单 -> 汇总所有新旧检验单，避免同批跨入口超检。 */
    static BigDecimal inspected(List<SupplyRecord> children, Long current) {
        // 子记录也可能是内部批次，按明确允许的三种类型计入。
        return sum(children.stream().filter(row -> !Objects.equals(row.id, current)
                && Inbound.sources.contains(row.kind) && InspectionSource.receipt(row.sourceType) && ACTIVE.contains(row.status)));
    }

    /** 在同一事务内锁定单据和来源，复核版本、占用及字段权限。 */
    @Transactional(rollbackFor=Exception.class,isolation=Isolation.READ_COMMITTED)
    public String execute(SupplyKind k,String action,Command command) {
        // 仅服务端内部退单可指定原检验单，外部参数始终无法写入此关联。
        return execute(k, action, command, null);
    }

    /** 复核操作与来源 -> 锁定版本并写单 -> 同事务记录事件和下游自动动作。 */
    private String execute(SupplyKind k, String action, Command command, Long inspection) {
        return execute(k, action, command, inspection, false);
    }

    /** 自动创建专用入口，转单权与目标字段、仓库、单据权限均须通过。生成标识不得由外部指定。 */
    String createFromDelivery(SupplyKind source, SupplyKind target, Command input) {
        require(canAutomateDelivery(source, target)
                && see(target.resource, "sourceId", "quantity", "warehouseId", "materialId", "batch", "purchaseId"));
        return execute(target, "add", input, null, true);
    }

    /** 各送货、质检入口分别授权。普通转单或其他品类的自动执行权不能替代当前权限。 */
    static boolean canAutomateDelivery(SupplyKind source, SupplyKind target) {
        return allowed(source.permission + "transfer")
                && (source.delivery() && target == Receipt && allowed(source.permission + "autoReceipt")
                || source.quality() && target == Inbound && allowed(source.permission + "autoInbound"));
    }

    /** 只有来自自动转单的新增事件由服务端标识，后续状态流转仍复用原事件和记账。 */
    private String execute(SupplyKind k, String action, Command command, Long inspection, boolean generated) {
        require(allowed(k.permission+"query") && allowed(k.permission+action) && view(k,"status"));
        boolean add="add".equals(action), update="update".equals(action);
        var r=add ? new SupplyRecord() : read(k,command.id(),true);
        if (add) {
            check(command.id()==null,"新增不能指定主键");
            r.id=IdWorker.getId();
            r.kind=k.name();
            r.autoReturnOf = inspection;
            r.departmentId=RequestUtil.getRequestUser().getDepartmentId();
            check(r.departmentId!=null,"请先设置建档部门");
            if (k.scope!=null) {
                var scope=resolver.resolve(k.scope);
                require(!"NONE".equals(scope.kind().name()) &&
                    (!"DEPARTMENTS".equals(scope.kind().name())||scope.departmentIds().contains(r.departmentId)));
            }
            r.status=DRAFT;
            r.version=0;
            r.deleted=false;
            r.number=numbers.generateOrderNo(BizOrderTypeEnum.valueOf("SUPPLY_"+k.name().toUpperCase(Locale.ROOT)));
        } else check(Objects.equals(command.version(),r.version),"版本已变化，请刷新");
        // 已生成退货即使在另一入口办理，也不能绕过原检验单范围和自动执行权。
        if (!add && r.autoReturnOf != null) verifyReturnInspection(k, r, "void".equals(action) || "reverse".equals(action));
        // 自动草稿允许补录备注和扩展字段，数量、来源、日期须与原检验一致。
        if (update && r.autoReturnOf != null && command.values() != null) {
            check(command.values().keySet().stream().allMatch(key -> "remark".equals(key)
                    || "sourceId".equals(key) && txt(r.sourceId).equals(command.values().get(key))
                    || "bizDate".equals(key) && txt(r.bizDate).equals(command.values().get(key))
                    || "quantity".equals(key) && plain(r.quantity).equals(command.values().get(key))),
                    "自动退货的日期、来源和数量不能修改");
        }
        // 仅检验单支持独立提交和撤回，已提交单据在关闭开关后仍需先撤回再编辑。
        boolean submission = k.inspection() && ("submit".equals(action) || "unsubmit".equals(action));
        if (k.inspection() && !add) {
            boolean required = (submission || "approve".equals(action)) && automation.get(InspectionPolicies.SUBMIT);
            if (submission || required) {
                require(view(k, "submitted"));
            }
            checkSubmission(r, action, required);
        }
        // 排产锁不影响审核和已审冲销。锁定草稿不能通过通用编辑、作废绕开。
        boolean toggle = k == Schedule && ("lock".equals(action) || "unlock".equals(action));
        if (k == Schedule && (update || "void".equals(action))) {
            check(!Boolean.TRUE.equals(r.scheduleLocked), "排产已锁定，请先解锁");
        }
        // 作废、冲销和换仓都须能操作原仓，防止将只读仓的单据转到本人仓库。
        if (!add && r.warehouseId!=null) require(includes(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE),r.warehouseId));
        // 直接审核、过账、编辑和释放自动目标时，原送货与收货来源必须仍在操作者范围内。
        boolean generatedByDelivery = !add && (k == Receipt || k == Inbound) && requireDeliveryHistory(k, r);
        var old=r.status;
        if (add || update) {
            check(DRAFT.equals(old),"只有草稿可以编辑");
            if (k.requiresTransfer()) require(allowed(k.permission+"transfer"));
            var values=command.values();
            if (update && values==null && command.extensions()!=null && !command.extensions().isEmpty()) {
                values=Map.of();
            }
            // 旧值参与必填和规则差异校验，不能直接引用即将被补丁修改的实体。
            SupplyRecord previous = null;
            if ((k.inspection() || k.delivery() || k == Receipt || k == Inbound || k.mpsExecution()
                    || k == Issue || k == Extra || k == Refund) && update) {
                // 仅保留本次修改前的受控字段用于规则校验。
                previous = new SupplyRecord();
                // 实体只有不可变的标量值，无额外深拷贝需求。
                BeanUtils.copyProperties(r, previous);
            }
            // 只合并当前操作获授权的字段。
            patch(k,r,values,add);
            // 自动单的原始关联必须可追溯，不允许通过改挂来源绕开后续的反向授权。
            if (generatedByDelivery) check(Objects.equals(previous.sourceId, r.sourceId)
                    && Objects.equals(previous.purchaseId, r.purchaseId), "自动生成的单据不能更换来源，请先作废后重新转单");
            if (previous != null && k.mpsExecution() && (!Objects.equals(previous.mpsLineId, r.mpsLineId)
                    || !Objects.equals(previous.sourceId, r.sourceId) || !Objects.equals(previous.productionId, r.productionId))) {
                // 修改归属不能将既有数量挪到另一个无权操作的生产行。
                if (previous.mpsLineId != null || r.mpsLineId != null || k == Progress || k == Accept) {
                    fields.requireEdit(k.resource, "quantity");
                    requireExecutionHistory(k, previous);
                }
            }
            if (previous != null && (k == Issue || k == Extra || k == Refund)) {
                requireMaterialChange(k, previous, r);
            }
            if (k == Schedule && changedSchedule(previous, r)) {
                workdays.validateProductionDate(r.bizDate);
            }
            // 单张、拆排和顺延复用同一套公司必填与值规则。
            if (k == Schedule) pageFields.validateRequired(k.resource, r, previous);
            if (k.delivery() || k == Receipt) {
                if (previous != null && (!Objects.equals(previous.purchaseId,r.purchaseId)
                        || !Objects.equals(previous.sourceId,r.sourceId))) {
                    // 禁止将无权修改的原数量或批次带到其他采购/送货来源。
                    fields.requireEdit(k.resource, "quantity");
                    fields.requireEdit(k.resource, "batch");
                    if (previous.sourceId != null) {
                        require(view(k, "sourceId"));
                        origin(previous.sourceId, List.of(FabricDelivery.name(), AccessoryDelivery.name()), true);
                    }
                    check(!orderLines(false, previous.purchaseId, null, false).isEmpty(), "原采购明细不可用");
                }
                pageFields.validateRequired(k.resource, r, previous);
            }
            // 自动入库与人工保存统一执行公司必填和值规则，不能因跳过前端而绕开。
            if (k == Inbound) pageFields.validateRequired(k.resource, r, previous);
            if (k.inspection()) {
                // 切换收货批次或检验方式时，禁止把原物料的无权数值挪给其他批次。
                validateInspectionPatch(k, r, previous, values);
                configureQualityPlan(k, r, previous);
                inspectionDetails.configure(k, r, previous);
                // 公司设计的附加约束与主单保存共享事务。
                pageFields.validateRequired(k.resource, r, previous);
            }
        } else {
            check(command.extensions()==null && (command.values()==null || command.values().isEmpty()),"流程操作不能修改表单");
            if (toggle) {
                // 独立动作从不接收其他字段，状态与版本条件和供给事件仍由公共写入路径处理。
                require(view(k, "scheduleLocked") && view(k, "productionId"));
                check(DRAFT.equals(old), "只有排产草稿可以锁定或解锁");
                check(Boolean.TRUE.equals(r.scheduleLocked) != "lock".equals(action), "锁排状态已变化，请刷新");
                r.scheduleLocked = "lock".equals(action);
            } else if (submission) {
                r.submitted = "submit".equals(action);
                if (!r.submitted) r.scoreResult = null;
            } else r.status=next(k,old,action);
        }
        boolean release="void".equals(action)||"reverse".equals(action);
        if (release) {
            // 释放不要求来源仍可接单，但原生产制单和上游仍必须在操作员范围内。
            if (k.mpsExecution()) lockExecutionRelease(k, r);
            // 旧付款冲销会改变对账时的结算余额，须先撤销有效对账。
            if (k == Settlement || k == Payment) statements.guardSupply(r, false);
            if (r.mpsId != null) requireMaterialHistory(k, r);
            // 科目被有效档案引用时只可停用，避免作废导致历史关联失效。
            if (k == Subject) check(!dao.usedSubject(r.id), "科目已有档案引用，不能作废");
            // 原单尚处于有效状态时先释放自动退单。后续任一保护失败即回滚整个冲销。
            if (k.inspection() && "reverse".equals(action)) inspectionReturn(k, r, true);
            if ("reverse".equals(action) && (k.delivery() || k.quality())) {
                reverseGeneratedDelivery(k, r);
            }
            check(!dao.usedRecord(r.id),"存在有效下游，请先撤销下游单据");
            if (k==Inbound) {
                // 未过账外协领料没有实存流水，但已经占用此批次。
                check(!dao.cooperationUsed(r.id),"存在有效外协领料，请先撤销领料单");
                // 零差盘点和调增也依赖该批次，不能只用余额判断是否有下游。
                check(!dao.stockUsed(r.id),"入库批次已有库存单据或领料配库，请先解除占用");
                check(dao.balance(r.id).compareTo(POSTED.equals(old)?r.quantity:ZERO)==0,"入库批次已发生出库");
            }
            if (r.lotId!=null) dao.lock(r.lotId);
            if (k==Refund && POSTED.equals(old)) check(available(dao.selectById(r.lotId)).compareTo(r.quantity)>=0,"冲销退料将导致库存不足");
        } else if (toggle && !r.scheduleLocked) {
            // 解锁不改变数量、日期或来源。工厂停用后仍可解锁再作废，不能把历史关联当作新选工厂。
            require(see(Schedule.resource, "factoryId", "lineId") && allowed("partner:factory:query")
                    && see("partnerFactory", "code", "name") && allowed("partner:factory:lineQuery")
                    && see("partnerFactoryLine", "groupName"));
            // 锁后复核生产行、款号及原订单归属，禁止仅凭排产操作权越过来源范围。
            require(r.productionId != null && orderLines(true, r.productionId, null, true).stream()
                    .anyMatch(line -> Objects.equals(line.getOrderId(), r.orderId)));
            if (r.mpsLineId != null) {
                // 已选择制单的草稿继续检查原行授权、归属及可见范围。
                require(view(Schedule, "mpsLineId"));
                mps.executionLine(r.mpsLineId, r.productionId, true);
            }
            // 沿用生产单 -> 制单 -> 产线的加锁顺序，核对持久化的产线与工厂关系。
            require(dao.lockLine(r.lineId, r.factoryId) != null);
        } else if (!"disable".equals(action)) {
            validate(k,r,add,update);
            // 领补料按本次用料订单，不把所领批次的历史采购单当作领料订单。
            if ((k == Issue || k == Extra) && ("approve".equals(action) || "post".equals(action))) {
                warehouseMaterialPolicies.guardTransfer(r.warehouseId, r.orderId);
            }
            // 检验主键和版本已锁定，先保存受控明细，同事务内从本次卷疵数据判定，主单失败一并回滚。
            if (k.inspection() && (add || update)) {
                inspectionDetails.save(k, r, command.values() == null ? Map.of() : command.values(), add, () -> inspectionRoll(r));
            }
            // 草稿即时判定，提交时锁定。无提交流程的草稿在审核时再次复核。
            if (k == FabricQuality && (add || update || "submit".equals(action)
                    || "approve".equals(action) && !Boolean.TRUE.equals(r.submitted))) {
                r.scoreResult = !InspectionType.EXEMPT.equalsValue(r.inspectionType) && automation.get(InspectionPolicies.SCORE)
                        ? inspectionScore(r) : null;
            }
        }
        RequestUtil.verifyCurrentSession();
        if (add) check(dao.insert(r)==1,"未能保存");
        else {
            var condition=Wrappers.lambdaUpdate(SupplyRecord.class).eq(SupplyRecord::getId,r.id)
                    .eq(SupplyRecord::getKind,r.kind).eq(SupplyRecord::getStatus,old);
            if (toggle) condition.eq(SupplyRecord::getScheduleLocked, !r.scheduleLocked);
            // 更新时再次限定原记录的仓库，未关联仓库的单据继续按本人或部门授权处理。
            var scope=resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE);
            if (scope.kind()!=ResolvedDataScope.Kind.ALL) {
                // 用户可操作的仓库覆盖原仓与新仓，先前已校验实际更新目标。
                condition.and(q -> q.isNull(SupplyRecord::getWarehouseId)
                        .or(!scope.warehouseIds().isEmpty()).in(!scope.warehouseIds().isEmpty(),SupplyRecord::getWarehouseId,scope.warehouseIds()));
            }
            if (k==Bom || k==Substitute) condition.in(SupplyRecord::getStyleId,styles(null,null).stream().map(ProductItemEntity::getId).toList());
            // 旧时间来自锁定的主单，清空后交给统一审计填充器写入本次更新时间。
            r.setUpdateTime(null);
            check(dao.update(r,k.scope==null?condition:scopes.update(condition,k.scope,SupplyRecord::getDepartmentId,
                    SupplyRecord::getCreateBy))==1,"记录已变化或无操作权限");
        }
        BigDecimal delta=ZERO;
        if (r.lotId!=null && ("post".equals(action)||("reverse".equals(action)&&POSTED.equals(old)))) {
            delta=(k==Inbound || k==Refund)?r.quantity:r.quantity.negate();
            if (release) delta=delta.negate();
        }
        // 非零实存变动才占用物料期间；草稿预占、收货检验等零流水不结转。
        if (delta.signum() != 0) {
            stockPeriods.requireMaterialOpen(r.warehouseId, null, r.bizDate);
        }
        if (delta.signum()<0) {
            check(dao.balance(r.lotId).add(delta).signum()>=0,"过账后库存不足");
        }
        String event = generated ? (k == Hold || k == Transit ? "planAutoAdd" : "deliveryAutoAdd") : action;
        check(dao.event(IdWorker.getId(),r,event,delta,RequestUtil.getRequestUserId(),DateUtil.now())==1,"记账失败");
        // 由已生效的检验单触发下游，任何异常交外层事务回滚。
        if (k.inspection() && "approve".equals(action)) inspectionReturn(k, r, false);
        // 新增和草稿编辑沿用同一事务、版本与仓库范围，流程操作不得夹带动态字段。
        if (add || update && command.extensions()!=null) {
            pageFields.save(k.resource,r.id,command.extensions(),add);
        }
        // 仅在原单从草稿一次性转为已审后执行，目标使用同一事务、操作员和版本校验。
        if ("approve".equals(action) && (k.delivery() || k.quality())) {
            deliveryAutomation.afterApproval(k, r, this);
        }
        return txt(r.id);
    }

    /** 读取锁内已提交标记 -> 校验草稿状态与公司开关 -> 审核前拦截未提交单据。 */
    static void checkSubmission(SupplyRecord row, String action, boolean required) {
        boolean submitted = Boolean.TRUE.equals(row.submitted);
        switch (action) {
            case "submit" -> check(required && !submitted && DRAFT.equals(row.status), "当前检验单不能提交");
            case "unsubmit" -> check(submitted && DRAFT.equals(row.status), "仅已提交的检验草稿可撤回");
            case "approve" -> check(!required || submitted, "请先提交检验单");
            case "update", "void" -> check(!submitted, "已提交的检验单请先撤回");
            default -> { /* 其他状态由公共状态机校验。 */ }
        }
    }

    /** 锁物料与分类 -> 选最近正合格线或公司公式 -> 按实检数、逐卷记录和疵点生成只读判定。 */
    private String inspectionScore(SupplyRecord row) {
        // 只读取本次计算必要的字段，禁止无权人员通过计算结果探测其他部门的物料数据。
        require(see(FabricQuality.resource, "scoreResult", "inspectionType", "quantity", "rolls", "rollNo",
                "rollQuantity", "flaws", "flawRollNo", "flawPoints") && inherited(FabricQuality, row, "materialId")
                && allowed("material:category:query") && see("materialCategory", "qualifiedLine", "disabledFlag")
                && see("materialItem", "categoryId"));
        // 先按实际部门锁定面料，再逐级核对可用分类。
        require(items.lockVersion(row.materialId, resolver.resolve(MaterialArchive.of(false).scope)) != null);
        var visible = items(row.materialId, null);
        require(visible.size() == 1 && Boolean.FALSE.equals(visible.getFirst().getAccessoryFlag()));
        var item = visible.getFirst();
        Long category = item.getCategoryId();
        var visited = new HashSet<Long>();
        Integer weave = null;
        BigDecimal limit = null;
        while (category != null && category > 0) {
            // 历史异常分类关系不允许无限追溯或静默放宽标准。
            check(visited.add(category) && materialCategories.lockVersion(category) != null, "请检查物料分类路径");
            var current = materialCategories.selectById(category);
            check(current != null && !Boolean.TRUE.equals(current.getDisabledFlag()), "请检查物料分类状态");
            if (visited.size() == 1) weave = current.getWeaveType();
            if (current.getQualifiedLine() != null && current.getQualifiedLine() > 0) {
                limit = BigDecimal.valueOf(current.getQualifiedLine());
                break;
            }
            category = current.getParentId();
        }
        // 分类阈值只比较总分。其余根据织法或本单的实检单位选取上限。
        boolean byCategory = limit != null;
        String mode = byCategory ? "0" : automation.get(InspectionPolicies.MODE);
        if ("2".equals(mode)) {
            require(see("materialCategory", "weaveType"));
            check(weave != null && (weave == 1 || weave == 2), "平均扣分需要在物料分类维护针织或梭织");
            limit = automation.get(weave == 1 ? InspectionPolicies.KNIT : InspectionPolicies.WOVEN);
        } else if (!byCategory) {
            // 无采购行的档案检验按物料采购单位判定，禁止猜测未知单位。
            String unit = row.unit;
            if (InspectionSource.MATERIAL.equalsValue(row.sourceType)) {
                require(see("materialItem", "purchaseUnitId"));
                unit = dictionaries.lockActiveLabel("product_unit", item.getPurchaseUnitId());
            } else {
                require(inherited(FabricQuality, row, "unit") && see(OrderKind.FABRIC_PURCHASE.resource + "Line", "unitName"));
            }
            boolean meter = "米".equals(unit) || "M".equalsIgnoreCase(unit);
            check(meter || "码".equals(unit) || "YARD".equalsIgnoreCase(unit), "扣分判定只支持米或码，请检查单位或分类合格线");
            limit = automation.get(meter ? InspectionPolicies.METER : InspectionPolicies.YARD);
        }
        // 抽检使用实抽数。幅宽按物料档案厘米值代入公式，非公式不读取。
        boolean sample = InspectionType.SAMPLE.equalsValue(row.inspectionType);
        boolean formula = "1".equals(mode) || "3".equals(mode);
        if (sample) require(view(FabricQuality, "sampleQuantity"));
        if (formula) require(see("materialItem", "fabricWidth"));
        return InspectionPolicies.result(inspectionDetails.find(row.id), sample ? row.sampleQuantity : row.quantity,
                formula ? item.getFabricWidth() : null, mode, limit, byCategory);
    }

    /** 检查原检验独立执行权 -> 检验转单与继承字段 -> 目标退货、仓库与转单授权。 */
    private void requireReturnAccess(SupplyKind kind, SupplyRecord row, SupplyKind target) {
        // 面料、辅料权限分离，既有转单权不能隐式授予自动退货权。
        require(kind.inspection() && allowed(kind.permission + "autoReturn") && allowed(kind.permission + "transfer")
                && see(kind.resource, "rejected", "sourceId", "sourceType", "bizDate")
                && inherited(kind, row, "warehouseId") && allowed(target.permission + "query")
                && allowed(target.permission + "transfer") && see(target.resource, "sourceId", "quantity", "status", "warehouseId"));
        if (target == Return) require(see(Inbound.resource, "warehouseId", "quantity"));
    }

    /** 根据服务端自动关联复核检验授权 -> 锁检验及原始来源 -> 核验金额以外的来源和实物关系。 */
    private void verifyReturnInspection(SupplyKind target, SupplyRecord returned, boolean release) {
        // 首次读取仅辨识服务端记录的面辅料类别。后续按真实类型校验部门、创建人、来源和仓库。
        var reference = dao.selectById(returned.autoReturnOf);
        require(reference != null && (FabricQuality.name().equals(reference.kind) || AccessoryQuality.name().equals(reference.kind)));
        var kind = valueOf(reference.kind);
        require(allowed(kind.permission + "query") && see(kind.resource, "number", "status"));
        var quality = read(kind, returned.autoReturnOf, true);
        requireReturnAccess(kind, quality, target);
        // 采购退货直接来源为入库而非检验，原入库及复检两者不可任意替换。
        boolean receipt = InspectionSource.receipt(quality.sourceType);
        require(receipt ? target == Reject && quality.id.equals(returned.sourceId)
                : target == Return && InspectionSource.INBOUND.equalsValue(quality.sourceType)
                        && Objects.equals(quality.sourceId, returned.sourceId));
        var parentKind = receipt ? Receipt : Inbound;
        require(allowed(parentKind.permission + "query") && see(parentKind.resource, "number", "status", "warehouseId"));
        var parent = read(parentKind, quality.sourceId, true);
        // 撤销只核对历史归属，不要求历史来源仍能新增。正向必须继续满足已审核、已过账条件。
        require(release || live(quality) && live(parent));
        require(quality.warehouseId != null && quality.warehouseId.equals(returned.warehouseId)
                && quality.warehouseId.equals(parent.warehouseId) && Objects.equals(quality.materialId, returned.materialId)
                && Objects.equals(quality.materialId, parent.materialId) && Objects.equals(quality.bizDate, returned.bizDate)
                && quality.rejected != null && quality.rejected.compareTo(returned.quantity) == 0);
    }

    /** 识别来源 -> 锁内查重 -> 正向按不合格量生成并可选审核、过账，反向只释放本检验自动生成的有效退单。 */
    private void inspectionReturn(SupplyKind kind, SupplyRecord row, boolean reverse) {
        // 前检、档案检验没有可退库存。收货不良退货不走实存，入库复检须引用原入库。
        if (num(row.rejected).signum() <= 0 || !reverse && !automation.get(InspectionPolicies.RETURN)) return;
        boolean receipt = InspectionSource.receipt(row.sourceType);
        if (!receipt && !InspectionSource.INBOUND.equalsValue(row.sourceType)) return;
        SupplyKind target = receipt ? Reject : Return;
        Long source = receipt ? row.id : row.sourceId;
        // 检验主单已锁，按既有来源索引查重。冲销时不依赖当前公司开关，排除所有手工退单。
        var generated = dao.selectList(Wrappers.lambdaQuery(SupplyRecord.class)
                .eq(SupplyRecord::getSourceId, source).eq(SupplyRecord::getKind, target.name())
                .eq(SupplyRecord::getAutoReturnOf, row.id).in(SupplyRecord::getStatus, ACTIVE));
        if (reverse && generated.isEmpty()) return;
        requireReturnAccess(kind, row, target);
        if (reverse) {
            // 即使在权限收回后也不得越权撤销目标，使用最新锁定版本及当前状态决定动作。
            check(generated.size() == 1, "自动退货记录异常，请核对下游");
            var current = read(target, generated.getFirst().id, true);
            check(row.id.equals(current.autoReturnOf) && source.equals(current.sourceId)
                    && Objects.equals(current.warehouseId, row.warehouseId) && row.rejected.compareTo(current.quantity) == 0,
                    "自动退货与原检验不一致，请核对下游");
            // 流程入口还会重读原检验与收货或入库的历史权限和关联。
            transitionReturn(target, current, DRAFT.equals(current.status) ? "void" : "reverse");
            return;
        }
        // 仅在公共创建路径增加可信检验关联，目标字段、仓库、库存期间和动态字段仍由目标业务校验。
        check(generated.isEmpty(), "检验单已生成退货，请勿重复操作");
        RequestUtil.requireOpenRoute("POST /openapi/supply/" + target.name());
        var values = Map.of("bizDate", row.bizDate.toString(), "sourceId", source.toString(), "quantity", plain(row.rejected));
        Long id = Long.valueOf(execute(target, "add", new Command(null, null, values, null), row.id));
        if (automation.get(InspectionPolicies.APPROVE)) {
            // 审核和过账均需独立授权，任一步异常回滚整条链路。
            transitionReturn(target, read(target, id, true), "approve");
            if (target.posting && automation.get(InspectionPolicies.POST)) {
                transitionReturn(target, read(target, id, true), "post");
            }
        }
    }

    /** 复核开放应用目标目录授权 -> 按最新版本执行退货标准动作。 */
    private void transitionReturn(SupplyKind kind, SupplyRecord row, String action) {
        RequestUtil.requireOpenRoute("POST /openapi/supply/" + kind.name() + "/transitions/" + action);
        execute(kind, action, new Command(row.id, row.version, null, null));
    }

    static String next(SupplyKind k,String old,String action) {
        String next=switch(action) {
            case "approve" -> DRAFT.equals(old)?APPROVED:null;
            case "post" -> k.posting && APPROVED.equals(old)?POSTED:null;
            case "reverse" -> !k.archive() && (APPROVED.equals(old)||POSTED.equals(old))?"REVERSED":null;
            case "void" -> DRAFT.equals(old)?"VOID":null;
            case "disable" -> k.archive() && APPROVED.equals(old)?"DISABLED":null;
            case "enable" -> k.archive() && "DISABLED".equals(old)?APPROVED:null;
            default -> null;
        };
        check(next!=null,"当前状态不允许此操作");
        return next;
    }
    private static BigDecimal sum(Stream<SupplyRecord> stream) {
        return stream.map(r->num(r.quantity)).reduce(ZERO,BigDecimal::add);
    }
    private Stream<SupplyRecord> others(SupplyRecord r,SupplyKind kind) {
        return dao.children(r.sourceId).stream().filter(v->!v.id.equals(r.id)&&kind.name().equals(v.kind));
    }
    private List<SupplyRecord> matching(SupplyRecord r) {
        var query=Wrappers.lambdaQuery(SupplyRecord.class).eq(SupplyRecord::getKind,r.kind)
            .ne(r.id != null, SupplyRecord::getId,r.id).in(SupplyRecord::getStatus,ACTIVE);
        switch(valueOf(r.kind)) {
            case Subject -> query.eq(SupplyRecord::getName,r.name);
            case Bom -> query.eq(SupplyRecord::getStyleId,r.styleId).eq(SupplyRecord::getName,r.name);
            case Schedule,Outsource -> query.eq(SupplyRecord::getProductionId,r.productionId)
                    .eq(r.processId!=null,SupplyRecord::getProcessId,r.processId);
            case Issue -> query.eq(SupplyRecord::getBomId,r.bomId).eq(SupplyRecord::getStyleLineId,r.styleLineId);
            case Substitute -> query.eq(SupplyRecord::getSourceId,r.sourceId).eq(SupplyRecord::getOriginalId,r.originalId)
                    .eq(SupplyRecord::getMaterialId,r.materialId);
            default -> throw new IllegalArgumentException(r.kind);
        }
        return dao.selectList(query);
    }
    /** 锁定自动单原始链路。历史单只核对权限和归属，非释放动作另外执行正常业务校验。 */
    boolean requireDeliveryHistory(SupplyKind target, SupplyRecord row) {
        if (row.sourceId == null || !dao.generatedDeliveryTargets(row.sourceId, target.name()).contains(row.id)) return false;
        require(see(target.resource, "sourceId", "purchaseId", "materialId", "warehouseId")
                && row.purchaseOrderId != null && row.purchaseId != null && row.warehouseId != null);
        var receipt = row;
        if (target == Inbound) {
            var quality = deliveryHistory(row.sourceId, Inbound.sources, row);
            var kind = valueOf(quality.kind);
            require(view(kind, "sourceId") && InspectionSource.receipt(quality.sourceType)
                    && (!kind.inspection() || view(kind, "sourceType")));
            receipt = deliveryHistory(quality.sourceId, List.of(Receipt.name()), row);
            require(view(Receipt, "sourceId"));
        }
        // read 复用送货来源可见性联查，核对采购行、订单范围、物料及送货本身的部门和创建人。
        require(dao.lockOrder(row.purchaseOrderId) != null);
        var delivery = deliveryHistory(receipt.sourceId, List.of(FabricDelivery.name(), AccessoryDelivery.name()), row);
        require(canUseDeliverySource(valueOf(delivery.kind), fields) && Objects.equals(delivery.partyId, row.partyId));
        return true;
    }

    /** 逐级按实际来源类型和记录范围查询，避免把无权或同号异类来源带入释放链。 */
    private SupplyRecord deliveryHistory(Long id, List<String> expected, SupplyRecord row) {
        require(id != null);
        var candidate = dao.selectById(id);
        require(candidate != null && expected.contains(candidate.kind));
        var kind = valueOf(candidate.kind);
        require(allowed(kind.permission + "query") && see(kind.resource, "number", "status", "purchaseId", "materialId"));
        var source = read(kind, id, true);
        require(Objects.equals(source.purchaseId, row.purchaseId) && Objects.equals(source.purchaseOrderId, row.purchaseOrderId)
                && Objects.equals(source.materialId, row.materialId)
                && (kind.delivery() || view(kind, "warehouseId") && Objects.equals(source.warehouseId, row.warehouseId)));
        return source;
    }

    /** 原单冲销仅可联动系统生成且未被人工改写的收货或入库。人工下游仍由 usedRecord 拦截。 */
    private void reverseGeneratedDelivery(SupplyKind source, SupplyRecord origin) {
        var target = source.delivery() ? Receipt : Inbound;
        if (!automation.get(source.delivery() ? DeliveryPolicies.RECEIPT : DeliveryPolicies.INBOUND)) return;
        if (source.quality() && !InspectionSource.receipt(origin.sourceType)) return;
        var ids = dao.generatedDeliveryTargets(origin.id, target.name());
        if (ids.isEmpty()) return;
        check(ids.size() == 1, "存在多个自动转单，请先复核下游");
        require(canAutomateDelivery(source, target) && allowed(target.permission + "query")
                && allowed(target.permission + "transfer") && see(source.resource, "quantity", "purchaseId")
                && see(target.resource, "sourceId", "quantity", "warehouseId", "purchaseId", "status"));
        var child = read(target, ids.getFirst(), true);
        // 草稿编辑会改变版本。锁后再次核对单据身份，不能误冲销人工改过或重新挂接的单据。
        check(DeliveryAutomationService.unchanged(origin, child, target), "下游已修改，请先处理下游");
        // 目标执行释放动作时统一复核完整历史链路，不按新单规则要求档案仍启用。
        if (source.quality()) require(view(source, "rejected") && view(source, "sourceId"));
        else require(view(source, "batch") && view(target, "batch"));
        String action = DRAFT.equals(child.status) ? "void" : "reverse";
        RequestUtil.requireOpenRoute("POST /openapi/supply/" + target.name() + "/transitions/" + action);
        execute(target, action, new Command(child.id, child.version, null, null));
    }

    /** 加锁复核收货、送货、采购和供应商身份。直收没有送货转入，不触发联动。 */
    boolean verifyDeliveredReceipt(SupplyRecord quality) {
        var receipt = origin(quality.sourceId, List.of(Receipt.name()), true);
        require(allowed(Receipt.permission + "query") && view(Receipt, "sourceId"));
        if (receipt.sourceId == null) return false;
        require(see(Receipt.resource, "purchaseId", "materialId", "warehouseId", "batch"));
        var delivery = origin(receipt.sourceId, List.of(FabricDelivery.name(), AccessoryDelivery.name()), true);
        var kind = valueOf(delivery.kind);
        require(allowed(kind.permission + "query") && see(kind.resource, "quantity", "materialId", "purchaseId", "batch")
                && canUseDeliverySource(kind, fields));
        var purchase = new SupplyRecord();
        purchase.purchaseId = receipt.purchaseId;
        order(purchase, false);
        require(purchase.partyId != null && !suppliers.suppliers(false, true, Set.of(purchase.partyId)).isEmpty());
        check(Objects.equals(purchase.partyId, delivery.partyId) && Objects.equals(purchase.materialId, receipt.materialId)
                && Objects.equals(delivery.purchaseId, receipt.purchaseId) && Objects.equals(delivery.materialId, receipt.materialId)
                && Objects.equals(delivery.batch, receipt.batch) && Objects.equals(receipt.warehouseId, quality.warehouseId)
                && Objects.equals(receipt.purchaseId, quality.purchaseId), "送货及收货来源已变化，请复核");
        return true;
    }

    /** 只在已打开超数规则时复核额外的供应商和采购字段，不对在途抵扣增加额度。 */
    private BigDecimal deliveryLimit(SupplyRecord row, OrderLineEntity line) {
        if (!deliveryAutomation.overageEnabled()) return line.getQuantity();
        var type = OrderKind.valueOf(orders.selectById(row.purchaseOrderId).getKind());
        var kind = type == OrderKind.ACCESSORY_PURCHASE ? AccessoryDelivery : FabricDelivery;
        require(canUseDeliverySource(kind, fields) && row.partyId != null
                && !suppliers.suppliers(false, true, Set.of(row.partyId)).isEmpty());
        return deliveryAutomation.limit(line, type.resource + "Line");
    }

    /** 锁定采购单 -> 按当前配置复核累计入库。关闭超数后仍以采购原量为限，不回刷历史成本。 */
    private void checkInboundLimit(SupplyRecord inbound) {
        check(inbound.purchaseId != null, "采购入库缺少来源采购行");
        var purchase = new SupplyRecord();
        purchase.purchaseId = inbound.purchaseId;
        var line = order(purchase, false);
        check(Objects.equals(purchase.materialId, inbound.materialId) && Objects.equals(purchase.partyId, inbound.partyId),
                "采购来源与入库不一致");
        // 仅累计有效采购入库。退货不另占入库量，作废与冲销沿原释放路径，不受新上限阻断。
        var used = sum(dao.reservations(inbound.purchaseId).stream()
                .filter(row -> Inbound.name().equals(row.kind) && !row.id.equals(inbound.id)));
        check(used.add(inbound.quantity).compareTo(deliveryLimit(purchase, line)) <= 0, "入库超过采购允许数量");
    }

    /** 在途尚未收货，必须按锁内采购单的指定仓库授权。历史未指定仓库的单据仍按采购数据范围授权。 */
    void requireTransitWarehouse(TradeOrderEntity purchase) {
        if (blank(purchase.getWarehouse())) return;
        require(fields.canView(OrderKind.valueOf(purchase.getKind()).resource, "warehouse"));
        transitWarehouses.requirePurchaseWarehouse(purchase.getWarehouse());
    }

    private OrderLineEntity order(SupplyRecord r,boolean production) {
        var list=orderLines(production,production?r.productionId:r.purchaseId,null,true);
        check(!list.isEmpty(),"请选择可见的已审订单明细");
        var l=list.getFirst();
        var h=orders.selectById(l.getOrderId());
        check(!"PENDING".equals(h.getAdjustmentStatus()),"请先完成订单调整审批");
        if (production) {
            r.orderId=h.getId();
            r.styleId=l.getItemId();
            return l;
        }
        var resource=OrderKind.valueOf(h.getKind()).resource+"Line";
        // 手工与自动新增、修改、审核均在锁定采购行来源后复核仓库。
        if (Transit.name().equals(r.kind)) requireTransitWarehouse(h);
        // 采购前检使用原行身份，无须开放全部物流字段；展示时逐项复核采购权限。
        if (!InspectionSource.PURCHASE.equalsValue(r.sourceType)) require(see(resource,"unitName","colorCode","color","spec"));
        r.purchaseOrderId=h.getId();
        r.materialId=l.getItemId();
        r.partyId=h.getPartyId();
        r.currencyId=h.getCurrencyId();
        r.unitCost=l.getPrice();
        r.unit=l.getUnitName();
        r.color=blank(l.getColorCode())?l.getColor():l.getColorCode();
        r.spec=l.getSpec();
        return l;
    }
    private void inherit(SupplyKind k,SupplyRecord r,SupplyRecord from) {
        // 内部批次和采购批次使用相同库存字段，只有实际采购单据才受采购数量字段约束。
        boolean internal = SupplyRecord.internalLot(from.kind);
        // 内部库存类型不能传给路由枚举。
        var source=internal ? Inbound : valueOf(from.kind);
        if (source.inspection()) {
            // 独立前检和复检仅供质量追溯，绝不能重复转入库存或者不良退货。
            check(InspectionSource.receipt(from.sourceType), "仅收货检验可转入库或不良退货");
        }
        if (k == Inbound) {
            // 按服务端锁定的实际来源决定质检仓库权限，禁止跨入口借用。
            require(view(source, "warehouseId"));
            // 入库量上限直接使用合格数，不能只检查输入的两项数量。
            if (source.inspection()) require(view(source, "accepted"));
        }
        require(view(k,"sourceId"));
        if (!internal && source.inputs.contains("quantity")) require(view(source,"quantity"));
        if (source.inputs.contains("rejected")) require(view(source,"rejected"));
        r.warehouseId=from.warehouseId;
        if (k!=Inbound) r.binId=from.binId;
        r.materialId=k==Substitute?r.materialId:from.materialId;
        r.batch=from.batch;
        r.spec=from.spec;
        r.color=from.color;
        r.unit=from.unit;
        r.purchaseId=from.purchaseId;
        r.purchaseOrderId=from.purchaseOrderId;
        r.partyId=from.partyId;
        r.currencyId=from.currencyId;
        r.unitCost=from.unitCost;
        r.lotId=from.lotId;
        r.styleId=from.styleId;
        r.factoryId=from.factoryId;
        r.processId=from.processId;
        if (k == Progress || k == Accept) {
            // 报工与验收只能继承已审上游的制单行，换源时同步清掉旧关联。
            r.productionId = from.productionId;
            r.mpsLineId = from.mpsLineId;
            if (r.mpsLineId != null) {
                require(view(k, "mpsLineId") && view(source, "mpsLineId") && view(source, "productionId"));
                // 上游已占用制单额度，本次只复核来源，不重复占用。
                mps.executionLine(r.mpsLineId, r.productionId, true);
            }
        }
        if (k==Refund) {
            r.bomId=from.bomId;
            r.styleLineId=from.styleLineId;
            r.mpsId=from.mpsId;
            if (r.mpsId != null) {
                // 不接收客户端指定的退料制单，沿已过账领补料原路退回。
                require(view(Refund, "mpsId") && view(source, "mpsId")
                        && mps.historySource(r.mpsId).productionId().equals(from.orderId));
                mps.get(r.mpsId, true);
            }
        }
        if (k==Refund || r.bomId==null) r.orderId=from.orderId;
        if (r.purchaseId!=null) {
            var visible=orderLines(false,r.purchaseId,null,true);
            check(!visible.isEmpty(),"采购来源不可用");
            // 只有实际关联生产订单的采购入库受控，退料、退货、释放和普通草稿均不经此限制。
            if (k == Inbound && (APPROVED.equals(r.status) || POSTED.equals(r.status))) {
                warehouseMaterialPolicies.guardInbound(r.warehouseId, visible.getFirst());
            }
        }
        if (r.lotId!=null) dao.lock(r.lotId);
        // 使用内部批次来源的退料仍需操作原仓和原批次，不能仅凭领料单可见就回补。
        if (k == Refund && r.purchaseId == null) {
            require(r.lotId != null && canUseLot(dao.selectById(r.lotId),null,true));
        }
    }
    /** 清除旧来源维度 -> 对物料、采购行、已入库批次分别加锁核验 -> 复核通用检验约束。 */
    private void independentInspection(SupplyKind kind, SupplyRecord row) {
        // 历史单改换来源时禁止残留先前的收货批次、单位、往来单位和采购成本。
        row.warehouseId = row.binId = row.purchaseId = row.purchaseOrderId = row.currencyId = row.partyId = row.lotId = null;
        row.batch = row.unit = row.spec = row.color = null;
        row.unitCost = null;
        // 审核和仅改动态字段也必须有权查看实际来源。
        require(view(kind, "sourceType") && view(kind, "sourceId") && row.sourceId != null);
        if (InspectionSource.MATERIAL.equalsValue(row.sourceType)) {
            // 原始物料无需采购或仓库权限，按档案类别锁定实际物料。
            var material = MaterialArchive.of(kind == AccessoryQuality);
            require(allowed(material.permission + "query") && see(material.resource, "code", "name"));
            check(items.lockVersion(row.sourceId, resolver.resolve(material.scope)) != null
                    && !items(row.sourceId, null).isEmpty(), "请选择启用且可见的物料");
            row.materialId = row.sourceId;
        } else if (InspectionSource.PURCHASE.equalsValue(row.sourceType)) {
            // 采购行前检每次不得超过对应采购数量，不改变收货和检验执行量。
            row.purchaseId = row.sourceId;
            var line = order(row, false);
            check(row.quantity.compareTo(line.getQuantity()) <= 0, "本次检验数量超过采购行数量");
        } else if (InspectionSource.DELIVERY.equalsValue(row.sourceType)) {
            var kindOfDelivery = deliveryOf(kind);
            require(see(kindOfDelivery.resource, "number", "status", "quantity", "materialId"));
            var delivery = origin(row.sourceId, List.of(kindOfDelivery.name()), true);
            check(delivery.purchaseId != null && row.quantity.compareTo(delivery.quantity) <= 0, "检验量超过本批送货量");
            inherit(kind, row, delivery);
            row.lotId = null;
        } else {
            // 只允许真实的采购入库批次，内部库存、冲销和未过账数据均不可选。
            check(InspectionSource.INBOUND.equalsValue(row.sourceType), "未知检验来源");
            require(see(Inbound.resource, "number", "status", "quantity", "materialId"));
            var inbound = origin(row.sourceId, List.of(Inbound.name()), true);
            check(inbound.purchaseId != null && row.quantity.compareTo(inbound.quantity) <= 0, "请选择有效入库批次并核对复检量");
            // 继承实际批次并复核可操作仓。仅保留来源，不在库存事件表登记为库存批次。
            inherit(kind, row, inbound);
            row.lotId = null;
            validateStorage(row, kind);
        }
        // 复核检验员、档案实际所属类别及数量。
        verifyInspection(kind, row);
    }

    private void validate(SupplyKind k,SupplyRecord r,boolean add,boolean update) {
        if (r.quantity!=null) check(r.quantity.signum()>0,"数量或替代系数必须大于零");
        if (r.rejected!=null) check(good(r).signum()>=0,"不合格数不能超过总数");
        // 各类质检均要求不合格时填写原因。
        if (k.quality() && num(r.rejected).signum()>0) check(!blank(r.defect),"请说明不合格原因");
        if (r.dueDate!=null) check(!r.dueDate.isBefore(r.bizDate),"交期不能早于业务日期");
        for (String key:List.of("factoryId","lineId","processId","accountId")) {
            if (k.inputs.contains(key) && property(r,key)!=null) {
                require(view(k,key));
                check(!references(key,r.factoryId,(Long)property(r,key),null).isEmpty(),"关联资料不可用");
            }
        }
        if (k.inspection() && r.qualityCustomerId != null) {
            // 审核和保存都复核客户范围，历史查看不因更换版本重新计算。
            require(!blank(qualityPlans.customerName(r.qualityCustomerId)));
        }
        if (k.inspection() && !InspectionSource.receipt(r.sourceType)) {
            // 按真实类型加锁并清理切换前的旧维度。前检与复检不占收货额度。
            independentInspection(k, r);
            return;
        }
        // 配库与转出按生产单、库存批次、采购单顺序加锁。直接领料和抵扣也必须先取得生产单锁。
        if (k == Issue || k == Hold || k == Transit) {
            // 在范围校验前先检查查询权，新建还需独立转单权。
            require(allowed("order:materialplan:query") && (!add || allowed("order:materialplan:transfer")));
            // 只检查单头归属，避免每次转出将整单 BOM 展开两遍。锁后 plan 复核来源、明细及其权限。
            var source = Wrappers.lambdaQuery(TradeOrderEntity.class)
                    .eq(TradeOrderEntity::getKind, OrderKind.PRODUCTION_ORDER.name())
                    .eq(TradeOrderEntity::getId, r.orderId);
            // 生产订单范围与物料计划一致，无权限时不得取得其他部门的生产单锁。
            require(orders.exists(scopes.query(source, OrderKind.PRODUCTION_ORDER.scope, TradeOrderEntity::getDepartmentId))
                    && dao.lockOrder(r.orderId) != null);
        }
        if (r.mpsId != null && (k == Issue || k == Extra)) {
            // 与通知转出保持同一锁序，防止两条入口同时占用最后一份用料。
            validateMaterialOrder(k, r, add);
        }
        SupplyRecord parent=null;
        if (!k.sources.isEmpty()) {
            // 在同一批次锁内复核内部批次授权，其他来源仍走原单据范围。
            if (LOT_CONSUMERS.contains(k) && r.sourceId != null && dao.lock(r.sourceId) != null) {
                // 锁后重读，不接受尚未过账或已经冲销的内部批次。
                var candidate = dao.selectById(r.sourceId);
                if (candidate != null && SupplyRecord.internalLot(candidate.kind)) {
                    // 该来源仅接受生产领用、补料和库存抵扣。
                    require(canUseLot(candidate,null,true));
                    parent = candidate;
                }
            }
            // 普通来源仍要求原单查询、字段权限和部门范围。
            if (parent == null) parent=origin(r.sourceId,k.sources,true);
            inherit(k,r,parent);
            if (k.inspection()) {
                // 加锁继承实际批次后复核来源类型、检验员和抽样关系，审核也执行相同校验。
                verifyInspection(k, r);
            }
        }
        // 来源单据可能已换仓，按本次实际继承的归属再校验操作范围。
        if (r.warehouseId!=null && k!=Receipt) validateStorage(r, k);
        if (k.archive()) {
            check(matching(r).isEmpty(),"已存在同名科目");
            return;
        }
        switch(k) {
            case FabricDelivery, AccessoryDelivery, Receipt, Transit -> {
                SupplyRecord delivery = null;
                if (k == Receipt && r.sourceId != null) {
                    require(view(k,"sourceId"));
                    delivery = origin(r.sourceId, List.of(FabricDelivery.name(),AccessoryDelivery.name()),true);
                    require(see(valueOf(delivery.kind).resource, "quantity", "materialId", "purchaseId", "batch"));
                }
                var l=order(r,false);
                var claims=dao.reservations(r.purchaseId).stream().filter(x->!r.id.equals(x.id)).toList();
                if (k.delivery()) {
                    var expected = k == AccessoryDelivery ? OrderKind.ACCESSORY_PURCHASE : OrderKind.FABRIC_PURCHASE;
                    check(expected.name().equals(orders.selectById(r.purchaseOrderId).getKind())
                            && Boolean.valueOf(expected.accessory()).equals(items.accessory(r.materialId)), "采购行与送货类别不一致");
                    require(canUseDeliverySource(k, fields)
                            && r.partyId != null && !suppliers.suppliers(false, true, Set.of(r.partyId)).isEmpty());
                    DeliveryClaims.validate(r, deliveryLimit(r, l), claims, null);
                } else if (k==Receipt) {
                    validateStorage(r, k);
                    var cap = deliveryLimit(r, l);
                    DeliveryClaims.validate(r, cap, claims, delivery);
                    var received=sum(claims.stream().filter(x->"Receipt".equals(x.kind)));
                    check(received.add(r.quantity).compareTo(cap)<=0,"收货超过采购允许数量");
                } else {
                    check(l.getDemandShares()==null || l.getDemandShares().portions().isEmpty(),"该采购已分摊订单需求，不能重复抵扣");
                    var used=sum(claims.stream().filter(x->"Transit".equals(x.kind) || "Receipt".equals(x.kind)));
                    check(used.add(r.quantity).compareTo(l.getQuantity())<=0,"在途可用量不足，请改用实存批次");
                    plan(k,r,add);
                }
            }
            case Quality,FabricQuality,AccessoryQuality,Inbound,Reject,Accept,Progress -> {
                var limit=k==Inbound ? good(parent) : k==Reject ? parent.rejected : parent.quantity;
                // 同一收货行由三种质检共用，草稿也占量，编辑时只排除当前记录。
                var used = k.quality() ? inspected(dao.children(r.sourceId), r.id) : sum(others(r,k));
                // 采购入库、不良退货仍分别按该张质检的合格、不合格量核算。
                check(used.add(r.quantity).compareTo(num(limit))<=0,"超过来源剩余数量");
                if (k==Inbound) {
                    checkInboundLimit(r);
                    r.lotId=r.id;
                }
                if (k==Accept) {
                    require(canPrice(parent));
                    r.price=parent.price;
                    r.amount=money(good(r),r.price);
                }
            }
            case Return,Issue,Extra,Hold -> {
                if (k==Extra) order(r,true);
                if (k==Issue || k==Hold) plan(k,r,add);
                if (k==Return) {
                    var settled=sum(others(r,Settlement));
                    check(settled.add(sum(others(r,Return))).add(r.quantity).compareTo(parent.quantity)<=0,"已有结算占用，请先处理结算");
                }
                // 若其他单已占量，在途预留再转实存可能超配。先按实数扣减，再返还本次领料使用的预留。
                var free=k==Issue && r.reservationId!=null ? reservation(r,parent) : reserved(parent,r.id,null,null).available();
                check(free.compareTo(r.quantity)>=0,"可用库存不足，已扣除其他草稿和预留");
            }
            case Refund -> check(sum(others(r,k)).add(r.quantity).compareTo(parent.quantity)<=0,"退料超过原领料数量");
            case Bom -> {
                require(view(k,"revision"));
                check(!styles(r.styleId,null).isEmpty() && dao.lockStyle(r.styleId)!=null,"款号不可用");
                check(matching(r).isEmpty(),"该款号已有同名版本");
                if (add || update) { require(see("supplyBomLine","materialId","quantity")); snapshot(r); }
                else check(!visibleRevision(r).isEmpty(),"版本用料不可用");
            }
            case Substitute -> {
                check(!r.originalId.equals(r.materialId) && matching(r).isEmpty(),"原料与替代料不能相同或重复");
                require(view(Bom,"revision") && see("supplyBomLine","materialId"));
                check(visibleRevision(parent).stream().anyMatch(x->txt(r.originalId).equals(x.get("materialId"))),"原料不属于该版本");
                check(!items(r.materialId,null).isEmpty(),"替代料不可用");
            }
            case Rate -> check(r.price.signum()>0,"工价必须大于零");
            case Schedule,Outsource -> {
                var l=order(r,true);
                // 先锁生产单，再校验所选制单行归属和额度，两级检查共用一次占用查询。
                if (r.mpsLineId != null) require(view(k, "mpsLineId") && view(k, "productionId"));
                checkExecutionSource(r, l, true);
                if (k==Schedule) capacity(r);
                else {
                    require(view(Rate,"price"));
                    r.price=parent.price;
                    r.amount=money(r.quantity,r.price);
                }
            }
            case Settlement -> {
                origin(r.subjectId,List.of("Subject"),true);
                var returned=sum(others(r,Return));
                check(sum(others(r,k)).add(r.quantity).add(returned).compareTo(good(parent))<=0,"可结算数量不足");
                require(canPrice(parent));
                r.price=parent.unitCost!=null?parent.unitCost:parent.price;
                r.amount=money(r.quantity,r.price);
                r.lotId=null;
            }
            case Payment -> {
                require(canPrice(parent) && view(Settlement,"amount"));
                // 已占用的旧付款仍可审核、过账；调额或新增必须先撤销现有对账。
                if (add || update) statements.guardPayment(r, parent);
                var used=others(r,Payment).map(x->x.amount).reduce(ZERO,BigDecimal::add);
                check(r.amount.signum()>0 && used.add(r.amount).compareTo(parent.amount)<=0,"金额必须为正且不超过未付余额");
                r.lotId=null;
            }
            default -> throw new IllegalArgumentException(r.kind);
        }
    }

    static BigDecimal money(BigDecimal qty,BigDecimal price) {
        check(price!=null && price.signum()>0,"来源没有有效单价");
        var result=qty.multiply(price).setScale(10,RoundingMode.HALF_UP);
        check(result.precision()<=36,"计算金额超出范围");
        return result;
    }
    private boolean canPrice(SupplyRecord r) {
        if (r.purchaseOrderId!=null) {
            var h=orders.selectById(r.purchaseOrderId);
            return h!=null && see(OrderKind.valueOf(h.getKind()).resource+"Line","price")
                && !orderLines(false,r.purchaseId,null,false).isEmpty();
        }
        if (!allowed(Rate.permission+"query") || !view(Rate,"price")) return false;
        SupplyRecord origin=r;
        while (origin!=null && !"Rate".equals(origin.kind) && origin.sourceId!=null) {
            var next=dao.selectById(origin.sourceId);
            if (next==null || SupplyRecord.internalLot(next.kind) || !allowed(valueOf(next.kind).permission+"query")
                    || find(valueOf(next.kind),next.id,null,null,1,1).getRecords().isEmpty()) return false;
            origin=next;
        }
        return origin!=null && "Rate".equals(origin.kind);
    }
    /** 改换原来源或撤销关联前，复核原单据、原制单行和上游字段的授权。 */
    private MpsService.Source requireExecutionHistory(SupplyKind kind, SupplyRecord row) {
        if (row.mpsLineId == null) return null;
        var source = executionSources(kind, List.of(row)).get(row.mpsLineId);
        require(source != null && source.productionId().equals(row.orderId));
        if (kind == Progress || kind == Accept) {
            // 两个下游都只接受各自唯一的上游类型。
            var parent = origin(row.sourceId, kind.sources, false);
            require(row.mpsLineId.equals(parent.mpsLineId));
        }
        return source;
    }

    /** 先复核历史关联，再按成本确认的顺序锁定生产订单和制单，避免冲销在试算与确认之间提交。 */
    void lockExecutionRelease(SupplyKind kind, SupplyRecord row) {
        var source = requireExecutionHistory(kind, row);
        // 历史单未绑定制单时无需新增锁。已绑定时不要求生产订单仍可下达新任务。
        if (source == null) return;
        var locked = mps.get(source.id(), true);
        require(source.productionId().equals(locked.productionId));
    }

    /** 生产单范围核准后复核制单行，写入时与按子款下达共用生产单锁。 */
    private void checkExecutionSource(SupplyRecord row, OrderLineEntity line, boolean lock) {
        // 选择子件须通过制单查询、来源生产行及套装和子款的可见性检查。
        var issued = row.mpsLineId == null ? null : mps.executionLine(row.mpsLineId, row.productionId, lock);
        // 无制单或选了整套制单也要检查其他部门已下达的子件，不能靠隐藏制单绕开互斥。
        boolean split = mps.splitProductionLines(Set.of(row.productionId)).contains(row.productionId);
        checkExecutionQuota(row, matching(row), line, issued, split);
        // 报工、验收继承实际加工的款号，原套装仍由生产明细追溯。
        row.styleId = split ? issued.itemId : line.getItemId();
    }

    /** 普通款核对生产行和制单两层数量，子款仅按对应制单配码的件数核销。 */
    static void checkExecutionQuota(SupplyRecord row, List<SupplyRecord> claims, OrderLineEntity line,
                                    MpsLine issued, boolean split) {
        if (split) {
            // 子件总量已按每套用量在下达时核定，其他子件的件数不能从本行扣减。
            check(issued != null && issued.setItemId != null && issued.setItemId.equals(line.getItemId())
                    && issued.itemId != null && issued.piecesPerSet != null && issued.piecesPerSet > 0
                    && row.mpsLineId != null && row.mpsLineId.equals(issued.id), "请选择对应的子款制单配码行");
            check(claims.stream().noneMatch(claim -> claim.mpsLineId == null), "生产明细已有整套执行占用");
        } else {
            check(issued == null || issued.setItemId == null, "生产明细的制单来源已变化，请刷新");
            check(sum(claims.stream()).add(row.quantity).compareTo(line.getQuantity()) <= 0, "超过生产明细可安排数量");
        }
        if (row.mpsLineId == null) return;
        // 外发沿用同工序限制，报工与验收只继承来源，不在这里再扣一次。
        var occupied = sum(claims.stream().filter(claim -> row.mpsLineId.equals(claim.mpsLineId)));
        check(issued != null && occupied.add(row.quantity).compareTo(issued.quantity) <= 0, "超过制单配码行可安排数量");
    }

    /** 对照原草稿 -> 日期、产线、来源及数量变化必须重新验证工作日，纯备注允许保留历史。 */
    static boolean changedSchedule(SupplyRecord previous, SupplyRecord row) {
        return previous == null || !Objects.equals(previous.bizDate, row.bizDate)
                || !Objects.equals(previous.factoryId, row.factoryId) || !Objects.equals(previous.lineId, row.lineId)
                || !Objects.equals(previous.productionId, row.productionId) || !Objects.equals(previous.mpsLineId, row.mpsLineId)
                || previous.quantity.compareTo(row.quantity) != 0 || previous.capacity.compareTo(row.capacity) != 0;
    }

    /** 按生产线和日期核实剩余产能。 */
    private void capacity(SupplyRecord r) {
        check(r.capacity.signum()>0,"当日产能必须大于零");
        check(dao.lockLine(r.lineId,r.factoryId)!=null,"生产线不可用");
        // 单张、批量和顺延必须遵循同一份日上限。先锁生产线再读配置。
        var configured = scheduleCapacity.selectOne(Wrappers.lambdaQuery(ScheduleCapacityEntity.class)
                .select(ScheduleCapacityEntity::getCapacity).eq(ScheduleCapacityEntity::getLineId, r.lineId)
                .eq(ScheduleCapacityEntity::getBizDate, r.bizDate));
        check(configured == null || configured.getCapacity().compareTo(r.capacity) == 0, "请按该产线当日配置填写产能");
        var rows=dao.selectList(Wrappers.lambdaQuery(SupplyRecord.class).eq(SupplyRecord::getLineId,r.lineId)
            .eq(SupplyRecord::getBizDate,r.bizDate).eq(SupplyRecord::getKind,r.kind)
            .ne(SupplyRecord::getId,r.id).in(SupplyRecord::getStatus,ACTIVE));
        check(rows.stream().allMatch(v->v.capacity.compareTo(r.capacity)==0),"同一生产线当日产能须一致");
        check(sum(rows.stream()).add(r.quantity).compareTo(r.capacity)<=0,"超过该生产线当日剩余产能");
    }
    private List<MaterialPlanLineVO> visiblePlan(SupplyRecord r) {
        return demand(r.orderId,null).stream().filter(v->demandKey(v).equals(demandKey(r))).toList();
    }

    /** 仅允许双向有权的转单 -> 批量取已通过计划范围校验的生产单 -> 剔除待审批调整。 */
    private List<MaterialPlanLineVO> transferableDemand(SupplyKind kind, Long parent, String search) {
        // 转单候选比历史行查看要求更高；已有单据展示仍复用 demand。
        require(allowed(kind.permission + "transfer") && allowed("order:materialplan:transfer"));
        // 生产订单及 BOM 原有查询、业务范围及字段裁剪由计划服务执行。
        var lines = demand(parent, search);
        if (lines.isEmpty()) return List.of();
        // 只对有权生产单查询调整状态，不额外向外暴露审核信息。
        var ids = lines.stream().map(MaterialPlanLineVO::getSourceOrderId).distinct().toList();
        var eligible = orders.selectList(Wrappers.lambdaQuery(TradeOrderEntity.class)
                .select(TradeOrderEntity::getId, TradeOrderEntity::getAdjustmentStatus)
                .in(TradeOrderEntity::getId, ids).eq(TradeOrderEntity::getKind, OrderKind.PRODUCTION_ORDER.name())
                .in(TradeOrderEntity::getStatus, APPROVED, "FINANCED"))
                .stream().filter(SupplyService::planReady).map(TradeOrderEntity::getId).toList();
        // 待批调整在选项中不可见，最终保存时再持锁复核。
        return lines.stream().filter(line -> eligible.contains(line.getSourceOrderId())).toList();
    }

    /** 读取单头调整状态 -> 缺失或正在审批的来源不得投入新的抵扣和生产领料。 */
    static boolean planReady(TradeOrderEntity order) {
        // 历史未提出调整的生产单状态可为空。
        return order != null && !"PENDING".equals(order.getAdjustmentStatus());
    }

    /** 比对原单及新申请 -> 新建、切换来源或扩大占量必须重新校验计划转单权。 */
    static boolean createsPlanClaim(SupplyRecord previous, SupplyRecord current) {
        // 既有记录仅减量、原样审批不增加引用额度；作废和冲销不进入此分支。
        return previous == null || !Objects.equals(previous.orderId, current.orderId)
                || !Objects.equals(previous.bomId, current.bomId)
                || !Objects.equals(previous.styleLineId, current.styleLineId)
                || !Objects.equals(previous.mpsId, current.mpsId)
                || !Objects.equals(previous.sourceId, current.sourceId)
                || !Objects.equals(previous.purchaseId, current.purchaseId)
                || !Objects.equals(previous.reservationId, current.reservationId)
                || num(current.quantity).compareTo(num(previous.quantity)) > 0;
    }

    /**
     * 判断转出领料是否改变来源或配量。比较原生产需求与批次 -> 比较抵扣和数量 -> 忽略备注与等值精度变化。
     * @param previous 锁定的原领料单
     * @param current 已从批次重新继承采购和库存信息的领料单
     * @return 调换需求、替换批次或调整数量时为真
     */
    static boolean changesAllocation(SupplyRecord previous, SupplyRecord current) {
        // 原有计划转单判断包含换批、换抵扣单和增量，配库转出后减量同样禁止。
        return createsPlanClaim(previous, current) || current.quantity.compareTo(previous.quantity) < 0;
    }

    /** 换源时先核对数量修改权与旧范围。退料在继承新来源前尚不知道新制单，不能仅按制单号判断。 */
    void requireMaterialChange(SupplyKind kind, SupplyRecord previous, SupplyRecord current) {
        boolean changedSource = !Objects.equals(previous.sourceId, current.sourceId);
        boolean changedOrder = (previous.mpsId != null || current.mpsId != null)
                && (changedSource || !Objects.equals(previous.mpsId, current.mpsId)
                || !Objects.equals(previous.productionId, current.productionId)
                || !Objects.equals(previous.styleLineId, current.styleLineId)
                || !Objects.equals(previous.bomId, current.bomId));
        if (!changedOrder && !(kind == Refund && changedSource)) return;
        fields.requireEdit(kind.resource, "quantity");
        if (previous.mpsId != null || kind == Refund) requireMaterialHistory(kind, previous);
    }

    /** 核对原制单范围并锁定 -> 退料核对原领补料，订单调整期间也可释放原占量。 */
    private void requireMaterialHistory(SupplyKind kind, SupplyRecord row) {
        if (row.mpsId != null) {
            require(view(kind, "mpsId") && mps.historySource(row.mpsId).productionId().equals(row.orderId));
            mps.get(row.mpsId, true);
        }
        if (kind == Refund) {
            require(view(kind, "sourceId"));
            var original = origin(row.sourceId, kind.sources, false);
            var source = valueOf(original.kind);
            require(view(source, "quantity") && Objects.equals(row.mpsId, original.mpsId)
                    && (row.mpsId == null || view(source, "mpsId")));
        }
    }

    /**
     * 生产单已确定 -> 锁定同源制单 -> 按用料和生产配码行核对通知与领料共同占量。
     * @param kind 生产领料或补料
     * @param row 当前领补料记录
     * @param add 新增时不加回任何原数量
     */
    private void validateMaterialOrder(SupplyKind kind, SupplyRecord row, boolean add) {
        require(view(kind, "mpsId") && view(kind, kind == Issue ? "demand" : "productionId"));
        if (kind == Extra) {
            // 补料用独立的原因及库存额度，不消耗常规领料的 BOM 限额。
            order(row, true);
            require(mps.execution(row.mpsId, row.orderId, true).stream()
                    .anyMatch(line -> row.productionId.equals(line.productionLineId)));
            return;
        }
        var allocation = mps.source(row.mpsId, true);
        require(row.orderId.equals(allocation.productionId()));
        var limit = materialLimit(allocation, row.bomId, row.styleLineId);
        // 直接领料和已转出的通知都由生产领料记录占用，未转通知由通知单行占用。
        var occupied = materialClaims.occupied(row.orderId, row.mpsId, null).stream()
                .filter(line -> row.bomId.equals(line.bomId) && row.styleLineId.equals(line.styleLineId))
                .map(line -> line.quantity).reduce(ZERO, BigDecimal::add);
        var previous = add ? null : dao.selectById(row.id);
        check(materialFits(row, previous, limit, occupied), "该制单未下达此用料或该生产行剩余领料额度不足");
    }

    /** 比对制单和需求三元组 -> 仅释放本单原占量 -> 核验本次总额，缺行不得回退到订单额度。 */
    static boolean materialFits(SupplyRecord row, SupplyRecord previous, BigDecimal limit, BigDecimal occupied) {
        var self = previous != null && row.mpsId.equals(previous.mpsId) && row.orderId.equals(previous.orderId)
                && row.bomId.equals(previous.bomId) && row.styleLineId.equals(previous.styleLineId)
                && ACTIVE.contains(previous.status) ? previous.quantity : ZERO;
        return limit.signum() > 0 && occupied.subtract(self).add(row.quantity).compareTo(limit) <= 0;
    }

    /** 在生产单锁内判断新增或调整占量 -> 复核计划权限与调整状态 -> 核验通知及直接领料总额。 */
    private void plan(SupplyKind k,SupplyRecord r,boolean add) {
        // 旧单已经由写入口加锁，使用持久化来源判断有无换单、换批或增加数量。
        var old = add ? null : dao.selectById(r.id);
        // 先复核转出链，再核对直接领料的新增占量；用户可另行冲销或作废释放原额度。
        if (k == Issue && !add && changesAllocation(old, r)) {
            // 通知负责确定批次及数量，不能在下游草稿改变承接关系。
            check(!noticeClaims.transferred(k.name(), r.id), "通知转出的领料单不能更改来源、抵扣、批次或数量");
        }
        if (createsPlanClaim(old, r)) require(allowed("order:materialplan:transfer"));
        // 按最新授权展开已锁定单据的生产需求。
        var list=visiblePlan(r);
        check(!list.isEmpty(),"需求不存在或不在授权范围内");
        // 有权查看真实来源后才提示待审批，不能从无权生产单查到其调整状态。
        check(planReady(orders.selectById(r.orderId)), "请先处理生产订单待审批调整，再抵扣或领料");
        var target=list.getFirst();
        // 内部批次没有采购行，颜色直接匹配批次自身值。
        var purchase=r.purchaseId == null ? null : lines.selectById(r.purchaseId);
        require(see("materialPlanLine","spec","unitName","colorCode","color","itemId"));
        check(matchesPlan(target, r, purchase),"物料、单位、规格或颜色与计划不符");
        if (k==Issue) {
            // 只计算未转出通知及有效领料，不会在转单事务内对同一份需求重复扣减。
            var issued=sum(matching(r).stream()).add(noticeClaims.planned(r.orderId, r.bomId, r.styleLineId));
            // 直接领料不能抢占已经保存的通知额度。
            check(issued.add(r.quantity).compareTo(target.getPlannedQty())<=0,"超过订单用量，额外领用请走生产补料");
        } else {
            // 同一计划行只加回当前记录的原占用。
            var self=old!=null && Objects.equals(demandKey(old),demandKey(r)) ? old.quantity : ZERO;
            check(target.getRemainingQty().add(self).compareTo(r.quantity)>=0,"超过待覆盖需求");
            if (k==Hold && r.purchaseId != null) check(orders.selectById(r.purchaseOrderId)!=null &&
                (lines.selectById(r.purchaseId).getDemandShares()==null || lines.selectById(r.purchaseId).getDemandShares().portions().isEmpty()),
                "采购已关联用料计划，不可重复抵扣");
        }
    }

    /** 自动匹配和手工转单共用物料、工艺单位、规格、颜色条件。 */
    static boolean matchesPlan(MaterialPlanLineVO target, SupplyRecord row, OrderLineEntity purchase) {
        return Objects.equals(target.getItemId(), row.materialId) && Objects.equals(txt(target.getUnitName()), txt(row.unit))
                && (blank(target.getSpec()) || target.getSpec().equals(row.spec))
                && (blank(target.getColorCode()) || target.getColorCode().equals(row.color)
                || (purchase != null && blank(purchase.getColorCode()) && !blank(target.getColor())
                && target.getColor().equals(purchase.getColor())));
    }

    /**
     * 持有生产单锁时对可见的未覆盖明细先抵库存、再抵在途。所有生成和审核都在来源审批事务内。
     * @param order 已审核的生产单
     * @param demand 按 BOM 和配码展开、剔除已有占用的计划
     */
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.MANDATORY, rollbackFor = Exception.class)
    public void reservePlan(TradeOrderEntity order, List<MaterialPlanLineVO> demand) {
        require(OrderKind.current() == OrderKind.PRODUCTION_ORDER && allowed("order:materialplan:query")
                && allowed("order:materialplan:transfer") && allowed("order:productionorder:transfer")
                && see("productionOrder", "status", "orderDate")
                && see("materialPlanLine", "itemId", "itemName", "unitName", "spec", "colorCode", "color", "remainingQty"));
        var pending = demand.stream().filter(line -> line.getRemainingQty().signum() > 0).toList();
        if (pending.isEmpty()) return;
        var materials = pending.stream().map(MaterialPlanLineVO::getItemId).collect(Collectors.toSet());
        for (var line : pending) {
            var archive = MaterialArchive.of(line.getAccessoryFlag());
            require(order.getId().equals(line.getSourceOrderId()) && line.getAccessoryFlag() != null
                    && allowed(archive.permission + "query") && see(archive.resource, "name", "code", "specifications", "colors", "processUnitId"));
            check(!blank(line.getUnitName()), "自动抵扣须按生产 BOM 用量单位执行");
        }
        if (automation.get(OrderBomPolicies.HOLD)) {
            var warehouse = automation.get(OrderBomPolicies.WAREHOUSE);
            require(allowed("order:materialplan:autoHold") && canReadLots() && allowed(Inbound.permission + "query")
                    && see(Inbound.resource, "available", "quantity", "number", "status", "spec", "unit", "color", "purchaseId")
                    && includes(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY), warehouse));
            var target = new SupplyRecord();
            target.warehouseId = warehouse;
            validateStorage(target, Hold);
            reserveLots(order, pending, materials, warehouse);
        }
        if (automation.get(OrderBomPolicies.TRANSIT)) {
            require(allowed("order:materialplan:autoTransit"));
            for (var type : List.of(OrderKind.FABRIC_PURCHASE, OrderKind.ACCESSORY_PURCHASE)) {
                var needed = pending.stream().filter(line -> line.getAccessoryFlag() == type.accessory()
                        && line.getRemainingQty().signum() > 0).toList();
                if (!needed.isEmpty()) type.withTarget(() -> {
                    reserveTransit(order, needed, type);
                    return null;
                });
            }
        }
    }

    /** 同仓可见批次按主键升序加锁，已占用生产需求的采购批次不允许再次抵扣。 */
    private void reserveLots(TradeOrderEntity order, List<MaterialPlanLineVO> pending, Set<Long> materials, Long warehouse) {
        var query = Wrappers.lambdaQuery(SupplyRecord.class).select(SupplyRecord::getId, SupplyRecord::getMaterialId)
                .in(SupplyRecord::getKind, Inbound.name(), SupplyRecord.PROCESSED_LOT, SupplyRecord.STOCK_LOT)
                .eq(SupplyRecord::getStatus, POSTED).eq(SupplyRecord::getWarehouseId, warehouse)
                .in(SupplyRecord::getMaterialId, materials).orderByAsc(SupplyRecord::getId);
        var pool = dao.selectList(scopes.query(query, Inbound.scope, SupplyRecord::getDepartmentId, SupplyRecord::getCreateBy));
        var approve = automation.get(OrderBomPolicies.APPROVE_HOLD);
        for (var candidate : pool) {
            var matching = pending.stream().filter(line -> line.getRemainingQty().signum() > 0
                    && candidate.materialId.equals(line.getItemId())).toList();
            if (matching.isEmpty()) continue;
            check(dao.lock(candidate.id) != null, "库存批次已变化，请重试");
            var lot = dao.selectById(candidate.id);
            require(canUseLot(lot, MaterialArchive.of(matching.getFirst().getAccessoryFlag()), true)
                    && warehouse.equals(lot.warehouseId) && candidate.materialId.equals(lot.materialId));
            // 采购批次还须复核原采购行，其颜色文字可在原行没有色号时参与匹配。
            OrderLineEntity purchase = null;
            if (lot.purchaseId != null) {
                var type = matching.getFirst().getAccessoryFlag() ? OrderKind.ACCESSORY_PURCHASE : OrderKind.FABRIC_PURCHASE;
                purchase = type.withTarget(() -> visibleLotPurchase(lot, type));
                if (purchase == null) continue;
                if (purchase.getDemandShares() != null && !purchase.getDemandShares().portions().isEmpty()) continue;
            }
            var quantity = available(lot);
            for (var line : matching) {
                if (quantity.signum() <= 0) break;
                if (!matchesPlan(line, lot, purchase)) continue;
                quantity = allocatePlan(order, line, lot.id, quantity, Hold, approve);
            }
        }
    }

    /** 已结案采购不能再抵在途，已过账批次仍有可用实存。按原单范围和采购行归属取用。 */
    private OrderLineEntity visibleLotPurchase(SupplyRecord lot, OrderKind type) {
        require(canReadPurchase(type, fields) && see(type.resource + "Line", "color", "colorCode", "productionNo"));
        var query = Wrappers.lambdaQuery(TradeOrderEntity.class).select(TradeOrderEntity::getId)
                .eq(TradeOrderEntity::getId, lot.purchaseOrderId).eq(TradeOrderEntity::getKind, type.name())
                .in(TradeOrderEntity::getStatus, "APPROVED", "FINANCED", "CLOSED");
        var header = orders.selectOne(scopes.query(query, type.scope, TradeOrderEntity::getDepartmentId).last("FOR SHARE"));
        if (header == null) return null;
        return lines.selectOne(Wrappers.lambdaQuery(OrderLineEntity.class)
                .eq(OrderLineEntity::getId, lot.purchaseId).eq(OrderLineEntity::getOrderId, header.getId())
                .eq(OrderLineEntity::getItemId, lot.materialId).last("FOR SHARE"));
    }

    /** 仅锁定已审核且可见的采购单。采购行占用、已收货和在途抵扣采用与手工保存一致的核算口径。 */
    private void reserveTransit(TradeOrderEntity order, List<MaterialPlanLineVO> pending, OrderKind type) {
        require(canReadPurchase(type, fields) && see(type.resource + "Line", "unitName", "spec", "colorCode", "color", "productionNo"));
        var materials = pending.stream().map(MaterialPlanLineVO::getItemId).collect(Collectors.toSet());
        var query = Wrappers.lambdaQuery(TradeOrderEntity.class).select(TradeOrderEntity::getId)
                .eq(TradeOrderEntity::getKind, type.name()).in(TradeOrderEntity::getStatus, "APPROVED", "FINANCED")
                .orderByAsc(TradeOrderEntity::getId);
        var ids = orders.selectList(scopes.query(query, type.scope, TradeOrderEntity::getDepartmentId))
                .stream().map(TradeOrderEntity::getId).toList();
        var approve = automation.get(OrderBomPolicies.APPROVE_TRANSIT);
        for (int i = 0; i < ids.size(); i += 500) {
            if (pending.stream().noneMatch(line -> line.getRemainingQty().signum() > 0)) break;
            var candidates = lines.selectList(Wrappers.lambdaQuery(OrderLineEntity.class)
                    .select(OrderLineEntity::getId, OrderLineEntity::getItemId)
                    .in(OrderLineEntity::getOrderId, ids.subList(i, Math.min(i + 500, ids.size())))
                    .in(OrderLineEntity::getItemId, materials)
                    .orderByAsc(OrderLineEntity::getOrderId, OrderLineEntity::getId));
            for (var candidate : candidates) {
                var matching = pending.stream().filter(line -> line.getRemainingQty().signum() > 0
                        && candidate.getItemId().equals(line.getItemId())).toList();
                if (matching.isEmpty()) continue;
                var resolved = orderLines(false, candidate.getId(), null, true, type);
                if (resolved.isEmpty()) continue;
                var purchase = resolved.getFirst();
                if (purchase.getDemandShares() != null && !purchase.getDemandShares().portions().isEmpty()) continue;
                var stock = new SupplyRecord();
                stock.materialId = purchase.getItemId();
                stock.unit = purchase.getUnitName();
                stock.spec = purchase.getSpec();
                stock.color = blank(purchase.getColorCode()) ? purchase.getColor() : purchase.getColorCode();
                var quantity = transitRemaining(purchase, dao.reservations(purchase.getId()));
                for (var line : matching) {
                    if (quantity.signum() <= 0) break;
                    if (!matchesPlan(line, stock, purchase)) continue;
                    quantity = allocatePlan(order, line, purchase.getId(), quantity, Transit, approve);
                }
            }
        }
    }

    /** 送货未收货时仍在途，已收货或已抵扣部分不可再分配。 */
    static BigDecimal transitRemaining(OrderLineEntity purchase, List<SupplyRecord> claims) {
        return purchase.getQuantity().subtract(claims.stream().filter(row -> "Transit".equals(row.kind) || "Receipt".equals(row.kind))
                .map(row -> row.quantity).reduce(ZERO, BigDecimal::add)).max(ZERO);
    }

    /** 复用转单入口逐字段授权、来源锁和占用校验，每条自动抵扣单写入来源行键与执行事件。 */
    private BigDecimal allocatePlan(TradeOrderEntity order, MaterialPlanLineVO line, Long id, BigDecimal available,
                                    SupplyKind kind, boolean approve) {
        var amount = available.min(line.getRemainingQty());
        var values = Map.of("bizDate", order.getOrderDate().toString(), "demand", demandKey(line),
                "quantity", plain(amount), kind == Hold ? "sourceId" : "purchaseId", id.toString());
        var route = "POST /openapi/supply/" + kind.name();
        RequestUtil.requireOpenRoute(route);
        var created = execute(kind, "add", new Command(null, null, values, null), null, true);
        if (approve) {
            RequestUtil.requireOpenRoute(route + "/transitions/approve");
            execute(kind, "approve", new Command(Long.valueOf(created), 0, null, null));
        }
        line.setRemainingQty(line.getRemainingQty().subtract(amount));
        return available.subtract(amount);
    }

    /** 扣完预留后的可用差额和本批已分配的在途预留。 */
    record LotCapacity(BigDecimal available, BigDecimal transit) {}

    /** 同一采购行的所有批次共用在途池。先扣实际占量，再按批次顺序分配剩余在途。 */
    LotCapacity reserved(SupplyRecord lot,Long except,Long cooperationDoc,Long stockDoc) {
        // 内部批次仅有单一批次锁；采购行跨批次分摊，使用同一语句快照，避免读取不同事务版本。
        var docs=lot.purchaseId==null ? dao.children(lot.id) : dao.purchasePool(lot.purchaseId,cooperationDoc,stockDoc);
        // 领料即使还在草稿，也会消耗关联的抵扣额度并预占所在批次。过账后改由余额体现，不重复扣减。
        Map<Long,BigDecimal> used=new HashMap<>(), occupied=new HashMap<>();
        for (var row:docs) {
            if (row.id.equals(except)) continue;
            if (row.reservationId!=null) used.merge(row.reservationId,row.quantity,BigDecimal::add);
            if (!POSTED.equals(row.status) && List.of("Issue","Extra","Return").contains(row.kind)) {
                occupied.merge(row.sourceId,row.quantity,BigDecimal::add);
            }
        }
        // 库存抵扣仅余量继续占本批，已经领用的部分由草稿预占或实存体现。
        BigDecimal transit=ZERO;
        for (var hold:docs) {
            if (hold.id.equals(except) || !List.of("Hold","Transit").contains(hold.kind)) continue;
            var left=hold.quantity.subtract(used.getOrDefault(hold.id,ZERO)).max(ZERO);
            if ("Transit".equals(hold.kind)) transit=transit.add(left);
            else occupied.merge(hold.sourceId,left,BigDecimal::add);
        }
        // 内部批次不关联采购行，无在途预留，写入时本批次已锁定。
        if (lot.purchaseId==null) {
            var free=dao.balance(lot.id).subtract(occupied.getOrDefault(lot.id,ZERO))
                    .subtract(dao.cooperationPending(lot.id,cooperationDoc)).subtract(dao.stockPending(lot.id,stockDoc));
            return new LotCapacity(free,ZERO);
        }
        // 所有前序批次都先扣未过账的领料、退货、外协和库存单，不可把已经占用的空间再次分配给在途。
        BigDecimal free=ZERO;
        for (var batch:docs) {
            if (!"Inbound".equals(batch.kind)||!POSTED.equals(batch.status)||batch.id>lot.id) continue;
            var capacity=batch.beforeSupply.subtract(occupied.getOrDefault(batch.id,ZERO));
            if (batch.id.equals(lot.id)) free=capacity;
            else transit=transit.subtract(capacity.max(ZERO)).max(ZERO);
        }
        var onLot=transit.min(free.max(ZERO));
        return new LotCapacity(free.subtract(onLot),onLot);
    }

    /** 按库存来源选择预留池 -> 内部批次取本批子单 -> 采购批次保留原采购行的在途分配。 */
    private List<SupplyRecord> claims(SupplyRecord lot) {
        // 禁止以空采购主键把不同内部批次合为一个预留池。
        return lot.purchaseId == null ? dao.children(lot.id) : dao.reservations(lot.purchaseId);
    }

    /** 查询时不排除任何草稿或预留，已超配时可用数量显示为零。 */
    private BigDecimal available(SupplyRecord lot) {
        return reserved(lot,null,null,null).available().max(ZERO);
    }

    /** 对外协重算整单可用数 -> 只排除原外协单 -> 其他供货预留仍然有效。 */
    public BigDecimal cooperationAvailable(SupplyRecord lot, Long document) {
        // 仅供已按仓库授权选出的批次使用。
        return reserved(lot,null,document,null).available().max(ZERO);
    }

    /**
     * 用于已核验权限的物料批次，写入前调用方需先锁定该批次。
     * @param lot 已核验的物料批次
     * @param exceptStockDocumentId 整单重算时排除的原库存单主键，其他入口传空
     * @return 全部部门共用的可用数量，最低为零
     */
    public BigDecimal availableForStock(SupplyRecord lot,Long exceptStockDocumentId) {
        // 仅排除本库存单，保留全部供货与外协占用。
        return reserved(lot,null,null,exceptStockDocumentId).available().max(ZERO);
    }

    /** 锁定抵扣单 -> 核验本次可用额度和批次分摊 -> 返还本次领用的预留。 */
    private BigDecimal reservation(SupplyRecord r,SupplyRecord lot) {
        var hold=origin(r.reservationId,List.of("Hold","Transit"),true);
        check(demandKey(hold).equals(demandKey(r)) && Objects.equals(r.purchaseId,hold.purchaseId)
                && ("Transit".equals(hold.kind)||r.sourceId.equals(hold.sourceId)),"抵扣单与订单需求或批次不匹配");
        // 排除当前供货行，避免修改后重复占量。库存抵扣的剩余额度仅归本批。
        var used=sum(claims(lot).stream().filter(x->!r.id.equals(x.id)&&hold.id.equals(x.reservationId)));
        check(used.add(r.quantity).compareTo(hold.quantity)<=0,"抵扣单剩余数量不足");
        var capacity=reserved(lot,r.id,null,null);
        if ("Transit".equals(hold.kind)) {
            check(capacity.transit().compareTo(r.quantity)>=0,"本批次分配到的抵扣数不足");
        }
        return capacity.available().add(r.quantity);
    }

    /** 版本只保存已核验的生产用料快照。来源更新后须显式新建版本。 */
    private void snapshot(SupplyRecord r) {
        require(see("productItem","materials"));
        var source=materials.selectList(Wrappers.lambdaQuery(ProductItemMaterialEntity.class)
            .eq(ProductItemMaterialEntity::getItemId,r.styleId).orderByAsc(ProductItemMaterialEntity::getSortOrder,ProductItemMaterialEntity::getId));
        check(!source.isEmpty(),"当前款号没有用料");
        List<Map<String,String>> data=new ArrayList<>();
        for (var m:source) {
            check(!items(m.getMaterialId(),null).isEmpty(),"款号用料不可用");
            var v=new LinkedHashMap<String,String>();
            v.put("materialId",txt(m.getMaterialId()));
            v.put("quantity",txt(m.getQuantity()));
            v.put("unitName",m.getSnapshot()==null?"":txt(m.getSnapshot().getProcessUnit()));
            v.put("specName",txt(m.getSpecName()));
            v.put("colorNumber",txt(m.getColorNumber()));
            v.put("styleColor",txt(m.getStyleColor()));
            v.put("styleSize",txt(m.getStyleSize()));
            v.put("usageName",txt(m.getUsageName()));
            v.put("lossRate",txt(m.getLossRate()));
            data.add(v);
        }
        try { r.revision=json.writeValueAsString(data); }
        catch (java.io.IOException ex) {throw new IllegalStateException("用料快照保存失败",ex);}
    }
    private List<Map<String,String>> visibleRevision(SupplyRecord r) {
        try {
            List<Map<String,String>> data=json.readValue(r.revision,new TypeReference<>(){});
            for (var v:data) {
                var selected=items(Long.valueOf(v.get("materialId")),null);
                if (selected.isEmpty()) return List.of();
                var material=selected.getFirst();
                v.put("materialName",material.getName());
                v.put("materialCode",material.getCode());
                v.put("sourceVersion",txt(material.getVersion()));
                v.put("accessoryFlag",txt(material.getAccessoryFlag()));
            }
            return data;
        } catch (java.io.IOException ex) {throw new IllegalStateException("用料快照读取失败",ex);}
    }

    /** 按可见款号列出审核版本，替代审批作为可选方案，永不静默改原物料。 */
    public List<Option> versions(SupplyKind k,Long styleId) {
        require(k==Bom && allowed(Bom.permission+"transfer") && allowed(Bom.permission+"query")
                && allowed("order:productionorder:query") && see("productionOrder","productionBom")
                && see(Bom.resource,"number","status","name","styleId","revision") && see("productItem","materials"));
        check(!styles(styleId,null).isEmpty(),"款号不在授权范围内");
        var rows=dao.selectList(Wrappers.lambdaQuery(SupplyRecord.class).eq(SupplyRecord::getStyleId,styleId)
                .eq(SupplyRecord::getKind,"Bom").eq(SupplyRecord::getStatus,APPROVED)
                .orderByDesc(SupplyRecord::getCreateTime));
        var result=new ArrayList<Option>();
        for (var row:rows) {
            result.add(new Option(txt(row.id),label(row)));
            if (!substitutionAllowed()) continue;
            for (var sub:dao.children(row.id)) {
                if (!APPROVED.equals(sub.status)||!"Substitute".equals(sub.kind)) continue;
                var a=items(sub.originalId,null);
                var b=items(sub.materialId,null);
                if (!a.isEmpty()&&!b.isEmpty()) result.add(new Option(row.id+"/"+sub.id,
                        label(row)+" · "+a.getFirst().getName()+" → "+b.getFirst().getName()+" × "+
                                sub.quantity.stripTrailingZeros().toPlainString()));
            }
        }
        return result;
    }

    private boolean substitutionAllowed() {
        return allowed(Substitute.permission+"query") && see(Substitute.resource,"sourceId","originalId",
                "materialId","status","number","quantity") && see("supplyBomLine","materialId","quantity");
    }

    public List<Map<String,String>> transfer(SupplyKind k,Long styleId,Long id,Long substitute) {
        String selected=id+(substitute==null?"":"/"+substitute);
        require(versions(k,styleId).stream().anyMatch(v->v.value().equals(selected)));
        var bom=origin(id,List.of("Bom"),false);
        var sub=substitute==null?null:origin(substitute,List.of("Substitute"),false);
        require(see("productionOrderBom","itemId","materialId","quantity","accessoryFlag"));
        var result=revisionFields(bom,sub,true);
        check(!result.isEmpty(),"版本用料失效，请检查物料档案");
        return result;
    }

    private List<Map<String,String>> revisionFields(SupplyRecord r,SupplyRecord sub,boolean transfer) {
        var data=visibleRevision(r);
        for (var row:data) {
            if (sub!=null && txt(sub.originalId).equals(row.get("materialId"))) {
                var before=items(sub.originalId,null).getFirst();
                var after=items(sub.materialId,null).getFirst();
                check(Objects.equals(before.getProcessUnitId(),after.getProcessUnitId())
                        && before.getProcessUnitId()!=null,"替代物料工艺单位不一致，请先换算");
                var qty=new BigDecimal(row.get("quantity")).multiply(sub.quantity).stripTrailingZeros();
                check(qty.scale()<=8,"替代后的单耗超过订单精度，请核对系数");
                row.put("quantity",qty.toPlainString());
                row.put("materialId",txt(after.getId()));
                row.put("materialName",after.getName());
                row.put("materialCode",after.getCode());
                row.put("accessoryFlag",txt(after.getAccessoryFlag()));
                row.put("sourceVersion",txt(after.getVersion()));
                row.remove("specName");
                row.remove("colorNumber");
            }
            var source=MaterialArchive.of(Boolean.valueOf(row.get("accessoryFlag"))).resource;
            if (!see(source,"specifications")) row.remove("specName");
            if (!see(source,"colors")) row.remove("colorNumber");
            if (!see(source,"processUnitId")) row.remove("unitName");
            row.keySet().removeIf(key->!see("supplyBomLine",key) || (transfer&&!see("productionOrderBom",key)));
            if (transfer) {
                check(row.keySet().containsAll(List.of("materialId","quantity","accessoryFlag")),"缺少用料字段权限");
                row.put("itemId",txt(r.styleId));
                if (see("productionOrderBom","itemCode")) row.put("itemCode",styles(r.styleId,null).getFirst().getCode());
            }
        }
        return data;
    }

    /** 批次库存按仓库授权读取。禁止借库存查询返回其他部门的采购及入库单头。 */
    public Map<String,Object> inventory(SupplyKind kind,Long id,String keyword,Long warehouseId,int page,int size) {
        return inventory(kind,id,keyword,warehouseId,page,size,null);
    }
    public Map<String,Object> inventory(SupplyKind kind,Long id,String keyword,Long warehouseId,int page,int size,String extensionFilter) {
        var filter = filters(keyword, null, page, size);
        filter.setExtensionFilter(extensionFilter);
        var result = inventory(kind, id, warehouseId, filter);
        return Map.of("list", result.getList(), "total", result.getTotal());
    }

    /** 库存台账入口 -> 复核入库字段、仓库及物料范围 -> 仅在授权批次内筛选和分页。 */
    public PageResult<Map<String,Object>> inventory(SupplyKind kind, Long id, Long warehouseId, SupplyQueryDTO filter) {
        var page = filter.getPageNum();
        var size = filter.getPageSize();
        var keyword = filter.getKeyword();
        var extensionFilter = filter.getExtensionFilter();
        require(kind==Inbound && allowed(Inbound.permission+"inventory") && see(Inbound.resource,"warehouseId","materialId")
                && canReadWarehouse());
        check(size>0 && size<=500 && page>0,"分页范围无效");
        // 内部批次和采购批次按同一仓库授权与分页规则进入库存台账。
        var q=Wrappers.lambdaQuery(SupplyRecord.class).in(SupplyRecord::getKind, Inbound.name(), SupplyRecord.PROCESSED_LOT, SupplyRecord.STOCK_LOT)
                .eq(SupplyRecord::getStatus,POSTED).eq(id!=null,SupplyRecord::getId,id)
                .eq(warehouseId!=null,SupplyRecord::getWarehouseId,warehouseId);
        // 台账复用入库扩展字段，不能拿业务单据的状态、价格或其他条件试探内部库存批次。
        check(blank(filter.getStatus()) && filter.getOrderId() == null && filter.getScheduleLocked() == null
                && filter.getSourceType() == null && filter.getInspectionType() == null
                && filter.getStartDate() == null && filter.getEndDate() == null, "库存台账不支持该单据条件");
        var columns = List.of("materialId", "balance", "available", "unit", "warehouseId", "binId", "batch", "spec", "color");
        var headers = filter.applyHeaders(q, key -> columns.contains(key) && view(kind, key), columns);
        q.orderByDesc(SupplyRecord::getId);
        if (!blank(extensionFilter)) {
            require(allowed(Inbound.permission+"query"));
            pageFields.restrict(q, Inbound.resource, extensionFilter);
        }
        var empty = PageUtil.convert2PageResult(new Page<>(page, size), List.<Map<String,Object>>of());
        // 应用代办在绑定身份时已按双方仓库范围求交，批次查询与业务单据使用同一权限来源。
        var scope=resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY);
        if (scope.kind()!=ResolvedDataScope.Kind.ALL) {
            if (scope.warehouseIds().isEmpty()) return empty;
            // 分页前限制仓库，以免总数泄露范围外库存。
            q.in(SupplyRecord::getWarehouseId,scope.warehouseIds());
        }
        // 筛选和总数同样只使用可见物料。
        var materialMap=new HashMap<Long,MaterialItemEntity>();
        for (var type:MaterialArchive.values()) {
            if (!allowed(type.permission+"query") || !see(type.resource,"code","name")) continue;
            var source=Wrappers.lambdaQuery(MaterialItemEntity.class).select(MaterialItemEntity::getId,
                    MaterialItemEntity::getName,MaterialItemEntity::getCode,MaterialItemEntity::getAccessoryFlag)
                    .eq(MaterialItemEntity::getAccessoryFlag,type.accessory());
            items.selectList(scopes.query(source,type.scope,MaterialItemEntity::getDepartmentId))
                    .forEach(item->materialMap.put(item.getId(),item));
        }
        if (materialMap.isEmpty()) return empty;
        q.in(SupplyRecord::getMaterialId,materialMap.keySet());
        if (!blank(keyword)) {
            var ids=materialMap.values().stream().filter(i->txt(i.getName()).contains(keyword)||txt(i.getCode()).contains(keyword))
                    .map(MaterialItemEntity::getId).toList();
            if (ids.isEmpty()&&!view(kind,"batch")) return empty;
            q.and(group -> {
                if (!ids.isEmpty()) group.in(SupplyRecord::getMaterialId, ids);
                if (view(kind, "batch")) group.or().like(SupplyRecord::getBatch, keyword);
            });
        }
        var result = selectPage(q, filter, headers, rows -> inventoryRows(kind, rows, materialMap, false));
        return PageUtil.convert2PageResult(result, inventoryRows(kind, result.getRecords(), materialMap, id != null));
    }

    /** 逐项复核档案字段 -> 回显同一批次的库存及仓库；仅定位单一批次时加载流水。 */
    private List<Map<String,Object>> inventoryRows(SupplyKind kind, List<SupplyRecord> rows,
                                                   Map<Long, MaterialItemEntity> materialMap, boolean detail) {
        var records = new ArrayList<Map<String,Object>>();
        for (var r : rows) {
            var row=new LinkedHashMap<String,Object>();
            row.put("id",txt(r.id));
            var material=materialMap.get(r.materialId);
            String res=MaterialArchive.of(material.getAccessoryFlag()).resource;
            link(row,kind,"materialId",r.materialId,material.getCode()+" · "+material.getName());
            text(row,kind,"batch",r.batch);
            if (see(res,"specifications")) text(row,kind,"spec",r.spec);
            if (see(res,"colors")) text(row,kind,"color",r.color);
            if (see(res,"purchaseUnitId")) text(row,kind,"unit",r.unit);
            if (view(kind,"balance")) {
                text(row,kind,"balance",dao.balance(r.id));
                if (detail) row.put("movements",dao.history(r.id,true));
            }
            if (view(kind,"available")) text(row,kind,"available",available(r));
            records.add(row);
        }
        // 批次展示沿用入库单仓库、库位字段授权。
        bindStorage(kind, rows, records);
        return records;
    }
}
