package com.diluxue.diplus.boot.module.business.supply.service;

import com.diluxue.diplus.boot.module.business.stock.transport.service.TransportService;
import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.beans.factory.ObjectProvider;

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
import com.diluxue.diplus.boot.module.business.finance.tradefee.dao.TradeFeeDao;
import com.diluxue.diplus.boot.module.business.schedule.dao.ScheduleCapacityDao;
import com.diluxue.diplus.boot.module.business.schedule.domain.bo.ScheduleLineBO;
import com.diluxue.diplus.boot.module.business.schedule.domain.dto.ScheduleDTO;
import com.diluxue.diplus.boot.module.business.schedule.domain.vo.ScheduleCapacityVO;
import com.diluxue.diplus.boot.module.business.schedule.domain.entity.ScheduleCapacityEntity;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.enumeration.ApiEntryEnum;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.dict.dao.DictDataDao;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.cutting.service.CuttingService;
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
import com.diluxue.diplus.boot.module.business.stock.dao.StockLotDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.*;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.*;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationKind;
import com.diluxue.diplus.boot.module.business.cooperation.service.CooperationService;
import com.diluxue.diplus.boot.module.business.supply.domain.bo.MaterialMovementBO;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.supply.dao.SupplyDao;
import com.diluxue.diplus.boot.module.business.quality.service.QualityPlanService;
import com.diluxue.diplus.boot.module.business.supply.constant.InspectionType;
import com.diluxue.diplus.boot.module.business.supply.constant.InspectionSource;
import com.diluxue.diplus.boot.module.business.supply.constant.InboundMode;
import com.diluxue.diplus.boot.module.business.supply.domain.dto.InspectionBatchDTO;
import com.diluxue.diplus.boot.module.business.supply.domain.dto.ReservationBatchDTO;
import com.diluxue.diplus.boot.module.business.supply.domain.dto.AqlQueryDTO;
import com.diluxue.diplus.boot.module.business.supply.domain.vo.AqlVO;
import com.diluxue.diplus.boot.module.business.supply.domain.dto.DeliveryBatchDTO;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import com.diluxue.diplus.boot.module.business.supply.dao.DeliveryBarcodeDao;
import com.diluxue.diplus.boot.module.business.supply.dao.DeliverySignatureDao;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.DeliverySignatureEntity;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.DeliveryBarcodeEntity;
import com.diluxue.diplus.boot.module.business.supply.domain.dto.InspectionSearchDTO;
import com.diluxue.diplus.boot.module.business.supply.domain.dto.SupplyQueryDTO;
import com.diluxue.diplus.boot.module.business.supply.domain.vo.InspectionLinkVO;
import com.diluxue.diplus.boot.module.business.supply.domain.vo.InspectionStatisticsVO;
import com.diluxue.diplus.boot.module.business.supply.domain.vo.InspectionWorkbookVO;
import com.diluxue.diplus.boot.module.business.supply.domain.vo.InspectionOptionVO;
import com.diluxue.diplus.boot.module.business.supply.domain.vo.SupplyFields.Reference;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.base.module.support.file.service.FileService;
import com.diluxue.diplus.boot.module.system.user.dao.UserDao;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.stock.service.StockPeriodGuard;
import com.diluxue.diplus.boot.module.business.stock.service.StockLots;
import com.diluxue.diplus.boot.module.business.stock.service.StockKind;
import com.diluxue.diplus.boot.module.business.stock.service.StockCountPolicies;
import com.diluxue.diplus.boot.module.business.stock.service.StockService;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockUpdateDTO;
import com.diluxue.diplus.base.common.util.DateUtil;
import jakarta.annotation.Resource;
import org.springframework.beans.BeanUtils;
import org.apache.commons.lang3.StringUtils;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.*;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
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
import java.math.BigInteger;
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
    @Resource
    private ObjectProvider<TransportService> transport;
    @Resource
    private ObjectProvider<StockService> inspectionStock;
    /** 外协库存本身依赖供给单据，只有真实的外协流水需要反向复核。 */
    @Resource
    private ObjectProvider<CooperationService> movementCooperation;
    @Resource
    private ObjectProvider<StockLots> inspectionLots;

    /** 复核送货与采购来源字段 -> 锁后重读时核验已审状态 -> 返回授权单号和数量。 */
    public List<Option> transportDeliveries(SupplyKind kind, Long id, String keyword, boolean lock, boolean active) {
        // 新装运使用供应商送货单查询和原采购行权限，不接受其他供货品类。
        require(kind.delivery() && allowed(kind.permission + "query") && see(kind.resource, "number", "status",
                "purchaseId", "quantity") && canUseDeliverySource(kind, fields));
        if (id != null && lock) {
            // 送货单撤审和装运写入持有同一来源锁。
            require(APPROVED.equals(read(kind, id, true).status));
        }
        // 已失效或采购来源失权的送货单不能进入授权候选。
        return find(kind, id, keyword, APPROVED, 1, 50).getRecords().stream()
                .filter(row -> row.purchaseId != null && !transportPurchases(row.purchaseId, null, lock, active).isEmpty())
                .map(row -> new Option(txt(row.id), row.number, null, plain(row.quantity))).toList();
    }

    /** 按采购行所属权限和记录范围筛选 -> 写入时锁采购单 -> 返回可用于空运的行键和归属。 */
    public List<Option> transportPurchases(Long id, String keyword, boolean lock, boolean active) {
        // 先限定采购与物料范围，再复核来源指定仓。保留原撤销守卫使用的父单键。
        var options = includeReferences() && !lock ? new LinkedHashMap<Long, Option>() : null;
        var source = orderLines(null, id, keyword, lock, options);
        if (source.isEmpty()) return List.of();
        var headers = orders.selectByIds(source.stream().map(OrderLineEntity::getOrderId).distinct().toList()).stream()
                .filter(order -> transportWarehouse(order, lock, active))
                .collect(Collectors.toMap(TradeOrderEntity::getId, Function.identity()));
        return source.stream().filter(line -> headers.containsKey(line.getOrderId())).map(line -> {
            // 仓库复核后的单头仍须与本次已授权的采购类别及明细归属相同。
            var header = headers.get(line.getOrderId());
            var option = options == null ? null : options.get(line.getId());
            var keys = option == null ? null : option.referenceKeys();
            if (keys != null && !OrderKind.valueOf(header.getKind()).resource.equals(keys.get("purchaseId").source())) keys = null;
            return new Option(txt(line.getId()), lineLabel(line, header), txt(line.getOrderId()), plain(line.getQuantity()), keys);
        }).toList();
    }

    /** 空运和独立物测共用。先核对采购仓字段权和查询范围 -> 写入另核对操作仓，逆向允许停用仓释放。 */
    public boolean transportWarehouse(TradeOrderEntity order, boolean lock, boolean active) {
        // 没有指定仓库的旧采购沿用原采购范围。
        if (blank(order.getWarehouse())) return true;
        if (!fields.canView(OrderKind.valueOf(order.getKind()).resource, "warehouse")) return false;
        if (!lock) return transitWarehouses.visiblePurchaseWarehouse(order.getWarehouse());
        return transitWarehouses.requirePurchaseWarehouse(order.getWarehouse(), active) != null;
    }

    /** 撤销采购状态前 -> 与空运申请共锁采购单 -> 持锁检查下游，避免等待期间新建引用。 */
    public void lockTransportPurchase(Long id) {
        // 采购服务已检查原单范围。
        check(dao.lockOrder(id) != null, "采购来源已变更");
    }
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

    /** 与进口费用共用采购入库单锁，防止冲销后仍保留有效费用。 */
    @Resource
    private TradeFeeDao tradeFeeDao;

    /** 采购入退、生产领退和补料必须与仓库月结在同一把锁上串行。 */
    @Resource
    private StockPeriodGuard stockPeriods;
    /** 真实采购、生产关联及收发仓均从已锁定来源取得。 */
    @Resource
    private WarehouseMaterialPolicies warehouseMaterialPolicies;
    @Resource
    @org.springframework.context.annotation.Lazy
    private StockReferences transitWarehouses;
    /** 与库存预警共用按采购行、实存批次、已领用量核算的净在途。 */
    @Resource
    private StockLotDao reservationLots;
    /** 库存服务会读取本服务的批次余额，仅在转拨时解析依赖。 */
    @Resource
    @org.springframework.context.annotation.Lazy
    private ReservationAllot reservationAllot;
    /** 编排送货转收货、质检合格入库并消费既有物料超数控制。 */
    @Resource
    private DeliveryAutomationService deliveryAutomation;
    @Resource
    @org.springframework.context.annotation.Lazy
    private CuttingService cutting;
    @Resource
    private SnowflakeIdGenerator deliveryEvents;
    @Resource
    private DeliveryBarcodeDao deliveryBarcodes;
    @Resource
    private DeliverySignatureDao signatureDetails;
    @Resource
    private DeliverySignatureGuard deliverySignatures;

    private final SupplyDao dao;

    /** 已审科目共用科目引用列作为上级。锁当前行 -> 沿父链逐一加锁防环 -> 条件更新并登记原科目履历。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String moveSubject(Long id, Integer version, Long parentId) {
        // 仅公司可查、可编辑且具备独立层级操作授权的用户可以调整。
        require(allowed(Subject.permission + "query") && allowed(Subject.permission + "update")
                && allowed(Subject.permission + "hierarchy") && see(Subject.resource, "parentId", "status", "number", "name"));
        fields.requireEdit(Subject.resource, "parentId");
        // 按锁后版本核对，历史停用节点不允许新挂接。
        var current = read(Subject, id, true);
        check(APPROVED.equals(current.status) && version.equals(current.version), "科目状态或版本已变化");
        check(!Objects.equals(current.subjectId, parentId), "科目上级没有变化");
        // 祖先锁序冲突由数据库回滚，不能把同一节点同时挂在其子树下。
        var visited = new HashSet<Long>();
        visited.add(id);
        for (Long cursor = parentId; cursor != null;) {
            check(visited.add(cursor), "不能把科目挂在自身或下级");
            var parent = read(Subject, cursor, true);
            check(APPROVED.equals(parent.status), "上级科目未审核或已停用");
            cursor = parent.subjectId;
        }
        // 独立补丁避免修改供货记录中不属于科目的其他列。
        var patch = new SupplyRecord();
        patch.version = version;
        RequestUtil.verifyCurrentSession();
        check(dao.update(patch, Wrappers.lambdaUpdate(SupplyRecord.class)
                .eq(SupplyRecord::getId, id).eq(SupplyRecord::getKind, Subject.name())
                .eq(SupplyRecord::getStatus, APPROVED).set(SupplyRecord::getSubjectId, parentId)) == 1, "科目调整冲突");
        // 层级操作沿用单据已有事件表，历史仅含动作与时间。
        current.version = patch.version;
        check(dao.event(deliveryEvents.nextLongId(), current, "调整上级", BigDecimal.ZERO,
                RequestUtil.getRequestUserId(), DateUtil.now()) == 1, "科目履历登记失败");
        return id.toString();
    }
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
    /** 每个追溯方向最多返回一百张可见单据，来源授权分段沿用同一上限。 */
    private static final int LINK_LIMIT = 100;
    /** 来源单号、送货赠量和物料条码均沿供货单据追溯，物料或采购前检不适用。 */
    private static final Set<SupplyKind> BARCODE_DOCUMENTS = Set.of(Receipt, Inbound, Reject, Return);

    public record Command(Long id, Integer version, @AuditField(policy = AuditFieldPolicy.IGNORE) Map<String,String> values,
                          @com.diluxue.diplus.base.module.support.audit.security.AuditField(
                                  policy=com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
                          Map<String,List<String>> extensions,
                          @AuditField(policy = AuditFieldPolicy.IGNORE)
                          @jakarta.validation.constraints.PositiveOrZero
                          @com.diluxue.diplus.base.common.json.annotation.SerializeAsString Long expectedPlanId) {
        /** 未经过预览的内部操作没有预期版本，仍由服务端按真实来源选版。 */
        public Command(Long id, Integer version, Map<String,String> values, Map<String,List<String>> extensions) {
            this(id, version, values, extensions, null);
        }
    }
    /**
     * @param value 表单原始选择值，保留明细行键
     * @param label 本人可见的单号或档案信息
     * @param batch 已授权批次
     * @param remaining 可转数量
     * @param referenceKeys 供管理端显示来源扩展列的只读主表引用
     */
    public record Option(String value, String label, String batch, String remaining,
                         @JsonInclude(JsonInclude.Include.NON_EMPTY) @AuditField(policy = AuditFieldPolicy.IGNORE)
                         @Schema(hidden = true)
                         Map<String, Reference> referenceKeys) {
        /** 保留原有批次和余量选项构造方式。 */
        public Option(String value, String label, String batch, String remaining) { this(value, label, batch, remaining, null); }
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
        // 生产用料的关联主键、标签、筛选和导出都必须服从采购行及生产来源的字段权限。
        if (k.delivery() && "demand".equals(key)) {
            var type = k == AccessoryDelivery ? OrderKind.ACCESSORY_PURCHASE : OrderKind.FABRIC_PURCHASE;
            return fields.canView(k.resource, "purchaseId") && fields.canView(type.resource + "Line", "productionNo")
                    && allowed("order:materialplan:query")
                    && see("materialPlanLine", "itemId", "itemName", "sourceOrderNo", "plannedQty", "remainingQty");
        }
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

    /**
     * 只给已通过管理端鉴权的交互请求返回主键。开放应用和后台任务沿用原响应。
     * @return 当前请求能否附带只读来源引用
     */
    private static boolean includeReferences() {
        return RequestUtil.getInterfaceEntry() == ApiEntryEnum.ADMIN && RequestUtil.getOpenAccount() == null;
    }

    /**
     * 使用原字段名索引来源 -> 保留主表键字符串精度。调用方先复核标签、原字段与来源范围。
     * @param field 已授权的业务字段
     * @param source 已在业务查询中核定的来源资源
     * @param id 同次查询核实的主表键
     * @return 无权或来源缺失时省略
     */
    private static Map<String, Reference> referenceKeys(String field, String source, Object id) {
        if (!includeReferences() || blank(source) || blank(txt(id))) return null;
        return Map.of(field, new Reference(source, txt(id)));
    }

    /**
     * 先复核本行可见值 -> 逐项附加真实来源。只在本行新建的投影中操作，不能从原始提交取引用。
     * @param output 当前请求中单独生成的供货行
     * @param field 已成功投影的关联字段，供方为可见文字
     * @param source 已授权来源模块
     * @param id 已授权来源主表键
     */
    private static void reference(Map<String, Object> output, String field, String source, Object id) {
        if (blank(txt(output.get(field))) || !"party".equals(field) && blank(txt(output.get(field + "Label")))) return;
        // 无引用时不创建空映射，撤权不会留下空记录或字段名。
        var value = referenceKeys(field, source, id);
        if (value == null) return;
        // referenceKeys 仅在此处生成，始终是当前服务新建的字段到只读来源的映射。
        @SuppressWarnings("unchecked")
        var keys = (Map<String, Reference>) output.computeIfAbsent("referenceKeys", ignored -> new LinkedHashMap<String, Reference>());
        keys.putAll(value);
    }

    /** 核实实际档案类别 -> 类别缺失时绝不将辅料回退为面料。 */
    private static String materialResource(MaterialItemEntity item) {
        return item.getAccessoryFlag() == null ? null : MaterialArchive.of(item.getAccessoryFlag()).resource;
    }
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

    /** 送货按自然月整体关期，不能由某部门代替全公司部分结账。仅返回有权核对的单据数。 */
    public int deliveryMonth(LocalDate start, boolean first, boolean close) {
        // 面辅料分别核对来源及送货日期、状态字段。草稿必须在结账前处理。
        int total = 0;
        for (var kind : List.of(FabricDelivery, AccessoryDelivery)) {
            require(allowed(kind.permission + "query") && see(kind.resource, "bizDate", "status", "purchaseId")
                    && canUseDeliverySource(kind, fields));
            // 首结不允许跳过以前的有效送货单。
            if (first) check(!dao.exists(Wrappers.lambdaQuery(SupplyRecord.class).eq(SupplyRecord::getKind, kind.name())
                    .in(SupplyRecord::getStatus, ACTIVE).lt(SupplyRecord::getBizDate, start)), "请从首个有效送货月开始月结");
            // 总数只用于与写范围交叉校验，任何越权记录都不返回计数。
            var query = Wrappers.lambdaQuery(SupplyRecord.class).eq(SupplyRecord::getKind, kind.name())
                    .ge(SupplyRecord::getBizDate, start).lt(SupplyRecord::getBizDate, start.plusMonths(1))
                    .in(SupplyRecord::getStatus, ACTIVE);
            long count = dao.selectCount(query);
            // 分段检查送货、采购、物料范围，避免使用本人关联查看授权做月结。
            var scoped = scopes.query(query.select(SupplyRecord::getId, SupplyRecord::getStatus, SupplyRecord::getPartyId)
                    .orderByAsc(SupplyRecord::getId), kind.scope, SupplyRecord::getDepartmentId, SupplyRecord::getCreateBy);
            long offset = 0;
            boolean pending = false;
            while (offset < count) {
                // 只把本批主键交给来源授权服务，禁止传空集合回查全部记录。
                var visible = dao.selectPage(new Page<>(offset / 500 + 1, 500, false), scoped).getRecords();
                require(!visible.isEmpty());
                var ids = visible.stream().map(row -> row.id).toList();
                require(deliveryIds(kind, ids).size() == ids.size());
                var parties = visible.stream().map(row -> row.partyId).collect(Collectors.toSet());
                require(!parties.contains(null) && suppliers.suppliers(false, false, parties).size() == parties.size());
                pending |= visible.stream().anyMatch(row -> !APPROVED.equals(row.status));
                offset += visible.size();
                require(visible.size() == 500 || offset == count);
            }
            require(offset == count);
            if (close) check(!pending, "本月有未审核送货单，请先审核或作废");
            total = Math.addExact(total, Math.toIntExact(count));
        }
        return total;
    }

    /** 按采购行加载送货批次，以所有部门的有效收货计算余额，不泄露其他部门的单号。 */
    private List<Option> deliveryOptions(Long purchase, String search) {
        require(allowed(Receipt.permission + "transfer") && see(Receipt.resource, "batch", "purchaseId", "quantity"));
        if (purchase == null) return List.of();
        var source = orderLines(false, purchase, null, false);
        if (source.isEmpty()) return List.of();
        var line = source.getFirst();
        var kind = Boolean.TRUE.equals(items.accessory(line.getItemId())) ? AccessoryDelivery : FabricDelivery;
        if (!allowed(kind.permission + "query") || !canUseDeliverySource(kind, fields)
                || !see(kind.resource, "number", "status", "quantity", "materialId", "purchaseId", "batch")) {
            return List.of();
        }
        // 候选与转单使用同一个采购主体，避免供应商停用或采购变更后仍能选择旧送货。
        var head = orders.selectById(line.getOrderId());
        var expected = kind == AccessoryDelivery ? OrderKind.ACCESSORY_PURCHASE : OrderKind.FABRIC_PURCHASE;
        if (head == null || !expected.name().equals(head.getKind()) || head.getPartyId() == null
                || "PENDING".equals(head.getAdjustmentStatus())
                || suppliers.suppliers(false, true, Set.of(head.getPartyId())).isEmpty()) return List.of();
        var query = Wrappers.lambdaQuery(SupplyRecord.class)
                .eq(SupplyRecord::getKind, kind.name()).eq(SupplyRecord::getPurchaseId, purchase)
                .eq(SupplyRecord::getPartyId, head.getPartyId())
                .eq(SupplyRecord::getPurchaseOrderId, line.getOrderId()).eq(SupplyRecord::getMaterialId, line.getItemId())
                .eq(SupplyRecord::getStatus, APPROVED).and(!blank(search), q -> {
                    // 跟单匹配按完整条码关联，原送货单号仍可模糊匹配。
                    q.like(SupplyRecord::getNumber, search);
                    if (view(kind, "deliveryBarcode") && view(Receipt, "materialBarcode")) {
                        q.or().eq(SupplyRecord::getDeliveryBarcode, search);
                    }
                })
                .orderByDesc(SupplyRecord::getId);
        var visible = dao.selectList(scopes.query(query, kind.scope, SupplyRecord::getDepartmentId, SupplyRecord::getCreateBy));
        if (visible.isEmpty()) return List.of();
        // 同一采购行的直收与转收都占用收货上限。规则收紧后，不能继续提示原送货的全部余量。
        var claims = dao.reservations(purchase);
        var cap = deliveryAutomation.overageEnabled()
                ? deliveryAutomation.limit(line, expected.resource + "Line") : line.getQuantity();
        var unreceived = cap.subtract(sum(claims.stream().filter(row -> Receipt.name().equals(row.kind))));
        if (unreceived.signum() <= 0) return List.of();
        // 单批剩余还要扣除已经转来的收货，不因其他送货有余量而扩大本批数量。
        var rows = claims.stream()
                .filter(row -> Receipt.name().equals(row.kind) && row.sourceId != null)
                .collect(java.util.stream.Collectors.groupingBy(row -> row.sourceId));
        var result = new ArrayList<Option>();
        for (var delivery : visible) {
            var remaining = DeliveryClaims.remaining(delivery, rows.getOrDefault(delivery.id, List.of())).min(unreceived);
            if (remaining.signum() > 0) result.add(new Option(txt(delivery.id), delivery.number, delivery.batch, plain(remaining),
                    referenceKeys("sourceId", kind.resource, delivery.id)));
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
        if (input.allocation() != null) {
            // 分配是单独授权的操作，必须在同一事务重新按原始权重计算。
            require(allowed(kind.permission + "allocate") && view(kind, "quantity"));
            var ratios = input.rows().stream().map(row -> row.values().get("quantity")).map(value -> {
                // 仅接受十进制权重，避免浮点数与指数形式改变分摊。
                check(value != null && value.matches("[0-9]{1,14}([.][0-9]{1,10})?"), "请输入有效分配比例");
                return new BigDecimal(value);
            }).toList();
            var quantities = DeliveryClaims.distribute(new BigDecimal(input.allocation()), ratios);
            // 一行一张送货单，仍走原单号、动态字段和采购行锁。
            var result = new ArrayList<String>();
            for (var row : input.rows()) {
                var values = new LinkedHashMap<>(row.values());
                values.put("quantity", plain(quantities.get(result.size())));
                result.add(execute(kind, "add", new Command(null, null, values, row.extensions())));
            }
            return result;
        }
        return input.rows().stream().map(row -> execute(kind, "add", row)).toList();
    }
    /** 核对版本来源权限 -> 锁定当前阶段内的独立款 -> 按锁内状态决定是否可带入用料。 */
    private void lockRevisionStyle(Long styleId) {
        require(styleId != null && allowed("product:item:query") && see("productItem", "code", "name"));
        // 与款号主档写入共用行锁，避免两次查询之间发生转款、停用或改挂套装。
        var locked = styles.lockItems(List.of(styleId), resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM));
        check(locked.size() == 1 && styleId.equals(locked.getFirst().getId())
                && Boolean.FALSE.equals(locked.getFirst().getDisabledFlag()) && locked.getFirst().getOwnerSetId() == null,
                "款号不可用");
    }

    private List<ProductItemEntity> styles(Long id,String search) {
        if (!allowed("product:item:query") || !see("productItem","code","name")) return List.of();
        var q=Wrappers.lambdaQuery(ProductItemEntity.class).eq(id!=null,ProductItemEntity::getId,id)
            .eq(ProductItemEntity::getDisabledFlag,false).isNull(ProductItemEntity::getOwnerSetId)
            .and(!blank(search),t -> t.like(ProductItemEntity::getName,search).or().like(ProductItemEntity::getCode,search))
            .orderByDesc(ProductItemEntity::getId);
        return styles.selectList(scopes.query(q,DataScopeTypeEnum.PRODUCT_ITEM,ProductItemEntity::getDepartmentId));
    }

    /**
     * 对本页已通过生产订单范围及物料档案检查的配码行回填赠量。
     * 检查开关和计划字段 -> 分面辅料核实送货、采购与来源权限 -> 按可见批次汇总，撤审自动移除。
     * @param demand 订单物料计划展开的逐行明细，不允许以合并行或名称反推来源
     */
    public void fillDeliveryGifts(List<MaterialPlanLineVO> demand) {
        // 该值是独立的只读统计，不参与采购抵扣、应付或实收数量计算。
        if (demand.isEmpty() || !see("materialPlanLine", "deliveryGiftQty", "unitName", "accessoryFlag")
                || !automation.get(DeliveryPolicies.DELIVERY_GIFT)) return;
        for (var kind : List.of(FabricDelivery, AccessoryDelivery)) {
            // 只要任意来源字段撤权，整个对应类别均不返回该列，不能以零代替隐藏数据。
            if (!allowed(kind.permission + "query") || !view(kind, "demand") || !canUseDeliverySource(kind, fields)
                    || !see(kind.resource, "giftQuantity", "status", "unit", "materialId", "quantity")) continue;
            // 订单、BOM 和配码行构成唯一来源，无法确认计划单位时不折算。
            var targets = demand.stream().filter(line -> Boolean.valueOf(kind == AccessoryDelivery).equals(line.getAccessoryFlag())
                            && !blank(line.getUnitName()) && line.getSourceLineIds().size() == 1)
                    .collect(Collectors.toMap(this::demandKey, Function.identity()));
            if (targets.isEmpty()) continue;
            // 每个授权范围单独取数，避免按批次逐条查询采购或档案。
            fillVisibleGifts(kind, targets);
        }
    }

    /**
     * 初始化可见行 -> 按送货和采购各自范围取数 -> 只累计仍匹配供应商、实际用料和单位的已审核记录。
     * @param kind 仅面料或辅料送货
     * @param targets 当前类型可见的订单计划行
     */
    private void fillVisibleGifts(SupplyKind kind, Map<String, MaterialPlanLineVO> targets) {
        // 有权但本次尚无有效赠量的配码行可参与同一 BOM 内的精确求和。
        targets.values().forEach(line -> line.setDeliveryGiftQty(ZERO));
        // 限定生产单和已审送货，避免把收货、入库再次投影回原用料。
        var orderIds = targets.values().stream().map(MaterialPlanLineVO::getSourceOrderId).collect(Collectors.toSet());
        var query = Wrappers.lambdaQuery(SupplyRecord.class)
                .select(SupplyRecord::getOrderId, SupplyRecord::getBomId, SupplyRecord::getStyleLineId, SupplyRecord::getMaterialId,
                        SupplyRecord::getPartyId, SupplyRecord::getPurchaseOrderId, SupplyRecord::getPurchaseId,
                        SupplyRecord::getUnit, SupplyRecord::getGiftQuantity)
                .in(SupplyRecord::getOrderId, orderIds).eq(SupplyRecord::getKind, kind.name())
                .eq(SupplyRecord::getStatus, APPROVED).gt(SupplyRecord::getGiftQuantity, ZERO)
                .isNotNull(SupplyRecord::getPurchaseId).isNotNull(SupplyRecord::getPurchaseOrderId).isNotNull(SupplyRecord::getPartyId);
        // 只读统计仍按来源单自身部门及创建人授权。
        var deliveries = dao.selectList(scopes.query(query, kind.scope, SupplyRecord::getDepartmentId));
        if (deliveries.isEmpty()) return;
        // 历史停用供应商可以回查，已丢失访问范围的来源一律排除。
        var parties = deliveries.stream().map(SupplyRecord::getPartyId).collect(Collectors.toSet());
        var visible = suppliers.suppliers(false, false, parties).stream().map(option -> option.getValue()).collect(Collectors.toSet());
        if (visible.isEmpty()) return;
        // 按真实采购单类别过滤单头和供应商，采购行不能借其他单头的可见性进入统计。
        var purchase = kind == AccessoryDelivery ? OrderKind.ACCESSORY_PURCHASE : OrderKind.FABRIC_PURCHASE;
        var heads = Wrappers.lambdaQuery(TradeOrderEntity.class).select(TradeOrderEntity::getId, TradeOrderEntity::getPartyId)
                .in(TradeOrderEntity::getId, deliveries.stream().map(SupplyRecord::getPurchaseOrderId).collect(Collectors.toSet()))
                .in(TradeOrderEntity::getPartyId, visible).eq(TradeOrderEntity::getKind, purchase.name())
                .in(TradeOrderEntity::getStatus, APPROVED, "FINANCED");
        // 采购单头与明细共用记录范围，仅加载通过范围核验的单头所属行。
        var owners = orders.selectList(scopes.query(heads, purchase.scope, TradeOrderEntity::getDepartmentId)).stream()
                .collect(Collectors.toMap(TradeOrderEntity::getId, TradeOrderEntity::getPartyId));
        if (owners.isEmpty()) return;
        // 沿用采购行现有的配码分摊 JSON 解析，不能只按订单和物料名称归集。
        var sources = lines.selectList(Wrappers.lambdaQuery(OrderLineEntity.class).in(OrderLineEntity::getOrderId, owners.keySet())
                        .in(OrderLineEntity::getId, deliveries.stream().map(SupplyRecord::getPurchaseId).collect(Collectors.toSet())))
                .stream().collect(Collectors.toMap(OrderLineEntity::getId, Function.identity()));
        // 无效关联不向目标提供数量，其他批次仍按可见范围累计。
        for (var delivery : deliveries) {
            if (delivery.partyId.equals(owners.get(delivery.purchaseOrderId))) {
                // 逐批进行配码与用量单位复核，保留十位小数。
                addDeliveryGift(targets.get(demandKey(delivery)), delivery, sources.get(delivery.purchaseId));
            }
        }
    }

    /** 核对送货采购归属、物料、单位及配码份额 -> 只累加仍可追溯到本计划行的赠量。 */
    static void addDeliveryGift(MaterialPlanLineVO target, SupplyRecord delivery, OrderLineEntity purchase) {
        // 配码未命中、无采购权限、料号或单位不一致时，不能把其他配码的赠量记入本行。
        if (target == null || purchase == null || !Objects.equals(delivery.purchaseOrderId, purchase.getOrderId())
                || !Objects.equals(delivery.materialId, target.getItemId()) || !Objects.equals(delivery.unit, target.getUnitName())
                || !Objects.equals(delivery.unit, purchase.getUnitName()) || !purchaseDemandMatches(purchase, target)) return;
        // 只修改本次查询结果，不改写冻结 BOM 或任何原单。
        target.setDeliveryGiftQty(target.getDeliveryGiftQty().add(delivery.giftQuantity));
    }

    /** 通过原采购行取得订单用料 -> 复核实际配码及分摊值，不允许跨订单引用。 */
    private List<Option> deliveryDemand(SupplyKind kind, OrderLineEntity purchase, String keyword) {
        // 旧采购没有明确生产单和用料时，不按物料名称推定关联。
        if (purchase.getSourceOrderId() == null || purchase.getSourceBomId() == null) return List.of();
        var expected = kind == AccessoryDelivery ? OrderKind.ACCESSORY_PURCHASE : OrderKind.FABRIC_PURCHASE;
        require(view(kind, "purchaseId") && see(expected.resource + "Line", "productionNo"));
        // 与收货复用同一明细键判断，权限仍以当前送货入口为准。
        return transferableDemand(kind, purchase.getSourceOrderId(), keyword).stream()
                .filter(line -> purchaseDemandMatches(purchase, line))
                .map(line -> new Option(demandKey(line), line.getSourceOrderNo() + " · " + line.getItemName()
                        + " · " + plain(line.getPlannedQty()))).toList();
    }

    /** 送货草稿绑定订单用料 -> 核对生产单和采购明细的真实来源 -> 验证物料与配码一致。 */
    private void validateDeliveryDemand(SupplyKind kind, SupplyRecord row, OrderLineEntity purchase) {
        // 按生产单授权范围锁定，不能用请求体的生产单主键直接锁其他部门记录。
        require(view(kind, "demand") && allowed("order:materialplan:query"));
        var source = Wrappers.lambdaQuery(TradeOrderEntity.class).eq(TradeOrderEntity::getId, row.orderId)
                .eq(TradeOrderEntity::getKind, OrderKind.PRODUCTION_ORDER.name());
        require(orders.exists(scopes.query(source, OrderKind.PRODUCTION_ORDER.scope, TradeOrderEntity::getDepartmentId))
                && dao.lockOrder(row.orderId) != null);
        // 原采购已指向明确的生产用料时不能换绑其他采购需求。
        check(deliveryDemand(kind, purchase, null).stream().anyMatch(option -> demandKey(row).equals(option.value())),
                "请选择原采购明细关联的订单用料");
    }

    /** 锁定送货 -> 确认独立动作权、版本、状态和源档可见性。 */
    private SupplyRecord deliveryTarget(SupplyKind kind, DeliveryBatchDTO.Target input, String action, String status) {
        // 所有专用操作都复核送货类别，拒绝通过受控供货通用路径跨类执行。
        require(kind.delivery() && allowed(kind.permission + action) && allowed(kind.permission + "query")
                && canUseDeliverySource(kind, fields) && see(kind.resource, "number", "status", "purchaseId", "quantity", "batch"));
        var row = read(kind, input.id(), true);
        check(input.version().equals(row.version) && status.equals(row.status), "送货状态或版本已变化，请刷新");
        // 撤销只要求原档及记录范围可见，供应商停用不能令历史签收无法处理。
        require(row.partyId != null && !suppliers.suppliers(false, !"unsign".equals(action), Set.of(row.partyId)).isEmpty());
        if (!"unsign".equals(action)) {
            // 在新动作前重读采购行，禁止调整审批期间换挂来源或跨供货方签收。
            var current = new SupplyRecord();
            current.purchaseId = row.purchaseId;
            var purchase = order(current, false);
            require(Objects.equals(current.purchaseOrderId, row.purchaseOrderId)
                    && Objects.equals(current.materialId, row.materialId) && Objects.equals(current.partyId, row.partyId));
            if (row.bomId != null) validateDeliveryDemand(kind, row, purchase);
        }
        return row;
    }

    /** 同事务核对锁期和版本 -> 限定类别、状态和可操作范围 -> 记一笔不改变实存的供货事件。 */
    private String recordDeliveryAction(SupplyKind kind, SupplyRecord row, String action) {
        // 持锁检查送货期间，关闭期间不允许签收或重新发码。
        stockPeriods.requireDeliveryOpen(row.bizDate);
        RequestUtil.verifyCurrentSession();
        // 使用完整的锁内实体保留其他可空列，乐观锁插件负责递增。
        var where = Wrappers.lambdaUpdate(SupplyRecord.class).eq(SupplyRecord::getKind, kind.name())
                .eq(SupplyRecord::getId, row.id).eq(SupplyRecord::getStatus, row.status);
        row.setUpdateTime(null);
        check(dao.update(row, scopes.update(where, kind.scope, SupplyRecord::getDepartmentId)) == 1,
                "送货单据已变化或无操作权限");
        // 历史记录与主单版本共同保证同一操作不会重复占量。
        check(dao.event(deliveryEvents.nextLongId(), row, action, ZERO, RequestUtil.getRequestUserId(), DateUtil.now()) == 1,
                "送货操作记录失败");
        return txt(row.id);
    }

    /** 按入库和来源单据范围核对可签收批次 -> 限定真实入库、仓库权限和完整送货路径。 */
    private boolean deliveryLotAccess(SupplyRecord shipment, SupplyRecord lot) {
        // 红单和其他采购批次不能借同批号混入。
        if (!Inbound.name().equals(lot.kind) || !POSTED.equals(lot.status)
                || !DeliveryAutomationService.samePurchaseBatch(shipment, lot) || !canReadWarehouse()
                || !includes(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE), lot.warehouseId)
                || !includes(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY), lot.warehouseId)) return false;
        if (find(Inbound, lot.id, null, null, 1, 1).getRecords().isEmpty()) return false;
        // 未检可直接追至收货，合格与特采必须另有真实且可见的检验单。
        var source = dao.selectById(lot.sourceId);
        if (source == null) return false;
        if (Inbound.sources.contains(source.kind)) {
            var quality = valueOf(source.kind);
            if (!allowed(quality.permission + "query") || !see(quality.resource, "status", "sourceId")
                    || !APPROVED.equals(source.status) || !InspectionSource.receipt(source.sourceType)
                    || find(quality, source.id, null, null, 1, 1).getRecords().isEmpty()) return false;
            source = dao.selectById(source.sourceId);
        }
        // 一律核对来源主键，不能按单号相近或批号近似匹配。
        return source != null && Receipt.name().equals(source.kind) && APPROVED.equals(source.status)
                && shipment.id.equals(source.sourceId) && Objects.equals(lot.warehouseId, source.warehouseId)
                && !find(Receipt, source.id, null, null, 1, 1).getRecords().isEmpty();
    }

    /** 校验送货、收货、入库记录及来源字段查看权 -> 无权时禁止通过选择和签收推断批次。 */
    private void requireDeliverySign(SupplyKind kind, String action) {
        // 独立核实各入口，不从签收权推算上游或目标单据授权。
        require(kind.delivery() && allowed(kind.permission + "query") && allowed(kind.permission + action)
                && see(kind.resource, "signed", "number", "status", "purchaseId", "quantity", "batch")
                && allowed(Receipt.permission + "query") && see(Receipt.resource, "status", "sourceId", "warehouseId")
                && allowed(Inbound.permission + "query") && see(Inbound.resource, "number", "status", "sourceId",
                "warehouseId", "materialId", "purchaseId", "quantity", "batch"));
    }

    /** 按签收权限筛选 -> 只返回尚未签收的可操作批次。 */
    public List<Option> deliveryLots(SupplyKind kind, Long id) {
        // 送货已部分签收时可以继续签收其他入库单。
        return deliveryLots(kind, id, false);
    }

    /** 按撤签权限筛选 -> 只返回仍有有效签收的可操作批次。 */
    public List<Option> signedDeliveryLots(SupplyKind kind, Long id) {
        // 草稿关联和其他仓库的入库单不出现在候选中。
        return deliveryLots(kind, id, true);
    }

    /** 读取已审核送货 -> 按签收关系划分候选 -> 过滤真实来源和可操作仓库 -> 返回授权批次及实收量。 */
    private List<Option> deliveryLots(SupplyKind kind, Long id, boolean signed) {
        // 新签收和撤签的动作权限不可互相替代。
        requireDeliverySign(kind, signed ? "unsign" : "sign");
        // 先限定送货记录范围，再读取所属签收关系。
        var row = read(kind, id, false);
        check(APPROVED.equals(row.status), "请选择已审核的送货单");
        // 真实入库主键区分同一批号下的多次入库。
        var registered = signatures(row.id).stream().map(DeliverySignatureEntity::getId).toList();
        if (signed && registered.isEmpty()) return List.of();
        // 仅加载同采购行、同批次的已过账入库。
        var query = Wrappers.lambdaQuery(SupplyRecord.class).eq(SupplyRecord::getKind, Inbound.name())
                .eq(SupplyRecord::getStatus, POSTED).eq(SupplyRecord::getPurchaseId, row.purchaseId)
                .eq(SupplyRecord::getBatch, row.batch).in(signed, SupplyRecord::getId, registered)
                .notIn(!signed && !registered.isEmpty(), SupplyRecord::getId, registered)
                .orderByDesc(SupplyRecord::getCreateTime, SupplyRecord::getId);
        // 只展示有权追溯到当前送货的实物，跨部门不可推断。
        return dao.selectList(scopes.query(query, Inbound.scope, SupplyRecord::getDepartmentId)).stream()
                .filter(lot -> deliveryLotAccess(row, lot))
                .map(lot -> new Option(txt(lot.id), lot.number + " · " + lot.batch + " · " + plain(lot.quantity),
                        lot.batch, plain(lot.quantity))).toList();
    }

    /** 按已核权送货主键加载有效签收 -> 稳定排序供撤签后重建主表引用。写入前已锁定送货。 */
    private List<DeliverySignatureEntity> signatures(Long deliveryId) {
        // 不按仓库裁剪内部占用，防止旧批次被跨部门重复签收。
        return signatureDetails.selectList(Wrappers.lambdaQuery(DeliverySignatureEntity.class)
                .eq(DeliverySignatureEntity::getDeliveryId, deliveryId).orderByDesc(DeliverySignatureEntity::getId));
    }

    /** 锁定送货和入库批次 -> 复核来源和仓库 -> 单批生成下游草稿 -> 登记占用并写事件。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String signDelivery(SupplyKind kind, DeliveryBatchDTO.Signature input) {
        // 不信任预览结果，签收与入库冲销通过锁定同一批次串行。
        requireDeliverySign(kind, "sign");
        var row = deliveryTarget(kind, new DeliveryBatchDTO.Target(input.id(), input.version()), "sign", APPROVED);
        // 实际入库是签收的最小单位，一张入库单只能使用一次。
        var lot = read(Inbound, input.inboundId(), true);
        require(deliveryLotAccess(row, lot));
        // 范围外已签收的入库也要计入总额，但不回显其他部门数量。
        DeliveryClaims.checkSignature(row, lot, signatures(row.id));
        // 主表保留一组当前有效引用，不得把上一批的调拨或领料带到新批次。
        row.signedTransferId = null;
        row.signedIssueId = null;
        // 下游写入、签收状态和事件共用事务，任何环节失败回滚。
        deliveryAutomation.dispatch(kind, row, lot, input);
        // 在目标事务成功后按实物入库主键登记。唯一约束兼作防重兜底。
        var link = new DeliverySignatureEntity();
        link.setId(lot.id);
        link.setDeliveryId(row.id);
        link.setQuantity(lot.quantity);
        link.setTransferId(row.signedTransferId);
        link.setIssueId(row.signedIssueId);
        check(signatureDetails.insert(link) == 1, "入库批次签收登记失败");
        // 保持原送货单返回契约，版本或锁期失败一并回滚。
        return recordDeliveryAction(kind, row, input.processId() == null ? "sign" : "dispatch");
    }

    /** 锁定已签收送货单 -> 按原入库批次、目标权限撤回草稿 -> 清除签收占用。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String cancelDeliverySignature(SupplyKind kind, DeliveryBatchDTO.Cancellation input) {
        // 撤签必须使用原始批次和已持久化的目标，客户端不能更换下游单据。
        requireDeliverySign(kind, "unsign");
        // 锁定同一送货主键并复核版本，避免并发撤签或追加。
        var row = deliveryTarget(kind, new DeliveryBatchDTO.Target(input.id(), input.version()), "unsign", APPROVED);
        // 仅有一批时兼容旧版按送货撤签，多批必须明确指定入库单。
        var active = signatures(row.id);
        var link = DeliveryClaims.cancellation(active, input.inboundId());
        // 复核该批入库范围、数量、原始链路，不能绕开仓库授权撤签。
        var lot = read(Inbound, link.getId(), true);
        require(deliveryLotAccess(row, lot));
        check(link.getQuantity().compareTo(lot.quantity) == 0, "签收时的入库数量已变化，请核对库存");
        // 仅把用户选择的这批历史目标交给原撤销逻辑。
        DeliveryClaims.restoreSignature(row, link);
        deliveryAutomation.withdraw(kind, row);
        // 目标撤销、释放签收及送货版本更新必须同时成功。
        check(signatureDetails.delete(Wrappers.lambdaQuery(DeliverySignatureEntity.class)
                .eq(DeliverySignatureEntity::getId, link.getId())
                .eq(DeliverySignatureEntity::getDeliveryId, row.id)) == 1, "签收关联已变化，请刷新");
        // 剩余签收继续阻断原单撤审。最后一批撤销后由 withdraw 清空主表引用。
        active.stream().filter(other -> !other.getId().equals(link.getId())).findFirst()
                .ifPresent(other -> DeliveryClaims.restoreSignature(row, other));
        // 继续通过原送货单版本和事件完成本次撤销。
        return recordDeliveryAction(kind, row, "unsign");
    }

    /** 读取本人可操作的草稿 -> 使用通用编号服务 -> 登记条码并同事务回填送货单。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String createDeliveryBarcode(SupplyKind kind, DeliveryBatchDTO.Target input) {
        // 仅在首次生成时占号，后续不能覆盖原条码。
        var row = deliveryTarget(kind, input, "barcode", DRAFT);
        require(view(kind, "deliveryBarcode"));
        check(row.deliveryBarcode == null, "本批已有送货条码");
        var record = new DeliveryBarcodeEntity();
        record.setId(row.id);
        record.setBarcode(numbers.generateOrderNo(BizOrderTypeEnum.SUPPLY_DELIVERY_BARCODE));
        check(deliveryBarcodes.insert(record) == 1, "送货条码登记失败");
        row.deliveryBarcode = record.getBarcode();
        return recordDeliveryAction(kind, row, "barcode");
    }

    /** 拆出新批次 -> 原卷先减量 -> 新批按原采购开单并发码，任何阶段失败回滚原卷。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String splitDelivery(SupplyKind kind, DeliveryBatchDTO.Split request) {
        // 未发码的原卷不能参与拆码，拆出的新卷必须使用独立条码。
        var row = deliveryTarget(kind, new DeliveryBatchDTO.Target(request.id(), request.version()), "split", DRAFT);
        require(allowed(kind.permission + "barcode") && see(kind.resource, "deliveryBarcode", "bizDate"));
        check(row.deliveryBarcode != null, "请先生成原卷条码");
        var amount = new BigDecimal(request.quantity());
        check(amount.signum() > 0 && amount.compareTo(row.quantity) < 0, "拆出数量须大于零且小于原卷数量");
        // 原卷保留原码，新卷按比例分摊毛重、净重、赠量，原值与新值不得重复。
        var old = new LinkedHashMap<String, String>();
        var split = new LinkedHashMap<String, String>();
        old.put("quantity", plain(row.quantity.subtract(amount)));
        split.put("purchaseId", txt(row.purchaseId));
        split.put("bizDate", txt(row.bizDate));
        split.put("quantity", plain(amount));
        split.put("batch", request.batch());
        if (!blank(request.rollNumber())) split.put("rollNumber", request.rollNumber());
        // 自动继承的字段也走新增授权及源档校验。
        for (var key : List.of("supplierNo", "dueDate", "demand")) {
            var original = property(row, key);
            if (original != null) split.put(key, txt(original));
        }
        for (var key : List.of("giftQuantity", "grossWeight", "netWeight")) {
            var original = (BigDecimal) property(row, key);
            if (original == null) continue;
            // 十位小数与原送货单的数值契约一致，舍入尾差留在原卷。
            var share = original.multiply(amount).divide(row.quantity, 10, RoundingMode.HALF_UP);
            old.put(key, plain(original.subtract(share)));
            split.put(key, plain(share));
        }
        // 复用普通编辑与新增操作，采购有效性、动态列必填、仓库和卷号重复均由原入口复核。
        execute(kind, "update", new Command(row.id, row.version, old, null));
        var child = execute(kind, "add", new Command(null, null, split, request.extensions()));
        return createDeliveryBarcode(kind, new DeliveryBatchDTO.Target(Long.valueOf(child), 0));
    }

    /** 以真实收货单为键 -> 在锁内汇总所有检验对应的已占用赠量 -> 只给本行分配尚未消耗的份额。 */
    private BigDecimal inboundGift(SupplyRecord row, SupplyRecord parent) {
        // 未检入库可直接关联收货，其余须沿来料质检追至原收货。
        if (!Receipt.name().equals(parent.kind) && !Inbound.sources.contains(parent.kind)) return null;
        if (!Receipt.name().equals(parent.kind) && !InspectionSource.receipt(parent.sourceType)) return null;
        var receipt = Receipt.name().equals(parent.kind) ? parent : origin(parent.sourceId, List.of(Receipt.name()), true);
        if (receipt.giftQuantity == null) return null;
        // 直接收货和检验入库都应在同一收货行下扣减，不可按单独检验单重置额度。
        var sources = dao.children(receipt.id).stream().filter(x -> Inbound.sources.contains(x.kind))
                .map(SupplyRecord::getId).collect(Collectors.toSet());
        sources.add(receipt.id);
        var others = dao.reservations(receipt.purchaseId).stream().filter(other -> Inbound.name().equals(other.kind)
                && !row.id.equals(other.id) && sources.contains(other.sourceId)).toList();
        return DeliveryClaims.gift(receipt.quantity, receipt.giftQuantity, row.quantity, others);
    }

    /**
     * 识别真实供货类型 -> 按操作范围核对仓库和来源 -> 仅在本次投影内复用有权记录和缺失结果。
     * @param id 当前授权单据指向的供货主键
     * @param sources 本次投影的严格来源范围，不存入关联只读范围的结果
     * @return 未关联、已删除、内部批次或无权时为空。权限解析失败直接向调用方传递
     */
    private SupplyRecord visibleSource(Long id, Map<Long, Optional<SupplyRecord>> sources) {
        if (id == null) return null;
        // 显式保存未命中，避免来源单号、赠量和条码对同一缺失主键反复查找。
        return sources.computeIfAbsent(id, key -> {
            // 首次查找只判定真实类型，不能用未授权的记录进行字段回显。
            var candidate = dao.selectById(key);
            if (candidate == null || SupplyRecord.internalLot(candidate.kind)) return Optional.empty();
            // 不同来源须分别具有操作权和记录范围，拒绝时不影响本单其他字段。
            var type = valueOf(candidate.kind);
            if (!allowed(type.permission + "query")) return Optional.empty();
            // 严格来源不含本人关联扩展，只使用再次核权后的记录。
            return find(type, key, null, null, 1, 1).getRecords().stream().findFirst();
        }).orElse(null);
    }

    /**
     * 核验直接来源编号 -> 按实际链路复核赠量和条码 -> 分别裁剪字段。
     * @param kind 只接收支持条码追溯的单据种类
     * @param row 当前已授权单据
     * @param sources 本次投影的实际供货来源，不跨请求保存
     * @param out 当前行的可见结果，来源失权时不回填相应字段
     */
    private void bindTrace(SupplyKind kind, SupplyRecord row, Map<Long, Optional<SupplyRecord>> sources,
                           Map<String, Object> out) {
        // 来源编号和条码、赠量各自受字段授权，不能互相借权。
        if (row.sourceId != null && view(kind, "sourceId")) {
            // 来源不可用时仍可显示本单。
            var source = visibleSource(row.sourceId, sources);
            if (source != null && view(valueOf(source.kind), "number")) {
                putReference(out, "sourceId", source.id, source.number);
                // 条码链必须以本单直接来源为准，不能把间接送货或收货记录当作直接引用。
                bindSourceReference(out, kind, row, valueOf(source.kind));
            }
        }
        // 赠量沿送货来源逐级验证，单号隐藏不能代替赠量字段判断。
        if ((kind == Receipt || kind == Inbound) && row.giftQuantity != null && view(kind, "giftQuantity")
                && visibleDeliveryGift(kind, row, sources)) text(out, kind, "giftQuantity", row.giftQuantity);
        // 条码来源失权时连同表头筛选、明细和导出一起裁剪。
        if (row.materialBarcode != null && view(kind, "materialBarcode") && barcodeVisible(row, sources)) {
            text(out, kind, "materialBarcode", row.materialBarcode);
        }
    }

    /**
     * 区分收货与入库 -> 入库经检验或直接定位到收货 -> 核实原送货赠量字段。
     * @param kind 收货或入库入口
     * @param row 当前单据
     * @param sources 本次投影中已经严格核实的供货来源
     * @return 仅在完整链路的来源和赠量都可见时返回真
     */
    private boolean visibleDeliveryGift(SupplyKind kind, SupplyRecord row, Map<Long, Optional<SupplyRecord>> sources) {
        // 读操作按来源范围做投影，撤权时整列值缺省。
        if (!view(kind, "sourceId") || !view(Receipt, "giftQuantity") || !view(Receipt, "sourceId")
                || !allowed(Receipt.permission + "query")) return false;
        // 收货自身已在当前单据范围内，入库须另查收货。
        var receipt = row;
        if (kind == Inbound) {
            // 直接来源可能是检验或收货，必须取实际种类。
            var source = visibleSource(row.sourceId, sources);
            if (source == null) return false;
            // 检验的来源字段撤权后不允许跳到收货。
            if (Inbound.sources.contains(source.kind)) {
                if (!view(valueOf(source.kind), "sourceId") || !InspectionSource.receipt(source.sourceType)) return false;
                source = visibleSource(source.sourceId, sources);
            }
            // 采购退货等其他种类不能代替原收货。
            if (source == null || !Receipt.name().equals(source.kind)) return false;
            receipt = source;
        }
        // 原送货自身还必须有赠量查看权。
        var delivery = visibleSource(receipt.sourceId, sources);
        return delivery != null && valueOf(delivery.kind).delivery() && view(valueOf(delivery.kind), "giftQuantity");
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
                showRoll ? row.rollNumber : null, view(kind, "materialId") ? txt(row.materialId) : null,
                inspectionReferences(kind, mode, row))).toList();
    }

    /**
     * 按已授权的检验来源分支返回主键 -> 物料列独立受控。采购分支的原值始终是采购行。
     * @param kind 已核实的检验类别
     * @param mode 本次已通过权限与记录范围的查询分支
     * @param row 该分支实际返回的候选
     * @return 每个可见关联字段的主键，旧入口未授权来源类型时不派生类别
     */
    private Map<String, Reference> inspectionReferences(SupplyKind kind, InspectionSource mode, SupplyRecord row) {
        if (!includeReferences()) return null;
        // SQL 已按检验类别要求物料与采购同时匹配，不能从显示名解析档案类型。
        var archive = MaterialArchive.of(kind == AccessoryQuality);
        // 两个可见字段可能指向不同类型的主表。
        var keys = new LinkedHashMap<String, Reference>();
        if (view(kind, "materialId") && row.materialId != null) {
            keys.put("materialId", new Reference(archive.resource, txt(row.materialId)));
        }
        if (view(kind, "sourceType") && row.id != null) {
            // 来源主键必须来自本次分支；缺少采购单头时不回退到采购行。
            var source = switch (mode) {
                case PURCHASE -> (kind == AccessoryQuality ? OrderKind.ACCESSORY_PURCHASE : OrderKind.FABRIC_PURCHASE).resource;
                case MATERIAL -> Objects.equals(row.id, row.materialId) ? archive.resource : null;
                case DELIVERY -> deliveryOf(kind).resource;
                case RECEIPT -> Receipt.resource;
                case INBOUND -> Inbound.resource;
            };
            // 只有直接采购检验使用行作为表单值、头作为动态字段归属。
            var id = mode == InspectionSource.PURCHASE ? row.purchaseOrderId : row.id;
            if (source != null && id != null) keys.put("sourceId", new Reference(source, txt(id)));
        }
        return keys.isEmpty() ? null : keys;
    }

    /** 校验整批入口 -> 依提交顺序逐单复用版本、权限、锁和事件 -> 任一失败回滚全部。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public List<String> batch(SupplyKind kind, InspectionBatchDTO request) {
        // 批量权限不替代单据新增和转单，后两者在每次 execute 内复核。
        boolean reservation = kind == Hold || kind == Transit;
        require(reservation ? allowed("order:materialplan:transfer") && allowed(kind.permission + "transfer")
                : kind.inspection() && allowed(kind.permission + "batch"));
        // 不允许将其他单据混入同一事务。
        check(request.rows() != null && !request.rows().isEmpty() && request.rows().size() <= 50, "每批请提交 1 至 50 张同类单据");
        if (reservation) check(request.rows().stream().allMatch(row -> row != null && row.id() == null && row.version() == null),
                "批量追加抵扣不能指定已有单据或版本");
        // 当前事务在各单保存后保留来源锁，下一张读取同一收货可见本批先前的占量。
        return request.rows().stream().map(row -> execute(kind, "add", row)).toList();
    }

    /**
     * 按抵扣单主键顺序加锁，使用单笔流转逻辑校验来源、仓库和下游。任一单失败时整批回滚。
     * @param kind 库存或在途抵扣
     * @param action 审核、作废或冲销
     * @param request 选中的抵扣单和版本
     * @return 按提交顺序排列的抵扣单主键
     */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public List<String> transitionReservations(SupplyKind kind, String action, ReservationBatchDTO request) {
        var rows = request.rows();
        checkReservationBatch(kind, action, rows);
        rows.stream().sorted(Comparator.comparing(ReservationBatchDTO.Row::id)).forEach(row ->
                execute(kind, action, new Command(row.id(), row.version(), null, null)));
        return rows.stream().map(row -> txt(row.id())).toList();
    }

    /** 在第一次加锁及状态变更前，排除混入的其他单据、操作、重复行或无效版本。 */
    static void checkReservationBatch(SupplyKind kind, String action, List<ReservationBatchDTO.Row> rows) {
        check((kind == Hold || kind == Transit) && List.of("approve", "void", "reverse").contains(action),
                "仅允许对库存或在途抵扣批量审核、作废、冲销");
        check(rows != null && !rows.isEmpty() && rows.size() <= 50, "请勾选 1 至 50 张抵扣单");
        var ids = new HashSet<Long>();
        for (var row : rows) {
            check(row != null && row.id() != null && row.id() > 0 && row.version() != null && row.version() >= 0,
                    "请选择有效的抵扣单及版本");
            check(ids.add(row.id()), "同一抵扣单不能重复提交");
        }
    }

    /** 先核对整批主键与版本，再固定锁顺序逐张审核。检验与退货、入库、过账共享同一事务。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public List<String> approveInspections(SupplyKind kind, InspectionBatchDTO request) {
        require(kind.inspection() && allowed(kind.permission + "batch") && allowed(kind.permission + "approve"));
        var rows = request.rows();
        validateInspectionApprovals(rows);
        rows.stream().sorted(Comparator.comparing(Command::id)).forEach(row -> execute(kind, "approve", row));
        return rows.stream().map(row -> txt(row.id())).toList();
    }

    /** 审核不接受业务字段，重复行须在产生审核事件前拒绝。 */
    static void validateInspectionApprovals(List<Command> rows) {
        check(rows != null && !rows.isEmpty() && rows.size() <= 50, "每批请提交 1 至 50 张检验单");
        var ids = new HashSet<Long>();
        for (var row : rows) {
            check(row != null && row.id() != null && row.id() > 0 && row.version() != null && row.version() >= 0
                    && row.values() == null && row.extensions() == null, "批量审核只接受有效的检验单主键和版本");
            check(ids.add(row.id()), "同一检验单不能重复审核");
        }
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
                + (quantity ? " · 收货 " + row.quantity.stripTrailingZeros().toPlainString() : ""), null, null,
                view(kind, "sourceType") ? referenceKeys("sourceId", Receipt.resource, row.id) : null)).toList();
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
        // 普通查询在本次调用解析仓库范围。
        limitWarehouses(query, resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY));
    }

    /**
     * 仓库全量授权时保留当前条件 -> 其他范围追加无仓或授权仓限制。
     * @param query 已设置业务条件的查询
     * @param scope 当前身份在本次查询中解析的仓库范围，不能复用单据部门或操作范围
     */
    private void limitWarehouses(LambdaQueryWrapper<SupplyRecord> query, ResolvedDataScope scope) {
        // 仓库和单据两层条件必须同时命中。
        if (scope.kind() != ResolvedDataScope.Kind.ALL) {
            // 无仓库和有权仓库放在同一对括号中，避免与部门授权产生或关系。
            query.and(q -> q.isNull(SupplyRecord::getWarehouseId)
                    .or(!scope.warehouseIds().isEmpty()).in(!scope.warehouseIds().isEmpty(), SupplyRecord::getWarehouseId, scope.warehouseIds()));
        }
    }

    /**
     * 按关联条件、仓库和单据范围读取候选 -> 分段复核送货或检验来源 -> 按可见记录数截取。
     * @param kind 直接关联的单据类型
     * @param query 服务端限定的来源或目标条件
     * @param warehouse 本次追溯共用的仓库查询范围
     * @return 最新的一百张可见单据，未授权的单据不占用名额，无权查询时返回空列表
     */
    private List<SupplyRecord> linkedRows(SupplyKind kind, LambdaQueryWrapper<SupplyRecord> query, ResolvedDataScope warehouse) {
        // 禁止通过反查读取无权单据的编号或状态。
        if (!allowed(kind.permission + "query") || !see(kind.resource, "number", "status")) return List.of();
        // 仅取摘要和可转量所需列，不拉取图片、备注等无关内容。
        query.select(SupplyRecord::getId, SupplyRecord::getKind, SupplyRecord::getNumber, SupplyRecord::getStatus,
                        SupplyRecord::getQuantity, SupplyRecord::getRejected, SupplyRecord::getMaterialId, SupplyRecord::getSourceType)
                .eq(SupplyRecord::getKind, kind.name());
        // 无仓库的前检和授权仓库的批次沿用相同范围。
        limitWarehouses(query, warehouse);
        // 在应用本人关联只读范围前，按原业务顺序和唯一键稳定分页。
        query.orderByDesc(SupplyRecord::getCreateTime, SupplyRecord::getId);
        // 本人关联只读规则只用于查阅，所有转单仍在写入口复核。
        var scoped = scopes.read(query, kind.scope, SupplyRecord::getDepartmentId, SupplyRecord::getCreateBy);
        // 记录已通过目标与上游两层范围的单据，按候选顺序输出。
        var result = new ArrayList<SupplyRecord>();
        // 当前段被部分裁剪时向后补足，不将数据库的前一百条当成可见的一百条。
        for (long page = 1; result.size() < LINK_LIMIT; page++) {
            // 没有直接关联时无需扫描整类单据的采购、仓库和物料范围。
            var candidates = dao.selectPage(new Page<>(page, LINK_LIMIT, false), scoped).getRecords();
            // 其余业务上游无需二次裁剪，第一段就是最终结果。
            if (!kind.delivery() && !kind.inspection()) return candidates;
            if (candidates.isEmpty()) break;
            // 仅用本段的真实主键复核上游来源，禁止空集合回退成全库范围。
            var ids = candidates.stream().map(SupplyRecord::getId).toList();
            // 送货与检验分别使用原有来源授权。
            var visible = new HashSet<>(kind.delivery() ? deliveryIds(kind, ids) : inspectionIds(kind, ids));
            // 保留原查询顺序，授权匹配结果的返回顺序不能影响展示。
            candidates.stream().filter(row -> visible.contains(row.id)).limit(LINK_LIMIT - result.size()).forEach(result::add);
            // 末段不满时不再发起空查询。
            if (candidates.size() < LINK_LIMIT) break;
        }
        return result;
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
        return linkSummaries(linkedRows(kind, criteria, resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY)));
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
        // 本次反查的多个方向共用仓库查询范围，目标单据授权及来源范围仍分类型独立复核。
        var warehouse = resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY);
        if (current.sourceId != null && view(kind, "sourceId")
                && (InspectionSource.receipt(current.sourceType) || InspectionSource.INBOUND.equalsValue(current.sourceType)
                        || InspectionSource.DELIVERY.equalsValue(current.sourceType))) {
            // 复检指向入库，其他关联只允许原登记的直接来源。
            var parents = directSources(kind, current);
            for (String parent : parents) {
                // 避免未授权的某个入口影响其他类型的结果。
                rows.addAll(linkedRows(valueOf(parent), Wrappers.lambdaQuery(SupplyRecord.class)
                        .eq(SupplyRecord::getId, current.sourceId), warehouse));
            }
        }
        // 只追溯直接子单，不透传无权下游的数量和单号。
        if (kind.inspection() && InspectionSource.INBOUND.equalsValue(current.sourceType)
                && current.sourceId != null && view(kind, "sourceId") && view(kind, "sourceType")
                && view(Return, "sourceId") && rows.stream().anyMatch(row -> Inbound.name().equals(row.kind))) {
            // 采购退货的直接来源是入库批次，另以检验关联限定本次生成的单据，不展示同批手工退货。
            rows.addAll(linkedRows(Return, Wrappers.lambdaQuery(SupplyRecord.class)
                    .eq(SupplyRecord::getSourceId, current.sourceId).eq(SupplyRecord::getAutoReturnOf, current.id), warehouse));
        }
        List<SupplyKind> next = switch (kind) {
            case FabricDelivery -> List.of(Receipt, FabricQuality);
            case AccessoryDelivery -> List.of(Receipt, AccessoryQuality);
            case Receipt -> List.of(Quality, FabricQuality, AccessoryQuality, Inbound);
            case Inbound -> List.of(FabricQuality, AccessoryQuality, Return);
            case Quality, FabricQuality, AccessoryQuality -> InspectionSource.receipt(current.sourceType)
                    ? List.of(Inbound, Reject) : List.of();
            default -> List.of();
        };
        for (var child : next) {
            // 从上游反查也要拥有对应子单的来源字段权。
            if (!view(child, "sourceId")) continue;
            var filter = Wrappers.lambdaQuery(SupplyRecord.class).eq(SupplyRecord::getSourceId, id);
            // 限定来源表，避免不同业务表主键碰撞。
            if (kind == Inbound && child.inspection()) filter.eq(SupplyRecord::getSourceType, InspectionSource.INBOUND.name());
            else if (kind.delivery() && child.inspection()) filter.eq(SupplyRecord::getSourceType, InspectionSource.DELIVERY.name());
            else filter.and(q -> q.isNull(SupplyRecord::getSourceType).or().eq(SupplyRecord::getSourceType, InspectionSource.RECEIPT.name()));
            rows.addAll(linkedRows(child, filter, warehouse));
        }
        return linkSummaries(rows);
    }

    /**
     * 按单据类型及物料字段收敛 -> 批量读取可见档案 -> 按实际类别核对检验入口。
     * @param rows 本次有权追溯的单据
     * @return 单据主键与目标检验类型，档案不可查、字段撤权或检验入口未授权时缺省
     */
    private Map<Long, String> inspectionKinds(List<SupplyRecord> rows) {
        // 同一个物料在不同单据上的查看权独立，先排除无权使用的单据。
        var eligible = rows.stream().filter(row -> row.materialId != null).filter(row -> {
            // 只有收货、入库和送货可直接发起检验。
            var kind = valueOf(row.kind);
            return (kind == Receipt || kind == Inbound || kind.delivery()) && view(kind, "materialId");
        }).toList();
        // 档案 ID 只做批量查询条件，是否可见仍需逐类独立复核。
        var visible = visibleMaterials(eligible.stream().map(SupplyRecord::getMaterialId).collect(Collectors.toSet()), null);
        // 回填时按单据主键匹配，防止其他单据借相同物料显露入口。
        var targets = new HashMap<Long, String>();
        for (var row : eligible) {
            // 没有查到的物料不回退到面料或辅料默认值。
            var material = visible.get(row.materialId);
            if (material == null) continue;
            // 有权查看物料也必须有权打开相应检验单。
            var target = Boolean.TRUE.equals(material.getAccessoryFlag()) ? AccessoryQuality : FabricQuality;
            if (allowed(target.permission + "query")) targets.put(row.id, target.name());
        }
        return targets;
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
                    .select(SupplyRecord::getId, SupplyRecord::getSourceId, SupplyRecord::getKind, SupplyRecord::getQuantity,
                            SupplyRecord::getStatus, SupplyRecord::getInboundMode)
                    .in(SupplyRecord::getSourceId, ids).in(SupplyRecord::getStatus, ACTIVE)
                    .and(q -> q.isNull(SupplyRecord::getSourceType).or().eq(SupplyRecord::getSourceType, InspectionSource.RECEIPT.name())));
            // 每个来源按真实主键分开。
            children.forEach(child -> used.computeIfAbsent(child.sourceId, ignored -> new ArrayList<>()).add(child));
        }
        // 同一批次的物料类别只读取一次，包含未命中情况。
        var targets = inspectionKinds(rows);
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
                        available = plain(good(row).subtract(inspectedUse(claims, null, false)).max(ZERO));
                    }
                    returnable = plain(num(row.rejected).subtract(inspectedUse(claims, null, true)).max(ZERO));
                }
            }
            // 所有主键及精确小数均以字符串输出。
            output.add(new InspectionLinkVO(row.kind, txt(row.id), row.number, row.status,
                    quantity ? plain(row.quantity) : null, rejected ? plain(row.rejected) : null,
                    available, returnable, targets.get(row.id)));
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
        return find(k, id, filter, display, archiveId, null);
    }

    /** 同仓转拨的来源先按已核验的批次或采购行限定，再做分页，旧抵扣不受其他批次的候选上限影响。 */
    private Page<SupplyRecord> find(SupplyKind k, Long id, SupplyQueryDTO filter, boolean display, Long archiveId,
                                    SupplyRecord reservationLot) {
        return find(k, id, filter, display, archiveId, reservationLot, false);
    }

    /** 采购退货换源候选在分页前叠加原入库批次的操作仓范围。历史回显保留查询范围。 */
    private Page<SupplyRecord> find(SupplyKind k, Long id, SupplyQueryDTO filter, boolean display, Long archiveId,
                                    SupplyRecord reservationLot, boolean purchaseReturnSource) {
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
        if (purchaseReturnSource) {
            require(k == Inbound && !display && POSTED.equals(status));
            var operate = resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE);
            query.isNotNull(SupplyRecord::getWarehouseId);
            if (operate.kind() != ResolvedDataScope.Kind.ALL) {
                if (operate.kind() != ResolvedDataScope.Kind.WAREHOUSES || operate.warehouseIds().isEmpty()) {
                    return new Page<>(page, size);
                }
                query.in(SupplyRecord::getWarehouseId, operate.warehouseIds());
            }
        }
        if (reservationLot != null) {
            if (k == Hold) query.eq(SupplyRecord::getSourceId, reservationLot.id);
            else {
                require(k == Transit && reservationLot.purchaseId != null);
                query.eq(SupplyRecord::getPurchaseId, reservationLot.purchaseId);
            }
        }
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
                // 扫码采用完整文本匹配，不允许无权账号通过筛选推断条码。
                if (k.delivery() && view(k,"deliveryBarcode")) q.or().eq(SupplyRecord::getDeliveryBarcode,search);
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
        // 内部按唯一主键读取只使用记录，不查询总数；列表及表头筛选仍保留完整计数。
        if (id != null && headers == null) return dao.selectPage(new Page<>(page, size, false), scoped);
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
        var visible = productionStyles(rows, false);
        return rows.stream().filter(row -> row.getItemId() != null && visible.contains(row.getItemId()))
                .map(OrderLineEntity::getId).toList();
    }

    /** 从已授权生产行批量提取主键 -> 复核独立款范围及启用状态 -> 正向引用在同次查询锁定。 */
    private Set<Long> productionStyles(List<OrderLineEntity> rows, boolean lock) {
        if (rows.isEmpty() || !allowed("product:item:query") || !see("productItem", "code", "name")) return Set.of();
        // 空键不能触发全表查询，也不能用任意可用款号补足缺失来源。
        var ids = rows.stream().map(OrderLineEntity::getItemId).filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) return Set.of();
        var styleQuery = Wrappers.lambdaQuery(ProductItemEntity.class).select(ProductItemEntity::getId)
                .in(ProductItemEntity::getId, ids).eq(ProductItemEntity::getDisabledFlag, false)
                .isNull(ProductItemEntity::getOwnerSetId).orderByAsc(lock, ProductItemEntity::getId);
        // 排产和外发锁定真实来源，进度反查、导出与候选不占行锁。
        return styles.selectList(scopes.query(styleQuery, DataScopeTypeEnum.PRODUCT_ITEM,
                ProductItemEntity::getDepartmentId).last(lock, "FOR SHARE")).stream()
                .map(ProductItemEntity::getId).collect(Collectors.toSet());
    }

    /** 同步核对排产来源 -> 核对生产订单主表和配码 -> 验证款号描述权。 */
    private boolean canReadScheduleOrders() {
        // 生产行标签同时包括订单、款号和件数，缺少任何一项均无法展示。
        var type = OrderKind.PRODUCTION_ORDER;
        return view(Schedule, "productionId") && allowed("order:productionorder:query")
                && see(type.resource, "orderNo", "lines", "status")
                && see(type.resource + "Line", "itemId", "quantity", "itemName")
                && allowed("product:item:query") && see("productItem", "code", "name");
    }

    /** 先按已通过范围校验的排产查明细，再对生产单、款号分别求交。 */
    private Map<Long, Option> scheduleOrders(List<SupplyRecord> rows) {
        var type = OrderKind.PRODUCTION_ORDER;
        if (!canReadScheduleOrders()) return Map.of();
        var ids = rows.stream().map(SupplyRecord::getProductionId).filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) return Map.of();
        // 只加载生成来源文案的字段，不读取单价、金额等无关列。
        var children = lines.selectList(Wrappers.lambdaQuery(OrderLineEntity.class)
                .select(OrderLineEntity::getId, OrderLineEntity::getOrderId, OrderLineEntity::getItemId,
                        OrderLineEntity::getPositionNo, OrderLineEntity::getItemName, OrderLineEntity::getQuantity,
                        OrderLineEntity::getPo, OrderLineEntity::getColor, OrderLineEntity::getSizeName)
                .in(OrderLineEntity::getId, ids));
        if (children.isEmpty()) return Map.of();
        var allowedStyles = productionStyles(children, false);
        var query = Wrappers.lambdaQuery(TradeOrderEntity.class)
                .select(TradeOrderEntity::getId, TradeOrderEntity::getOrderNo, TradeOrderEntity::getKind)
                .eq(TradeOrderEntity::getKind, type.name()).in(TradeOrderEntity::getStatus, "APPROVED", "FINANCED")
                .in(TradeOrderEntity::getId, children.stream().map(OrderLineEntity::getOrderId).distinct().toList());
        var heads = orders.selectList(scopes.query(query, type.scope, TradeOrderEntity::getDepartmentId)).stream()
                .collect(Collectors.toMap(TradeOrderEntity::getId, row -> row));
        return children.stream().filter(row -> row.getItemId() != null && allowedStyles.contains(row.getItemId())
                        && heads.containsKey(row.getOrderId()))
                .collect(Collectors.toMap(OrderLineEntity::getId, row -> orderOption(row, heads.get(row.getOrderId()), type, true)));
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
            if (row.productionId != null) bindProduction(out, row, production.get(row.productionId));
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

    /** 限定指定产线与日期 -> 应用排产范围 -> 批量求交生产订单及款号，未获授权的来源不计入明细。 */
    List<ScheduleCapacityVO.Plan> visiblePlans(ScheduleDTO.Calendar input) {
        // 宏观报表需要查看订单明细，无权时不返回看似无排产的空报表。
        require(canReadScheduleOrders());
        // 只取组成授权明细需要的列，日期和工厂均与已经核验的日历一致。
        var query = Wrappers.lambdaQuery(SupplyRecord.class)
                .select(SupplyRecord::getId, SupplyRecord::getNumber, SupplyRecord::getBizDate,
                        SupplyRecord::getStatus, SupplyRecord::getProductionId, SupplyRecord::getOrderId, SupplyRecord::getQuantity)
                .eq(SupplyRecord::getKind, Schedule.name()).eq(SupplyRecord::getFactoryId, input.factoryId())
                .eq(SupplyRecord::getLineId, input.lineId()).in(SupplyRecord::getStatus, DRAFT, APPROVED)
                .between(SupplyRecord::getBizDate, input.startDate(), input.endDate())
                .orderByDesc(SupplyRecord::getCreateTime, SupplyRecord::getId);
        // 与排产查询使用相同的仓库、部门、本人及关联人可读范围。
        limitWarehouses(query);
        var visible = scopes.read(query, Schedule.scope, SupplyRecord::getDepartmentId, SupplyRecord::getCreateBy);
        // 与排产导出保持相同上限，禁止返回截断的汇总数。
        var page = dao.selectPage(new Page<>(1, 2000), visible);
        check(page.getTotal() <= 2000 && page.getTotal() == page.getRecords().size(), "排产明细超过 2000 条，请缩短查询期间");
        // 以来源可见标签为准，保留同一订单同一天的不同排产。
        var labels = scheduleOrders(page.getRecords());
        return page.getRecords().stream().filter(row -> row.productionId != null && labels.containsKey(row.productionId))
                .map(row -> new ScheduleCapacityVO.Plan(row.id, row.number, row.bizDate, row.status,
                        labels.get(row.productionId).label(), row.quantity, productionKeys(row, labels.get(row.productionId)))).toList();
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
        var records = projectRows(Schedule, result.getRecords(), false);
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

    /**
     * 步骤一 -> 按原单权限核对数量和来源 -> 步骤二 -> 复用来源详情或库存批次范围 -> 步骤三 -> 仅返回换算需要的单位。
     * @param target 由控制器固定的采购入库或生产领料
     * @param sourceId 已选来源
     * @param inboundMode 当前入库方式，领料为空
     * @return 物料主键、档案类别和原单位，不含库存、价格及来源单号
     */
    public Map<String, String> conversionSource(SupplyKind target, Long sourceId, String inboundMode) {
        require((target == Inbound || target == Issue) && sourceId != null && allowed(target.permission + "query")
                && allowed("material:conversion:query") && see(target.resource, "sourceId", "quantity", "materialId", "unit")
                && ((allowed(target.permission + "add") && fields.canEdit(target.resource + "Create", "quantity"))
                || (allowed(target.permission + "update") && fields.canEdit(target.resource, "quantity"))));
        // 领料可取内部批次，入库严格按当前方式限制来源。
        SupplyRecord source;
        var candidate = target == Issue ? dao.selectById(sourceId) : null;
        if (candidate != null && SupplyRecord.internalLot(candidate.kind)) {
            require(canUseLot(candidate, null, true) && view(Inbound, "unit"));
            source = candidate;
        } else {
            var draft = new SupplyRecord();
            if (!blank(inboundMode)) {
                require(target == Inbound && view(Inbound, "inboundMode"));
                draft.inboundMode = inboundMode;
            }
            source = origin(sourceId, target == Inbound ? inboundSources(draft) : target.sources, false);
            var type = valueOf(source.kind);
            require(allowed(type.permission + "query"));
            // 采购行、单位、继承的检验字段和物料档案均必须可见。
            var projection = detail(type, source);
            require(projection.containsKey("materialId") && projection.containsKey("unit"));
            if (target == Issue) require(canUseLot(source, null, true));
        }
        // 入库的仓库由来源带入，不能凭单据查看权访问其他仓库。
        require(source.materialId != null && !blank(source.unit) && source.warehouseId != null
                && includes(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY), source.warehouseId)
                && includes(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE), source.warehouseId));
        String goods = warehouseGoods(source.materialId);
        require(see(MaterialArchive.of("accessory".equals(goods)).resource, "purchaseUnitId"));
        return Map.of("materialId", txt(source.materialId), "materialType", goods, "unit", source.unit);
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
        return orderLines(production ? OrderKind.PRODUCTION_ORDER : only, id, search, lock, null);
    }

    /**
     * 校验订单明细 -> 按类别核对原单与款号或物料 -> 只在展示时随同一批可见原单建立候选。
     * @param only 指定生产或采购类别，为空时仅查两类采购
     * @param id 精确行键，空值取候选
     * @param search 单号搜索
     * @param lock 写入时按原规则锁单
     * @param options 只读展示需要的行键与原单配对，写入时为空
     * @return 经过原范围、权限和状态核验的订单行
     */
    private List<OrderLineEntity> orderLines(OrderKind only, Long id, String search, boolean lock, Map<Long, Option> options) {
        // 未限定业务的旧入口只接受采购单，不能混入申购和生产订单。
        boolean production = only == OrderKind.PRODUCTION_ORDER;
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
            // 复用刚刚通过范围核验的原单，避免为每个候选重复按主键读取。
            Map<Long, TradeOrderEntity> documents = options == null ? Map.of() : heads.stream()
                    .collect(Collectors.toMap(TradeOrderEntity::getId, head -> head));
            var children=lines.selectList(Wrappers.lambdaQuery(OrderLineEntity.class)
                .in(OrderLineEntity::getOrderId,heads.stream().map(TradeOrderEntity::getId).toList())
                .eq(id!=null,OrderLineEntity::getId,id).orderByAsc(OrderLineEntity::getPositionNo));
            // 按本批生产行一次核验所有实际款号，采购单仍只校验对应物料。
            var visibleStyles = production ? productionStyles(children, lock) : Set.<Long>of();
            for (var child:children) {
                // 继续按原来源可用性取行，只有真实类别、主键均匹配的档案才可附带主单引用。
                boolean matches;
                if (production) {
                    if (child.getItemId() == null || !visibleStyles.contains(child.getItemId())) continue;
                    matches = options != null;
                } else {
                    // 面料采购和辅料采购的扩展值不能通过另一类档案展示。
                    var visible = items(child.getItemId(), null);
                    if (visible.isEmpty()) continue;
                    matches = options != null && child.getItemId() != null
                            && visible.stream().anyMatch(item -> child.getItemId().equals(item.getId())
                                && Objects.equals(item.getAccessoryFlag(), type.accessory()));
                }
                result.add(child);
                if (options != null && documents.containsKey(child.getOrderId())) {
                    options.put(child.getId(), orderOption(child, documents.get(child.getOrderId()), type, matches));
                }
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
    /** 复用原单的订单、用料与配码复合值，供手工和送货自动转收货一致校验。 */
    static String demandKey(SupplyRecord r) {
        return DeliveryClaims.demandKey(r);
    }

    static String label(SupplyRecord r) {
        return r.number+(blank(r.name)?"":" · "+r.name);
    }
    /** 依原筛选顺序选择订单行，保留原明细值，额外引用只来自该行真实订单。 */
    private List<Option> orderOptions(OrderKind type, Long id, String search) {
        // 限于当前请求，不能复用上次事件的授权或标签。
        var options = new LinkedHashMap<Long, Option>();
        orderLines(type, id, search, false, options);
        return List.copyOf(options.values());
    }

    /**
     * 使用同批授权订单组装候选和排产标签 -> 校验原行归属 -> 附加只读头键。
     * @param line 已授权订单行
     * @param head 同批查询可见的原单
     * @param type 查询入口所绑定的单据类型
     * @param itemMatches 行对应的款号或物料身份是否匹配
     * @return 保留原明细键的候选
     */
    private Option orderOption(OrderLineEntity line, TradeOrderEntity head, OrderKind type, boolean itemMatches) {
        // 通过单据类别确定引用属于哪个字段。
        String field = type == OrderKind.PRODUCTION_ORDER ? "productionId" : "purchaseId";
        // 禁止从错误的原单类别、无款号或错误物料的行获取主单引用。
        boolean linked = itemMatches && type.name().equals(head.getKind()) && Objects.equals(line.getOrderId(), head.getId());
        return new Option(txt(line.getId()), lineLabel(line, head), null, null,
                linked ? referenceKeys(field, type.resource, head.getId()) : null);
    }

    /** 复核原生产行和已保存的订单归属，历史错配时保留原标签，禁止跨单取值。 */
    private static Map<String, Reference> productionKeys(SupplyRecord row, Option option) {
        if (option.referenceKeys() == null || !txt(row.productionId).equals(option.value())) return null;
        // 旧单未保存冗余单头时仍以已核实的实际生产行所属订单为准。
        var source = option.referenceKeys().get("productionId");
        return source != null && (row.orderId == null || txt(row.orderId).equals(source.id())) ? option.referenceKeys() : null;
    }

    /** 原生产行可见时回填行键与标签 -> 另按已核对的生产单归属提供引用。 */
    private void bindProduction(Map<String, Object> out, SupplyRecord row, Option option) {
        if (option == null || !txt(row.productionId).equals(option.value())) return;
        link(out, valueOf(row.kind), "productionId", row.productionId, option.label());
        // 保留表单的明细行键，只有来源扩展列使用主单。
        var keys = productionKeys(row, option);
        if (keys != null) reference(out, "productionId", OrderKind.PRODUCTION_ORDER.resource, keys.get("productionId").id());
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

    /**
     * 执行流程：先核仓库和物料范围 -> 按创建时间和主键分段取批 -> 仅统计通过领料规则的候选。
     * @param archive 本次领料允许的物料档案
     * @param warehouse 业务已选仓库
     * @param material 实际物料主键
     * @param keyword 可见的批次检索条件
     * @param options 领料或通知对本段候选统一核验来源，并按原顺序投影授权字段
     * @return 最新的一百个可见选项，不暴露已排除的批次和数量
     */
    public List<Map<String, Object>> cooperationLots(MaterialArchive archive, Long warehouse, Long material,
            String keyword, Function<List<SupplyRecord>, Stream<Map<String, Object>>> options) {
        // 权限只在本次选批内复用，查询仓和操作仓缺一不可。
        if (warehouse == null || material == null || !canReadLots()
                || !includes(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY), warehouse)
                || !includes(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE), warehouse)
                || items(material, null).stream().noneMatch(r -> MaterialArchive.of(r.getAccessoryFlag()) == archive)) {
            return List.of();
        }
        // 前一段的最后一条原始记录定位下一段。整段均不符合条件时也必须继续。
        var result = new ArrayList<Map<String, Object>>();
        SupplyRecord last = null;
        while (result.size() < LINK_LIMIT) {
            var query = Wrappers.lambdaQuery(SupplyRecord.class)
                    .select(SupplyRecord::getId, SupplyRecord::getCreateTime, SupplyRecord::getKind,
                            SupplyRecord::getMaterialId, SupplyRecord::getPurchaseId, SupplyRecord::getBatch,
                            SupplyRecord::getSpec, SupplyRecord::getColor, SupplyRecord::getUnit)
                    .in(SupplyRecord::getKind, Inbound.name(), SupplyRecord.PROCESSED_LOT, SupplyRecord.STOCK_LOT)
                    .eq(SupplyRecord::getStatus, POSTED).eq(SupplyRecord::getWarehouseId, warehouse)
                    .eq(SupplyRecord::getMaterialId, material).like(!blank(keyword), SupplyRecord::getBatch, keyword);
            if (last != null) {
                // 同一秒创建的批次用主键继续排序，括号内的 OR 不能越过当前仓库和物料条件。
                var time = last.getCreateTime();
                var id = last.id;
                query.and(next -> next.lt(SupplyRecord::getCreateTime, time)
                        .or(same -> same.eq(SupplyRecord::getCreateTime, time).lt(SupplyRecord::getId, id)));
            }
            query.orderByDesc(SupplyRecord::getCreateTime, SupplyRecord::getId);
            // 不查询总数，不在取得真实可选批次之前按数据库行数截断。
            var candidates = dao.selectPage(new Page<>(1, LINK_LIMIT, false), query).getRecords();
            if (candidates.isEmpty()) break;
            options.apply(candidates).limit(LINK_LIMIT - result.size()).forEachOrdered(result::add);
            if (candidates.size() < LINK_LIMIT) break;
            last = candidates.getLast();
        }
        return result;
    }

    /**
     * 批量核对物测引用的已过账入库批次，避免逐条查询面辅料档案。
     * 执行流程：无数据或缺少库存查看条件时返回空集 -> 复核入库单、批次和仓库 ->
     * 分别按面辅料权限批查有效物料 -> 返回仍具备有效来源的入库主键。
     * @param rows 物测服务已用入库单范围和仓库范围查出的真实记录
     * @return 可作为只读物测来源的入库键，不授予库存操作或转单权限
     */
    public Set<Long> physicalLotIds(List<SupplyRecord> rows) {
        return postedInboundIds(rows, false);
    }

    /**
     * 分批核对采购入库来源，与 canUseLot 使用相同仓库、物料及档案授权。
     * @param rows 调用者已按原入库单范围查出的真实记录
     * @param writing 是否还需操作仓范围
     * @return 仅返回本人可见的已过账采购入库键，不含内部批次和其他业务来源
     */
    public Set<Long> postedInboundIds(List<SupplyRecord> rows, boolean writing) {
        // 仅对有入库与库存查看权的请求查询后续物料。
        if (rows.isEmpty() || !allowed(Inbound.permission + "query") || !canReadLots()) return Set.of();
        // 批量入口使用与 canUseLot 相同的查询仓库判定，不放行空仓或内部衍生批次。
        var scope = resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY);
        var operation = writing ? resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE) : null;
        // 单据必须是自身同一批次，避免其他收发记录借已有 lotId 冒用权限。
        var candidates = rows.stream().filter(row -> Inbound.name().equals(row.kind) && POSTED.equals(row.status)
                && row.id.equals(row.lotId) && row.materialId != null && !blank(row.batch)
                && includes(scope, row.warehouseId) && (!writing || includes(operation, row.warehouseId))).toList();
        // 一次按材料类别核验有效原档、字段权及归属部门，授权集合为空时不扫描档案。
        var readable = visibleMaterials(candidates.stream().map(row -> row.materialId).collect(Collectors.toSet()), null);
        // 仅将入库键传回原服务，不能把物料键或物料名称带入物测扩展值。
        return candidates.stream().filter(row -> readable.containsKey(row.materialId))
                .map(SupplyRecord::getId).collect(Collectors.toSet());
    }

    /**
     * 批量检查物测查询中指定仓库的采购单权限。无指定仓的旧单仍由原调用方按历史规则处理。
     * 执行流程：空集、非采购或无授权均直接返回空集 -> 对全体业务仓判定唯一性 -> 核验采购及仓库范围。
     * @param kind 按物测真实来源确定的采购类型
     * @param ids 已按采购单和明细裁剪的非空指定仓单头键
     * @return 可读采购主键，不返回完整仓库档案、标签或其他仓库键
     */
    public Set<Long> physicalWarehouseOrders(OrderKind kind, Set<Long> ids) {
        // 权限与只读 transportWarehouse 相同，项目名称和编码均须可查看。
        if (ids.isEmpty() || kind != OrderKind.FABRIC_PURCHASE && kind != OrderKind.ACCESSORY_PURCHASE
                || !canReadPurchase(kind, fields) || !fields.canView(kind.resource, "warehouse") || !canReadWarehouse()) {
            return Set.of();
        }
        // 全体可用业务仓先判唯一，之后再按个人仓库范围求交，防止越界同名仓被错误选中。
        return new HashSet<>(dao.physicalWarehouseOrders(kind.accessory(), ids,
                resolver.resolve(kind.scope), resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY)));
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
        var inspection = origin(parent, List.of(Quality.name(), FabricQuality.name(), AccessoryQuality.name(),
                Receipt.name(), Return.name()), false);
        // 未检与回引单据的仓库也需核验相应来源及操作权。
        if (Receipt.name().equals(inspection.kind) || Return.name().equals(inspection.kind)) {
            require(view(Inbound, "inboundMode") && (!Receipt.name().equals(inspection.kind)
                    || automation.get(InspectionPolicies.UNTESTED)));
        }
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
        // 原入口按目标业务在合格和不合格池中取数。
        return qualityOptions(target, search, target == Reject);
    }

    /** 复核实际质检入口与双仓范围 -> 选择合格或不合格池 -> 组装可见来源。 */
    private List<Option> qualityOptions(SupplyKind target, String search, boolean defective) {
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
        var rows = dao.qualityOptions(defective ? Reject.name() : Inbound.name(), search, sources, warehouseScopes, documents);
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
            result.add(new Option(txt(row.id), title, null, null, referenceKeys("sourceId", source.resource, row.id)));
        }
        return result;
    }

    /**
     * 按本页主键取交集 -> 仅查询有权档案类别 -> 生成收货或检验来源的物料标签。
     * @param target 选单入口
     * @param rows 通过单据范围检查的候选
     * @return 授权档案标签，档案失权时不提供关联键
     */
    private Map<Long, String> inspectionLabels(SupplyKind target, List<SupplyRecord> rows) {
        // 收货转检验只涉及一种档案，检验转入退库允许两类供货批次。
        var ids = rows.stream().filter(row -> target.inspection() ? seeMaterial(target) : seeMaterial(valueOf(row.kind)))
                .map(SupplyRecord::getMaterialId).filter(Objects::nonNull).collect(Collectors.toSet());
        // 新检验单仅选取同类已审收货批次。
        var archive = target.inspection() ? MaterialArchive.of(target == AccessoryQuality) : null;
        // 收货转检验时附带物料编码，其他入口沿用原有名称。
        var labels = new HashMap<Long, String>();
        visibleMaterials(ids, archive).forEach((id, item) -> labels.put(id,
                target.inspection() ? item.getCode() + " · " + item.getName() : item.getName()));
        return labels;
    }

    /**
     * 复核面辅料各自的档案操作权和字段 -> 按本次单据引用的主键及部门范围批量查启用档案。
     * @param ids 已有业务记录上的物料主键，不接受外部传入的权限范围
     * @param only 限定档案类别，空值表示分别核对两类
     * @return 仅本次投影可见的物料，不可见或停用的档案不回显
     */
    private Map<Long, MaterialItemEntity> visibleMaterials(Set<Long> ids, MaterialArchive only) {
        // 空页不得触发无主键限制的查询。
        if (ids.isEmpty()) return Map.of();
        // 单个档案只可能归属一种类别。
        var visible = new HashMap<Long, MaterialItemEntity>();
        // 按面辅料两种档案的操作权和记录范围分别批量查询。
        for (var archive : MaterialArchive.values()) {
            // 单类选单不能借用另一类档案授权。
            if (only != null && archive != only) continue;
            // 档案授权不足时不显示该类别物料名称。
            if (!allowed(archive.permission + "query") || !see(archive.resource, "code", "name")) continue;
            // 限定本页有权物料集合。
            var query = Wrappers.lambdaQuery(MaterialItemEntity.class)
                    .select(MaterialItemEntity::getId, MaterialItemEntity::getCode, MaterialItemEntity::getName,
                            MaterialItemEntity::getAccessoryFlag)
                    .in(MaterialItemEntity::getId, ids).eq(MaterialItemEntity::getAccessoryFlag, archive.accessory())
                    .eq(MaterialItemEntity::getDisabledFlag, false);
            // 不能用未收敛范围的物料类型或名称替代查询结果。
            items.selectList(scopes.query(query, archive.scope, MaterialItemEntity::getDepartmentId))
                    .forEach(item -> visible.put(item.getId(), item));
            // 当前批次已全部匹配时无需继续查另一类别。
            if (visible.size() == ids.size()) break;
        }
        return visible;
    }

    /** 来源候选区分原订单行量和可新排数量，不能通过余量倒推出其他部门占用。 */
    private List<Option> scheduleOptions(Long parent, String search) {
        // 数量试算和候选引用共用同一批订单行及已授权主单。
        var options = new LinkedHashMap<Long, Option>();
        var candidates = orderLines(OrderKind.PRODUCTION_ORDER, parent, search, false, options);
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
        return candidates.stream().filter(line -> options.containsKey(line.getId())).map(line -> {
            // 不能因排产余额不可见而丢失已经授权的生产单引用。
            var option = options.get(line.getId());
            if (!show || !ids.contains(line.getId())) return option;
            var available = line.getQuantity().subtract(used.getOrDefault(line.getId(), ZERO)).max(ZERO)
                    .stripTrailingZeros().toPlainString();
            return new Option(option.value(), option.label() + " · 本行可新排 " + available, null, available, option.referenceKeys());
        }).toList();
    }

    /** 依单据可写关联类型取得本人可选项，仓库、库位与来源单据分别检查权限。 */
    public List<Option> options(SupplyKind k,String field,Long parent,String search) {
        return options(k, field, parent, search, null);
    }

    /** 核对候选授权 -> 生产领料额外匹配订单用料行 -> 其余沿用原有来源。 */
    public List<Option> options(SupplyKind k,String field,Long parent,String search,Long bomId) {
        require(allowed(k.permission+"query") && k.inputs.contains(field) && view(k,field));
        // 退货新选来源会占用原单数量，不得用目标查询权代替转单权。
        boolean purchaseReturnSource = k == Return && "sourceId".equals(field);
        if (purchaseReturnSource) {
            require(allowed(k.permission + "transfer") && view(k, "quantity") && view(Inbound, "quantity"));
        }
        if ("mpsId".equals(field)) return materialOrders(k, parent, bomId, search);
        if ("mpsLineId".equals(field)) {
            // parent 为生产明细行，只列出已审核且当前用户可转用的配码行。
            require(allowed(k.permission + "transfer") && view(k, "productionId"));
            if (parent == null || orderLines(true, parent, null, false).isEmpty()) return List.of();
            return mps.executions(null, search, parent).stream().flatMap(order -> order.lines().stream()
                    .filter(line -> txt(parent).equals(line.productionLineId()))
                    .map(line -> new Option(line.id(), order.number(), null, null,
                            referenceKeys("mpsLineId", "mpsOrder", order.id())))).toList();
        }
        if (k == Receipt && "sourceId".equals(field)) return deliveryOptions(parent, search);
        // 选定采购行后只提供该行已关联的生产用料，不提供任意生产单的跨单选择。
        if (k == Receipt && "demand".equals(field)) return receiptDemand(parent, search);
        if (k.delivery() && "demand".equals(field)) {
            // 以当前采购权限和采购行作为唯一候选入口，复核生产单、BOM、配码。
            if (parent == null) return List.of();
            require(canUseDeliverySource(k, fields));
            var expected = k == AccessoryDelivery ? OrderKind.ACCESSORY_PURCHASE : OrderKind.FABRIC_PURCHASE;
            var lines = orderLines(false, parent, null, false, expected);
            return lines.isEmpty() ? List.of() : deliveryDemand(k, lines.getFirst(), search);
        }
        if (k.delivery() && "purchaseId".equals(field)) {
            require(allowed(k.permission + "transfer") && canUseDeliverySource(k, fields));
            var expected = k == AccessoryDelivery ? OrderKind.ACCESSORY_PURCHASE : OrderKind.FABRIC_PURCHASE;
            return orderOptions(expected, parent, search);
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
        if ("productionId".equals(field) || "purchaseId".equals(field)) {
            return orderOptions("productionId".equals(field) ? OrderKind.PRODUCTION_ORDER : null, parent, search);
        }
        if ("styleId".equals(field)) return styles(null,search).stream().limit(100)
            .map(s->new Option(txt(s.getId()),s.getCode()+" · "+s.getName())).toList();
        if ("materialId".equals(field)||"originalId".equals(field)) return items(null,search).stream()
            .map(i -> new Option(txt(i.getId()), i.getCode() + " · " + i.getName(), null, null,
                    referenceKeys(field, materialResource(i), i.getId()))).toList();
        List<String> types=switch(field) {
            case "sourceId" -> k.sources;
            case "reservationId" -> List.of("Hold","Transit");
            case "subjectId" -> List.of("Subject");
            default -> List.of();
        };
        if (types.isEmpty()) return references(field,parent,null,search);
        boolean moving = k == Hold && "reservationId".equals(field);
        if (moving && parent == null) return List.of();
        var selectedLot = moving ? dao.selectById(parent) : null;
        if (moving) {
            require(view(Hold, "sourceId") && allowed(Hold.permission + "transfer")
                    && selectedLot != null && canUseLot(selectedLot, null, true));
            if (!SupplyRecord.internalLot(selectedLot.kind)) origin(parent, Hold.sources, false);
        }
        var result=new ArrayList<Option>();
        // 内部批次走台账来源，不冒充采购单据。
        if ("sourceId".equals(field) && LOT_CONSUMERS.contains(k)) addInternalLots(result,search);
        for (var type:types) {
            var source=valueOf(type);
            if (!allowed(source.permission+"query") || !see(source.resource,"number","status")) continue;
            if (k == Hold && "reservationId".equals(field) && (!allowed(source.permission + "allot")
                    || !allowed("stock:transfer:query") || !allowed("stock:transfer:add")
                    || !see(source.resource, "quantity", "demand"))) continue;
            if (moving && (source == Hold ? !view(Hold, "sourceId")
                    : !view(Transit, "purchaseId") || selectedLot.purchaseId == null)) continue;
            // 报工和验收须能使用上游关联的制单，不能从候选标签泄露无权的制单号。
            var candidates = find(source, null, filters(search, source.posting ? POSTED : APPROVED, 1, 100),
                    false, null, selectedLot, purchaseReturnSource).getRecords();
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
                        // 退货另受结算占用约束，不把可用库存标成可退量。
                        prefix=k == Return ? " · 库存可用 " : " · 可用 ";
                    }
                    title+=prefix+shown.stripTrailingZeros().toPlainString();
                }
                result.add(new Option(txt(r.id), title, null, null, referenceKeys(field, source.resource, r.id)));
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
        // 来源行、档案和用料以当前可见页为界批量读取，表头筛选复用相同投影。
        var records = projectRows(k, rows, false);
        if (k == Schedule) bindScheduleLabels(rows, records);
        bindStorage(k, rows, records);
        bindExecutions(k, rows, records);
        bindInspectors(k, rows, records);
        bindSubmissions(k, rows, records);
        bindAllots(k, rows, records);
        bindDeliveryChecks(k, rows, records);
        bindInspectionCounts(k, rows, records);
        return records;
    }

    /** 按送货直接前检取已审检验 -> 复核逐单范围 -> 汇总可见数量和匹数，冲销随即退出统计。 */
    private void bindDeliveryChecks(SupplyKind kind, List<SupplyRecord> rows, List<Map<String, Object>> output) {
        if (!kind.delivery() || rows.isEmpty()) return;
        // 签收状态走送货自身的只读授权，不能依赖检验单的查询权。
        if (view(kind, "signed")) bindDeliverySignatures(kind, rows, output);
        // 送货前检与收货检验可能指向同一件实物，不能把两阶段的量相加。
        var quality = kind == FabricDelivery ? FabricQuality : AccessoryQuality;
        if (!allowed(quality.permission + "query") || !see(quality.resource, "sourceType", "sourceId", "status")) return;
        boolean quantity = view(kind, "inspectedQuantity") && view(quality, "quantity");
        boolean rolls = kind == FabricDelivery && view(kind, "inspectedRolls") && see(quality.resource, "rolls", "rollNo");
        if (!quantity && !rolls) return;
        // 仅选当前页送货单，不读取不同来源的实测量。
        var query = Wrappers.lambdaQuery(SupplyRecord.class)
                .select(SupplyRecord::getId, SupplyRecord::getSourceId, SupplyRecord::getQuantity)
                .eq(SupplyRecord::getKind, quality.name()).eq(SupplyRecord::getStatus, APPROVED)
                .eq(SupplyRecord::getSourceType, InspectionSource.DELIVERY.name())
                .in(SupplyRecord::getSourceId, rows.stream().map(row -> row.id).toList());
        limitWarehouses(query);
        var children = dao.selectList(scopes.query(query, quality.scope, SupplyRecord::getDepartmentId));
        if (children.isEmpty()) return;
        // 复用检验原单及采购行范围。没有可见检验时不伪造零值。
        var visible = inspectionIds(quality, children.stream().map(row -> row.id).toList());
        var ids = new HashSet<>(visible);
        var details = rolls ? inspectionDetails.inspectedRolls(visible) : Map.<Long, Integer>of();
        var groups = children.stream().filter(row -> ids.contains(row.id)).collect(Collectors.groupingBy(SupplyRecord::getSourceId));
        for (int i = 0; i < rows.size(); i++) {
            var matches = groups.get(rows.get(i).id);
            if (matches == null) continue;
            if (quantity) text(output.get(i), kind, "inspectedQuantity", sum(matches.stream()));
            if (rolls) text(output.get(i), kind, "inspectedRolls",
                    matches.stream().mapToInt(row -> details.getOrDefault(row.id, 0)).sum());
        }
    }

    /** 单页一次读取签收量 -> 仅回传状态。详情、导出和表头筛选沿用同一投影。 */
    private void bindDeliverySignatures(SupplyKind kind, List<SupplyRecord> rows, List<Map<String, Object>> output) {
        // 未签收时避免查询明细。只读取当前页送货范围，不投影入库数量或目标主键。
        var ids = rows.stream().filter(row -> row.signedLotId != null).map(SupplyRecord::getId).toList();
        if (ids.isEmpty()) return;
        // 一张送货可能经多张收货、检验单入库，以入库实物累计数判断是否已签足。
        var amounts = signatureDetails.selectList(Wrappers.lambdaQuery(DeliverySignatureEntity.class)
                        .select(DeliverySignatureEntity::getDeliveryId, DeliverySignatureEntity::getQuantity)
                        .in(DeliverySignatureEntity::getDeliveryId, ids)).stream()
                .collect(Collectors.toMap(DeliverySignatureEntity::getDeliveryId, DeliverySignatureEntity::getQuantity, BigDecimal::add));
        // 数组位置与当前页送货一一对应。
        for (int index = 0; index < rows.size(); index++) {
            // 签收未达原送货量时保留继续签收以及分批撤签入口。
            var row = rows.get(index);
            if (row.signedLotId != null && amounts.getOrDefault(row.id, ZERO).compareTo(row.quantity) < 0) {
                // 只显示进度，不泄露可操作仓库之外的批次明细。
                text(output.get(index), kind, "signed", "部分签收");
            }
        }
    }

    /** 单号与目标抵扣单字段双重授权，库存服务还须按单据范围裁剪。 */
    private void bindAllots(SupplyKind kind, List<SupplyRecord> rows, List<Map<String, Object>> records) {
        if (kind != Hold || !view(Hold, "allotNumber")) return;
        var ids = rows.stream().filter(row -> row.reservationId != null).map(row -> row.id).toList();
        if (ids.isEmpty()) return;
        var numbers = reservationAllot.numbers(ids);
        for (int i = 0; i < rows.size(); i++) {
            var number = numbers.get(rows.get(i).id);
            if (number != null) records.get(i).put("allotNumber", number);
        }
    }

    /** 检查提交字段权限 -> 每批仅读一次公司开关 -> 已提交草稿停用开关后仍保留撤回入口。 */
    private void bindSubmissions(SupplyKind kind, List<SupplyRecord> rows, List<Map<String, Object>> output) {
        // 工价用版本事件表示提交，不能读写面辅料检验专用的提交列。
        if (kind == Rate) {
            bindRateSubmissions(rows, output);
            return;
        }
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

    /**
     * 工价审批的列表、详情和表头筛选共用同一投影。
     * 过滤已结束的审批 -> 按当前版本批量读取提交事件 -> 对未开启流程的普通草稿省略提交状态。
     * @param rows 已按工价权限过滤的原记录
     * @param output 与原记录顺序一致的授权投影，查询失败中止整页
     */
    private void bindRateSubmissions(List<SupplyRecord> rows, List<Map<String, Object>> output) {
        // 提交标志为只读流程字段，不能借此看到已撤权的单据状态。
        if (rows.isEmpty() || !see(Rate.resource, "status", "submitted")) return;
        // 只需对草稿查找当前提交版本。已审核单据保留动作历史。
        var drafts = rows.stream().filter(row -> DRAFT.equals(row.status)).toList();
        if (drafts.isEmpty()) return;
        // 关闭开关后旧提交仍可撤回、驳回或独立审核。
        var submitted = Set.copyOf(dao.submittedRates(drafts));
        boolean enabled = submitted.size() < drafts.size() && automation.get(RatePolicies.SUBMIT);
        // 以原始行位置写回，不能用过滤后的草稿位置覆盖其他行。
        for (int i = 0; i < rows.size(); i++) {
            var row = rows.get(i);
            if (submitted.contains(row.id)) output.get(i).put("submitted", "已提交");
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
                    "aqlSample", "aqlAc", "aqlRe", "inspectedQuantity", "inspectedRolls").contains(field);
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
    /** 打印与检验工作簿使用同一导出授权，按业务范围重取已保存内容，过滤附件链接和操作记录。 */
    public Map<String,Object> inspectionPrint(SupplyKind kind, Long id) {
        require(kind.inspection() && allowed(kind.permission + "query") && allowed(kind.permission + "export")
                && see(kind.resource, "number", "status"));
        var output = detail(kind, read(kind, id, false));
        // 打印只使用原单字段，管理端关联定位不是打印数据。
        output.remove("referenceKeys");
        output.remove("defectFiles");
        output.remove("history");
        return output;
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
        // 试发可能来自管理端，仍须保持 Webhook 的原有字段白名单。
        output.remove("referenceKeys");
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
        var output = projectRows(k, List.of(row), true).getFirst();
        bindStorage(k,List.of(row),List.of(output));
        bindExecutions(k, List.of(row), List.of(output));
        // 详情和 Webhook 与列表使用相同的人员范围。
        bindInspectors(k, List.of(row), List.of(output));
        bindSubmissions(k, List.of(row), List.of(output));
        bindDeliveryChecks(k, List.of(row), List.of(output));
        bindInspectionCounts(k, List.of(row), List.of(output));
        bindAllots(k, List.of(row), List.of(output));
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
            if (Objects.equals(row.orderId, ref.productionId())) {
                putReference(output.get(i), "mpsLineId", row.mpsLineId, ref.number());
                // 生产单归属不明时不附加制单主键，禁止把制单配码行键当作单头。
                if (row.orderId != null) reference(output.get(i), "mpsLineId", "mpsOrder", ref.id());
            }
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
        if (list.isEmpty()) return;
        // 保留原有来源文案，抵扣仅可指向已授权的库存或在途抵扣单。
        var source = list.getFirst();
        link(output, k, key, id, type.inputs.contains("name") && view(type, "name") ? label(source) : source.number);
        if ("reservationId".equals(key) && k.inputs.contains(key) && (type == Hold || type == Transit)
                && id.equals(source.id) && type.name().equals(source.kind)) reference(output, key, type.resource, id);
    }

    /** 按实际业务链限定直接来源，单据追溯和跨模块读取复用同一规则。 */
    private static List<String> directSources(SupplyKind kind, SupplyRecord row) {
        return InspectionSource.INBOUND.equalsValue(row.sourceType) ? List.of(Inbound.name()) :
                InspectionSource.DELIVERY.equalsValue(row.sourceType) ? List.of(deliveryOf(kind).name()) :
                kind == Receipt ? List.of(FabricDelivery.name(), AccessoryDelivery.name())
                        : kind == Inbound ? inboundSources(row) : kind.sources;
    }

    /**
     * 复核原字段与实际来源类型 -> 仅支持同一条直接业务链。内部批次及前检物料、采购行不走此路径。
     * @param out 已投影直接来源键及标签的单据
     * @param kind 当前业务入口
     * @param row 本单原始关联
     * @param source 已通过操作权限、单号和严格来源范围核验的单据类型
     */
    private void bindSourceReference(Map<String, Object> out, SupplyKind kind, SupplyRecord row, SupplyKind source) {
        if (!includeReferences() || !txt(row.sourceId).equals(out.get("sourceId"))) return;
        if (kind.inspection()) {
            // 来源类型不可见时即使原默认收货标签可读，也不得以引用暴露来源类型。
            if (!view(kind, "sourceType") || !(InspectionSource.receipt(row.sourceType)
                    || InspectionSource.INBOUND.equalsValue(row.sourceType)
                    || InspectionSource.DELIVERY.equalsValue(row.sourceType))) return;
        } else if (row.sourceType != null) {
            // 其他业务不能套用检验专用规则。
            return;
        }
        if (kind == Inbound && row.inboundMode != null && (!view(kind, "inboundMode")
                || Arrays.stream(InboundMode.values()).noneMatch(mode -> mode.equalsValue(row.inboundMode)))) return;
        if (directSources(kind, row).contains(source.name())) {
            reference(out, "sourceId", source.resource, row.sourceId);
        }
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

    /**
     * 汇总可信采购主键 -> 逐类别复核单头与明细字段权限 -> 按采购单范围和已审状态取展示所需列。
     * @param rows 已通过本单范围的记录
     * @return 当前投影允许引用的单头，未授权和查无的单头都不参与后续行匹配
     */
    private Map<Long, TradeOrderEntity> purchaseHeads(List<SupplyRecord> rows) {
        // 不接受没有具体采购行的单头，避免以其他可见采购行替代缺失来源。
        var ids = rows.stream().filter(row -> row.purchaseId != null && row.purchaseOrderId != null)
                .map(SupplyRecord::getPurchaseOrderId).collect(Collectors.toSet());
        // 单头按主键唯一，一个采购单只属于一种采购类别。
        var heads = new HashMap<Long, TradeOrderEntity>();
        if (ids.isEmpty()) return heads;
        // 与选单的采购鉴权一致，申购和生产订单不能作为采购来源。
        for (var type : List.of(OrderKind.FABRIC_PURCHASE, OrderKind.ACCESSORY_PURCHASE)) {
            // 单头与明细基础字段任一撤权，跳过对应类别。
            if (!canReadPurchase(type, fields)) continue;
            // 保留原有已审和已财审两种可见状态，供应商与币种快照另做字段裁剪。
            var query = Wrappers.lambdaQuery(TradeOrderEntity.class)
                    .select(TradeOrderEntity::getId, TradeOrderEntity::getKind, TradeOrderEntity::getOrderNo,
                            TradeOrderEntity::getPartyId, TradeOrderEntity::getPartyName, TradeOrderEntity::getCurrencyName)
                    .eq(TradeOrderEntity::getKind, type.name()).in(TradeOrderEntity::getId, ids)
                    .in(TradeOrderEntity::getStatus, APPROVED, "FINANCED");
            // 采购来源使用实际操作范围，不能借用单据本人关联的只读范围。
            orders.selectList(scopes.query(query, type.scope, TradeOrderEntity::getDepartmentId))
                    .forEach(head -> heads.put(head.getId(), head));
            // 已找到全部主键时不再访问另一类别。
            if (heads.size() == ids.size()) break;
        }
        return heads;
    }

    /**
     * 限定本页实际引用的行 -> 与已授权单头取交集 -> 只取采购标签和物料身份所需字段。
     * @param rows 本次单据记录
     * @param heads 已通过采购单头范围的记录
     * @return 通过单头范围的明细，没有可查单头时不查询明细。回填仍逐行复核归属和物料范围
     */
    private Map<Long, OrderLineEntity> purchaseLines(List<SupplyRecord> rows, Map<Long, TradeOrderEntity> heads) {
        // 未获授权的采购单不能单独按行键查询。
        var ids = rows.stream().filter(row -> row.purchaseId != null && heads.containsKey(row.purchaseOrderId))
                .map(SupplyRecord::getPurchaseId).collect(Collectors.toSet());
        // 无来源的行也可能在同一页内，空键不得用于查询全量采购明细。
        if (ids.isEmpty()) return Map.of();
        // 采购行只受已核实的单头约束，不加载明细中的价格、金额和 JSON。
        var query = Wrappers.lambdaQuery(OrderLineEntity.class)
                .select(OrderLineEntity::getId, OrderLineEntity::getOrderId, OrderLineEntity::getPositionNo,
                        OrderLineEntity::getItemId, OrderLineEntity::getItemName, OrderLineEntity::getQuantity)
                .in(OrderLineEntity::getOrderId, heads.keySet()).in(OrderLineEntity::getId, ids);
        // 以采购行主键索引，不能按同物料的其他行替代实际来源。
        return lines.selectList(query).stream().collect(Collectors.toMap(OrderLineEntity::getId, Function.identity()));
    }

    /**
     * 复核同单同料的采购行 -> 裁剪采购字段、供应商与币种 -> 仅在有采购行价格授权时展示结算金额。
     * @param row 已通过本单范围的记录
     * @param head 已授权且和明细匹配的采购单头
     * @param line 已复核物料档案的采购行
     * @param parties 本页可见的供应商主键
     * @param out 当前行输出，缺少权限的字段保持缺省
     */
    private void bindPurchase(SupplyRecord row, TradeOrderEntity head, OrderLineEntity line,
                              Set<Long> parties, Map<String, Object> out) {
        // 按单据实际类型决定可输出的继承字段。
        var kind = valueOf(row.kind);
        // 采购字段由原单类别授权，不能用供货入口字段替代。
        var resource = OrderKind.valueOf(head.getKind()).resource;
        // 沿用明细字段的独立目录，单位、规格、颜色和价格分别复核。
        var lineResource = resource + "Line";
        if (kind.delivery() || kind.quality() || List.of(Receipt, Inbound, Return, Reject, Hold, Transit, Issue, Extra, Refund).contains(kind)) {
            // 单据上的采购键和直接采购前检的来源键分别受控。
            if (inherited(kind, row, "purchaseId")) putReference(out, "purchaseId", row.purchaseId, lineLabel(line, head));
            if (kind.inspection() && InspectionSource.PURCHASE.equalsValue(row.sourceType) && line.getId().equals(row.sourceId)) {
                // 采购行不能误连同号供给单。
                link(out, kind, "sourceId", row.sourceId, lineLabel(line, head));
            }
            // 继承文本必须同时满足实际来源和目标字段授权。
            if (see(lineResource, "unitName")) inheritedText(out, row, "unit", row.unit);
            if (see(lineResource, "spec")) inheritedText(out, row, "spec", row.spec);
            if (see(lineResource, "colorCode", "color")) inheritedText(out, row, "color", row.color);
            inheritedText(out, row, "batch", row.batch);
        }
        // 收货行不能借用另一供应商的访问权展示单头快照。
        if (row.partyId != null && row.partyId.equals(head.getPartyId()) && parties.contains(row.partyId)
                && see(resource, "partyId")) inheritedText(out, row, "party", head.getPartyName());
        // 币种需要采购字段、币种档案与本单三方授权。
        if (see(resource, "currencyId") && allowed("basic:currency:query") && see("basicCurrency", "name", "code")) {
            text(out, kind, "currency", head.getCurrencyName());
        }
        // 采购来源的价款与单号共享同一次已审行核验，写入仍由 canPrice 独立复核。
        if ((kind == Outsource || kind == Accept || kind == Settlement || kind == Payment) && see(lineResource, "price")) {
            text(out, kind, "price", row.price);
            text(out, kind, "amount", row.amount);
        }
    }

    /**
     * 批量核实本次投影的采购、物料与制单 -> 逐行比对真实归属 -> 补齐独立授权的单据内容。
     * @param kind 受控单据类型
     * @param rows 范围内的原始记录，单条详情与列表共用
     * @param detail 是否读取仅详情展示的履历与附件
     * @return 与输入同序的字段结果。未命中和被裁剪的来源不回退到逐条查询，后续请求重新取数
     */
    private List<Map<String, Object>> projectRows(SupplyKind kind, List<SupplyRecord> rows, boolean detail) {
        // 制单关联不向无权的生产单或款号暴露标识。
        var materialOrders = visibleMaterialOrders(kind, rows);
        // 先核实两类采购各自的字段和部门范围。
        var heads = purchaseHeads(rows);
        // 仅查询已通过范围的采购单所含行。
        var purchases = purchaseLines(rows, heads);
        // 单据与采购行分别收集物料，档案撤权时不能以其他可见物料替代。
        var ids = rows.stream().filter(row -> row.materialId != null && (inherited(kind, row, "materialId")
                        || kind.inspection() && InspectionSource.MATERIAL.equalsValue(row.sourceType) && view(kind, "sourceId")))
                .map(SupplyRecord::getMaterialId).collect(Collectors.toSet());
        // 单据隐藏物料时，采购标签仍须独立核对采购行的档案授权。
        purchases.values().stream().map(OrderLineEntity::getItemId).filter(Objects::nonNull).forEach(ids::add);
        // 按物料档案各自的范围核实同一批主键。
        var visible = visibleMaterials(ids, null);
        // 只有采购归属与档案共同可见的记录才可继续查供方和生产用料。
        var linkedRows = rows.stream().filter(row -> {
            // 明细和单头必须来自同一张原单，历史错配的物料不可取用采购信息。
            var line = row.purchaseId == null ? null : purchases.get(row.purchaseId);
            return line != null && Objects.equals(row.purchaseOrderId, line.getOrderId())
                    && heads.containsKey(row.purchaseOrderId) && line.getItemId() != null && visible.containsKey(line.getItemId())
                    && (row.materialId == null || row.materialId.equals(line.getItemId()));
        }).map(SupplyRecord::getId).collect(Collectors.toSet());
        // 只为已核实且有权展示供应商的单据访问档案。
        var partyIds = rows.stream().filter(row -> row.partyId != null && linkedRows.contains(row.id)
                        && row.partyId.equals(heads.get(row.purchaseOrderId).getPartyId()) && inherited(kind, row, "party"))
                .map(SupplyRecord::getPartyId).collect(Collectors.toSet());
        // 历史停用档案可回查，档案权限缺失时不展示快照。
        var parties = partyIds.isEmpty() || !allowed("partner:supplier:query") || !see("partnerSupplier", "name")
                ? Set.<Long>of() : suppliers.suppliers(false, false, partyIds).stream()
                .map(option -> option.getValue()).collect(Collectors.toSet());
        // 每个生产单本次只展开一次原有用料范围，没有匹配的生产单也保留空结果。
        var demands = new HashMap<Long, List<MaterialPlanLineVO>>();
        // 只在本次可见页复用供货来源，同一仓库、主键和操作范围不反复查询。
        var sources = new HashMap<Long, Optional<SupplyRecord>>();
        // 使用原始顺序，不能让批量查询的回传顺序改变表头筛选或翻页。
        var result = new ArrayList<Map<String, Object>>(rows.size());
        for (var row : rows) {
            // 每行独立裁剪，不能共享其他单据的已投影字段。
            var out = new LinkedHashMap<String, Object>();
            // 档案标签和物料前检来源各自受字段权限约束。
            var item = row.materialId == null ? null : visible.get(row.materialId);
            if (item != null) {
                // 保持既有编码和名称格式，不显示内部主键作为名称。
                var label = item.getCode() + " · " + item.getName();
                if (inherited(kind, row, "materialId")) putReference(out, "materialId", row.materialId, label);
                // 已核实档案及当前可见物料单独决定物料列归属。
                reference(out, "materialId", materialResource(item), item.getId());
                if (kind.inspection() && InspectionSource.MATERIAL.equalsValue(row.sourceType) && row.materialId.equals(row.sourceId)) {
                    link(out, kind, "sourceId", row.sourceId, label);
                    if (view(kind, "sourceType") && Objects.equals(item.getAccessoryFlag(), kind == AccessoryQuality)) {
                        reference(out, "sourceId", materialResource(item), item.getId());
                    }
                }
            }
            // 采购主键和明细键同时匹配才能回显，不能从同页其他采购借字段。
            var head = heads.get(row.purchaseOrderId);
            // 仅当本行已通过主键与物料身份复核时，读取其对应的授权采购明细。
            boolean linked = linkedRows.contains(row.id);
            if (linked) {
                // 联合校验已排除跨单错行，引用还须核对面辅料类型和当前入口。
                var line = purchases.get(row.purchaseId);
                bindPurchase(row, head, line, parties, out);
                // 采购归属优先使用已授权的真实单据类别，不能从物料名推测。
                var type = OrderKind.valueOf(head.getKind());
                if (Objects.equals(visible.get(line.getItemId()).getAccessoryFlag(), type.accessory())
                        && (!(kind.delivery() || kind.inspection()) || type.accessory() == (deliveryOf(kind) == AccessoryDelivery))) {
                    reference(out, "purchaseId", type.resource, head.getId());
                    // 只有真实采购前检才与采购关联键共用原单。
                    if (kind.inspection() && view(kind, "sourceType") && InspectionSource.PURCHASE.equalsValue(row.sourceType)
                            && line.getId().equals(row.sourceId)) reference(out, "sourceId", type.resource, head.getId());
                    // 供方名称只有在采购供应商匹配且当前供应商档案可见时才已写入。
                    reference(out, "party", "partnerSupplier", row.partyId);
                }
            }
            // 收货和送货用料额外检查采购生产单号，领料与抵扣仍依赖原有生产单范围。
            if (row.orderId != null && kind.inputs.contains("demand") && view(kind, "demand") && demandKey(row) != null
                    && (kind != Receipt && !kind.delivery() || linked && see(OrderKind.valueOf(head.getKind()).resource + "Line", "productionNo"))
                    && allowed("order:materialplan:query") && see("materialPlanLine", "itemName", "sourceOrderNo", "plannedQty", "remainingQty", "itemId")) {
                // 用生产单、用料和配码的完整复合键匹配，同单多行不互借名称。
                var key = demandKey(row);
                demands.computeIfAbsent(row.orderId, id -> demand(id, null)).stream().filter(entry -> key.equals(demandKey(entry)))
                        .findFirst().ifPresent(entry -> link(out, kind, "demand", key, entry.getSourceOrderNo() + " · " + entry.getItemName()));
            }
            // 单号、赠量与条码按各自字段授权共用严格来源，其他单据仍走原有来源分支。
            if (BARCODE_DOCUMENTS.contains(kind)) bindTrace(kind, row, sources, out);
            // 单据自身与其他来源按原有流程完成裁剪，随后保持逐行对应。
            project(kind, row, detail, materialOrders, out);
            result.add(out);
        }
        return result;
    }

    /**
     * 补齐本单可见输入 -> 分辨供货来源与外部档案 -> 复核库存、履历和详情字段。
     * @param k 单据类型
     * @param r 当前授权记录
     * @param detail 详情才读取图片与历史
     * @param materialOrders 已核验范围的制单
     * @param out 已按行裁剪采购、物料和用料的结果，其他不可见字段不回显
     */
    private void project(SupplyKind k, SupplyRecord r, boolean detail, Map<Long, MpsService.Source> materialOrders,
                         Map<String, Object> out) {
        // 本单主键和版本随记录返回。
        out.put("id",txt(r.id));
        out.put("version",r.version);
        text(out,k,"number",r.number);
        text(out,k,"status",r.status);
        text(out,k,"createTime",r.getCreateTime());
        text(out,k,"updateTime",r.getUpdateTime());
        if (k == Schedule && view(k, "scheduleLocked")) out.put("scheduleLocked", Boolean.TRUE.equals(r.scheduleLocked));
        if (k.delivery()) {
            // 图片仅在详情中读取短时地址，不把文件管理元数据拼入列表或审计。
            text(out, k, "deliveryBarcode", r.deliveryBarcode);
            text(out, k, "signed", r.signedLotId == null ? "未签收" : "已签收");
            if (detail && view(k, "deliveryImages") && !blank(r.deliveryImages)) {
                out.put("deliveryFiles", files.getFileListByIds(imageIds(r.deliveryImages)).stream()
                        .filter(SupplyService::imageFile).map(SupplyService::preview).toList());
            }
        }
        if (k == Hold && r.reservationId != null && view(k, "status")) out.put("manualEditLocked", true);
        for (String key:k.inputs) {
            if (k.inspection() && ("rolls".equals(key) || "flaws".equals(key) || "tests".equals(key))) continue;
            // 列表和排期导出统一通过 bindScheduleLabels 批量复核，详情仍逐项校验。
            if (k == Schedule && !detail && ("productionId".equals(key) || "factoryId".equals(key) || "lineId".equals(key))) continue;
            if (!view(k,key)) continue;
            Object v=property(r,key);
            if (v==null) continue;
            switch (key) {
                case "mpsLineId" -> { /* bindExecutions 在复核上游范围后统一投影。 */ }
                case "materialBarcode" -> { /* 上游条码同时受供应商送货、收货和入库单权限保护。 */ }
                case "warehouseId","binId","sourceId","reservationId","subjectId","styleId","purchaseId","originalId","materialId","inspectorId","qualityCustomerId" -> {}
                case "mpsId" -> { /* 制单和制单号在原业务来源可见后成对返回。 */ }
                case "amount", "demand" -> { /* 价款按采购或工价核验，用料按生产单批量复核。 */ }
                case "productionId" -> orderOptions(OrderKind.PRODUCTION_ORDER, r.productionId, null).stream()
                        .findFirst().ifPresent(option -> bindProduction(out, r, option));
                case "processId","factoryId","lineId","accountId" -> {
                    try {
                        references(key,r.factoryId,(Long)v,null).stream().findFirst().ifPresent(o->link(out,k,key,v,o.label()));
                    } catch (BusinessException denied) { /* 无来源权限不返回主键和名称 */ }
                }
                default -> text(out,k,key,v);
            }
        }
        // 物料和采购前检已按各自档案授权回填，不得误连同号供给单。
        if (r.sourceId != null && !BARCODE_DOCUMENTS.contains(k) && !(k.inspection() && (InspectionSource.MATERIAL.equalsValue(r.sourceType)
                || InspectionSource.PURCHASE.equalsValue(r.sourceType)))) {
            // 内部批次仅是内部库存标识，不作为可直接路由的供货单据类型。
            var source = dao.selectById(r.sourceId);
            if (source != null && SupplyRecord.internalLot(source.kind)) {
                // 历史引用在仓库或物料撤权后不再显示批次信息。
                if (LOT_CONSUMERS.contains(k)) bindInternalLot(out,k,source);
            } else if (source != null) {
                // 保留原业务来源的单据和字段授权。
                bind(out,k,"sourceId",source.id,valueOf(source.kind));
                // 已经通过原单范围与字段裁剪的来源还须满足当前单据类型。
                bindSourceReference(out, k, r, valueOf(source.kind));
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
        if (r.reservationId != null && k.inputs.contains("reservationId") && view(k, "reservationId")) {
            // 原抵扣不存在、已删除或类型错误时保留本单其余内容。
            var reservation = dao.selectById(r.reservationId);
            if (reservation != null && (Hold.name().equals(reservation.kind) || Transit.name().equals(reservation.kind))) {
                bind(out, k, "reservationId", r.reservationId, valueOf(reservation.kind));
            }
        }
        bind(out,k,"subjectId",r.subjectId,Subject);
        if (k==Bom) {
            styles(r.styleId,null).stream().findFirst().ifPresent(s->link(out,k,"styleId",r.styleId,s.getName()));
            if (detail && view(k,"revision") && see("productItem","materials")) out.put("revision",revisionFields(r,null,false));
        }
        if (k == Substitute && r.originalId != null && view(k, "originalId")) {
            // 替代前后物料各自按真实档案类别授权。
            items(r.originalId, null).stream().filter(item -> r.originalId.equals(item.getId())).findFirst().ifPresent(item -> {
                link(out, k, "originalId", r.originalId, item.getName());
                reference(out, "originalId", materialResource(item), item.getId());
            });
        }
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
        // 委外来源的工厂须单独授权，采购来源缺权时不能以工厂替代。
        if (r.purchaseOrderId == null && r.factoryId!=null && view(k,"party") && allowed("partner:factory:query") && see("partnerFactory","name","code")
                && view(Rate,"factoryId") && allowed(Rate.permission+"query")) {
            references("factoryId", null, r.factoryId, null).stream().filter(v -> txt(r.factoryId).equals(v.value()))
                    .findFirst().ifPresent(v -> {
                        text(out, k, "party", v.label());
                        // 委外只按已经核验的加工厂归属读取，不能因往来名称相同跳转供应商。
                        reference(out, "party", "partnerFactory", r.factoryId);
                    });
        }
        if ((k == Inbound || k == Rate) && view(k, "financeChecked")) out.put("financeChecked", Boolean.TRUE.equals(r.financeChecked));
        if (k==Inbound && view(k,"quantity")) {
            text(out,k,"balance",dao.balance(r.id));
            text(out,k,"available",available(r));
        }
        // 未引用采购单的结算仍按工价链复核。
        if (r.purchaseOrderId == null && (k==Outsource || k==Accept || k==Settlement || k==Payment)) {
            if (canPrice(r)) {
                text(out,k,"price",r.price);
                text(out,k,"amount",r.amount);
            }
        }
        if (detail && view(k,"status")) {
            // 提交状态不可见时，历史也不能暴露提交或撤回记录。
            boolean submissionVisible = !(k.inspection() || k == Rate) || view(k, "submitted");
            out.put("history", dao.history(r.id, false).stream()
                    .filter(event -> k != FabricQuality || view(k, "countNumber") || !"shortageCount".equals(event.get("action")))
                    .filter(event -> k != Inbound && k != Rate || view(k, "financeChecked")
                            || !Set.of("financeApprove", "financeReverse").contains(event.get("action")))
                    .filter(event -> k != Inbound || view(k, "inboundMode") || !"forceApprove".equals(event.get("action")))
                    .filter(event -> submissionVisible || !Set.of("submit", "unsubmit", "reject").contains(event.get("action")))
                    .map(x -> reservationHistory(x, k == Hold && r.reservationId != null && out.containsKey("reservationId")
                            && view(k, "allotDelta") && view(k, "quantity") ? r.quantity : null)).toList());
            if (k==Inbound && view(k,"balance") && view(k,"quantity")) out.put("movements", materialMovements(r, out));
        }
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

    /** 转拨目标数量自建单起不可修改。根据不可变事件展示目标正向承接和反向负数补偿，实存流水始终独立。 */
    static Map<String, Object> reservationHistory(Map<String, Object> event, BigDecimal amount) {
        var output = new LinkedHashMap<String, Object>();
        output.put("time", event.get("time"));
        output.put("action", event.get("action"));
        if (amount != null) {
            switch (event.get("action").toString()) {
                case "reserveAllot", "transitAllot" -> output.put("allotDelta", plain(amount));
                case "reverse", "void" -> output.put("allotDelta", plain(amount.negate()));
                default -> { /* 审核和过账不再改变草稿已承接的数量。 */ }
            }
        }
        return output;
    }

    /** 新检验或改变匹配依据时重新选版。历史单即使尚无方案也不得因修改备注自动换版。 */
    boolean configureQualityPlan(SupplyKind kind, SupplyRecord row, SupplyRecord previous) {
        if (previous != null) {
            boolean sameCustomer = Objects.equals(previous.qualityCustomerId, row.qualityCustomerId);
            boolean sameSource = Objects.equals(previous.sourceId, row.sourceId)
                    && Objects.equals(Objects.requireNonNullElse(previous.sourceType, InspectionSource.RECEIPT.name()),
                    Objects.requireNonNullElse(row.sourceType, InspectionSource.RECEIPT.name()));
            if (sameSource && sameCustomer && Objects.equals(previous.bizDate, row.bizDate)
                    && Objects.equals(previous.materialId, row.materialId)
                    && previous.quantity != null && row.quantity != null && previous.quantity.compareTo(row.quantity) == 0) return false;
            // 先核验原客户，不能通过清空或改写客户绕过已撤销的来源权限。
            if (previous.qualityCustomerId != null) {
                require(view(kind, "qualityCustomerId") && !blank(qualityPlans.customerName(previous.qualityCustomerId)));
            }
        }
        String type = kind == FabricQuality ? "FABRIC" : "ACCESSORY";
        var plan = row.materialId == null ? qualityPlans.match(type, row.qualityCustomerId, row.bizDate)
                : qualityPlans.matchMaterial(type, row.qualityCustomerId, row.materialId, row.quantity, row.bizDate);
        if (plan != null && plan.getMaterialCategoryId() != null) require(inherited(kind, row, "materialId"));
        if (plan != null && plan.getMinQty() != null) require(view(kind, "quantity"));
        row.qualityPlanId = plan == null ? null : plan.getId();
        return true;
    }

    /** 预览主键仅用于校验。零表示当时未命中，禁止用客户端的预期值替代实际版本。 */
    void lockInspectionPlan(SupplyKind kind, SupplyRecord row, SupplyRecord previous, Long expectedPlanId) {
        boolean rematched = configureQualityPlan(kind, row, previous);
        if (expectedPlanId != null) {
            // 未重新匹配时不通过比较结果泄露原先已锁定的方案主键。
            check(rematched, "未更换检验依据，不能指定方案预览版本");
            check(expectedPlanId.equals(row.qualityPlanId == null ? 0L : row.qualityPlanId), "检验方案已变化，请重新预览并核对抽检建议");
        }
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
                if ("demand".equals(key) && (k == Receipt || k.delivery()) && s == null) {
                    // 收货可按采购行直接办理，移除可选来源时清理全部订单维度。
                    r.orderId = r.bomId = r.styleLineId = null;
                } else if ("demand".equals(key)) {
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
                        case "materialBarcode" -> 100;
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
                && allowed(kind.permission + "update") && (!kind.requiresTransfer() || allowed(kind.permission + "transfer"))
                && view(kind, "status"));
        // 原主单和来源必须按写范围复查，禁止使用本人关联只读范围。
        var row = read(kind, id, true);
        // 仅允许草稿写入。
        if (kind.delivery()) stockPeriods.requireDeliveryOpen(row.bizDate);
        if (kind == Schedule) check(!Boolean.TRUE.equals(row.scheduleLocked), "排产已锁定，请先解锁");
        if (kind.inspection()) check(!Boolean.TRUE.equals(row.submitted), "已提交的检验单请先撤回");
        check(DRAFT.equals(row.status), "只有草稿可以编辑");
        // 工作簿更新同样会递增版本，不得借该入口使待审事件失效。
        if (kind == Rate) verifyRateApproval(row, "update");
        // 工作簿和表单编辑必须核对同一张自动退单背后的检验与原始入库。
        if (row.autoReturnOf != null) verifyReturnInspection(kind, row, false);
        if (kind == Receipt || kind == Inbound) requireDeliveryHistory(kind, row, false);
        if (row.warehouseId != null) require(includes(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE), row.warehouseId));
        // 与普通编辑共用来源和占用校验，但不直接更新主单。
        validate(kind, row, false, true);
    }

    /** 按有效下游列表排除本单 -> 汇总所有新旧检验单，避免同批跨入口超检。 */
    static BigDecimal inspected(List<SupplyRecord> children, Long current) {
        // 子记录也可能是内部批次，按明确允许的三种类型计入。
        return sum(children.stream().filter(row -> !Objects.equals(row.id, current)
                && (Inbound.sources.contains(row.kind) || Inbound.name().equals(row.kind)
                        && InboundMode.UNTESTED.equalsValue(row.inboundMode))
                && InspectionSource.receipt(row.sourceType) && ACTIVE.contains(row.status)));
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
        return execute(k, action, command, inspection, generated, false);
    }

    /** 预留转拨创建后只允许库存调拨流程联动目标抵扣状态。 */
    private String execute(SupplyKind k, String action, Command command, Long inspection, boolean generated, boolean allotAction) {
        require(allowed(k.permission+"query") && allowed(k.permission+action) && view(k,"status"));
        boolean add="add".equals(action), update="update".equals(action);
        if (command.expectedPlanId() != null) {
            check(k.inspection() && (add || update) && command.expectedPlanId() >= 0, "该操作不能指定检验方案预览版本");
            require(view(k, "qualityPlanId") && allowed("quality:plan:query"));
        }
        var r=add ? new SupplyRecord() : read(k,command.id(),true);
        // 先核对原日期，避免修改日期将已结单据挪到开放月。
        if (k.delivery() && !add) stockPeriods.requireDeliveryOpen(r.bizDate);
        // 释放时保留历史单据上记录的条码，只解除活动占用。
        String originalBarcode = r.materialBarcode;
        // 保存编辑前的实际来源，款号变更时原记录和新来源分别按当前授权校验。
        Long originalStyleId = r.styleId;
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
        // 只核对逆向动作，读取和新建不触发跨域检查。
        if (k == Inbound && !add && Set.of("reverse","void","unapprove","delete").contains(action)) {
            check(!tradeFeeDao.occupied("进口费用", r.id), "请先作废关联的进口费用和进口单");
        }
        if (!add && k == Hold) {
            check((r.reservationId != null) == allotAction, "该抵扣由同仓调拨控制，请从调拨单办理");
            check(command.values() == null || !command.values().containsKey("reservationId"), "已建单不能改挂转拨来源");
        }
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
        // 锁定工价草稿后再复核提交人、状态和开关，独立于检验单的提交配置。
        boolean rateAction = k == Rate && Set.of("submit", "unsubmit", "reject").contains(action);
        // 财审与业务审核分开办理，只有已审工价才进入财务复核。
        boolean rateFinance = k == Rate && ("financeApprove".equals(action) || "financeReverse".equals(action));
        if (k == Rate && !add && !rateFinance && (rateAction || DRAFT.equals(r.status))) verifyRateApproval(r, action);
        if (k == Rate && "reverse".equals(action)) check(!Boolean.TRUE.equals(r.financeChecked), "请先撤销工价财审");
        // 已提交检验单在关闭开关后仍需先撤回再编辑。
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
        // 正向操作复核供应商有效性。冲销与作废保留原供应商身份和权限校验。
        boolean release="void".equals(action)||"reverse".equals(action);
        // 已核实当前版本、单据范围和原仓操作权。在释放预留或冲销实存之前先检查签收。
        if (release && k == Inbound) deliverySignatures.beforeInboundRelease(r.id);
        // 换来源与释放都会改变旧订单可用量，不能只检查新归属。允许已完成采购释放历史占用。
        if ((release || update) && (k == Hold || k == Transit)) requireReservationHistory(k, r);
        // 自动退货已复核原检验、真实来源和目标授权。手工退货释放额度也须取得原批次和来源范围。
        if (release && (k == Return || k == Reject) && r.autoReturnOf == null) requireReturnHistory(k, r);
        boolean generatedByDelivery = !add && (k == Receipt || k == Inbound) && requireDeliveryHistory(k, r, release);
        var old=r.status;
        SupplyRecord previous = null;
        if (add || update) {
            check(DRAFT.equals(old),"只有草稿可以编辑");
            if (k.requiresTransfer()) require(allowed(k.permission+"transfer"));
            var values=command.values();
            if (update && values==null && command.extensions()!=null && !command.extensions().isEmpty()) {
                values=Map.of();
            }
            // 旧值参与必填和规则差异校验，不能直接引用即将被补丁修改的实体。
            if ((k.inspection() || k.delivery() || k == Receipt || k == Inbound || k == Return || k == Reject || k.mpsExecution()
                    || k == Hold || k == Transit || k == Issue || k == Extra || k == Refund) && update) {
                // 仅保留本次修改前的受控字段用于规则校验。
                previous = new SupplyRecord();
                // 实体只有不可变的标量值，无额外深拷贝需求。
                BeanUtils.copyProperties(r, previous);
            }
            // 只合并当前操作获授权的字段。
            patch(k,r,values,add);
            if (k.delivery() && values.containsKey("deliveryImages")) {
                // 新绑定图片必须属于当前操作者或有文件查询权，移除只改关联。
                verifyImages(r.deliveryImages, previous == null ? null : previous.deliveryImages);
            }
            // 自动单的原始关联必须可追溯，不允许通过改挂来源绕开后续的反向授权。
            if (generatedByDelivery) check(Objects.equals(previous.inboundMode, r.inboundMode)
                    && Objects.equals(previous.sourceId, r.sourceId)
                    && Objects.equals(previous.purchaseId, r.purchaseId), "自动生成的单据不能更换来源，请先作废后重新转单");
            // 换绑必须能释放旧行，禁止把隐藏数量、库位或条码挪给新来源。
            if (previous != null && k == Inbound && (!Objects.equals(previous.sourceId, r.sourceId)
                    || !Objects.equals(previous.inboundMode, r.inboundMode))) {
                require(view(k, "sourceId"));
                origin(previous.sourceId, inboundSources(previous), true);
                fields.requireEdit(k.resource, "quantity");
                fields.requireEdit(k.resource, "binId");
                if (previous.materialBarcode != null) fields.requireEdit(k.resource, "materialBarcode");
            }
            if (previous != null && k.mpsExecution() && (!Objects.equals(previous.mpsLineId, r.mpsLineId)
                    || !Objects.equals(previous.sourceId, r.sourceId) || !Objects.equals(previous.productionId, r.productionId))) {
                // 修改归属不能将既有数量挪到另一个无权操作的生产行。
                if (previous.mpsLineId != null || r.mpsLineId != null || k == Progress || k == Accept) {
                    fields.requireEdit(k.resource, "quantity");
                    requireExecutionHistory(k, previous);
                }
            }
            if (previous != null && (k == Return || k == Reject)) requireReturnChange(k, previous, r);
            if (previous != null && (k == Issue || k == Extra || k == Refund)) {
                requireMaterialChange(k, previous, r);
            }
            if (k == Schedule && changedSchedule(previous, r)) {
                workdays.validateProductionDate(r.bizDate);
            }
            // 单张、拆排和顺延复用同一套公司必填与值规则。
            if (k == Schedule) pageFields.validateRequired(k.resource, r, previous);
            if (k.delivery() || k == Receipt) {
                if (previous != null && k == Receipt && !Objects.equals(demandKey(previous), demandKey(r))) {
                    // 换配码会转移原收货数量的占用，原配码已失权时也不能直接清空。
                    fields.requireEdit(k.resource, "quantity");
                    if (previous.bomId != null) {
                        var originalDemand = demandKey(previous);
                        require(canReadProcurementDemand(previous) && previous.orderId != null
                                && demand(previous.orderId, null).stream()
                                .anyMatch(plan -> Objects.equals(originalDemand, demandKey(plan))));
                    }
                }
                if (previous != null && (!Objects.equals(previous.purchaseId,r.purchaseId)
                        || !Objects.equals(previous.sourceId,r.sourceId))) {
                    // 禁止将无权修改的原数量或批次带到其他采购/送货来源。
                    fields.requireEdit(k.resource, "quantity");
                    fields.requireEdit(k.resource, "batch");
                    if (k == Receipt && previous.materialBarcode != null) {
                        fields.requireEdit(k.resource, "materialBarcode");
                        require(barcodeVisible(previous));
                    }
                    if (previous.sourceId != null) {
                        require(view(k, "sourceId"));
                        origin(previous.sourceId, List.of(FabricDelivery.name(), AccessoryDelivery.name()), true);
                    }
                    check(!orderLines(false, previous.purchaseId, null, false).isEmpty(), "原采购明细不可用");
                }
                pageFields.validateRequired(k.resource, r, previous);
            }
            // 自动入库与人工保存统一执行公司必填和值规则，不能因跳过前端而绕开。
            if (k == Inbound || k == Hold || k == Transit) pageFields.validateRequired(k.resource, r, previous);
            if (k.inspection()) {
                // 切换收货批次或检验方式时，禁止把原物料的无权数值挪给其他批次。
                validateInspectionPatch(k, r, previous, values);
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
            } else if (k == Inbound) {
                // 独立审批动作不夹带表单内容，财审不重复过账。
                inboundTransition(r, action);
            } else if (k == FabricQuality && "shortageCount".equals(action)) {
                // 仅创建盘点草稿，审核和过账仍由库存业务办理。
                createShortageCount(r, false);
            } else if (rateFinance) {
                // 财审不改业务状态或价格，保留当前已审核单与下游引用。
                rateFinanceTransition(r, action);
            } else if (!rateAction) {
                // 工价提交、撤回和驳回保持草稿，仅追加版本事件。审核仍走公共状态机。
                r.status=next(k,old,action);
            }
        }
        if (release) {
            if (k == FabricQuality && r.inspectionCountId != null) {
                // 反向先锁定下游并复查状态与权限，禁止盘点仍生效时撤销复检。
                require(view(k, "countNumber"));
                inspectionStock.getObject().guardInspectionReverse(r.inspectionCountId);
            }
            // 释放不要求来源仍可接单，但原生产制单和上游仍必须在操作员范围内。
            if (k.mpsExecution()) lockExecutionRelease(k, r);
            // 排产锁内复核全部裁剪计划，避免已转计划失去有效来源。
            if (k == Schedule && APPROVED.equals(old)) cutting.requireScheduleFree(r.id);
            // 旧付款冲销会改变对账时的结算余额，须先撤销有效对账。
            if (k == Settlement || k == Payment) statements.guardSupply(r, false);
            if (r.mpsId != null) requireMaterialHistory(k, r);
            // 科目被有效档案引用时只可停用，避免作废导致历史关联失效。
            if (k == Subject) check(!dao.usedSubject(r.id), "科目已有档案、下级科目或凭证引用，不能作废");
            // 原单尚处于有效状态时先释放自动退单。后续任一保护失败即回滚整个冲销。
            if (k.inspection() && "reverse".equals(action)) inspectionReturn(k, r, true);
            if ("reverse".equals(action) && (k.delivery() || k.quality())) {
                if (k.delivery()) check(r.signedLotId == null, "请先撤销送货签收");
                reverseGeneratedDelivery(k, r);
            }
            if (k == Inbound && POSTED.equals(old)) {
                var linked = dao.generatedReservationTargets(r.id);
                if (!linked.isEmpty()) {
                    require(allowed(Inbound.permission + "autoAllot"));
                    linked.forEach(reservationAllot::release);
                }
            }
            // 报工与送货单被预约或拼柜引用后，必须先释放有效装运任务。
            if (k.delivery() || k == Progress) transport.getObject().guardSupply(r.id);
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
        } else if (rateAction && !"submit".equals(action) || rateFinance && "financeReverse".equals(action)) {
            // 撤销类动作不承接新业务，允许原档案停用，但须继续具备来源查询和字段权限。
            require(allowed("partner:factory:query") && see("partnerFactory", "code", "name")
                    && allowed("process:outsource:query") && see("processOutsource", "name"));
        } else if (k == Inbound && "financeReverse".equals(action)) {
            // 撤财审不受例外开关停用影响，仍复核来源与仓库。
            origin(r.sourceId, inboundSources(r), true);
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
        } else if (k == Subject && "disable".equals(action)) {
            // 父级停用前先解除全部下级引用，不能把仍在使用的子树错误地展示成顶级。
            check(!dao.exists(Wrappers.lambdaQuery(SupplyRecord.class).eq(SupplyRecord::getKind,Subject.name())
                    .eq(SupplyRecord::getSubjectId,r.id).ne(SupplyRecord::getStatus,"VOID")), "请先调整下级科目后再停用");
        } else if (!"disable".equals(action)) {
            validate(k,r,add,update);
            // 来源自动带出的条码也只能由有权新增或改写该字段的人员确认，流程本身不能悄悄改码。
            if ((k == Receipt || k == Inbound) && !Objects.equals(originalBarcode, r.materialBarcode)) {
                check(add || update, "原单条码已变化，请先复核草稿");
                fields.requireEdit(k.resource + (add ? "Create" : ""), "materialBarcode");
            }
            // 物料和收货批量由真实来源确认后再锁版，不能使用更换来源前的分类。
            if (k.inspection() && (add || update)) lockInspectionPlan(k, r, previous, command.expectedPlanId());
            // 领补料按本次用料订单，不把所领批次的历史采购单当作领料订单。
            if ((k == Issue || k == Extra) && ("approve".equals(action) || "post".equals(action))) {
                warehouseMaterialPolicies.guardTransfer(r.warehouseId, r.orderId);
            }
            // 检验主键和版本已锁定，先保存受控明细，同事务内从本次卷疵数据判定，主单失败一并回滚。
            if (k.inspection() && (add || update)) {
                inspectionDetails.save(k, r, command.values() == null ? Map.of() : command.values(), add, () -> inspectionRoll(r));
            } else if (k.inspection() && ("submit".equals(action) || "approve".equals(action))) {
                inspectionDetails.verifySaved(r, () -> inspectionRoll(r));
            }
            // 草稿即时判定，提交时锁定。无提交流程的草稿在审核时再次复核。
            if (k == FabricQuality && (add || update || "submit".equals(action)
                    || "approve".equals(action) && !Boolean.TRUE.equals(r.submitted))) {
                r.scoreResult = !InspectionType.EXEMPT.equalsValue(r.inspectionType) && automation.get(InspectionPolicies.SCORE)
                        ? inspectionScore(r) : null;
            }
        }
        // 仅对入库来源的面料全检尝试转盘点，手工转单和其他来源不触发联动审核。
        boolean countCreated = k == FabricQuality && "approve".equals(action) && InspectionSource.INBOUND.equalsValue(r.sourceType)
                && InspectionType.FULL.equalsValue(r.inspectionType) && automation.get(InspectionPolicies.SHORTAGE_COUNT)
                && createShortageCount(r, true);
        RequestUtil.verifyCurrentSession();
        // 转单、批量新增与手工改期都须复核最终送货日期。
        if (k.delivery() && (add || update)) stockPeriods.requireDeliveryOpen(r.bizDate);
        if (add) check(dao.insert(r)==1,"未能保存");
        else {
            var condition=Wrappers.lambdaUpdate(SupplyRecord.class).eq(SupplyRecord::getId,r.id)
                    .eq(SupplyRecord::getKind,r.kind).eq(SupplyRecord::getStatus,old);
            if (toggle) condition.eq(SupplyRecord::getScheduleLocked, !r.scheduleLocked);
            // 同状态的财审切换还需校验原财审标记及实体版本。
            if (rateFinance || k == Inbound && ("financeApprove".equals(action) || "financeReverse".equals(action))) {
                condition.eq(SupplyRecord::getFinanceChecked, !r.financeChecked);
            }
            // 更新时再次限定原记录的仓库，未关联仓库的单据继续按本人或部门授权处理。
            var scope=resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE);
            if (scope.kind()!=ResolvedDataScope.Kind.ALL) {
                // 用户可操作的仓库覆盖原仓与新仓，先前已校验实际更新目标。
                condition.and(q -> q.isNull(SupplyRecord::getWarehouseId)
                        .or(!scope.warehouseIds().isEmpty()).in(!scope.warehouseIds().isEmpty(),SupplyRecord::getWarehouseId,scope.warehouseIds()));
            }
            if (k == Bom || k == Substitute) {
                // 精确复查原款号，禁止把空授权变成无条件更新，也无需读取全量档案。
                require(originalStyleId != null && !styles(originalStyleId, null).isEmpty());
                condition.eq(SupplyRecord::getStyleId, originalStyleId);
            }
            // 旧时间来自锁定的主单，清空后交给统一审计填充器写入本次更新时间。
            r.setUpdateTime(null);
            check(dao.update(r,k.scope==null?condition:scopes.update(condition,k.scope,SupplyRecord::getDepartmentId,
                    SupplyRecord::getCreateBy))==1,"记录已变化或无操作权限");
        }
        if (k == Receipt && (release || !Objects.equals(originalBarcode, r.materialBarcode))) {
            // 同一版本内先释放旧码，再登记新码，唯一键冲突会回滚整个事务。
            if (originalBarcode != null) check(dao.releaseReceiptBarcode(r.id, originalBarcode) == 1, "原条码占用已变化");
            if (!release && r.materialBarcode != null) check(dao.bindReceiptBarcode(r) == 1, "收货条码登记失败");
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
        if (k == Hold && r.reservationId != null && add) event = generated ? "transitAllot" : "reserveAllot";
        check(dao.event(IdWorker.getId(),r,event,delta,RequestUtil.getRequestUserId(),DateUtil.now())==1,"记账失败");
        // 盘点和供货单关联已经落库。后续的审批、库存记账、退货任一失败均由原事务回滚。
        if (countCreated && automation.get(InspectionPolicies.SHORTAGE_APPROVE)) {
            advanceShortageCount(inspectionStock.getObject(), r.inspectionCountId);
        }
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
        // 排产审批和可选的裁剪草稿一次提交，保留审核独立授权。
        if (k == Schedule && r.mpsLineId != null && "approve".equals(action)) cutting.fromSchedule(r);
        if (k == Hold && r.reservationId != null && add) reservationAllot.create(r, generated);
        if (k == Inbound && "post".equals(action) && automation.get(ReservationPolicies.CREATE)) reserveInbound(r);
        return txt(r.id);
    }

    /**
     * 锁后检查工价提交状态，避免自审及工作簿绕过。
     * 核实草稿 -> 读取相同版本的提交事件 -> 已提交时限制审核人和可执行动作，否则按公司策略检查送审要求。
     * @param row 已经按操作范围加锁并核实版本的工价
     * @param action 当前动作，只有状态流转能产生提交或解除提交的版本
     * @throws BusinessException 无权查看审批依据、本人审核或状态不匹配时拒绝
     */
    private void verifyRateApproval(SupplyRecord row, String action) {
        // 草稿之外的审核、冲销、作废由通用状态机处理，不能给已审单重复送审。
        check(DRAFT.equals(row.status), "只有工价草稿可办理提交、撤回或驳回");
        // 版本与提交事件一一对应。普通编辑和作废不读取开关，也不能解锁已提交的原单。
        boolean submitted = !dao.submittedRates(List.of(row)).isEmpty();
        if ("update".equals(action) || "void".equals(action)) {
            check(!submitted, "工价已提交，请先撤回或由审核人驳回");
            return;
        }
        // 关闭开关前送审的工价仍须由他人复核，开关不能绕过已开始的流程。
        boolean required = submitted || automation.get(RatePolicies.SUBMIT);
        if (!required && "approve".equals(action)) return;
        // 流程动作不接受改价，送审和审核必须能看到实际工价及对应工序、加工厂。
        require(see(Rate.resource, "submitted", "price", "factoryId", "processId", "bizDate"));
        if ("submit".equals(action)) {
            check(required && !submitted, "公司未启用工价提交或工价已提交");
            return;
        }
        // 撤回、驳回与开启流程后的审核均须命中当前版本的提交记录。
        check(submitted, "请先提交工价");
        if ("approve".equals(action) || "reject".equals(action)) {
            // 提交版本的更新人由 MybatisPlusFillHandler 写入，提交期间所有编辑入口均被锁定。
            check(row.getUpdateBy() != null && !Objects.equals(row.getUpdateBy(), RequestUtil.getRequestUserId()),
                    "工价提交人不能审核或驳回本人提交的工价");
        }
    }

    /**
     * 复核工价财审与撤销权限，保留工价及关联金额。
     * 核实财审依据 -> 检查业务状态及原财审标记 -> 撤销时防止已有外发占用 -> 切换财审标记。
     * @param row 已锁定工价草稿或历史工价
     * @param action 财审或撤销财审
     * @throws BusinessException 审批依据缺失、状态错误或关联外发仍有效时中止
     */
    private void rateFinanceTransition(SupplyRecord row, String action) {
        // 只允许复核有权查看的工价、工厂和工序，不要求采购单或入库权限。
        require(see(Rate.resource, "financeChecked", "price", "factoryId", "processId", "bizDate"));
        // 已审核才允许财审，重复执行及逆序操作均无效。
        boolean approve = "financeApprove".equals(action);
        check(APPROVED.equals(row.status) && Boolean.TRUE.equals(row.financeChecked) != approve, "工价财审状态已变化，请核对原单");
        // 原单与外发建单共用工价行锁，任何部门的有效下游均阻断撤财审。
        if (!approve) check(!dao.usedRecord(row.id), "请先撤销关联的外发加工单");
        row.financeChecked = approve;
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

    /** 换源先释放旧批次占用，再由原校验流程锁新来源并继承仓、物料和条码。 */
    void requireReturnChange(SupplyKind kind, SupplyRecord original, SupplyRecord draft) {
        if (Objects.equals(original.sourceId, draft.sourceId)) return;
        require(original.autoReturnOf == null);
        fields.requireEdit(kind.resource, "quantity");
        requireReturnHistory(kind, original);
        // 两种退货的条码都是只读继承值，换卷时不能把上一次的卷码当成本次人工输入。
        draft.materialBarcode = null;
    }

    /** 换源、作废和冲销按真实上游复核原权限，历史单据无需重新符合新增条件。 */
    void requireReturnHistory(SupplyKind kind, SupplyRecord row) {
        require((kind == Return || kind == Reject) && row.sourceId != null && view(kind, "sourceId"));
        var source = Inbound;
        if (kind == Reject) {
            // 仅用于区分历史来料质检和两个独立检验入口，任何字段均须在锁内按原范围重取。
            var reference = dao.selectById(row.sourceId);
            require(reference != null && kind.sources.contains(reference.kind));
            source = valueOf(reference.kind);
            require(view(source, "rejected"));
        }
        require(allowed(source.permission + "query") && see(source.resource, "number", "status", "quantity"));
        var parent = read(source, row.sourceId, true);
        // 当前单的旧仓已核实操作权。只允许原仓、物料和采购行一致的退货释放该批额度。
        require(Objects.equals(parent.warehouseId, row.warehouseId) && Objects.equals(parent.materialId, row.materialId)
                && Objects.equals(parent.purchaseId, row.purchaseId)
                && (kind == Return ? row.sourceId.equals(row.lotId) : InspectionSource.receipt(parent.sourceType)));
        if (parent.purchaseId != null) {
            // 仅辨识单据类别。按采购头范围和采购行归属重读，已结案允许释放原占用。
            require(parent.purchaseOrderId != null && Objects.equals(parent.purchaseOrderId, row.purchaseOrderId));
            var header = orders.selectById(parent.purchaseOrderId);
            require(header != null && (OrderKind.FABRIC_PURCHASE.name().equals(header.getKind())
                    || OrderKind.ACCESSORY_PURCHASE.name().equals(header.getKind())));
            require(visiblePurchaseLine(parent, OrderKind.valueOf(header.getKind())) != null);
        }
    }

    /** 原单已锁定。采购退货与应付结算共用同一批额度，外发验收按合格量结算。 */
    static void checkReturnAndSettlement(SupplyKind kind, SupplyRecord row, SupplyRecord parent, List<SupplyRecord> children) {
        // 查询不按操作员过滤，排除本单和已撤销单据。退货过账还会在原有库存流程单独复核可用量。
        BigDecimal occupied = sum(children.stream().filter(child -> !Objects.equals(child.id, row.id)
                && ACTIVE.contains(child.status) && (Return.name().equals(child.kind) || Settlement.name().equals(child.kind))));
        BigDecimal limit = kind == Return ? parent.quantity : good(parent);
        check(occupied.add(row.quantity).compareTo(limit) <= 0, kind == Return
                ? "超出原入库数量，请先核对退货和结算占用" : "可结算数量不足");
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

    /**
     * 解析受控方式，采购入库与采购进度追溯共用相同的直接来源规则。调用方另验原单状态、字段及范围。
     * @param row 含真实入库方式的采购入库行
     * @return 与入库方式对应的检验、收货或采购退货类型
     */
    public static List<String> inboundSources(SupplyRecord row) {
        // 只有既有合格入库可省略方式，非法值不回退到普通入库。
        if (row.inboundMode == null || InboundMode.DEVIATION.equalsValue(row.inboundMode)) return Inbound.sources;
        if (InboundMode.FRAME.equalsValue(row.inboundMode)) return List.of(AccessoryQuality.name());
        if (InboundMode.UNTESTED.equalsValue(row.inboundMode)) return List.of(Receipt.name());
        check(InboundMode.REENTRY.equalsValue(row.inboundMode), "入库方式无效");
        return List.of(Return.name());
    }

    /** 核对独立操作权限 -> 处理财审或强批 -> 常规过账和冲销继续走原状态机。 */
    private void inboundTransition(SupplyRecord row, String action) {
        // 采购财审不改变库存状态，采用同一版本和同一审批事件。
        if ("financeApprove".equals(action) || "financeReverse".equals(action)) {
            require(see(Inbound.resource, "financeChecked", "purchaseId", "quantity", "sourceId"));
            // 财审必须有原采购价格查看权限。
            require(canPrice(row));
            // 已过账可先撤财审再冲销，撤销仍保留既有库存。
            boolean approve = "financeApprove".equals(action);
            check((APPROVED.equals(row.status) || !approve && POSTED.equals(row.status))
                    && Boolean.TRUE.equals(row.financeChecked) != approve, "财审状态已变化，请核对原单");
            row.financeChecked = approve;
            return;
        }
        if ("reverse".equals(action)) {
            // 防止已财审的单据直接被冲销。
            check(!Boolean.TRUE.equals(row.financeChecked), "请先撤销入库财审");
            origin(row.sourceId, inboundSources(row), true);
        }
        if ("post".equals(action) && automation.get(InspectionPolicies.FINANCE)) {
            require(view(Inbound, "financeChecked"));
            check(Boolean.TRUE.equals(row.financeChecked), "请先办理入库财审");
        }
        // 普通审核不能放行未检或不合格特采，强批不能代替合格入库审核。
        if ("approve".equals(action) || "forceApprove".equals(action)) {
            boolean forced = InboundMode.UNTESTED.equalsValue(row.inboundMode)
                    || InboundMode.DEVIATION.equalsValue(row.inboundMode);
            check(forced == "forceApprove".equals(action), "请使用与来源相符的入库审批方式");
            if (forced) {
                require(allowed(Inbound.permission + "approve") && see(Inbound.resource, "inboundMode", "quantity", "remark"));
                check(!blank(row.remark), "未检或不合格入库须在备注中说明原因");
            }
            row.status = next(Inbound, row.status, "approve");
            return;
        }
        row.status = next(Inbound, row.status, action);
    }

    /** 过滤有效占用并排除本单 -> 分别汇总合格入库与不良退货、特采共用的数量。 */
    static BigDecimal inspectedUse(List<SupplyRecord> children, Long current, boolean defective) {
        // 不合格池只能包含不良退货及不合格特采。
        return sum(children.stream().filter(row -> !Objects.equals(current, row.id) && ACTIVE.contains(row.status))
                .filter(row -> defective ? Reject.name().equals(row.kind)
                        || Inbound.name().equals(row.kind) && InboundMode.DEVIATION.equalsValue(row.inboundMode)
                        : Inbound.name().equals(row.kind) && (row.inboundMode == null || InboundMode.FRAME.equalsValue(row.inboundMode))));
    }

    /** 按真实来源区分用量池 -> 对所有部门有效下游求和 -> 比较当前累计量与锁内额度。 */
    static void checkSourceQuantity(SupplyKind kind, SupplyRecord row, SupplyRecord parent, List<SupplyRecord> claims) {
        // 送检与未检入库均占收货总量，特采与不良退货均占不合格量。
        boolean defective = kind == Reject || kind == Inbound && InboundMode.DEVIATION.equalsValue(row.inboundMode);
        // 合格池按实测不合格量扣减，红单回引与其他业务按原始数量。
        BigDecimal limit = defective ? num(parent.rejected)
                : kind == Inbound && (row.inboundMode == null || InboundMode.FRAME.equalsValue(row.inboundMode)) ? good(parent) : parent.quantity;
        // 只计算持久化的同一来源，不能按当前人的可见下游计算额度。
        BigDecimal used;
        if (kind.quality() || kind == Inbound && InboundMode.UNTESTED.equalsValue(row.inboundMode)) {
            used = inspected(claims, row.id);
        } else if (defective || kind == Inbound && (row.inboundMode == null || InboundMode.FRAME.equalsValue(row.inboundMode))) {
            used = inspectedUse(claims, row.id, defective);
        } else {
            used = sum(claims.stream().filter(other -> !Objects.equals(other.id, row.id)
                    && kind.name().equals(other.kind) && ACTIVE.contains(other.status)));
        }
        check(used.add(row.quantity).compareTo(num(limit)) <= 0, "超过来源剩余数量");
    }

    /** 核对审批例外开关 -> 锁定采购收货或退单 -> 带入条码并拒绝错卷、错框。 */
    private void bindInboundBarcode(SupplyKind kind, SupplyRecord row, SupplyRecord parent) {
        if (kind == Inbound && row.inboundMode != null) {
            require(view(kind, "inboundMode"));
            if (InboundMode.UNTESTED.equalsValue(row.inboundMode)) {
                check(automation.get(InspectionPolicies.UNTESTED), "公司未允许未检入库");
            } else if (InboundMode.DEVIATION.equalsValue(row.inboundMode)) {
                check(automation.get(InspectionPolicies.DEVIATION), "公司未允许不合格特采");
            }
        }
        // 合格、特采及拒收均回到原收货批次。红单只继承本次退货的条码和来源。
        var source = parent;
        if (Inbound.sources.contains(parent.kind)) {
            require(view(valueOf(parent.kind), "sourceId"));
            source = origin(parent.sourceId, List.of(Receipt.name()), true);
            check(Objects.equals(source.purchaseId, row.purchaseId) && Objects.equals(source.warehouseId, row.warehouseId)
                    && Objects.equals(source.materialId, row.materialId), "原收货仓库或物料已变化");
            // 分类免检在入库和过账时也须有效，停用后不再允许沿旧免检单新入库。
            if (kind == Inbound && InspectionType.EXEMPT.equalsValue(parent.inspectionType)) {
                require(canExempt(valueOf(parent.kind)));
                check(dao.exemptMaterials(List.of(row.materialId), true).contains(row.materialId), "免检资格已失效");
            }
        }
        if (InboundMode.FRAME.equalsValue(row.inboundMode)) {
            // 整框仅支持一张已全量覆盖该框的合格辅料检验，不得用零散合格量拼成框。
            require(view(Receipt, "quantity"));
            check(!blank(source.materialBarcode) && row.quantity.compareTo(source.quantity) == 0
                    && row.quantity.compareTo(good(parent)) == 0, "整框入库须采用同框全量合格的辅料检验单");
        }
        if (source.materialBarcode != null) {
            require(view(valueOf(source.kind), "materialBarcode") && view(kind, "materialBarcode"));
            check(row.materialBarcode == null || row.materialBarcode.equals(source.materialBarcode), "条码与来源卷码或框码不符");
            row.materialBarcode = source.materialBarcode;
        } else {
            check(row.materialBarcode == null, "请先在采购收货中绑定卷码或供应商框码");
        }
    }

    /** 核对采购生产来源字段 -> 限定原生产订单及同物料、同用料、同配码 -> 返回可选用料。 */
    private List<Option> receiptDemand(Long purchaseId, String keyword) {
        require(allowed(Receipt.permission + "transfer") && view(Receipt, "purchaseId"));
        if (purchaseId == null) return List.of();
        // 从有权采购行取得生产单和分摊来源，不接受外部任意指定订单。
        var candidates = orderLines(false, purchaseId, null, false);
        if (candidates.isEmpty()) return List.of();
        var line = candidates.getFirst();
        if (line.getSourceOrderId() == null || line.getSourceBomId() == null) return List.of();
        var head = orders.selectById(line.getOrderId());
        require(see(OrderKind.valueOf(head.getKind()).resource + "Line", "productionNo"));
        // 生产订单本身的记录范围、转单状态及可见数量由物料计划服务裁剪。
        return transferableDemand(Receipt, line.getSourceOrderId(), keyword).stream()
                .filter(plan -> purchaseDemandMatches(line, plan))
                .map(plan -> new Option(demandKey(plan), plan.getSourceOrderNo() + " · " + plan.getItemName()
                        + " · " + plain(plan.getPlannedQty()))).toList();
    }

    /** 复核生产订单、用料和物料一致 -> 验证所选配码实际在采购行分摊内。 */
    static boolean purchaseDemandMatches(OrderLineEntity line, MaterialPlanLineVO demand) {
        if (line.getSourceOrderId() == null || line.getSourceBomId() == null
                || !line.getSourceOrderId().equals(demand.getSourceOrderId())
                || !line.getSourceBomId().equals(demand.getSourceBomId())
                || !Objects.equals(line.getItemId(), demand.getItemId())
                || demand.getSourceLineIds() == null || demand.getSourceLineIds().isEmpty()) return false;
        // 配码来自生产订单用料需求，按原始字符串主键比较，不能从颜色名称猜测。
        var key = demand.getSourceLineIds().getFirst();
        return line.getSourceLineIds() != null && line.getSourceLineIds().contains(key)
                && (line.getDemandShares() == null || line.getDemandShares().portions().isEmpty()
                || line.getDemandShares().get(key) != null && new BigDecimal(line.getDemandShares().get(key)).signum() > 0);
    }

    /** 匹配锁内采购行与用料 -> 核对配码分摊余额 -> 绑定供应商卷码、框码。 */
    private void verifyReceiptBinding(SupplyRecord row, OrderLineEntity line, SupplyRecord delivery, List<SupplyRecord> claims) {
        if (delivery != null && delivery.bomId != null) {
            require(view(valueOf(delivery.kind), "demand") && view(Receipt, "demand"));
            check(Objects.equals(demandKey(row), demandKey(delivery)), "请选择送货单所绑定的订单用料");
        }
        if (row.bomId != null) {
            require(view(Receipt, "demand") && Objects.equals(row.orderId, line.getSourceOrderId()));
            check(dao.lockOrder(row.orderId) != null && receiptDemand(row.purchaseId, null).stream()
                    .anyMatch(option -> option.value().equals(demandKey(row))), "用料不属于原采购行或生产订单不可用");
            // 分摊存在时须按配码限量；无分摊数据的历史单仍使用采购行的整行上限。
            if (line.getDemandShares() != null && !line.getDemandShares().portions().isEmpty()) {
                var quota = line.getDemandShares().get(txt(row.styleLineId));
                var occupied = sum(claims.stream().filter(other -> Receipt.name().equals(other.kind)
                        && Objects.equals(demandKey(other), demandKey(row))));
                check(quota != null && occupied.add(row.quantity).compareTo(new BigDecimal(quota)) <= 0,
                        "收货量超过采购行分摊的用料数量");
            }
        }
        if (delivery != null && !blank(delivery.deliveryBarcode)) {
            // 送货登记过条码时只能整卷、整框收取，不能一张码重复收货。
            require(view(valueOf(delivery.kind), "deliveryBarcode") && view(Receipt, "materialBarcode"));
            check(row.quantity.compareTo(delivery.quantity) == 0, "已绑定送货条码，请整卷或整框收货");
            check(row.materialBarcode == null || delivery.deliveryBarcode.equals(row.materialBarcode), "条码与送货记录不符");
            row.materialBarcode = delivery.deliveryBarcode;
        }
        if (!blank(row.materialBarcode)) {
            // 对同采购行给出可理解的重复提示；其他采购行并发冲突由唯一键兜底。
            check(claims.stream().noneMatch(other -> Receipt.name().equals(other.kind)
                    && row.materialBarcode.equals(other.materialBarcode)), "该条码已有有效收货记录");
        }
    }

    /** 采购行必须在本人范围，且来源生产订单号可见，方可读取其关联的订单用料。 */
    private boolean canReadProcurementDemand(SupplyRecord row) {
        if (row.purchaseId == null || orderLines(false, row.purchaseId, null, false).isEmpty()) return false;
        // 同一物料跨采购档案不可用另一档案的字段权限替代。
        var head = orders.selectById(row.purchaseOrderId);
        return head != null && see(OrderKind.valueOf(head.getKind()).resource + "Line", "productionNo");
    }

    /**
     * 写入或选单时重新建立空的来源集合 -> 核实本次真实条码链。
     * @param row 待验证的单据
     * @return 来源不可见时返回假，绝不沿用列表或其他写入的查询结果
     */
    private boolean barcodeVisible(SupplyRecord row) {
        // 每次独立校验均重新读取原始来源与操作范围。
        return barcodeVisible(row, new HashMap<>());
    }

    /**
     * 沿实际条码向源头追溯 -> 逐级检查来源记录和字段 -> 按原送货条码或直接收货判断。
     * @param row 当前单据
     * @param sources 本次读取中已按真实供货类型及来源范围校验的结果
     * @return 无来源、循环引用或已撤权时不泄露条码
     */
    private boolean barcodeVisible(SupplyRecord row, Map<Long, Optional<SupplyRecord>> sources) {
        // 红单可再次回引，用主键去重以防历史脏数据形成环。
        var seen = new HashSet<Long>();
        var current = row;
        while (current != null && seen.add(current.id)) {
            var kind = valueOf(current.kind);
            if (kind.delivery()) return view(kind, "deliveryBarcode") && Objects.equals(row.materialBarcode, current.deliveryBarcode);
            if (!kind.quality() && !view(kind, "materialBarcode")) return false;
            if (current.sourceId == null) return kind == Receipt;
            if (!view(kind, "sourceId")) return false;
            // 仅允许走真实供货来源，不把物料或采购行主键猜成供货单。
            if (kind.quality() && !InspectionSource.receipt(current.sourceType)) return false;
            // 每一层都通过严格来源范围，不允许在前检主键碰撞时跳转到供货表。
            var source = visibleSource(current.sourceId, sources);
            if (source == null) return false;
            // 兼容没有送货条码的历史收货。
            if (kind == Receipt && valueOf(source.kind).delivery() && source.deliveryBarcode == null) return true;
            current = source;
        }
        return false;
    }

    /** 核对例外来源与配置 -> 查有权收货或红单 -> 按全部有效占用计算可转余额。 */
    public List<Option> inboundOptions(SupplyKind kind, String field, InboundMode mode, String keyword) {
        require(kind == Inbound && "sourceId".equals(field) && allowed(Inbound.permission + "query")
                && allowed(Inbound.permission + "transfer") && see(Inbound.resource, "inboundMode", "sourceId"));
        if (mode == InboundMode.FRAME) return frameOptions(keyword);
        if (mode == InboundMode.DEVIATION) {
            check(automation.get(InspectionPolicies.DEVIATION), "公司未允许不合格特采");
            return qualityOptions(Inbound, keyword, true);
        }
        // 未检用收货可检余额，红单用已过账退货余额，来源类型由服务端决定。
        boolean receipt = mode == InboundMode.UNTESTED;
        if (receipt) check(automation.get(InspectionPolicies.UNTESTED), "公司未允许未检入库");
        var source = receipt ? Receipt : Return;
        require(canReadWarehouse() && see(source.resource, "number", "status", "quantity", "warehouseId", "purchaseId"));
        var scope = resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE);
        // 仅从当前查询与操作范围内的实际原单计算可选数量。
        var rows = find(source, null, keyword, receipt ? APPROVED : POSTED, 1, 100).getRecords().stream()
                .filter(row -> includes(scope, row.warehouseId) && row.purchaseId != null
                        && !orderLines(false, row.purchaseId, null, false).isEmpty()).toList();
        if (rows.isEmpty()) return List.of();
        // 一次加载所有部门占用，返回余额时仍按本次目标字段查看权裁剪。
        var children = dao.selectList(Wrappers.lambdaQuery(SupplyRecord.class)
                .select(SupplyRecord::getId, SupplyRecord::getSourceId, SupplyRecord::getKind, SupplyRecord::getQuantity,
                        SupplyRecord::getStatus, SupplyRecord::getInboundMode, SupplyRecord::getSourceType)
                .in(SupplyRecord::getSourceId, rows.stream().map(row -> row.id).toList())
                .in(SupplyRecord::getStatus, ACTIVE)).stream().collect(Collectors.groupingBy(SupplyRecord::getSourceId));
        var result = new ArrayList<Option>();
        for (var row : rows) {
            var claims = children.getOrDefault(row.id, List.of());
            var used = receipt ? inspected(claims, null) : sum(claims.stream().filter(item -> Inbound.name().equals(item.kind)));
            var remaining = row.quantity.subtract(used);
            if (remaining.signum() <= 0) continue;
            var label = row.number;
            if (view(Inbound, "quantity")) label += " · 可入库 " + plain(remaining);
            result.add(new Option(txt(row.id), label, null, null, referenceKeys("sourceId", source.resource, row.id)));
        }
        return result;
    }

    /** 供库存单批量识别绑定关系，仅读取当前请求提供的盘点主键交集，不作为公开检验查询。 */
    public Set<Long> inspectionCountIds(Collection<Long> countIds) {
        if (countIds == null || countIds.isEmpty()) return Set.of();
        // 有效和已冲销的复检历史均保留对原盘点单的引用，不能删除后再以同号替换。
        return dao.selectList(Wrappers.lambdaQuery(SupplyRecord.class).select(SupplyRecord::getInspectionCountId)
                        .eq(SupplyRecord::getKind, FabricQuality.name()).in(SupplyRecord::getInspectionCountId, countIds))
                .stream().map(SupplyRecord::getInspectionCountId).collect(Collectors.toSet());
    }

    /** 汇总已授权复检关联键 -> 在库存服务复核盘点单范围与编号 -> 只回填可见单号。 */
    private void bindInspectionCounts(SupplyKind kind, List<SupplyRecord> rows, List<Map<String, Object>> out) {
        if (kind != FabricQuality || !view(kind, "countNumber") || !allowed("stock:count:query")) return;
        // 盘点单无业务主键透传，查询不到时省略整列值。
        var ids = rows.stream().map(SupplyRecord::getInspectionCountId).filter(Objects::nonNull).toList();
        if (ids.isEmpty()) return;
        var numbers = inspectionStock.getObject().inspectionCountNumbers(ids);
        for (int i = 0; i < rows.size(); i++) {
            var id = rows.get(i).inspectionCountId;
            if (id != null) text(out.get(i), kind, "countNumber", numbers.get(id));
        }
    }

    /** 核对单据身份、审核状态和检验方式，排除抽样、普通收货检验和重复转单。 */
    static void requireCountSource(SupplyRecord row) {
        // 前置检验及样本均不能用来确认库存实数。
        check(FabricQuality.name().equals(row.kind) && APPROVED.equals(row.status) && row.inspectionCountId == null
                && InspectionSource.INBOUND.equalsValue(row.sourceType) && InspectionType.FULL.equalsValue(row.inspectionType),
                "仅已审且未转盘点的入库全检可办理短码盘点");
    }

    /**
     * 通过整卷复检确认短码 -> 核对库存流水和实存 -> 生成盘点草稿并绑定原复检。
     * @param row 已锁定的面料复检
     * @param automatic 审核联动时排除不涉及短码的复检，并额外检查自动转单权
     * @return 本次是否实际生成草稿
     */
    private boolean createShortageCount(SupplyRecord row, boolean automatic) {
        // 自动化只能使用可见的来源和实测数，普通足量复检无需盘点操作授权。
        require(see(FabricQuality.resource, "sourceId", "sourceType", "inspectionType", "quantity")
                && allowed(Inbound.permission + "query") && see(Inbound.resource, "quantity"));
        requireCountSource(row);
        // 只用当前复检原始来源确定账面量，不能将本次不合格量推断为短码。
        var inbound = origin(row.sourceId, List.of(Inbound.name()), true);
        if (automatic && row.quantity.compareTo(inbound.quantity) >= 0) return false;
        if (automatic) {
            // 单独授权自动执行、手工转盘点和转单，开放平台还需有该检验的转盘点路由。
            require(allowed(FabricQuality.permission + "autoShortageCount") && allowed(FabricQuality.permission + "shortageCount")
                    && allowed(FabricQuality.permission + "transfer"));
            RequestUtil.requireOpenRoute("POST /openapi/supply/FabricQuality/transitions/shortageCount");
        }
        require(see(FabricQuality.resource, "countNumber", "sourceId", "sourceType", "inspectionType", "quantity",
                "bizDate", "rolls", "rollNo", "rollQuantity", "warehouseId")
                && allowed(Inbound.permission + "query") && see(Inbound.resource, "materialBarcode", "quantity",
                "warehouseId", "balance", "available", "materialId"));
        // 仅允许按真实来源整卷盘点，抽样量和不合格量都不能作为实际库存。
        var detail = inspectionDetails.find(row.id);
        check(detail != null && detail.getRolls().size() == 1 && !blank(inbound.materialBarcode)
                && inbound.materialBarcode.equals(detail.getRolls().getFirst().getRollNo())
                && row.quantity.compareTo(new BigDecimal(detail.getRolls().getFirst().getRollQuantity())) == 0,
                "请核对本次整卷实测量及原入库条码");
        // 锁定的批次必须尚未发生其他收发，不能按原始卷长冲减已领用或已退货的库存。
        var lot = inspectionLots.getObject().get(inbound.id);
        check(lot != null && Objects.equals(row.warehouseId, lot.warehouseId) && Objects.equals(row.materialId, lot.materialId)
                && Long.valueOf(1).equals(lot.eventMark) && inbound.quantity.compareTo(lot.balance) == 0
                && lot.balance.compareTo(lot.available) == 0 && row.quantity.compareTo(lot.balance) < 0,
                "非短码、已收发或有预占，请按库存实际情况重新盘点");
        // 开放调用须同时具备创建库存盘点的路由授权，仓库、字段和动态必填由库存原服务再次验证。
        RequestUtil.requireOpenRoute("POST /openapi/stock/count");
        var stock = inspectionStock.getObject();
        stock.require(StockKind.count, "fabric");
        var input = new StockUpdateDTO();
        input.put("date", row.bizDate.toString());
        input.put("warehouseId", txt(lot.warehouseId));
        var line = new StockUpdateDTO.Item();
        line.put("lotId", txt(lot.id));
        line.put("quantity", plain(row.quantity));
        line.put("eventMark", txt(lot.eventMark));
        input.setLines(List.of(line));
        // 保存与复检版本、操作历史同一事务。后续校验失败则盘点草稿一并回滚。
        row.inspectionCountId = Long.valueOf(stock.save(StockKind.count, input, true));
        return true;
    }

    /** 按库存盘点配置先提交 -> 使用本次新草稿的连续版本审核 -> 仅独立开启过账时调整实存。 */
    private void advanceShortageCount(StockService stock, Long countId) {
        // 只有当前事务刚创建的第零版盘点单进入自动操作，版本变化会触发原服务的冲突保护。
        int version = 0;
        if (automation.get(StockCountPolicies.SUBMIT)) {
            // 公司强制提交时必须取得提交权限，禁止跳步审核。
            RequestUtil.requireOpenRoute("POST /openapi/stock/count/transitions/submit");
            stock.transition(StockKind.count, "submit", new StockUpdateDTO.Transition(countId, version++));
        }
        // 原盘点服务逐步重验仓库、审批范围、盘中变动、锁期及本人操作权。
        RequestUtil.requireOpenRoute("POST /openapi/stock/count/transitions/approve");
        stock.transition(StockKind.count, "approve", new StockUpdateDTO.Transition(countId, version++));
        if (automation.get(InspectionPolicies.SHORTAGE_POST)) {
            // 审核和过账分别授权，未启用时停留在已审状态。
            RequestUtil.requireOpenRoute("POST /openapi/stock/count/transitions/post");
            stock.transition(StockKind.count, "post", new StockUpdateDTO.Transition(countId, version));
        }
    }

    /**
     * 核对批内重复和来源模式 -> 按来源主键顺序重查整框候选并复用入库写流程 -> 按扫码顺序返回。
     * @param kind 仅接受采购入库
     * @param input 每框一张检验单及独立库位和动态值
     * @return 按原扫码顺序排列的采购入库主键。任一框失效或失权整批回滚。
     */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public List<String> frameReceipts(SupplyKind kind, DeliveryBatchDTO.Frames input) {
        // 入口受普通采购入库查询、新增与转单权限共同控制。
        require(kind == Inbound && allowed(Inbound.permission + "query") && allowed(Inbound.permission + "add")
                && allowed(Inbound.permission + "transfer") && see(Inbound.resource, "materialBarcode", "sourceId",
                "inboundMode", "quantity", "binId"));
        // 先查整批格式，按来源稳定排序以避免两组逆序扫码互锁。
        var order = frameOrder(input.rows());
        for (int index : order) {
            // 复用新增的字段权限与数值格式校验，末框失权、占用或数量不符时不先给前框发号。
            var values = input.rows().get(index).values();
            var draft = new SupplyRecord();
            patch(Inbound, draft, values, true);
            check(draft.quantity != null && draft.quantity.signum() > 0, "第" + (index + 1) + "行请填写正数入库量");
            var candidates = inboundOptions(Inbound, "sourceId", InboundMode.FRAME, values.get("materialBarcode"));
            check(candidates.stream().anyMatch(item -> values.get("sourceId").equals(item.value())
                            && item.remaining() != null && item.remaining().matches("[0-9]{1,14}([.][0-9]{1,10})?")
                            && draft.quantity.compareTo(new BigDecimal(item.remaining())) == 0),
                    "第" + (index + 1) + "行框码、数量与来源不符，或该框已不可入库");
        }
        // 返回值与前端扫码顺序一一对应，不能用数据库锁定顺序替代。
        var result = new String[input.rows().size()];
        for (int index : order) {
            // 预检不能替代锁内复核，仍由普通新增检查实时来源、占用、原仓库位及动态值。
            RequestUtil.verifyCurrentSession();
            result[index] = execute(Inbound, "add", input.rows().get(index));
        }
        // 上层事务保证不会返回仅部分成功的结果。
        return List.of(result);
    }

    /** 拒绝混入已有单据或非整框模式 -> 检查重复框号及检验单 -> 按来源主键返回原始行号。 */
    static Collection<Integer> frameOrder(List<Command> rows) {
        // 框码保留原有前导零及大小写，主键必须采用候选返回的十进制文本。
        var codes = new HashSet<String>();
        var positions = new TreeMap<Long, Integer>();
        for (int index = 0; index < rows.size(); index++) {
            // 禁止用修改、检验预览或普通入库参数绕过按框校验。
            var command = rows.get(index);
            var values = command.values();
            check(command.id() == null && command.version() == null && command.expectedPlanId() == null && values != null
                    && InboundMode.FRAME.equalsValue(values.get("inboundMode")), "本次只能新建辅料整框入库单");
            // 精确扫描原框号，不允许空码通过普通入库继承来源。
            var code = values.get("materialBarcode");
            check(!blank(code) && code.length() <= 100 && codes.add(code.strip()), "请核对重复或无效的供应商框码");
            // 统一 Long 锁顺序，并在首次写入前拒绝重复检验来源。
            var source = values.get("sourceId");
            check(source != null && source.matches("[1-9][0-9]{0,18}") && new BigInteger(source).bitLength() <= 63
                    && positions.putIfAbsent(Long.valueOf(source), index) == null, "请核对重复或无效的整框检验单");
        }
        // 顺序只影响锁获取，不影响原扫描行号或响应次序。
        return positions.values();
    }

    /** 读取有权整框收货 -> 锁定候选所属仓库与辅料类型 -> 仅列无占用的整框合格单。 */
    private List<Option> frameOptions(String keyword) {
        require(canReadWarehouse() && see(Inbound.resource, "materialBarcode", "quantity") && allowed(Receipt.permission + "query")
                && see(Receipt.resource, "materialBarcode", "number", "status", "quantity", "warehouseId", "purchaseId")
                && allowed(AccessoryQuality.permission + "query") && see(AccessoryQuality.resource,
                "number", "status", "quantity", "rejected", "accepted", "warehouseId", "sourceId", "sourceType"));
        if (blank(keyword)) return List.of();
        // 供应商框码按原文精确匹配，保留前导零，禁止裸查跨仓框列表。
        var receiptId = dao.receiptForBarcode(keyword.strip());
        if (receiptId == null) return List.of();
        var query = Wrappers.lambdaQuery(SupplyRecord.class)
                .eq(SupplyRecord::getId, receiptId).eq(SupplyRecord::getKind, Receipt.name())
                .eq(SupplyRecord::getStatus, APPROVED);
        limitWarehouses(query);
        var receipt = dao.selectOne(scopes.query(query, Receipt.scope, SupplyRecord::getDepartmentId));
        if (receipt == null || !keyword.strip().equals(receipt.materialBarcode)
                || !includes(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE), receipt.warehouseId)
                || receipt.purchaseId == null || orderLines(false, receipt.purchaseId, null, false).isEmpty() || !barcodeVisible(receipt)) {
            return List.of();
        }
        // 使用已授权的收货和采购行确定辅料分类，只在本框全检通过且无其他占用时展示可转量。
        var checks = Wrappers.lambdaQuery(SupplyRecord.class)
                .eq(SupplyRecord::getKind, AccessoryQuality.name()).eq(SupplyRecord::getStatus, APPROVED)
                .eq(SupplyRecord::getSourceId, receipt.id).eq(SupplyRecord::getWarehouseId, receipt.warehouseId)
                .eq(SupplyRecord::getQuantity, receipt.quantity).eq(SupplyRecord::getRejected, ZERO)
                .and(q -> q.isNull(SupplyRecord::getSourceType).or().eq(SupplyRecord::getSourceType, InspectionSource.RECEIPT.name()));
        var candidates = dao.selectList(scopes.query(checks, AccessoryQuality.scope, SupplyRecord::getDepartmentId));
        var ids = inspectionIds(AccessoryQuality, candidates.stream().map(entry -> entry.id).toList());
        return candidates.stream().filter(entry -> ids.contains(entry.id) && inspectedUse(dao.children(entry.id), null, false).signum() == 0)
                .map(entry -> new Option(txt(entry.id), entry.number + " · " + receipt.materialBarcode + " · 整框 "
                        + plain(entry.quantity), null, plain(entry.quantity),
                        referenceKeys("sourceId", AccessoryQuality.resource, entry.id))).toList();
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
    /**
     * 确认自动生成事件 -> 加锁核对每级来源与档案权限 -> 依操作方向复核供应商。
     * @param target 采购收货或采购入库
     * @param row 已锁定的目标单
     * @param release 仅作废和冲销可使用已停用的历史供应商
     * @return 有原始自动生成事件且整条来源有效时返回真，手工单返回假
     * @throws BusinessException 来源身份不一致或权限不足时终止当前事务
     */
    boolean requireDeliveryHistory(SupplyKind target, SupplyRecord row, boolean release) {
        // 仅零版本自动事件能识别本流程的目标，手工单不得参与级联。
        if (row.sourceId == null || !dao.generatedDeliveryTargets(row.sourceId, target.name()).contains(row.id)) return false;
        // 释放时也要求仓库、批次及库位可见，但不要求原仓库、库位仍可新建单据。
        require(see(target.resource, "sourceId", "purchaseId", "materialId", "warehouseId", "batch", "quantity")
                && row.purchaseOrderId != null && row.purchaseId != null && row.partyId != null
                && canReadWarehouse() && includes(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_OPERATE), row.warehouseId));
        var receipt = row;
        if (target == Inbound) {
            require(view(target, "binId") && row.binId != null && canReadLocation());
            var quality = deliveryHistory(row.sourceId, Inbound.sources, row);
            var kind = valueOf(quality.kind);
            require(view(kind, "sourceId") && view(kind, "rejected") && InspectionSource.receipt(quality.sourceType)
                    && (!kind.inspection() || view(kind, "sourceType") && view(kind, "accepted")));
            receipt = deliveryHistory(quality.sourceId, List.of(Receipt.name()), row);
            require(view(Receipt, "sourceId"));
        }
        // read 复用送货来源可见性联查，核对采购行、订单范围、物料及送货本身的部门和创建人。
        require(dao.lockOrder(row.purchaseOrderId) != null);
        var delivery = deliveryHistory(receipt.sourceId, List.of(FabricDelivery.name(), AccessoryDelivery.name()), row);
        // 供应商身份可能在生成草稿之后发生变化，按原主键核对，不能借用另一主体。
        require(canUseDeliverySource(valueOf(delivery.kind), fields)
                && !suppliers.suppliers(false, !release, Set.of(row.partyId)).isEmpty());
        return true;
    }

    /** 逐级按实际来源类型和记录范围查询，避免把无权或同号异类来源带入释放链。 */
    private SupplyRecord deliveryHistory(Long id, List<String> expected, SupplyRecord row) {
        require(id != null);
        var candidate = dao.selectById(id);
        require(candidate != null && expected.contains(candidate.kind));
        var kind = valueOf(candidate.kind);
        require(allowed(kind.permission + "query") && see(kind.resource, "number", "status", "quantity")
                && view(kind, "purchaseId") && view(kind, "materialId") && view(kind, "batch"));
        var source = read(kind, id, true);
        require(live(source) && DeliveryAutomationService.samePurchaseBatch(source, row)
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
                && allowed(target.permission + "transfer") && see(source.resource, "quantity", "bizDate")
                && view(source, "purchaseId") && view(source, "materialId") && view(source, "batch")
                && see(target.resource, "sourceId", "quantity", "warehouseId", "purchaseId", "status", "bizDate", "materialId", "batch"));
        // 先验证合格量各组成字段，避免通过差异提示反推出隐藏的不良数或原仓。
        if (source.quality()) require(view(source, "rejected") && view(source, "sourceId") && view(source, "warehouseId")
                && (!source.inspection() || view(source, "sourceType") && view(source, "accepted")));
        var child = read(target, ids.getFirst(), true);
        // 草稿编辑会改变版本。锁后再次核对单据身份，不能误冲销人工改过或重新挂接的单据。
        check(DeliveryAutomationService.unchanged(origin, child, target), "下游已修改，请先处理下游");
        // 目标执行释放动作时统一复核完整历史链路，不按新单规则要求档案仍启用。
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
        // 先和实际采购头行核对，再校验送货、收货、质检间带入的供应商、物料和批次。
        check(Objects.equals(purchase.partyId, delivery.partyId) && Objects.equals(purchase.materialId, delivery.materialId)
                && Objects.equals(purchase.purchaseOrderId, delivery.purchaseOrderId)
                && DeliveryAutomationService.samePurchaseBatch(delivery, receipt)
                && DeliveryAutomationService.samePurchaseBatch(receipt, quality)
                && Objects.equals(receipt.warehouseId, quality.warehouseId), "送货及收货来源已变化，请复核");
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
                .filter(row -> Inbound.name().equals(row.kind) && !row.id.equals(inbound.id)
                        && !InboundMode.REENTRY.equalsValue(row.inboundMode)));
        // 回引由已扣库存的原退货单限额，不重复占采购额度，也不释放普通入库额度。
        if (!InboundMode.REENTRY.equalsValue(inbound.inboundMode)) {
            check(used.add(inbound.quantity).compareTo(deliveryLimit(purchase, line)) <= 0, "入库超过采购允许数量");
        }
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
        if (r.purchaseId != null && (k == Hold || k == Issue)) {
            // 已结案采购不能再抵在途，但其已过账实存仍可抵扣、领料。不能用另一张可见采购行替换历史归属。
            var type = "accessory".equals(warehouseGoods(r.materialId)) ? OrderKind.ACCESSORY_PURCHASE : OrderKind.FABRIC_PURCHASE;
            check(visibleLotPurchase(r, type) != null, "原批次采购来源不可用");
        } else if (r.purchaseId!=null) {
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
            if (parent == null) parent=origin(r.sourceId,k == Inbound ? inboundSources(r) : k.sources,true);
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
                // 采购行已锁。结案后不增加送货、直接收货或在途占用，原送货仍可按已发生的数量办理转收。
                if (delivery == null) {
                    check(!orders.hasLineClosure(l.getOrderId(), l.getId()), "该采购行已结案，请先在采购明细进度反结案");
                }
                var claims=dao.reservations(r.purchaseId).stream().filter(x->!r.id.equals(x.id)).toList();
                if (k.delivery()) {
                    var expected = k == AccessoryDelivery ? OrderKind.ACCESSORY_PURCHASE : OrderKind.FABRIC_PURCHASE;
                    check(expected.name().equals(orders.selectById(r.purchaseOrderId).getKind())
                            && Boolean.valueOf(expected.accessory()).equals(items.accessory(r.materialId)), "采购行与送货类别不一致");
                    require(canUseDeliverySource(k, fields)
                            && r.partyId != null && !suppliers.suppliers(false, true, Set.of(r.partyId)).isEmpty());
                    DeliveryClaims.validate(r, deliveryLimit(r, l), claims, null);
                    // 超数只能使用已审核的规则额度，审批人另需本类送货的超数权限。
                    if (APPROVED.equals(r.status) && DeliveryClaims.exceeds(r, l.getQuantity(), claims)) {
                        require(allowed(k.permission + "overage") && view(k, "quantity"));
                    }
                    check(r.giftQuantity == null || r.giftQuantity.signum() >= 0 && r.giftQuantity.compareTo(r.quantity) <= 0,
                            "赠量不能超过送货总量");
                    if (r.bomId != null) validateDeliveryDemand(k, r, l);
                } else if (k==Receipt) {
                    // 手工转收与自动转收都要核实供应商，关闭超数控制也不能绕过送货原有授权。
                    if (delivery != null) {
                        require(canUseDeliverySource(valueOf(delivery.kind), fields) && r.partyId != null
                                && !suppliers.suppliers(false, true, Set.of(r.partyId)).isEmpty());
                        check(Objects.equals(r.purchaseOrderId, delivery.purchaseOrderId)
                                && Objects.equals(r.partyId, delivery.partyId), "采购来源与送货不一致，请重新选择");
                    }
                    validateStorage(r, k);
                    verifyReceiptBinding(r, l, delivery, claims);
                    var cap = deliveryLimit(r, l);
                    DeliveryClaims.validate(r, cap, claims, delivery);
                    // 按同一送货行消耗赠量，直接采购收货不能继承其他送货的赠量。
                    r.giftQuantity = delivery == null ? null : DeliveryClaims.gift(delivery.quantity, delivery.giftQuantity,
                            r.quantity, claims.stream().filter(other -> Receipt.name().equals(other.kind)
                            && Objects.equals(other.sourceId, r.sourceId)).toList());
                    var received=sum(claims.stream().filter(x->"Receipt".equals(x.kind)));
                    check(received.add(r.quantity).compareTo(cap)<=0,"收货超过采购允许数量");
                } else {
                    check(l.getDemandShares()==null || l.getDemandShares().portions().isEmpty(),"该采购已分摊订单需求，不能重复抵扣");
                    // 分批到货后，已转实存的预留不能再抵一次在途。原单审批或减量不新占在途。
                    var prior = add ? null : dao.selectById(r.id);
                    var self = prior != null && r.purchaseId.equals(prior.purchaseId) ? prior.quantity : ZERO;
                    check(r.quantity.compareTo(self) <= 0 || r.quantity.subtract(self)
                                    .compareTo(freeTransit(l, add ? claims : dao.reservations(r.purchaseId))) <= 0,
                            "在途可用量不足，请改用实存批次");
                    plan(k,r,add);
                }
            }
            case Quality,FabricQuality,AccessoryQuality,Inbound,Reject,Accept,Progress -> {
                // 锁内按同一池核对未检、特采和红单回引，排除当前草稿。
                checkSourceQuantity(k, r, parent, dao.children(r.sourceId));
                if (k == Inbound || k == Reject) bindInboundBarcode(k, r, parent);
                if (k==Inbound) {
                    checkInboundLimit(r);
                    // 合格入库按收货批次共用赠量，不能让多张检验单重复带入。
                    r.giftQuantity = inboundGift(r, parent);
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
                    // 退货只沿用真实过账批次的条码。
                    r.materialBarcode = parent.materialBarcode;
                    checkReturnAndSettlement(k, r, parent, dao.children(r.sourceId));
                }
                // 若其他单已占量，在途预留再转实存可能超配。先按实数扣减，再返还本次领料使用的预留。
                var free=(k==Issue || k==Hold) && r.reservationId!=null ? reservation(r,parent) : reserved(parent,r.id,null,null).available();
                check(free.compareTo(r.quantity)>=0,"可用库存不足，已扣除其他草稿和预留");
            }
            case Refund -> check(sum(others(r,k)).add(r.quantity).compareTo(parent.quantity)<=0,"退料超过原领料数量");
            case Bom -> {
                require(view(k,"revision"));
                lockRevisionStyle(r.styleId);
                check(matching(r).isEmpty(),"该款号已有同名版本");
                if (add || update) { require(see("supplyBomLine","materialId","quantity")); snapshot(r); }
                else check(!visibleRevision(r).isEmpty(),"版本用料不可用");
            }
            case Substitute -> {
                check(!r.originalId.equals(r.materialId) && matching(r).isEmpty(),"原料与替代料不能相同或重复");
                require(view(Bom,"revision") && see("supplyBomLine","materialId"));
                // 替代方案的款号由已授权版本继承，禁止仅凭版本主键跳过阶段复核。
                require(Objects.equals(r.styleId, parent.styleId));
                lockRevisionStyle(parent.styleId);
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
                checkReturnAndSettlement(k, r, parent, dao.children(r.sourceId));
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

    /** 撤销、改挂先核对原需求和原仓。已关闭的来源只复核可见范围，不重新申请可购额度。 */
    private void requireReservationHistory(SupplyKind kind, SupplyRecord row) {
        requireReservationHistory(kind, row, true);
    }

    /** 查询预览按相同范围复核来源，正式操作仍按原次序逐个加锁。 */
    private void requireReservationHistory(SupplyKind kind, SupplyRecord row, boolean lock) {
        require(view(kind, "demand") && view(kind, "quantity") && allowed("order:productionorder:query")
                && allowed("order:materialplan:query") && row.orderId != null);
        var source = Wrappers.lambdaQuery(TradeOrderEntity.class)
                .eq(TradeOrderEntity::getKind, OrderKind.PRODUCTION_ORDER.name()).eq(TradeOrderEntity::getId, row.orderId);
        require(orders.exists(scopes.query(source, OrderKind.PRODUCTION_ORDER.scope, TradeOrderEntity::getDepartmentId))
                && (!lock || dao.lockOrder(row.orderId) != null));
        if (kind == Hold) {
            require(view(kind, "sourceId") && row.sourceId != null && (!lock || dao.lock(row.sourceId) != null));
            var lot = dao.selectById(row.sourceId);
            if (lot != null && SupplyRecord.internalLot(lot.kind)) require(canUseLot(lot, null, true));
            else origin(row.sourceId, kind.sources, false);
            return;
        }
        require(view(kind, "purchaseId") && row.purchaseOrderId != null && (!lock || dao.lockOrder(row.purchaseOrderId) != null));
        var purchase = orders.selectById(row.purchaseOrderId);
        require(purchase != null && (OrderKind.FABRIC_PURCHASE.name().equals(purchase.getKind())
                || OrderKind.ACCESSORY_PURCHASE.name().equals(purchase.getKind())));
        var type = OrderKind.valueOf(purchase.getKind());
        if (!lock) {
            RequestUtil.requireOpenRoute(type == OrderKind.FABRIC_PURCHASE
                    ? "GET /openapi/order/fabric-purchase/{id}" : "GET /openapi/order/accessory-purchase/{id}");
        }
        var header = Wrappers.lambdaQuery(TradeOrderEntity.class).eq(TradeOrderEntity::getId, row.purchaseOrderId);
        require(canReadPurchase(type, fields)
                && orders.exists(scopes.query(header, type.scope, TradeOrderEntity::getDepartmentId)));
        if (!blank(purchase.getWarehouse())) {
            if (lock) {
                require(fields.canView(type.resource, "warehouse"));
                transitWarehouses.requirePurchaseWarehouse(purchase.getWarehouse(), false);
            } else {
                require(transportWarehouse(purchase, false, false));
            }
        }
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
        boolean review = automation.get(OrderBomPolicies.APPROVAL);
        if (review) require(see("materialPlan", "approvalRequired", "approved"));
        var eligible = orders.selectList(Wrappers.lambdaQuery(TradeOrderEntity.class)
                .select(TradeOrderEntity::getId, TradeOrderEntity::getAdjustmentStatus, TradeOrderEntity::getMaterialPlanApproved)
                .in(TradeOrderEntity::getId, ids).eq(TradeOrderEntity::getKind, OrderKind.PRODUCTION_ORDER.name())
                .in(TradeOrderEntity::getStatus, APPROVED, "FINANCED"))
                .stream().filter(SupplyService::planReady)
                .collect(Collectors.toMap(TradeOrderEntity::getId, row -> Boolean.TRUE.equals(row.getMaterialPlanApproved())));
        // 待批调整在选项中不可见，最终保存时再持锁复核。
        return lines.stream().filter(line -> eligible.containsKey(line.getSourceOrderId()) && (!review
                || eligible.get(line.getSourceOrderId()) || Boolean.TRUE.equals(line.getApproved()))).toList();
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

    /** 已核验需求范围后复核调整与计划审核状态。跨订单转拨须同时核对转出行及目标行。 */
    private void requirePlanReady(SupplyRecord row) {
        var production = orders.selectById(row.orderId);
        check(planReady(production), "请先处理生产订单待审批调整，再抵扣或领料");
        if (automation.get(OrderBomPolicies.APPROVAL)) {
            require(see("materialPlan", "approvalRequired", "approved")
                    && (Boolean.TRUE.equals(production.getMaterialPlanApproved()) || see("materialPlanLine", "approved")));
            check(production.planApproved(row.bomId, row.styleLineId.toString()), "请先审核该配码的物料计划，再抵扣或领料");
        }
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
        // 改挂同量也会给新订单或批次增加占用，不能用原值绕开数量修改权。
        if (old != null && (k == Hold || k == Transit) && createsPlanClaim(old, r)) fields.requireEdit(k.resource, "quantity");
        // 按最新授权展开已锁定单据的生产需求。
        var list=visiblePlan(r);
        check(!list.isEmpty(),"需求不存在或不在授权范围内");
        // 有权查看真实来源后才提示待审批，不能从无权生产单查到其调整状态。
        requirePlanReady(r);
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
            if (k == Hold && add && r.reservationId != null) {
                var original = origin(r.reservationId, List.of("Hold", "Transit"), true);
                // 在途转本订单现货时只换占用类型。跨订单、跨配码均重新核验目标未覆盖需求。
                if (Objects.equals(demandKey(original), demandKey(r))) self = r.quantity;
            }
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
            // 调拨、改批和拆分不解除跟单。沿实际出库链核对归属，不能跨单自动抵扣。
            var owner = StockLots.planSource(reservationLots, lot, order.getId());
            if (owner == null) continue;
            // 原采购行仅用于复核范围和需求占用，不能将派生批次并回采购预留池。
            OrderLineEntity purchase = null;
            if (owner.purchaseId != null) {
                var type = matching.getFirst().getAccessoryFlag() ? OrderKind.ACCESSORY_PURCHASE : OrderKind.FABRIC_PURCHASE;
                purchase = type.withTarget(() -> visibleLotPurchase(owner, type));
                if (purchase == null) continue;
                if (purchase.getDemandShares() != null && !purchase.getDemandShares().portions().isEmpty()) continue;
                // 新批可能已经换色，按新批实际颜色匹配，不能借原采购颜色覆盖。
                if (SupplyRecord.STOCK_LOT.equals(lot.kind)) purchase = null;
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
        require(see(type.resource + "Line", "color", "colorCode", "productionNo"));
        return visiblePurchaseLine(lot, type);
    }

    /** 按真实采购类型核验查询权、主单范围和物料明细，保留结案采购的历史归属。 */
    private OrderLineEntity visiblePurchaseLine(SupplyRecord lot, OrderKind type) {
        require(canReadPurchase(type, fields));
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
                var quantity = freeTransit(purchase, dao.reservations(purchase.getId()));
                for (var line : matching) {
                    if (quantity.signum() <= 0) break;
                    if (!matchesPlan(line, stock, purchase)) continue;
                    quantity = allocatePlan(order, line, purchase.getId(), quantity, Transit, approve);
                }
            }
        }
    }

    /** 仅当采购行已转入实存时才需额外核算本批次分摊，草稿领用与库存预警保持一致。 */
    BigDecimal freeTransit(OrderLineEntity purchase, List<SupplyRecord> claims) {
        if (claims.stream().noneMatch(row -> "Inbound".equals(row.kind) && POSTED.equals(row.status))) {
            return transitRemaining(purchase, claims);
        }
        var pending = sum(reservationLots.pendingTransit(List.of(purchase.getId())).stream());
        var received = sum(claims.stream().filter(row -> "Receipt".equals(row.kind)));
        var transit = sum(claims.stream().filter(row -> "Transit".equals(row.kind)));
        // 盘盈可能令某批实存大于采购收货量。无论实存承接了多少，预留合计不能超过原采购行。
        return purchase.getQuantity().subtract(received.add(pending).max(transit)).max(ZERO);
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

    /** 已审在途按原单先后分配。已转库存、草稿领料及已过账领料都只消耗一次。 */
    static Map<Long, BigDecimal> inboundPortions(List<SupplyRecord> records, BigDecimal capacity) {
        var used = new HashMap<Long, BigDecimal>();
        for (var row : records) {
            if (row.reservationId != null) used.merge(row.reservationId, row.quantity, BigDecimal::add);
        }
        var result = new LinkedHashMap<Long, BigDecimal>();
        for (var claim : records.stream().filter(row -> Transit.name().equals(row.kind) && APPROVED.equals(row.status))
                .sorted(Comparator.comparing(SupplyRecord::getId)).toList()) {
            if (capacity.signum() <= 0) break;
            var amount = claim.quantity.subtract(used.getOrDefault(claim.id, ZERO)).min(capacity);
            if (amount.signum() <= 0) continue;
            result.put(claim.id, amount);
            capacity = capacity.subtract(amount);
        }
        return result;
    }

    /** 入库事件已写入，按本批实际承接量转拨。锁内再验真实抵扣、需求及来源，不按整张采购单提前生成。 */
    private void reserveInbound(SupplyRecord inbound) {
        if (inbound.purchaseId == null) return;
        var onLot = reserved(inbound, null, null, null).transit();
        if (onLot.signum() <= 0) return;
        var portions = inboundPortions(dao.reservations(inbound.purchaseId), onLot);
        if (portions.isEmpty()) return;
        require(allowed(Inbound.permission + "autoAllot") && allowed(Inbound.permission + "transfer")
                && see(Inbound.resource, "number", "status", "quantity", "warehouseId", "purchaseId", "batch", "bizDate")
                && see(Transit.resource, "demand", "purchaseId", "quantity"));
        for (var entry : portions.entrySet()) {
            var source = origin(entry.getKey(), List.of(Transit.name()), true);
            RequestUtil.requireOpenRoute("POST /openapi/supply/Hold");
            var values = Map.of("bizDate", inbound.bizDate.toString(), "sourceId", txt(inbound.id),
                    "reservationId", txt(source.id), "demand", demandKey(source), "quantity", plain(entry.getValue()));
            execute(Hold, "add", new Command(null, null, values, null), null, true);
        }
    }

    /**
     * 读取预留调拨本次抵扣和原抵扣 -> 按反拨权限复核两条来源。只读预览不锁定或改变额度。
     *
     * @param id 本次抵扣
     * @param warehouse 同仓调拨的实际仓库
     * @param lot 原批次
     * @param quantity 本次抵扣数量
     */
    public void requireReservationPreview(Long id, Long warehouse, Long lot, BigDecimal quantity) {
        RequestUtil.requireOpenRoute("GET /openapi/supply/Hold/{id}");
        RequestUtil.requireOpenRoute("GET /openapi/order/production-order/{id}");
        RequestUtil.requireOpenRoute("GET /openapi/order/material-plan/page");
        require(allowed(Hold.permission + "query") && allowed(Hold.permission + "reverse")
                && see(Hold.resource, "reservationId", "quantity", "demand", "sourceId", "status"));
        var target = read(Hold, id, false);
        require(target.reservationId != null && warehouse.equals(target.warehouseId) && lot.equals(target.sourceId)
                && quantity.compareTo(target.quantity) == 0 && APPROVED.equals(target.status));
        var source = origin(target.reservationId, List.of("Hold", "Transit"), false);
        var sourceKind = valueOf(source.kind);
        RequestUtil.requireOpenRoute("GET /openapi/supply/" + sourceKind.name() + "/{id}");
        require(allowed(sourceKind.permission + "query") && allowed(sourceKind.permission + "reverseAllot"));
        requireReservationHistory(sourceKind, source, false);
        requireReservationHistory(Hold, target, false);
    }

    /**
     * 锁定供应链两端 → 核对库存调拨单的批次及数量 → 过账确认目标，冲销恢复来源。
     * @param id 调拨主键，同时是不可改写的目标抵扣主键
     * @param warehouse 原仓
     * @param lot 原批次
     * @param quantity 转拨数量
     * @param action 库存单实际动作
     */
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.MANDATORY, rollbackFor = Exception.class)
    public void reservationTransfer(Long id, Long warehouse, Long lot, BigDecimal quantity, String action) {
        var target = read(Hold, id, true);
        require(target.reservationId != null && warehouse.equals(target.warehouseId) && lot.equals(target.sourceId)
                && quantity.compareTo(target.quantity) == 0 && see(Hold.resource, "reservationId", "quantity", "demand", "sourceId", "status"));
        boolean release = "reverse".equals(action) || "void".equals(action);
        check(("reverse".equals(action) ? APPROVED : DRAFT).equals(target.status), "抵扣单状态已变化");
        var source = origin(target.reservationId, List.of("Hold", "Transit"), true);
        var sourceKind = valueOf(source.kind);
        require(allowed(sourceKind.permission + (release ? "reverseAllot" : "allot")));
        requireReservationHistory(sourceKind, source);
        requireReservationHistory(Hold, target);
        if (release && !Objects.equals(demandKey(source), demandKey(target))) {
            // 原单在转出后可能又新开了申购或预留。恢复前不得挤占这部分已使用的额度。
            var original = visiblePlan(source);
            check(!original.isEmpty() && original.getFirst().getRemainingQty().compareTo(quantity) >= 0,
                    "原需求已另行占用，请先释放原需求额度再反拨");
        }
        if (!release && !"post".equals(action)) {
            if ("approve".equals(action)) validate(Hold, target, false, false);
            return;
        }
        String operation = release ? action : "approve";
        RequestUtil.requireOpenRoute("POST /openapi/supply/Hold/transitions/" + operation);
        execute(Hold, operation, new Command(id, target.version, null, null), null, false, true);
    }

    /** 锁定抵扣单 -> 核验本次可用额度和批次分摊 -> 返还本次领用的预留。 */
    private BigDecimal reservation(SupplyRecord r,SupplyRecord lot) {
        var hold=origin(r.reservationId,List.of("Hold","Transit"),true);
        boolean transfer = Hold.name().equals(r.kind);
        var source = valueOf(hold.kind);
        require(view(transfer ? Hold : Issue, "reservationId") && see(source.resource, "demand", "quantity"));
        if (transfer) {
            require(allowed(source.permission + "allot"));
            requireReservationHistory(source, hold);
            check(!visiblePlan(hold).isEmpty(), "原抵扣需求不存在或不在授权范围内");
            requirePlanReady(hold);
            check(source == Transit || !Objects.equals(demandKey(hold), demandKey(r)), "库存转拨须选择不同的订单需求");
        }
        check((transfer || demandKey(hold).equals(demandKey(r))) && Objects.equals(r.purchaseId,hold.purchaseId)
                && ("Transit".equals(hold.kind)||r.sourceId.equals(hold.sourceId)),"抵扣单与订单需求或批次不匹配");
        // 领用在途还需原采购仓操作范围，不能借实际入库仓越权。
        if (Transit.name().equals(hold.kind)) {
            require(view(Transit, "purchaseId") && Objects.equals(r.purchaseOrderId, hold.purchaseOrderId));
            var purchase = orders.selectById(hold.purchaseOrderId);
            require(purchase != null);
            if (transfer && !blank(purchase.getWarehouse())) {
                require(fields.canView(OrderKind.valueOf(purchase.getKind()).resource, "warehouse")
                        && lot.warehouseId.equals(transitWarehouses.requirePurchaseWarehouse(purchase.getWarehouse(), true)));
            } else requireTransitWarehouse(purchase);
        } else require(view(Hold, "sourceId"));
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

    /**
     * 台账来源动态列只接受有权读取的采购入库批次。
     * 步骤一 -> 复核原台账授权，空键只验权 -> 步骤二 -> 约束仓库和真实过账入库记录
     * -> 步骤三 -> 分别核对面、辅料来源，仅保留授权批次。
     * @param ids 已限量的本地采购入库主键
     * @return 台账可读的入库单主键，不含内部批次或越权物料
     */
    public List<Long> inventoryReferenceIds(List<Long> ids) {
        // 原台账的仓库、物料和入库扩展查询授权必须同时满足。
        require(allowed(Inbound.permission + "inventory") && allowed(Inbound.permission + "query")
                && see(Inbound.resource, "warehouseId", "materialId") && canReadWarehouse());
        if (ids.isEmpty()) return List.of();
        // 不扫描库存全表，不把其他业务产生的内部批次冒充采购入库单。
        var query = Wrappers.lambdaQuery(SupplyRecord.class)
                .select(SupplyRecord::getId, SupplyRecord::getMaterialId)
                .in(SupplyRecord::getId, ids).eq(SupplyRecord::getKind, Inbound.name())
                .eq(SupplyRecord::getStatus, POSTED).orderByDesc(SupplyRecord::getId);
        // 台账身份可能已与开放应用代办人求交，只使用本次请求解析的仓库集合。
        var scope = resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY);
        if (scope.kind() != ResolvedDataScope.Kind.ALL) {
            if (scope.warehouseIds().isEmpty()) return List.of();
            query.in(SupplyRecord::getWarehouseId, scope.warehouseIds());
        }
        // 仓库许可只允许查库存。原单的部门、本人范围和物料范围仍须分别核验。
        var lots = dao.selectList(scopes.query(query, Inbound.scope, SupplyRecord::getDepartmentId));
        var materials = visibleMaterials(lots.stream().map(SupplyRecord::getMaterialId)
                .filter(Objects::nonNull).collect(Collectors.toSet()), null);
        // 不暴露已失去来源访问权限的批次主键。
        return lots.stream().filter(lot -> lot.materialId != null && materials.containsKey(lot.materialId))
                .map(SupplyRecord::getId).toList();
    }

    /**
     * 执行流程：核对已授权的实存批次 -> 按原单类别分段复核 -> 按原事件顺序补单号。
     * @param lot 从台账或采购入库详情中读取的原批次
     * @param visible 已按实际物料档案和当前操作人裁剪的展示信息
     * @return 只含展示字段的流水，缺权、断链及未知类型保留原三列
     */
    List<Map<String, Object>> materialMovements(SupplyRecord lot, Map<String, Object> visible) {
        // 详情只读当前记录的原流水，未落库的批次禁止扩大查询。
        if (lot.id == null) return List.of();
        // 不把采购单详情、开放应用、代办人的权限等同于台账和档案权限。
        if (!includeReferences() || RequestUtil.getRequestUser() == null || !canReadLots()
                || !view(Inbound, "quantity") || !view(Inbound, "balance") || lot.materialId == null
                || !txt(lot.materialId).equals(visible.get("materialId")) || !lot.id.equals(lot.lotId)
                || !Inbound.name().equals(lot.kind) && !SupplyRecord.internalLot(lot.kind)
                || !includes(resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY), lot.warehouseId)) {
            return dao.history(lot.id, true);
        }
        // 过账与冲销共享原行，原行只查一次。不同业务的同号记录按原类别分开。
        var events = dao.materialMovements(lot.id, lot.materialId);
        var keys = events.stream().filter(event -> event.sourceKind() != null && event.recordId() != null)
                .collect(Collectors.groupingBy(MaterialMovementBO::sourceKind,
                        Collectors.mapping(MaterialMovementBO::recordId, Collectors.toCollection(LinkedHashSet::new))));
        // 只对本批次实际出现的原单查询单号，避免按条回查或生成过长的 IN。
        var labels = new HashMap<String, Map<Long, String>>();
        keys.forEach((kind, records) -> {
            var ids = List.copyOf(records);
            var names = new HashMap<Long, String>();
            for (int start = 0; start < ids.size(); start += MaterialMovementBO.LOOKUP_SIZE) {
                var batch = ids.subList(start, Math.min(ids.size(), start + MaterialMovementBO.LOOKUP_SIZE));
                names.putAll(movementNumbers(kind, lot, batch));
            }
            labels.put(kind, names);
        });
        // 只做投影，不合并同一秒发生的多笔过账和冲销。
        return events.stream().map(event -> event.display(labels)).toList();
    }

    /**
     * 执行流程：限定真实记账类别 -> 校验来源单字段 -> 在原操作范围内取当前批次的单号。
     * @param source 由原流水动作及原行确定的来源单类别
     * @param lot 已授权的台账批次
     * @param ids 当前业务去重后的原行键
     * @return 行键与可展示单号，内部批次编号不得冒充采购入库号
     */
    private Map<Long, String> movementNumbers(String source, SupplyRecord lot, List<Long> ids) {
        // 库存单据须自行核验调拨两仓、面辅料类别和原批次。
        for (var kind : List.of(StockKind.transfer, StockKind.frame, StockKind.roll, StockKind.otherin,
                StockKind.otherout, StockKind.count, StockKind.adjust)) {
            if (kind.name().equals(source)) {
                return inspectionStock.getObject().materialMovementNumbers(kind, lot, ids);
            }
        }
        // 外协退料沿用实际领料来源，不沿用任意一种领料单的权限。
        for (var kind : List.of(CooperationKind.fabricpick, CooperationKind.accessorypick, CooperationKind.fabricissue,
                CooperationKind.accessoryissue, CooperationKind.fabricin, CooperationKind.accessoryin, CooperationKind.refund)) {
            if (kind.name().equals(source)) {
                return movementCooperation.getObject().materialMovementNumbers(kind, lot, ids);
            }
        }
        for (var kind : List.of(Inbound, Issue, Extra, Refund, Return)) {
            // 采购入库须为同一原单。领料、补料、退料及退货还须可见对应的来源列。
            if (!kind.name().equals(source) || kind == Inbound && !Inbound.name().equals(lot.kind)
                    || !allowed(kind.permission + "query") || kind != Inbound && !view(kind, "sourceId")
                    || !see(kind.resource, "number", "status", "warehouseId", "materialId", "batch", "quantity")) continue;
            // 不按当前状态过滤历史原单。仅授予人员关联查看的记录不用于跨单反查。
            var query = Wrappers.lambdaQuery(SupplyRecord.class)
                    .select(SupplyRecord::getId, SupplyRecord::getNumber)
                    .eq(SupplyRecord::getKind, kind.name()).eq(SupplyRecord::getLotId, lot.id)
                    .eq(SupplyRecord::getWarehouseId, lot.warehouseId).eq(SupplyRecord::getMaterialId, lot.materialId)
                    .eq(kind == Inbound, SupplyRecord::getId, lot.id).in(SupplyRecord::getId, ids)
                    .orderByDesc(SupplyRecord::getCreateTime, SupplyRecord::getId);
            // 只投影实际匹配的单号，不返回行键、客户、成本或经办人。
            var documents = dao.selectList(scopes.query(query, kind.scope, SupplyRecord::getDepartmentId));
            return documents.stream().filter(row -> !blank(row.number))
                    .collect(Collectors.toMap(SupplyRecord::getId, row -> kind.title + " · " + row.number));
        }
        return Map.of();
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
        boolean matchInbound = PageDesignService.hasProjectionFilter(extensionFilter);
        if (matchInbound) {
            require(allowed(Inbound.permission+"query"));
            // 总数和筛选命中同样可以透露原单值，必须在分页前限定为有权查看的已过账采购单。
            q.eq(SupplyRecord::getKind, Inbound.name());
            pageFields.restrictProjection(q, PageModule.supplyInventory, extensionFilter);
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
                    .eq(MaterialItemEntity::getAccessoryFlag,type.accessory())
                    .eq(matchInbound, MaterialItemEntity::getDisabledFlag, false);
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
        // 先构造仓库、物料及关键字条件再施加入库权限，避免后续 OR 改变授权边界。
        var result = selectPage(matchInbound ? scopes.query(q, Inbound.scope, SupplyRecord::getDepartmentId) : q,
                filter, headers, rows -> inventoryRows(kind, rows, materialMap, false));
        return PageUtil.convert2PageResult(result, inventoryRows(kind, result.getRecords(), materialMap, id != null));
    }

    /** 逐项复核档案字段 -> 回显同一批次的库存及仓库；仅定位单一批次时加载流水。 */
    private List<Map<String,Object>> inventoryRows(SupplyKind kind, List<SupplyRecord> rows,
                                                   Map<Long, MaterialItemEntity> materialMap, boolean detail) {
        var records = new ArrayList<Map<String,Object>>();
        // 仅管理端详情提供来源入口。开放接口及代办请求沿用原台账投影，不增加来源提示。
        var inboundIds = detail && includeReferences() && allowed(Inbound.permission + "query")
                ? rows.stream().filter(row -> Inbound.name().equals(row.kind)).map(SupplyRecord::getId).toList()
                : List.<Long>of();
        var readable = inboundIds.isEmpty() ? Set.<Long>of() : Set.copyOf(inventoryReferenceIds(inboundIds));
        for (var r : rows) {
            var row=new LinkedHashMap<String,Object>();
            row.put("id",txt(r.id));
            // 仅采购入库批次可读取原单扩展。内部批次没有对应采购单，不向台账暴露内部来源类型。
            if (readable.contains(r.id)) {
                row.put("canReadInboundExtensions", true);
            }
            var material=materialMap.get(r.materialId);
            String res=MaterialArchive.of(material.getAccessoryFlag()).resource;
            link(row,kind,"materialId",r.materialId,material.getCode()+" · "+material.getName());
            // 台账只暴露实际物料档案，不能将库存内部批次变成采购入库引用。
            reference(row, "materialId", materialResource(material), material.getId());
            text(row,kind,"batch",r.batch);
            if (see(res,"specifications")) text(row,kind,"spec",r.spec);
            if (see(res,"colors")) text(row,kind,"color",r.color);
            if (see(res,"purchaseUnitId")) text(row,kind,"unit",r.unit);
            if (view(kind,"balance")) {
                text(row,kind,"balance",dao.balance(r.id));
                if (detail) row.put("movements", materialMovements(r, row));
            }
            if (view(kind,"available")) text(row,kind,"available",available(r));
            records.add(row);
        }
        // 批次展示沿用入库单仓库、库位字段授权。
        bindStorage(kind, rows, records);
        return records;
    }
}
