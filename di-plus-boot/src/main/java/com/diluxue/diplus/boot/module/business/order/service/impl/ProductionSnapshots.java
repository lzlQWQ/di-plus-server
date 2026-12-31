package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.aps.node.dao.ApsNodeDao;
import com.diluxue.diplus.boot.module.business.aps.node.domain.entity.ApsNodeEntity;
import com.diluxue.diplus.boot.module.business.aps.node.domain.vo.ApsNodeVO;
import com.diluxue.diplus.boot.module.business.aps.node.service.ApsNodeService;
import com.diluxue.diplus.boot.module.business.aps.period.domain.vo.ApsPeriodRowVO;
import com.diluxue.diplus.boot.module.business.aps.period.domain.vo.ApsPeriodVO;
import com.diluxue.diplus.boot.module.business.aps.workflow.dao.ApsWorkflowDao;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.entity.ApsWorkflowEntity;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.material.item.service.MaterialItemService;
import com.diluxue.diplus.boot.module.business.order.dao.*;
import com.diluxue.diplus.boot.module.business.order.domain.dto.*;
import com.diluxue.diplus.boot.module.business.order.domain.entity.*;
import com.diluxue.diplus.boot.module.business.order.domain.vo.*;
import com.diluxue.diplus.boot.module.business.order.service.OrderReferences;
import com.diluxue.diplus.boot.module.business.order.service.OrderRules;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductSetPartVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductSetSkuVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductSkuVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemColorVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemSizeVO;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemService;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import jakarta.annotation.Resource;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;
import static com.diluxue.diplus.boot.module.business.order.service.OrderReferences.check;

/** 生产订单专属明细按单头范围读写，款号与物料变化不回写本单。 */
@Component
class ProductionSnapshots {

    /** 按交期排节点时直接取订单出厂日期的专用节点名称。 */
    private static final String SPECIAL_NODE_EX_FACTORY = "出厂";

    /** 按交期排节点时直接取订单交货日期的专用节点名称。 */
    private static final String SPECIAL_NODE_DELIVERY = "交货";

    /** 预览分组说明：新增自动节点。 */
    private static final String REASON_ADDED = "按交期新增节点";

    /** 预览分组说明：更新已有自动节点计划日期。 */
    private static final String REASON_UPDATED = "按交期更新计划日期";

    /** 预览分组说明：已完工行保护（仅在具备 actualDate 查看权时展示）。 */
    private static final String REASON_KEPT_COMPLETED = "已完工，保留原计划日期";

    /** 预览分组说明：已完工行脱敏保护（无 actualDate 查看权时绝不泄露完工状态）。 */
    private static final String REASON_KEPT_LOCKED_MASKED = "已锁定或无需调整，保留原计划日期";

    /** 预览分组说明：已手调计划日期行保护。 */
    private static final String REASON_KEPT_MANUAL_ADJUSTED = "计划日期已手工调整，保留原计划日期";

    /** 预览分组说明：同来源自动行计划日期无变化。 */
    private static final String REASON_KEPT_UNCHANGED = "计划日期未变化，保持原样";

    /** 预览分组说明：同名或同节点历史/手工行疑似重合，保留原行不追加重复行。 */
    private static final String REASON_KEPT_CONFLICT_CHECK = "存在同名或同节点历史或手工行，请人工核对，未覆盖也未重复添加";

    /** 预览分组说明：手工节点、历史纯文本或非当前方案节点保留。 */
    private static final String REASON_KEPT_MANUAL_OR_OTHER = "手工或非本方案节点，保留原计划日期";

    /** 周期节点单头组字段标识。 */
    private static final String GROUP_MILESTONES = "milestones";

    /** 周期节点子资源编码。 */
    private static final String RESOURCE_MILESTONE = "productionOrderMilestone";

    /** 周期节点新增子资源编码。 */
    private static final String RESOURCE_MILESTONE_CREATE = "productionOrderMilestoneCreate";

    private final FieldAccess fields;
    private final OrderReferences refs;
    private final MaterialItemService materials;
    private final ProductItemService products;
    private final DataScopeOperations scopes;
    private final ProductionSection<ProductionBomEntity, ProductionBomUpdateDTO> sectionProductionBom;
    private final ProductionSection<ProductionMeasurementEntity, ProductionMeasurementUpdateDTO> sectionMeasurements;
    private final ProductionSection<ProductionRatioPlanEntity, ProductionRatioPlanUpdateDTO> sectionRatioPlans;
    private final ProductionSection<ProductionMilestoneEntity, ProductionMilestoneUpdateDTO> sectionMilestones;

    @Resource
    private ApsNodeService apsNodeService;

    @Resource
    private ApsNodeDao apsNodeDao;

    @Resource
    private ApsWorkflowDao apsWorkflowDao;

    /** 对四类子表分别声明新增权限和可写字段。 */
    ProductionSnapshots(FieldAccess fields, OrderReferences refs, MaterialItemService materials,
                        ProductItemService products, DataScopeOperations scopes,
                        ProductionBomDao productionBom,
                        ProductionMeasurementDao measurements,
                        ProductionRatioPlanDao ratioPlans,
                        ProductionMilestoneDao milestones) {
        this.fields = fields;
        this.refs = refs;
        this.materials = materials;
        this.products = products;
        this.scopes = scopes;
        sectionProductionBom = new ProductionSection<>(productionBom, fields, "productionBom", "productionOrderBom", "quantity",
                ProductionBomEntity.class, ProductionBomUpdateDTO.class,
                List.of("itemId", "childItemId", "materialId", "usageName", "mateSource", "spareFlag", "specName", "colorNumber",
                        "styleColor", "styleSize", "po", "unitName", "quantity", "lossRate", "price", "remark"));
        sectionMeasurements = new ProductionSection<>(measurements, fields, "measurements", "productionOrderMeasurement", "value",
                ProductionMeasurementEntity.class, ProductionMeasurementUpdateDTO.class,
                List.of("itemId", "position", "method", "sizeCode", "value", "tolerance", "remark"));
        sectionRatioPlans = new ProductionSection<>(ratioPlans, fields, "ratioPlans", "productionOrderRatioPlan", "ratio",
                ProductionRatioPlanEntity.class, ProductionRatioPlanUpdateDTO.class,
                List.of("itemId", "planName", "po", "color", "sizeName", "ratio", "plannedQty", "packCount", "boxCount", "looseQty", "remark"));
        sectionMilestones = new ProductionSection<>(milestones, fields, GROUP_MILESTONES, RESOURCE_MILESTONE, "nodeName",
                ProductionMilestoneEntity.class, ProductionMilestoneUpdateDTO.class,
                List.of("nodeId", "nodeName", "plannedDate", "actualDate", "workMinutes", "remark"),
                Map.of("nodeId", "nodeName"));
    }

    /** 只对实际有内容的分区增加审核要求。 */
    void requireReviews(TradeOrderEntity row, Set<String> values) {
        check(!ProductionReview.hasInstructions(row) || values.contains("instructions"), "请先审核生产说明");
        check(values.contains("packing") || sectionRatioPlans.load(row.getId()).isEmpty(), "请先审核箱规配比");
        check(values.contains("hours") || sectionMilestones.load(row.getId()).stream().noneMatch(r -> r.getWorkMinutes() != null),
                "请先审核生产工时");
        for (var entry : sectionProductionBom.load(row.getId())) {
            check(values.contains(Boolean.TRUE.equals(entry.getAccessoryFlag()) ? "accessory" : "fabric"), "请先审核生产面辅料用料");
        }
    }

    /** 按真实来源校验已保存的分区，不接收客户端声明的审核数量、用料或款色。 */
    void reviewSection(TradeOrderEntity row, List<OrderLineEntity> lines, String key) {
        switch (key) {
            case "colors" -> {
                // 已填写英文色的订单须由可核对英文色的人员审核，历史空列不增加门槛。
                check(fields.canView("fabricPurchaseLine", "colorNameEn")
                        || lines.stream().noneMatch(line -> StringUtils.isNotBlank(line.getColorNameEn())),
                        "请核对款色明细查看权限");
                check(fields.canView("fabricPurchase", "lines") && fields.canView("fabricPurchaseLine", "itemId")
                        && fields.canView("fabricPurchaseLine", "color") && fields.canView("fabricPurchaseLine", "sizeName")
                        && fields.canView("fabricPurchaseLine", "quantity"), "请核对款色、尺码及数量查看权限");
                check(!lines.isEmpty() && lines.stream().allMatch(l -> StringUtils.isNotBlank(l.getColor())
                        && StringUtils.isNotBlank(l.getSizeName()) && positive(l.getQuantity())), "请先完成款色、尺码和数量");
                refs.items(lines.stream().map(OrderLineEntity::getItemId).collect(Collectors.toSet()), true);
            }
            case "packing" -> {
                check(fields.canView("fabricPurchase", "ratioPlans") && fields.canView("fabricPurchase", "lines")
                        && List.of("itemId", "color", "sizeName", "po", "quantity").stream()
                            .allMatch(k -> fields.canView("fabricPurchaseLine", k))
                        && List.of("itemId", "sizeName", "po", "color", "planName", "ratio", "packCount", "plannedQty", "boxCount", "looseQty")
                            .stream().allMatch(k -> fields.canView("productionOrderRatioPlan", k)), "请核对订单明细、箱规和配比权限");
                var plans = sectionRatioPlans.load(row.getId());
                ProductionReview.checkPacking(plans, lines);
                refs.items(plans.stream().map(ProductionRatioPlanEntity::getItemId).collect(Collectors.toSet()), true);
            }
            case "hours" -> {
                check(fields.canView("fabricPurchase", "milestones") && fields.canView("productionOrderMilestone", "nodeName")
                        && fields.canView("productionOrderMilestone", "workMinutes"), "请核对生产节点与工时查看权限");
                var work = sectionMilestones.load(row.getId()).stream().map(ProductionMilestoneEntity::getWorkMinutes)
                        .filter(Objects::nonNull).toList();
                check(!work.isEmpty() && work.stream().allMatch(v -> v > 0), "请填写单件工时，分钟数必须为正数");
            }
            case "instructions" -> {
                check(fields.canView("fabricPurchase", "productionRemark") && fields.canView("fabricPurchase", "packingRemark"),
                        "请核对生产及包装说明查看权限");
                check(ProductionReview.hasInstructions(row), "请先填写生产或包装说明");
            }
            case "fabric", "accessory" -> {
                check(fields.canView("fabricPurchase", "productionBom")
                        && List.of("itemId", "materialId", "accessoryFlag", "quantity", "lossRate", "unitName", "po", "styleColor", "styleSize")
                        .stream().allMatch(k -> fields.canView("productionOrderBom", k)), "请核对物料、用量及适用条件权限");
                var bom = sectionProductionBom.load(row.getId()).stream()
                        .filter(r -> Boolean.TRUE.equals(r.getAccessoryFlag()) == "accessory".equals(key)).toList();
                check(!bom.isEmpty(), "请先填写对应类别用料");
                verifyBomSources(row, bom);
            }
            default -> check(false, "不支持该审核分区");
        }
    }

    /** 套装内建款不能当独立档案查询，须同时属于订单冻结组成且满足档案范围。 */
    private void verifyBomSources(TradeOrderEntity row, List<ProductionBomEntity> bom) {
        refs.items(bom.stream().map(ProductionBomEntity::getItemId).collect(Collectors.toSet()), true);
        var childIds = bom.stream().map(ProductionBomEntity::getChildItemId).filter(Objects::nonNull).collect(Collectors.toSet());
        if (!childIds.isEmpty()) {
            check(fields.canView("productionOrderBom", "childItemId") && fields.canView("productItem", "parts"),
                    "请核对领料子款和套装组成查看权限");
            var query = products.lambdaQuery().select(ProductItemEntity::getId, ProductItemEntity::getOwnerSetId)
                    .in(ProductItemEntity::getId, childIds).eq(ProductItemEntity::getSetFlag, false)
                    .eq(ProductItemEntity::getDisabledFlag, false);
            var children = scopes.query(query, DataScopeTypeEnum.PRODUCT_ITEM, ProductItemEntity::getDepartmentId).list()
                    .stream().collect(Collectors.toMap(ProductItemEntity::getId, Function.identity()));
            var parts = row.getSuitData() == null ? List.<TradeOrderEntity.SuitPart>of() : rows(row.getSuitData().parts());
            for (var line : bom) {
                if (line.getChildItemId() == null) continue;
                checkChild(line, children.get(line.getChildItemId()), parts);
            }
            refs.lockItems(childIds, true);
        }
        materialRows(bom.stream().map(ProductionBomEntity::getMaterialId).collect(Collectors.toSet()), true);
    }

    /** 独立子款可被多套装引用，内建子款不能跨套装，二者都须核对冻结版本。 */
    static void checkChild(ProductionBomEntity line, ProductItemEntity child, List<TradeOrderEntity.SuitPart> parts) {
        check(child != null && line.getChildItemId().equals(child.getId())
                && (child.getOwnerSetId() == null || child.getOwnerSetId().equals(line.getItemId()))
                && parts.stream().anyMatch(p -> line.getItemId().equals(p.setItemId())
                    && line.getChildItemId().equals(p.childItemId())), "领料子款不在本单套装内、已停用或超出可用范围");
    }

    /**
     * 只接收现有行键，复核分区、款号和物料，再沿用原行版本保存变更。
     * @param row 已锁定并占用版本的生产订单
     * @param changes 不允许重复、越单或夹带无变化的行
     */
    void adjustConsumption(TradeOrderEntity row, List<ProductionAdjustmentDTO.Consumption> changes) {
        check(List.of("itemId", "materialId", "accessoryFlag", "quantity", "lossRate")
                .stream().allMatch(key -> fields.canView("productionOrderBom", key)), "请检查物料和用量字段授权");
        // 保留原集合和整单顺序，避免局部调整被误判为删除未提交行。
        var before = sectionProductionBom.load(row.getId());
        var after = new ArrayList<>(before);
        var requested = changes.stream().map(ProductionAdjustmentDTO.Consumption::id).collect(Collectors.toSet());
        var changed = before.stream().filter(line -> requested.contains(line.getId())).toList();
        check(changed.size() == changes.size(), "用料行重复或不属于当前生产订单");
        // 面料和辅料的分区授权分开，子款同样需要在本人可见范围内。
        for (var line : changed) {
            check(fields.canView("productionReview", Boolean.TRUE.equals(line.getAccessoryFlag()) ? "accessory" : "fabric"),
                    "缺少用料分区状态查看权限");
        }
        verifyBomSources(row, changed);
        applyConsumption(after, changes, ProductionReview.marks(row));
        sectionProductionBom.save(row.getId(), after, before);
    }

    /** 按稳定行键替换变化行，未提交列和其他行保持原值。 */
    void applyConsumption(List<ProductionBomEntity> rows,
            List<ProductionAdjustmentDTO.Consumption> changes, Set<String> flags) {
        // 取用后立即移除行号，单次请求不得重复写同一行。
        var positions = new HashMap<Long, Integer>();
        for (int i = 0; i < rows.size(); i++) positions.put(rows.get(i).getId(), i);
        for (var patch : changes) {
            var index = positions.remove(patch.id());
            check(index != null, "用料行重复或不属于当前生产订单");
            var original = rows.get(index);
            check(original.getClosedByPurchaseId() == null, "用料已结案，请先处理关联采购单");
            check(!flags.contains(Boolean.TRUE.equals(original.getAccessoryFlag()) ? "accessory" : "fabric"),
                    "请先撤审对应面料或辅料分区");
            var next = BeanUtil.copy(original, ProductionBomEntity.class);
            if (patch.quantity() != null) {
                fields.requireEdit("productionOrderBom", "quantity");
                check(patch.quantity().compareTo(original.getQuantity()) != 0, "请只提交变化的单耗");
                next.setQuantity(patch.quantity());
            }
            if (patch.lossRate() != null) {
                fields.requireEdit("productionOrderBom", "lossRate");
                check(original.getLossRate() == null || patch.lossRate().compareTo(original.getLossRate()) != 0,
                        "请只提交变化的损耗率");
                next.setLossRate(patch.lossRate());
            }
            check(patch.quantity() != null || patch.lossRate() != null, "请填写新的单耗或损耗率");
            rows.set(index, next);
        }
    }

    /**
     * 供同包单元测试装配排产档案依赖，不改变 Spring 既有 9 参构造签名。
     *
     * 执行流程：步骤一 -> 赋值生产节点服务、节点 DAO 与流程 DAO 引用。
     *
     * @param apsNodeService 生产节点业务服务
     * @param apsNodeDao     生产节点 DAO
     * @param apsWorkflowDao 生产流程 DAO
     */
    void bindApsDependencies(ApsNodeService apsNodeService, ApsNodeDao apsNodeDao, ApsWorkflowDao apsWorkflowDao) {
        this.apsNodeService = apsNodeService;
        this.apsNodeDao = apsNodeDao;
        this.apsWorkflowDao = apsWorkflowDao;
    }

    /**
     * 周期节点整组保存对齐载体，使落库实体列表与动态列保存参数严格等长同序。
     *
     * @param rows          待落库的完整周期节点实体列表
     * @param detailColumns 与每行一一对应的动态列草稿承载对象
     * @param oldKeys       与每行一一对应的原行主键（新增行为 null）
     */
    record MilestonePlan(List<ProductionMilestoneEntity> rows,
                         List<DetailColumn> detailColumns,
                         List<Long> oldKeys) {
    }

    /**
     * 订单单头排期计算输入草稿，封装日期与周期天数。
     *
     * @param orderDate          开单日期
     * @param plannedOfflineDate 最晚下线日期
     * @param exFactoryDate      出厂日期
     * @param deliveryDate       交货日期
     * @param cycleDays          订单生产周期天数
     */
    record ScheduleDraft(LocalDate orderDate,
                         LocalDate plannedOfflineDate,
                         LocalDate exFactoryDate,
                         LocalDate deliveryDate,
                         Integer cycleDays) {
    }

    /** 新增或复制只接收本单可写的业务值。 */
    void create(TradeOrderEntity row, TradeOrderAddDTO input, boolean production) {
        create(row, input, null, production);
    }

    /**
     * 新增或复制生产订单快照，同时处理周期节点手选档案、明确删除拦截及可选锁内重排复验。
     *
     * 执行流程：步骤一 -> 创建用料、尺寸与配比三组原有快照 ->
     * 步骤二 -> 委托处理周期节点新增及可选重排复验，返回用于动态列对齐的完整组载体。
     *
     * @param row          待插入的订单主档实体
     * @param input        新增订单请求 DTO
     * @param lockedPeriod 事务内已加锁核验的周期视图（仅随单重排时非空）
     * @param production   当前是否为生产订单入口
     * @return 本次周期节点完整组对齐载体，未写入周期节点时返回 {@code null}
     */
    MilestonePlan create(TradeOrderEntity row, TradeOrderAddDTO input, ApsPeriodVO lockedPeriod, boolean production) {
        row.setProductionBom(sectionProductionBom.create(input.getProductionBom(), production));
        row.setMeasurements(sectionMeasurements.create(input.getMeasurements(), production));
        row.setRatioPlans(sectionRatioPlans.create(input.getRatioPlans(), production));
        return prepareMilestonesForCreate(row, input, lockedPeriod, production);
    }

    /** 未提交的组不改已有数据。 */
    void update(TradeOrderEntity row, TradeOrderEntity old, TradeOrderUpdateDTO input, boolean production) {
        update(row, old, input, null, production);
    }

    /**
     * 编辑生产订单快照：前三个子表保持原有整组替换行为，周期节点采用增量合并、明确删除与可选重排复验。
     *
     * 执行流程：步骤一 -> 沿用原有逻辑合并用料、尺寸（含尺寸单位切换保护）与配比 ->
     * 步骤二 -> 读取周期节点完整旧组并合入人工差异、明确删除与已确认重排建议，返回完整组动态列对齐载体。
     *
     * @param row          合并单头后的待保存订单实体
     * @param old          锁定读取的原订单实体
     * @param input        编辑订单请求 DTO
     * @param lockedPeriod 事务内已加锁核验的周期视图（仅随单重排时非空）
     * @param production   当前是否为生产订单入口
     * @return 本次周期节点完整组对齐载体，未修改周期节点组时返回 {@code null}
     */
    MilestonePlan update(TradeOrderEntity row, TradeOrderEntity old, TradeOrderUpdateDTO input,
                         ApsPeriodVO lockedPeriod, boolean production) {
        row.setProductionBom(null);
        if (sectionProductionBom.editing(input, input.getProductionBom(), production)) {
            old.setProductionBom(sectionProductionBom.load(old.getId()));
            ProductionReview.bomExtensions(old, input.getProductionBom());
            row.setProductionBom(sectionProductionBom.merge(input.getProductionBom(), old.getProductionBom()));
        }
        row.setMeasurements(null);
        if (sectionMeasurements.editing(input, input.getMeasurements(), production)) {
            old.setMeasurements(sectionMeasurements.load(old.getId()));
            row.setMeasurements(sectionMeasurements.merge(input.getMeasurements(), old.getMeasurements()));
        }
        if (production && StringUtils.isNotBlank(old.getSizeUnit())
                && !Objects.equals(old.getSizeUnit(), row.getSizeUnit())) {
            var existing = old.getMeasurements() == null ? sectionMeasurements.load(old.getId()) : old.getMeasurements();
            check(existing.isEmpty() || row.getMeasurements() != null && row.getMeasurements().isEmpty(),
                    "已有分码尺寸，请先移除或完成单位换算后再更改尺寸单位");
        }
        row.setRatioPlans(null);
        if (sectionRatioPlans.editing(input, input.getRatioPlans(), production)) {
            old.setRatioPlans(sectionRatioPlans.load(old.getId()));
            row.setRatioPlans(sectionRatioPlans.merge(input.getRatioPlans(), old.getRatioPlans()));
        }
        return prepareMilestonesForUpdate(row, old, input, lockedPeriod, production);
    }

    /**
     * 按单头主键读取生产订单当前库中完整的周期节点列表（按 positionNo 升序）。
     *
     * 执行流程：步骤一 -> 委托 sectionMilestones.load 查询并返回。
     *
     * @param orderId 生产订单主键 ID
     * @return 库中已有周期节点实体列表
     */
    List<ProductionMilestoneEntity> loadMilestones(Long orderId) {
        return sectionMilestones.load(orderId);
    }

    /**
     * 预收集本次人工周期节点新增或更换的新绑定生产节点主键，供事务开始阶段按统一表序加锁。
     *
     * 执行流程：步骤一 -> 构建已有行主键索引（编辑时） ->
     * 步骤二 -> 遍历本次提交的人工节点列表，收集所有新建或相对旧行变更的非空 nodeId ->
     * 步骤三 -> 返回去重后的节点主键集合。
     *
     * @param existing  库中已有周期节点行（新建传空列表）
     * @param submitted 本次提交的人工节点列表（新增为 AddDTO，编辑为 UpdateDTO）
     * @param creating  是否为新建订单场景
     * @return 本次需锁定并核验的新绑定生产节点主键集合
     */
    Set<Long> collectNewManualNodeIds(List<ProductionMilestoneEntity> existing,
                                      List<?> submitted,
                                      boolean creating) {
        if (submitted == null || submitted.isEmpty()) {
            return Set.of();
        }
        Map<Long, ProductionMilestoneEntity> existingById = existing == null
                ? Map.of()
                : existing.stream().collect(Collectors.toMap(ProductionMilestoneEntity::getId, Function.identity()));
        Set<Long> nodeIds = new LinkedHashSet<>();
        for (Object item : submitted) {
            if (item instanceof ProductionMilestoneAddDTO add && add.getNodeId() != null) {
                if (fields.canEdit(RESOURCE_MILESTONE_CREATE, "nodeName")) {
                    nodeIds.add(add.getNodeId());
                }
            } else if (item instanceof ProductionMilestoneUpdateDTO patch) {
                if (patch.getId() == null) {
                    if (patch.getNodeId() != null && fields.canEdit(RESOURCE_MILESTONE_CREATE, "nodeName")) {
                        nodeIds.add(patch.getNodeId());
                    }
                } else if (!creating && fields.submitted(patch, "nodeId")
                        && fields.canEdit(RESOURCE_MILESTONE, "nodeName")
                        && patch.getNodeId() != null) {
                    ProductionMilestoneEntity original = existingById.get(patch.getId());
                    if (original == null || !Objects.equals(original.getNodeId(), patch.getNodeId())) {
                        nodeIds.add(patch.getNodeId());
                    }
                }
            }
        }
        return nodeIds;
    }

    /**
     * 按订单交期与所选大货周期试算预览周期节点（不写库、不加锁）。
     *
     * 执行流程：步骤一 -> 校验排期草稿日期有效性并计算各流程节点目标日期 ->
     * 步骤二 -> 合并本次人工节点差异与明确删除行，校验手选节点适用性 ->
     * 步骤三 -> 按自动来源、完工保护、手调保护及疑似重合规则划分新增、更新、保留三组 ->
     * 步骤四 -> 裁剪历史保留行的来源可见键与无权完工说明，组装预览视图返回。
     *
     * @param draft      单头日期与周期天数草稿
     * @param period     经 queryForOrder(id, false) 完整校验后的大货周期视图
     * @param existing   库中已有周期节点行（新建为空列表）
     * @param changes    未保存的人工新增/修改差异列表
     * @param removedIds 本次明确要求删除的已有行主键列表
     * @param creating   是否为新建订单预览
     * @return 按新增、更新、保留分组的预览视图对象
     */
    ProductionMilestonePreviewVO previewMilestones(ScheduleDraft draft,
                                                   ApsPeriodVO period,
                                                   List<ProductionMilestoneEntity> existing,
                                                   List<ProductionMilestoneUpdateDTO> changes,
                                                   List<Long> removedIds,
                                                   boolean creating) {
        // 复用统一核心试算引擎（预览不加行锁，保留结果用于展示）
        PreviewComputation computed = computeMilestonePlan(draft, period, existing, changes, removedIds, creating, false);
        return computed.preview();
    }

    /** 单头版本占用成功后落表。 */
    void save(TradeOrderEntity row, TradeOrderEntity old) {
        sectionProductionBom.save(row.getId(), row.getProductionBom(), old == null ? null : old.getProductionBom());
        sectionMeasurements.save(row.getId(), row.getMeasurements(), old == null ? null : old.getMeasurements());
        sectionRatioPlans.save(row.getId(), row.getRatioPlans(), old == null ? null : old.getRatioPlans());
        sectionMilestones.save(row.getId(), row.getMilestones(), old == null ? null : old.getMilestones());
    }

    /** 在当前转产事务内按写入顺序复核生产单快照，包含已应用的阶梯损耗。 */
    void checkSampleDemand(Long orderId, TradeOrderAddDTO input) {
        verifySampleDemand(input, sectionProductionBom.load(orderId));
    }

    /**
     * 样单单耗适用于整款全部配码。按实际生产批量和已生效损耗复算，仍保存每件单耗。
     * @param input 按原样单逐行核对过的生产订单
     * @param saved 刚写入的本单用料快照，顺序与提交一致
     */
    static void verifySampleDemand(TradeOrderAddDTO input, List<ProductionBomEntity> saved) {
        var submitted = input.getProductionBom();
        check(!saved.isEmpty() && submitted.size() == saved.size(), "请完整带入样单用料");
        // 重复色码、不同交期及不同 PO 的件数均计入整单，不按色码去重。
        var total = input.getLines().stream().map(OrderLineAddDTO::getQuantity).reduce(BigDecimal.ZERO, BigDecimal::add);
        for (int index = 0; index < saved.size(); index++) {
            var current = saved.get(index);
            var original = submitted.get(index);
            check(original.getItemId().equals(current.getItemId()) && original.getMaterialId().equals(current.getMaterialId())
                    && positive(current.getQuantity()) && original.getQuantity().compareTo(current.getQuantity()) == 0,
                    "样单用料与生产订单不一致，请重新核对");
            var planned = OrderRules.plannedQuantity(total, current.getQuantity(), current.getLossRate());
            check(positive(planned) && planned.precision() - planned.scale() <= 12,
                    "按整单生产件数和生效损耗率计算的用料数量超出可用范围");
        }
    }

    /** 只在所属生产订单删除成功后清理。 */
    void delete(Long orderId) {
        sectionProductionBom.delete(orderId);
        sectionMeasurements.delete(orderId);
        sectionRatioPlans.delete(orderId);
        sectionMilestones.delete(orderId);
    }

    /** 有组权限而无数据时返回空数组，未授权组不返回。 */
    void detail(TradeOrderVO row, TradeOrderEntity.SuitData suitData) {
        if (fields.canView("fabricPurchase", "productionBom"))
            row.setProductionBom(BeanUtil.copyList(sectionProductionBom.load(row.getId()), ProductionBomVO.class));
        if (fields.canView("fabricPurchase", "measurements"))
            row.setMeasurements(BeanUtil.copyList(sectionMeasurements.load(row.getId()), ProductionMeasurementVO.class));
        if (fields.canView("fabricPurchase", "ratioPlans"))
            row.setRatioPlans(BeanUtil.copyList(sectionRatioPlans.load(row.getId()), ProductionRatioPlanVO.class));
        if (fields.canView("fabricPurchase", "milestones"))
            row.setMilestones(BeanUtil.copyList(sectionMilestones.load(row.getId()), ProductionMilestoneVO.class));
        protect(row, suitData);
    }

    /** 未提交的子表不写回，但删除款号时仍需防止留下悬空快照。 */
    void validate(TradeOrderEntity row, TradeOrderEntity old, List<OrderLineEntity> lines, List<OrderLineEntity> existing) {
        var items = lines.stream().map(OrderLineEntity::getItemId).collect(Collectors.toSet());
        if (old != null && existing.stream().anyMatch(line -> !items.contains(line.getItemId()))) {
            if (row.getProductionBom() == null) sectionProductionBom.load(old.getId()).forEach(v -> member(items, v.getItemId()));
            if (row.getMeasurements() == null) sectionMeasurements.load(old.getId()).forEach(v -> member(items, v.getItemId()));
            if (row.getRatioPlans() == null) sectionRatioPlans.load(old.getId()).forEach(v -> member(items, v.getItemId()));
        }
        var requested = new HashSet<Long>();
        var changedBom = new HashSet<Long>();
        var prior = index(old == null ? null : old.getProductionBom());
        var dimensions = index(old == null ? null : old.getMeasurements());
        var ratios = index(old == null ? null : old.getRatioPlans());
        for (var v : rows(row.getProductionBom())) {
            member(items, v.getItemId());
            check(v.getMaterialId() != null && positive(v.getQuantity()), "请选择用料并填写正数单耗");
            var previous = prior.get(v.getId());
            if (!v.equals(previous)) {
                requested.add(v.getItemId());
                changedBom.add(v.getMaterialId());
            }
        }
        var seen = new HashSet<List<String>>();
        for (var v : rows(row.getMeasurements())) {
            member(items, v.getItemId());
            check(StringUtils.isNotBlank(v.getPosition()) && positive(v.getValue()), "请填写测量部位和正数尺寸");
            check(seen.add(List.of(v.getItemId().toString(), v.getPosition().strip(), StringUtils.trimToEmpty(v.getSizeCode()))),
                    "同款、同部位、同尺码的尺寸重复");
            if (!v.equals(dimensions.get(v.getId())))
                requested.add(v.getItemId());
        }
        seen.clear();
        for (var v : rows(row.getRatioPlans())) {
            member(items, v.getItemId());
            check(StringUtils.isNotBlank(v.getPlanName()) && StringUtils.isNotBlank(v.getSizeName()) && positive(v.getRatio()),
                    "请填写配比方案、尺码和正数比例");
            check(seen.add(List.of(v.getItemId().toString(), v.getPlanName().strip(), StringUtils.trimToEmpty(v.getPo()),
                    StringUtils.trimToEmpty(v.getColor()), v.getSizeName().strip())), "同方案、同款、同 PO、同色同码的配比重复");
            if (!v.equals(ratios.get(v.getId())))
                requested.add(v.getItemId());
        }
        for (var v : rows(row.getMilestones()))
            check(StringUtils.isNotBlank(v.getNodeName()) && v.getPlannedDate() != null, "请填写节点名称和计划日期");
        // 成批复核款号与物料，已有行无换档时保留原编码和物料版本。
        var styles = refs.items(requested, true);
        var catalog = materialRows(changedBom, true);
        for (var v : rows(row.getProductionBom())) {
            var previous = prior.get(v.getId());
            if (previous == null || !Objects.equals(previous.getItemId(), v.getItemId()))
                v.setItemCode(styles.get(v.getItemId()).getItemCode());
            if (previous == null || !Objects.equals(previous.getMaterialId(), v.getMaterialId())) {
                var material = catalog.get(v.getMaterialId());
                v.setMaterialCode(material.getCode());
                v.setMaterialName(material.getName());
                v.setAccessoryFlag(material.getAccessoryFlag());
                v.setSourceVersion(material.getVersion());
            }
        }
        ProductionReview.bomChange(row, old);
        for (var v : rows(row.getMeasurements()))
            if (v.getId() == null || !v.getItemId().equals(dimensions.get(v.getId()).getItemId()))
                v.setItemCode(styles.get(v.getItemId()).getItemCode());
        for (var v : rows(row.getRatioPlans()))
            if (v.getId() == null || !v.getItemId().equals(ratios.get(v.getId()).getItemId()))
                v.setItemCode(styles.get(v.getItemId()).getItemCode());
    }

    /** 构造旧行索引，批量录入时避免反复扫描整个明细。 */
    private static <E extends ProductionSnapshotEntity> Map<Long, E> index(List<E> existing) {
        return rows(existing).stream().collect(Collectors.toMap(E::getId, Function.identity()));
    }

    /** 所选款号必须属于本单，不能利用子表挂入其他款号。 */
    private static void member(Set<Long> items, Long item) {
        check(item != null && items.contains(item), "生产快照的款号必须在本单明细内，请先处理关联资料");
    }

    /** 兼容缺少子表的历史单据。 */
    private static <E> List<E> rows(List<E> rows) {
        return rows == null ? List.of() : rows;
    }

    /** 编辑追加行时也需执行正数校验。 */
    private static boolean positive(BigDecimal value) {
        return value != null && value.signum() > 0;
    }

    /** 面辅料分别校验查询、名称、编码和当前记录范围。 */
    private Map<Long, MaterialItemEntity> materialRows(Set<Long> ids, boolean write) {
        var result = new HashMap<Long, MaterialItemEntity>();
        if (ids.isEmpty()) return result;
        var user = RequestUtil.getRequestUser();
        var grants = RequestUtil.getUserPermission();
        for (var kind : MaterialArchive.values()) {
            boolean query = user != null && Boolean.TRUE.equals(user.getAdministratorFlag())
                    || grants != null && grants.getPermissionList() != null && grants.getPermissionList().contains(kind.permission + "query");
            if (!query || !fields.canView(kind.resource, "code") || !fields.canView(kind.resource, "name")) continue;
            var condition = materials.lambdaQuery().select(MaterialItemEntity::getId, MaterialItemEntity::getCode,
                    MaterialItemEntity::getName, MaterialItemEntity::getAccessoryFlag, MaterialItemEntity::getDisabledFlag, MaterialItemEntity::getVersion)
                    .eq(MaterialItemEntity::getAccessoryFlag, kind.accessory())
                    .eq(write, MaterialItemEntity::getDisabledFlag, false).in(MaterialItemEntity::getId, ids);
            scopes.query(condition, kind.scope, MaterialItemEntity::getDepartmentId).list().forEach(v -> result.put(v.getId(), v));
        }
        if (write) {
            check(result.size() == ids.size(), "物料已停用、不存在或超出可用范围");
            refs.lockItems(ids, false);
        }
        return result;
    }

    /** 复核明细来源。被裁掉来源的原有行保留行号，避免编辑其他组时误删。 */
    private void protect(TradeOrderVO row, TradeOrderEntity.SuitData suitData) {
        var itemIds = new HashSet<Long>();
        // 尚未选择 BOM 的草稿也要允许从本单组成选择子款。
        var parts = suitData != null && fields.canView("fabricPurchase", "productionBom")
                && fields.canView("productionOrderBom", "itemId") && fields.canView("productionOrderBom", "childItemId")
                ? suitData.parts() : List.<TradeOrderEntity.SuitPart>of();
        parts.forEach(part -> itemIds.add(part.setItemId()));
        rows(row.getProductionBom()).forEach(v -> itemIds.add(v.getItemId()));
        rows(row.getMeasurements()).forEach(v -> itemIds.add(v.getItemId()));
        rows(row.getRatioPlans()).forEach(v -> itemIds.add(v.getItemId()));
        var styles = refs.items(itemIds, false);
        // 独立款与内建款都需受款号档案范围约束，内建款还必须归属对应的套装。
        var childIds = rows(row.getProductionBom()).stream().map(ProductionBomVO::getChildItemId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        parts.forEach(part -> childIds.add(part.childItemId()));
        var children = new HashMap<Long, ProductItemEntity>();
        if (!childIds.isEmpty() && !styles.isEmpty() && fields.canView("productionOrderBom", "childItemId")
                && fields.canView("productItem", "parts") && fields.canView("productItem", "code")) {
            var query = products.lambdaQuery().select(ProductItemEntity::getId, ProductItemEntity::getOwnerSetId,
                    ProductItemEntity::getDisabledFlag,
                    ProductItemEntity::getCode).in(ProductItemEntity::getId, childIds).eq(ProductItemEntity::getSetFlag, false);
            scopes.query(query, DataScopeTypeEnum.PRODUCT_ITEM, ProductItemEntity::getDepartmentId)
                    .list().forEach(child -> children.put(child.getId(), child));
            row.setSuitChoices(parts.stream().filter(part -> {
                // 独立子款可被多个套装复用，内建子款只可被本套装引用。
                var child = children.get(part.childItemId());
                return styles.containsKey(part.setItemId()) && child != null && !Boolean.TRUE.equals(child.getDisabledFlag())
                        && (child.getOwnerSetId() == null || child.getOwnerSetId().equals(part.setItemId()));
            }).map(part -> new TradeOrderVO.SuitChoice(part.setItemId().toString(), part.childItemId().toString(),
                    children.get(part.childItemId()).getCode())).toList());
        }
        var materialIds = rows(row.getProductionBom()).stream().map(ProductionBomVO::getMaterialId).collect(Collectors.toSet());
        var valid = materialRows(materialIds, false);
        for (var v : rows(row.getProductionBom())) {
            if (!styles.containsKey(v.getItemId()) || !fields.canView("productionOrderBom", "itemId")) {
                v.setItemId(null);
                v.setItemCode(null);
            }
            var child = children.get(v.getChildItemId());
            if (v.getItemId() == null || child == null || child.getOwnerSetId() != null
                    && !child.getOwnerSetId().equals(v.getItemId())) {
                v.setChildItemId(null);
                v.setChildItemCode(null);
            } else {
                v.setChildItemCode(child.getCode());
            }
            if (!valid.containsKey(v.getMaterialId()) || !fields.canView("productionOrderBom", "materialId")) {
                v.setMaterialId(null);
                v.setMaterialCode(null);
                v.setMaterialName(null);
                v.setSourceVersion(null);
                v.setAccessoryFlag(null);
                v.setPrice(null);
                v.setUnitName(null);
                v.setSpecName(null);
                v.setColorNumber(null);
            }
            if (v.getItemId() == null || !fields.canView("productItem", "colors")) v.setStyleColor(null);
            if (v.getItemId() == null || !fields.canView("productItem", "sizes")) v.setStyleSize(null);
            if (v.getMaterialId() != null) {
                var resource = MaterialArchive.of(v.getAccessoryFlag()).resource;
                if (!fields.canView(resource, "purchasePrice")) v.setPrice(null);
                if (!fields.canView(resource, "processUnitId")) v.setUnitName(null);
                if (!fields.canView(resource, "colors")) v.setColorNumber(null);
                if (!fields.canView(resource, "specifications")) v.setSpecName(null);
            }
        }
        for (var v : rows(row.getMeasurements())) {
            if (!styles.containsKey(v.getItemId()) || !fields.canView("productionOrderMeasurement", "itemId")) {
                v.setItemId(null);
                v.setItemCode(null);
            }
        }
        for (var v : rows(row.getRatioPlans())) {
            if (!styles.containsKey(v.getItemId()) || !fields.canView("productionOrderRatioPlan", "itemId")) {
                v.setItemId(null);
                v.setItemCode(null);
            }
        }
        // 按生产节点与生产流程的来源查询权、字段查看权与数据范围裁剪周期节点来源键及绑定节点名称
        protectMilestones(row.getMilestones());
    }

    /**
     * 处理新建订单时的周期节点创建与可选重排确认。
     *
     * 执行流程：步骤一 -> 拦截非生产订单的周期节点、删除列表或重排载荷 ->
     * 步骤二 -> 拦截新建单据提交非空 removedMilestoneIds ->
     * 步骤三 -> 存在 milestoneReschedule 时在锁内重算并逐项复核建议后合并；否则按手工新增解析手选节点并组装完整组。
     *
     * @param row          待插入的订单实体
     * @param input        新增订单请求 DTO
     * @param lockedPeriod 已加锁核验的周期视图（仅重排时非空）
     * @param production   当前是否为生产订单
     * @return 周期节点完整组对齐载体，无需写入时返回 {@code null}
     */
    private MilestonePlan prepareMilestonesForCreate(TradeOrderEntity row,
                                                     TradeOrderAddDTO input,
                                                     ApsPeriodVO lockedPeriod,
                                                     boolean production) {
        row.setMilestones(null);
        boolean hasManual = input.getMilestones() != null && !input.getMilestones().isEmpty();
        boolean hasRemoved = input.getRemovedMilestoneIds() != null && !input.getRemovedMilestoneIds().isEmpty();
        boolean hasReschedule = input.getMilestoneReschedule() != null;
        if (!hasManual && !hasRemoved && !hasReschedule) {
            return null;
        }
        check(production, "采购单不支持生产快照");
        check(!hasRemoved, "新建订单不能提交待删除的周期节点");
        fields.requireEdit("fabricPurchaseCreate", GROUP_MILESTONES);
        if (hasReschedule) {
            check(lockedPeriod != null, "请先选择有效的生产周期方案并重新预览");
            ScheduleDraft draft = new ScheduleDraft(
                    row.getOrderDate(), row.getPlannedOfflineDate(), row.getExFactoryDate(),
                    row.getDeliveryDate(), row.getCycleDays());
            PreviewComputation computed = computeMilestonePlan(
                    draft, lockedPeriod, List.of(), input.getMilestones(), List.of(), true, true);
            verifyRescheduleMatches(input.getMilestoneReschedule(), lockedPeriod, computed, true);
            row.setMilestones(computed.mergedRows());
            return new MilestonePlan(computed.mergedRows(), computed.detailColumns(), computed.oldKeys());
        }
        ManualMergeResult merged = mergeManualMilestones(List.of(), input.getMilestones(), List.of(), true, true);
        row.setMilestones(merged.rows());
        return new MilestonePlan(merged.rows(), merged.detailColumns(), merged.oldKeys());
    }

    /**
     * 处理编辑订单时的周期节点增量合并、明确删除与可选重排确认。
     *
     * 执行流程：步骤一 -> 判断是否提交了 milestones、removedMilestoneIds 或 milestoneReschedule ->
     * 步骤二 -> 非生产单有提交立即拒绝；普通表单无组写权忽略，重排无组写权直接拒绝 ->
     * 步骤三 -> 读取库中完整旧组，按是否携带重排载荷分别走锁内重算复验或纯增量差异合并，写入 row 与 old 并返回对齐载体。
     *
     * @param row          合并单头后的待保存订单实体
     * @param old          库中原订单实体
     * @param input        编辑订单请求 DTO
     * @param lockedPeriod 已加锁核验的周期视图（仅重排时非空）
     * @param production   当前是否为生产订单
     * @return 周期节点完整组对齐载体，未变更时返回 {@code null}
     */
    private MilestonePlan prepareMilestonesForUpdate(TradeOrderEntity row,
                                                     TradeOrderEntity old,
                                                     TradeOrderUpdateDTO input,
                                                     ApsPeriodVO lockedPeriod,
                                                     boolean production) {
        row.setMilestones(null);
        boolean milestonesSubmitted = fields.submitted(input, GROUP_MILESTONES);
        boolean removedSubmitted = fields.submitted(input, "removedMilestoneIds")
                && input.getRemovedMilestoneIds() != null && !input.getRemovedMilestoneIds().isEmpty();
        boolean rescheduleSubmitted = input.getMilestoneReschedule() != null;
        if (!milestonesSubmitted && !removedSubmitted && !rescheduleSubmitted) {
            return null;
        }
        if (!production) {
            boolean hasAnyNonEmpty = (input.getMilestones() != null && !input.getMilestones().isEmpty())
                    || removedSubmitted || rescheduleSubmitted;
            check(!hasAnyNonEmpty, "采购单不支持生产快照");
            return null;
        }
        if (rescheduleSubmitted) {
            fields.requireEdit("fabricPurchase", GROUP_MILESTONES);
        } else if (!fields.canEdit("fabricPurchase", GROUP_MILESTONES)) {
            return null;
        }
        if (milestonesSubmitted && !removedSubmitted && !rescheduleSubmitted) {
            check(input.getMilestones() != null, "生产快照应提交列表");
        }
        List<ProductionMilestoneEntity> existing = sectionMilestones.load(old.getId());
        old.setMilestones(existing);
        if (rescheduleSubmitted) {
            check(lockedPeriod != null, "请先选择有效的生产周期方案并重新预览");
            ScheduleDraft draft = new ScheduleDraft(
                    row.getOrderDate(), row.getPlannedOfflineDate(), row.getExFactoryDate(),
                    row.getDeliveryDate(), row.getCycleDays());
            PreviewComputation computed = computeMilestonePlan(
                    draft, lockedPeriod, existing, input.getMilestones(), input.getRemovedMilestoneIds(), false, true);
            verifyRescheduleMatches(input.getMilestoneReschedule(), lockedPeriod, computed, false);
            row.setMilestones(computed.mergedRows());
            return new MilestonePlan(computed.mergedRows(), computed.detailColumns(), computed.oldKeys());
        }
        ManualMergeResult merged = mergeManualMilestones(
                existing, input.getMilestones(), input.getRemovedMilestoneIds(), false, true);
        row.setMilestones(merged.rows());
        return new MilestonePlan(merged.rows(), merged.detailColumns(), merged.oldKeys());
    }

    /**
     * 核心排期计算与行合并引擎（预览与整单锁内重算 100% 共用同一算法）。
     *
     * 执行流程：步骤一 -> 校验单头交货日期、最晚下线日期、出厂日期与周期天数，计算起止日期与跨度 ->
     * 步骤二 -> 将来源流程节点按名称精确识别“出厂”“交货”两专用节点，其余（含“下线”）按顺序等分跨度并四舍五入 ->
     * 步骤三 -> 合并人工节点差异与明确删除，收集明确删除自动行的 workflowRowId 排除集合 ->
     * 步骤四 -> 按 workflowRowId 匹配、完工保护、手调保护与同名/同节点疑似重合规则分组 added/updated/kept ->
     * 步骤五 -> 组装最终落库行、动态列对齐列表及裁剪后的预览视图返回。
     *
     * @param draft      单头日期与周期天数草稿
     * @param period     已校验权限与完整范围的大货周期视图
     * @param existing   库中已有周期节点行列表
     * @param submitted  本次人工新增/修改节点列表
     * @param removedIds 本次明确删除的已有行 ID 列表
     * @param creating   是否为新建单据
     * @param lockNodes  是否对人工新绑定的手选节点加锁校验（保存传 true，预览传 false）
     * @return 包含预览视图、合并后最终实体列表及动态列对齐数据的计算结果
     */
    private PreviewComputation computeMilestonePlan(ScheduleDraft draft,
                                                    ApsPeriodVO period,
                                                    List<ProductionMilestoneEntity> existing,
                                                    List<?> submitted,
                                                    List<Long> removedIds,
                                                    boolean creating,
                                                    boolean lockNodes) {
        // 步骤一：校验交期与周期天数并计算起止日期
        LocalDate deliveryDate = draft.deliveryDate();
        check(deliveryDate != null, "请先填写交货日期");
        LocalDate effectiveOffline = draft.plannedOfflineDate() != null ? draft.plannedOfflineDate() : deliveryDate;
        LocalDate effectiveExFactory = draft.exFactoryDate() != null ? draft.exFactoryDate() : deliveryDate;
        Integer cycleDays = draft.cycleDays();
        check(cycleDays == null || cycleDays >= 0, "生产周期天数不能为负数");
        LocalDate startDate;
        if (cycleDays != null && cycleDays > 0) {
            startDate = effectiveOffline.minusDays(cycleDays);
        } else {
            check(draft.orderDate() != null, "未填写大于 0 的生产周期天数时，必须填写开单日期");
            startDate = draft.orderDate();
        }
        check(!effectiveOffline.isBefore(startDate) && !effectiveOffline.isAfter(deliveryDate),
                "最晚下线日期不能早于排期起点或晚于交货日期");
        check(!effectiveExFactory.isBefore(startDate) && !effectiveExFactory.isAfter(deliveryDate),
                "出厂日期不能早于排期起点或晚于交货日期");
        if (draft.plannedOfflineDate() != null) {
            check(!draft.plannedOfflineDate().isAfter(effectiveExFactory), "最晚下线日期不能晚于出厂日期");
        }
        LocalDate endDate = effectiveOffline.isBefore(effectiveExFactory) ? effectiveOffline : effectiveExFactory;
        long spanDays = ChronoUnit.DAYS.between(startDate, endDate);

        // 步骤二：按流程全序识别专用节点（仅精确“出厂”“交货”）并对普通节点（含“下线”）执行四舍五入均分
        List<ApsPeriodRowVO> periodRows = period.getRows() == null ? List.of() : period.getRows();
        check(!periodRows.isEmpty(), "所选生产周期缺少有效流程节点");
        int normalTotal = 0;
        for (ApsPeriodRowVO periodRow : periodRows) {
            if (!isSpecialNode(periodRow.getNodeName())) {
                normalTotal++;
            }
        }
        List<CalculatedNode> calculatedNodes = new ArrayList<>(periodRows.size());
        Map<String, Integer> nodeVersions = new LinkedHashMap<>(periodRows.size());
        int normalIndex = 0;
        for (ApsPeriodRowVO periodRow : periodRows) {
            String trimmedName = StringUtils.trimToEmpty(periodRow.getNodeName());
            LocalDate plannedDate;
            if (SPECIAL_NODE_EX_FACTORY.equals(trimmedName)) {
                plannedDate = effectiveExFactory;
            } else if (SPECIAL_NODE_DELIVERY.equals(trimmedName)) {
                plannedDate = deliveryDate;
            } else {
                normalIndex++;
                long offset = normalTotal == 0 ? 0L : BigDecimal.valueOf(spanDays)
                        .multiply(BigDecimal.valueOf(normalIndex))
                        .divide(BigDecimal.valueOf(normalTotal), 0, RoundingMode.HALF_UP)
                        .longValueExact();
                plannedDate = startDate.plusDays(offset);
            }
            calculatedNodes.add(new CalculatedNode(
                    periodRow.getWorkflowRowId(),
                    periodRow.getNodeId(),
                    periodRow.getNodeName(),
                    periodRow.getSortOrder(),
                    plannedDate));
            if (periodRow.getNodeId() != null) {
                nodeVersions.put(String.valueOf(periodRow.getNodeId()), periodRow.getNodeVersion());
            }
        }

        // 步骤三：先合并本次人工差异与明确删除，获取同轮被明确删除的自动来源排除集合
        ManualMergeResult manualMerged = mergeManualMilestones(existing, submitted, removedIds, creating, lockNodes);
        List<ProductionMilestoneEntity> workingRows = new ArrayList<>(manualMerged.rows());
        List<DetailColumn> workingColumns = new ArrayList<>(manualMerged.detailColumns());
        List<Long> workingOldKeys = new ArrayList<>(manualMerged.oldKeys());
        Set<Long> excludedWorkflowRowIds = manualMerged.removedWorkflowRowIds();

        // 建立工作集中的自动行索引（仅限仍保有 workflowRowId 的行）
        Map<Long, Integer> autoIndexByWorkflowRowId = new HashMap<>();
        for (int i = 0; i < workingRows.size(); i++) {
            Long wfRowId = workingRows.get(i).getWorkflowRowId();
            if (wfRowId != null) {
                autoIndexByWorkflowRowId.putIfAbsent(wfRowId, i);
            }
        }

        // 核对当前用户是否拥有 actualDate 查看权，用于决定已完工保留说明是否脱敏
        boolean canViewActualDate = fields.canView(RESOURCE_MILESTONE, "actualDate");
        // 预计算历史保留行的来源可见集合：当前周期已通过 queryForOrder 校验可见的节点与流程行直接纳入，仅对历史其他来源查库
        SourceVisibility historicalVisibility = resolveMilestoneSourceVisibility(workingRows, periodRows);

        List<ProductionMilestonePreviewVO.Row> addedPreview = new ArrayList<>();
        List<ProductionMilestonePreviewVO.Row> updatedPreview = new ArrayList<>();
        List<ProductionMilestonePreviewVO.Row> keptPreview = new ArrayList<>();
        // 记录已在周期遍历中被分类到 updated 或 kept 的工作行下标，避免重复输出
        Set<Integer> classifiedWorkingIndexes = new HashSet<>();

        // 步骤四：逐个比对周期全序节点，按保护与重合规则分流至 added / updated / kept
        for (CalculatedNode calc : calculatedNodes) {
            Integer matchedIdx = autoIndexByWorkflowRowId.get(calc.workflowRowId());
            if (matchedIdx != null) {
                classifiedWorkingIndexes.add(matchedIdx);
                ProductionMilestoneEntity existingAuto = workingRows.get(matchedIdx);
                if (existingAuto.getActualDate() != null) {
                    // 已完工行绝对保护，无 actualDate 查看权时使用脱敏说明不泄露完工状态
                    keptPreview.add(toPreviewRow(existingAuto, null, calc.sortOrder(),
                            canViewActualDate ? REASON_KEPT_COMPLETED : REASON_KEPT_LOCKED_MASKED,
                            historicalVisibility));
                } else if (Integer.valueOf(ProductionMilestoneEntity.MANUAL_ADJUSTED_YES)
                        .equals(existingAuto.getManualAdjustedFlag())) {
                    keptPreview.add(toPreviewRow(existingAuto, null, calc.sortOrder(),
                            REASON_KEPT_MANUAL_ADJUSTED, historicalVisibility));
                } else if (Objects.equals(existingAuto.getPlannedDate(), calc.plannedDate())) {
                    keptPreview.add(toPreviewRow(existingAuto, null, calc.sortOrder(),
                            REASON_KEPT_UNCHANGED, historicalVisibility));
                } else {
                    LocalDate previousPlannedDate = existingAuto.getPlannedDate();
                    existingAuto.setPlannedDate(calc.plannedDate());
                    existingAuto.setManualAdjustedFlag(ProductionMilestoneEntity.MANUAL_ADJUSTED_NO);
                    updatedPreview.add(toPreviewRow(existingAuto, previousPlannedDate, calc.sortOrder(),
                            REASON_UPDATED, historicalVisibility));
                }
                continue;
            }

            // 同轮明确且获准删除的自动行按原 workflowRowId 排除，本轮不补回
            if (excludedWorkflowRowIds.contains(calc.workflowRowId())) {
                continue;
            }

            // 检查工作集中是否存在同节点异来源、手工节点或历史同名行疑似重合（不覆盖且不追加重复行）
            List<Integer> overlapIndexes = findOverlapRowIndexes(workingRows, classifiedWorkingIndexes, calc);
            if (!overlapIndexes.isEmpty()) {
                for (Integer idx : overlapIndexes) {
                    classifiedWorkingIndexes.add(idx);
                    ProductionMilestoneEntity overlapRow = workingRows.get(idx);
                    String reason = overlapRow.getActualDate() != null
                            ? (canViewActualDate ? REASON_KEPT_COMPLETED : REASON_KEPT_LOCKED_MASKED)
                            : REASON_KEPT_CONFLICT_CHECK;
                    keptPreview.add(toPreviewRow(overlapRow, null, calc.sortOrder(), reason, historicalVisibility));
                }
                continue;
            }

            // 缺失且无重合的流程节点归入 added，并构造待落库的新自动行及空动态列占位
            ProductionMilestoneEntity newAuto = new ProductionMilestoneEntity();
            newAuto.setNodeId(calc.nodeId());
            newAuto.setNodeName(calc.nodeName());
            newAuto.setWorkflowRowId(calc.workflowRowId());
            newAuto.setPlannedDate(calc.plannedDate());
            newAuto.setManualAdjustedFlag(ProductionMilestoneEntity.MANUAL_ADJUSTED_NO);
            workingRows.add(newAuto);
            workingColumns.add(new EmptyDetailColumn());
            workingOldKeys.add(null);

            ProductionMilestonePreviewVO.Row previewRow = new ProductionMilestonePreviewVO.Row();
            previewRow.setWorkflowRowId(calc.workflowRowId());
            previewRow.setNodeId(calc.nodeId());
            previewRow.setNodeName(calc.nodeName());
            previewRow.setPlannedDate(calc.plannedDate());
            previewRow.setSortOrder(calc.sortOrder());
            previewRow.setManualAdjustedFlag(ProductionMilestoneEntity.MANUAL_ADJUSTED_NO);
            previewRow.setReason(REASON_ADDED);
            addedPreview.add(previewRow);
        }

        // 将工作集中未命中的其余手工行、历史行或旧流程残留行按原序归入 kept
        for (int i = 0; i < manualMerged.rows().size(); i++) {
            if (classifiedWorkingIndexes.contains(i)) {
                continue;
            }
            ProductionMilestoneEntity remaining = workingRows.get(i);
            String reason;
            if (remaining.getActualDate() != null) {
                reason = canViewActualDate ? REASON_KEPT_COMPLETED : REASON_KEPT_LOCKED_MASKED;
            } else if (Integer.valueOf(ProductionMilestoneEntity.MANUAL_ADJUSTED_YES)
                    .equals(remaining.getManualAdjustedFlag())) {
                reason = REASON_KEPT_MANUAL_ADJUSTED;
            } else {
                reason = REASON_KEPT_MANUAL_OR_OTHER;
            }
            keptPreview.add(toPreviewRow(remaining, null, null, reason, historicalVisibility));
        }

        // 统一为最终完整工作行赋展示顺序，供无变化比较与三步落库使用
        for (int i = 0; i < workingRows.size(); i++) {
            workingRows.get(i).setPositionNo(i + 1);
        }

        // 步骤五：组装标准化预览响应视图（不携带任何 actualDate）
        ProductionMilestonePreviewVO preview = new ProductionMilestonePreviewVO();
        preview.setPeriodId(period.getId());
        preview.setPeriodName(period.getName());
        preview.setPeriodVersion(period.getVersion());
        preview.setWorkflowId(period.getWorkflowId());
        preview.setWorkflowVersion(period.getWorkflowVersion());
        preview.setNodeVersions(nodeVersions);
        preview.setStartDate(startDate);
        preview.setEndDate(endDate);
        preview.setAdded(addedPreview);
        preview.setUpdated(updatedPreview);
        preview.setKept(keptPreview);
        return new PreviewComputation(preview, workingRows, workingColumns, workingOldKeys);
    }

    /**
     * 合并人工提交的周期节点增改差异与明确删除列表，处理手选节点校验、手调标志与解绑自动身份。
     *
     * 执行流程：步骤一 -> 校验 removedIds 去重、行归属、删除权及与修改行的删改冲突，记录被删自动行来源 ->
     * 步骤二 -> 逐条合并修改行（更新计划日标手调，改节点解绑原 workflowRowId）与新增行（强制非自动来源） ->
     * 步骤三 -> 批量核验并可选锁定所有新绑定手选 nodeId 的大货/通用适用性并填充档案名称 ->
     * 步骤四 -> 按完整行序或增量原位序组装完整保留组与动态列对齐列表返回。
     *
     * @param existing   库中已有周期节点行列表
     * @param submitted  本次提交的人工差异行列表（新增为 AddDTO，编辑为 UpdateDTO）
     * @param removedIds 本次明确删除的已有行主键列表
     * @param creating   是否为新建订单场景
     * @param lockNodes  是否对新绑定手选节点加锁校验
     * @return 合并后的完整工作行列表、动态列对齐列表及被删自动来源集合
     */
    private ManualMergeResult mergeManualMilestones(List<ProductionMilestoneEntity> existing,
                                                    List<?> submitted,
                                                    List<Long> removedIds,
                                                    boolean creating,
                                                    boolean lockNodes) {
        List<ProductionMilestoneEntity> existingList = existing == null ? List.of() : existing;
        Map<Long, ProductionMilestoneEntity> existingById = existingList.stream()
                .collect(Collectors.toMap(ProductionMilestoneEntity::getId, Function.identity()));

        // 步骤一：校验明确删除行列表及删除权限，并提取被删自动行的 workflowRowId 供同轮重排跳过补回
        Set<Long> removedIdSet = new LinkedHashSet<>();
        Set<Long> removedWorkflowRowIds = new LinkedHashSet<>();
        if (removedIds != null && !removedIds.isEmpty()) {
            check(!creating, "新建订单不能提交待删除的周期节点");
            sectionMilestones.requireRemovalPermission();
            for (Long id : removedIds) {
                check(id != null && id > 0 && removedIdSet.add(id), "待删除的周期节点 ID 重复或无效");
                ProductionMilestoneEntity target = existingById.get(id);
                check(target != null, "待删除的周期节点不属于此单据");
                if (target.getWorkflowRowId() != null) {
                    removedWorkflowRowIds.add(target.getWorkflowRowId());
                }
            }
        }

        // 步骤二：解析本次人工提交的新增与修改行，拦截重复主键、跨单主键与删改冲突
        Map<Long, ProductionMilestoneEntity> modifiedById = new LinkedHashMap<>();
        Map<Long, DetailColumn> modifiedColumnsById = new HashMap<>();
        List<Long> submittedExistingOrder = new ArrayList<>();
        List<ProductionMilestoneEntity> manualAdditions = new ArrayList<>();
        List<DetailColumn> additionColumns = new ArrayList<>();
        // 记录新绑定了 nodeId 的工作行，待末尾统一批量查询大货/通用适用性并覆盖档案名称
        List<ProductionMilestoneEntity> rowsNeedingNodeResolution = new ArrayList<>();

        if (submitted != null) {
            for (Object item : submitted) {
                if (item instanceof ProductionMilestoneAddDTO add) {
                    ProductionMilestoneEntity entity = buildManualNewRow(add, rowsNeedingNodeResolution);
                    manualAdditions.add(entity);
                    additionColumns.add(add);
                } else if (item instanceof ProductionMilestoneUpdateDTO patch) {
                    if (patch.getId() == null) {
                        ProductionMilestoneEntity entity = buildManualNewRow(patch, rowsNeedingNodeResolution);
                        manualAdditions.add(entity);
                        additionColumns.add(patch);
                    } else {
                        check(!creating, "新建订单的周期节点不能携带已有行 ID");
                        Long id = patch.getId();
                        check(!removedIdSet.contains(id), "同一周期节点不能同时修改和删除");
                        ProductionMilestoneEntity original = existingById.get(id);
                        check(original != null && !modifiedById.containsKey(id), "周期节点重复或不属于此单据");
                        ProductionMilestoneEntity merged = mergeExistingMilestone(original, patch, rowsNeedingNodeResolution);
                        modifiedById.put(id, merged);
                        modifiedColumnsById.put(id, patch);
                        submittedExistingOrder.add(id);
                    }
                }
            }
        }

        // 步骤三：批量核验并回写所有新绑定手选节点的真实档案名称（仅允许大货或通用节点）
        if (!rowsNeedingNodeResolution.isEmpty()) {
            resolveAndValidateManualNodes(rowsNeedingNodeResolution, lockNodes);
        }

        // 逐条校验人工变更后与新增后的节点名称与计划日期均非空
        for (ProductionMilestoneEntity row : modifiedById.values()) {
            check(StringUtils.isNotBlank(row.getNodeName()) && row.getPlannedDate() != null, "请填写节点名称和计划日期");
        }
        for (ProductionMilestoneEntity row : manualAdditions) {
            check(StringUtils.isNotBlank(row.getNodeName()) && row.getPlannedDate() != null, "请填写节点名称和计划日期");
        }

        // 步骤四：若前端提交了全部未删除已有行（如调序保存），沿用提交行序；否则按原行序原位替换，末尾追加新增行
        List<ProductionMilestoneEntity> survivingExisting = existingList.stream()
                .filter(e -> !removedIdSet.contains(e.getId()))
                .toList();
        boolean fullExistingOrderSubmitted = !survivingExisting.isEmpty()
                && submittedExistingOrder.size() == survivingExisting.size();

        List<ProductionMilestoneEntity> finalRows = new ArrayList<>(survivingExisting.size() + manualAdditions.size());
        List<DetailColumn> finalColumns = new ArrayList<>(survivingExisting.size() + manualAdditions.size());
        List<Long> finalOldKeys = new ArrayList<>(survivingExisting.size() + manualAdditions.size());

        if (fullExistingOrderSubmitted) {
            for (Long id : submittedExistingOrder) {
                finalRows.add(modifiedById.get(id));
                finalColumns.add(modifiedColumnsById.get(id));
                finalOldKeys.add(id);
            }
        } else {
            for (ProductionMilestoneEntity original : survivingExisting) {
                Long id = original.getId();
                ProductionMilestoneEntity modified = modifiedById.get(id);
                if (modified != null) {
                    finalRows.add(modified);
                    finalColumns.add(modifiedColumnsById.get(id));
                } else {
                    finalRows.add(BeanUtil.copy(original, ProductionMilestoneEntity.class));
                    finalColumns.add(new EmptyDetailColumn());
                }
                finalOldKeys.add(id);
            }
        }
        for (int i = 0; i < manualAdditions.size(); i++) {
            finalRows.add(manualAdditions.get(i));
            finalColumns.add(additionColumns.get(i));
            finalOldKeys.add(null);
        }
        for (int i = 0; i < finalRows.size(); i++) {
            finalRows.get(i).setPositionNo(i + 1);
        }
        return new ManualMergeResult(finalRows, finalColumns, finalOldKeys, removedWorkflowRowIds);
    }

    /**
     * 构造人工新增周期节点实体：强制剥离自动来源和手调标志，按新增权限裁剪可写列。
     *
     * 执行流程：步骤一 -> 使用 sectionMilestones.newRow 复制并按 Create 权限过滤字段 ->
     * 步骤二 -> 强制重置 workflowRowId 为 null、manualAdjustedFlag 为 0 ->
     * 步骤三 -> 若指定了 nodeId 则登记待查档案，否则去除手工节点名称首尾空白。
     *
     * @param source                     新增 DTO 或无主键的更新 DTO
     * @param rowsNeedingNodeResolution  待批量解析生产节点档案的收集列表
     * @return 规范化后的新增周期节点实体
     */
    private ProductionMilestoneEntity buildManualNewRow(Object source,
                                                        List<ProductionMilestoneEntity> rowsNeedingNodeResolution) {
        ProductionMilestoneEntity row = sectionMilestones.newRow(source);
        // 严禁客户端通过任何途径写入自动来源或手调标志
        row.setWorkflowRowId(null);
        row.setManualAdjustedFlag(ProductionMilestoneEntity.MANUAL_ADJUSTED_NO);
        if (row.getNodeId() != null) {
            rowsNeedingNodeResolution.add(row);
        } else {
            row.setNodeName(StringUtils.stripToNull(row.getNodeName()));
        }
        return row;
    }

    /**
     * 合并已有周期节点行的局部编辑差异，精准判定节点改换解绑自动来源与计划日手调标记。
     *
     * 执行流程：步骤一 -> 委托 sectionMilestones.mergeSingle 合并有权提交属性 ->
     * 步骤二 -> 判断是否变更了节点（更换 nodeId、清空 nodeId 或修改为不同手工 nodeName），变更时解除原 workflowRowId ->
     * 步骤三 -> 若新绑定了 nodeId 则登记待查档案；否则规范化手工名称 ->
     * 步骤四 -> 若有权提交并改变了 plannedDate，将 manualAdjustedFlag 标记为 1；否则保持原标志。
     *
     * @param original                  库中原有周期节点实体
     * @param patch                     局部编辑提交对象
     * @param rowsNeedingNodeResolution 待批量解析生产节点档案的收集列表
     * @return 合并后的新实体副本
     */
    private ProductionMilestoneEntity mergeExistingMilestone(ProductionMilestoneEntity original,
                                                             ProductionMilestoneUpdateDTO patch,
                                                             List<ProductionMilestoneEntity> rowsNeedingNodeResolution) {
        ProductionMilestoneEntity merged = sectionMilestones.mergeSingle(original, patch);
        // 始终保留服务端维护的自动来源与手调标志作为起点，绝不信任外部覆写
        merged.setWorkflowRowId(original.getWorkflowRowId());
        merged.setManualAdjustedFlag(original.getManualAdjustedFlag() == null
                ? ProductionMilestoneEntity.MANUAL_ADJUSTED_NO
                : original.getManualAdjustedFlag());

        boolean canEditNode = fields.canEdit(RESOURCE_MILESTONE, "nodeName");
        boolean nodeIdSubmitted = canEditNode && fields.submitted(patch, "nodeId");
        boolean nodeNameSubmitted = canEditNode && fields.submitted(patch, "nodeName");

        if (nodeIdSubmitted && patch.getNodeId() != null) {
            if (!Objects.equals(original.getNodeId(), patch.getNodeId())) {
                // 更换为另一生产节点档案：解除原自动来源，待服务端回填新档案名称
                merged.setNodeId(patch.getNodeId());
                merged.setWorkflowRowId(null);
                rowsNeedingNodeResolution.add(merged);
            } else {
                // 绑定节点主键未变化：保留历史节点名称快照与原自动来源
                merged.setNodeId(original.getNodeId());
                merged.setNodeName(original.getNodeName());
            }
        } else if (nodeIdSubmitted) {
            // 显式清空 nodeId 转为纯手工节点
            merged.setNodeId(null);
            String manualName = nodeNameSubmitted
                    ? StringUtils.stripToNull(patch.getNodeName())
                    : StringUtils.stripToNull(original.getNodeName());
            merged.setNodeName(manualName);
            if (original.getNodeId() != null || !Objects.equals(original.getNodeName(), manualName)) {
                merged.setWorkflowRowId(null);
            }
        } else if (nodeNameSubmitted) {
            String manualName = StringUtils.stripToNull(patch.getNodeName());
            if (!Objects.equals(StringUtils.stripToNull(original.getNodeName()), manualName)) {
                // 仅修改为不同节点文本：转为手工节点并解除原绑定节点及自动来源
                merged.setNodeId(null);
                merged.setNodeName(manualName);
                merged.setWorkflowRowId(null);
            } else {
                // 提交了与原名相同的文本且未提交 nodeId：视为未改节点，保留原绑定与自动身份
                merged.setNodeId(original.getNodeId());
                merged.setNodeName(original.getNodeName());
            }
        }

        // 计划日期被有权修改为不同值时标记为已手调，后续自动重排不再覆盖
        boolean plannedDateSubmitted = fields.submitted(patch, "plannedDate")
                && fields.canEdit(RESOURCE_MILESTONE, "plannedDate");
        if (plannedDateSubmitted && !Objects.equals(original.getPlannedDate(), merged.getPlannedDate())) {
            merged.setManualAdjustedFlag(ProductionMilestoneEntity.MANUAL_ADJUSTED_YES);
        }
        return merged;
    }

    /**
     * 批量校验手选生产节点权限、可选加锁、数据范围与大货/通用适用性，并用档案真实名称覆盖行快照。
     *
     * 执行流程：步骤一 -> 校验 aps:node:query 操作权与 apsNode.name 查看权 ->
     * 步骤二 -> 提取并升序排列全部待核验 nodeId；保存时执行排他锁防并发删除或改适用类型 ->
     * 步骤三 -> 调用 apsNodeService.queryReferences(ids, 0) 校验全部节点均在当前用户范围内且适用大货或通用 ->
     * 步骤四 -> 将服务端档案名称回填至对应里程碑行。
     *
     * @param rows      需核验节点绑定的周期节点行列表
     * @param lockNodes 是否在事务内对节点加排他锁
     */
    private void resolveAndValidateManualNodes(List<ProductionMilestoneEntity> rows, boolean lockNodes) {
        if (!hasPermission(ApsNodeEntity.PERM_QUERY) || !fields.canView(ApsNodeEntity.RESOURCE, "name")) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "缺少生产节点查询或名称查看权限");
        }
        check(apsNodeService != null, "生产节点服务未就绪");
        List<Long> sortedIds = rows.stream()
                .map(ProductionMilestoneEntity::getNodeId)
                .filter(Objects::nonNull)
                .distinct()
                .sorted()
                .toList();
        if (lockNodes && apsNodeDao != null) {
            List<ApsNodeEntity> locked = apsNodeDao.lockNodes(sortedIds);
            check(locked != null && locked.size() == sortedIds.size(), "所选生产节点已删除，请重新选择");
        }
        List<ApsNodeVO> validNodes = apsNodeService.queryReferences(
                sortedIds, ApsNodeEntity.OrderType.ORDER.getValue());
        Map<Long, ApsNodeVO> byId = validNodes == null
                ? Map.of()
                : validNodes.stream().collect(Collectors.toMap(ApsNodeVO::getId, Function.identity()));
        check(byId.size() == sortedIds.size(), "所选生产节点不存在、超出可见范围或不适用于大货生产订单");
        for (ProductionMilestoneEntity row : rows) {
            ApsNodeVO node = byId.get(row.getNodeId());
            check(node != null && StringUtils.isNotBlank(node.getName()), "所选生产节点无效");
            row.setNodeName(node.getName());
        }
    }

    /**
     * 在锁内复验客户端提交的重排载荷与服务端实时重算结果及版本依据是否 100% 一致。
     *
     * 执行流程：步骤一 -> 核对周期、流程与全部生产节点版本号 ->
     * 步骤二 -> 核对重排触发的新增/更新行子列写权 ->
     * 步骤三 -> 逐条精确比对 added 与 updated 的主键、来源流程行、节点及计划完成日期。
     *
     * @param submitted 客户端随单提交的重排确认对象
     * @param period    事务锁内读取的最新周期视图
     * @param computed  锁内以同一引擎重算的完整结果
     * @param creating  是否为新建订单
     */
    private void verifyRescheduleMatches(ProductionMilestonePreviewDTO.Reschedule submitted,
                                         ApsPeriodVO period,
                                         PreviewComputation computed,
                                         boolean creating) {
        ProductionMilestonePreviewVO preview = computed.preview();
        check(Objects.equals(submitted.getPeriodId(), period.getId())
                        && Objects.equals(submitted.getPeriodVersion(), period.getVersion())
                        && Objects.equals(submitted.getWorkflowId(), period.getWorkflowId())
                        && Objects.equals(submitted.getWorkflowVersion(), period.getWorkflowVersion())
                        && Objects.equals(submitted.getNodeVersions(), preview.getNodeVersions()),
                "排产周期、流程或生产节点已变化，请重新按交期预览");

        List<ProductionMilestonePreviewDTO.RescheduleRow> reqAdded = submitted.getAdded() == null
                ? List.of() : submitted.getAdded();
        List<ProductionMilestonePreviewDTO.RescheduleRow> reqUpdated = submitted.getUpdated() == null
                ? List.of() : submitted.getUpdated();
        List<ProductionMilestonePreviewVO.Row> calcAdded = preview.getAdded() == null
                ? List.of() : preview.getAdded();
        List<ProductionMilestonePreviewVO.Row> calcUpdated = preview.getUpdated() == null
                ? List.of() : preview.getUpdated();

        // 校验重排实际执行所需的子列写权限：新增行验 Create 权，更新行验编辑权
        if (!calcAdded.isEmpty()) {
            fields.requireEdit(RESOURCE_MILESTONE_CREATE, "nodeName");
            fields.requireEdit(RESOURCE_MILESTONE_CREATE, "plannedDate");
        }
        if (!calcUpdated.isEmpty()) {
            check(!creating, "新建订单不应存在待更新的已有周期节点");
            fields.requireEdit(RESOURCE_MILESTONE, "plannedDate");
        }

        check(reqAdded.size() == calcAdded.size(), "排期依据或计算结果已变化，请重新按交期预览后再保存");
        for (int i = 0; i < calcAdded.size(); i++) {
            ProductionMilestonePreviewDTO.RescheduleRow actual = reqAdded.get(i);
            ProductionMilestonePreviewVO.Row expected = calcAdded.get(i);
            check(actual.getId() == null
                            && Objects.equals(actual.getWorkflowRowId(), expected.getWorkflowRowId())
                            && Objects.equals(actual.getNodeId(), expected.getNodeId())
                            && Objects.equals(actual.getPlannedDate(), expected.getPlannedDate()),
                    "排期依据或计算结果已变化，请重新按交期预览后再保存");
        }

        check(reqUpdated.size() == calcUpdated.size(), "排期依据或计算结果已变化，请重新按交期预览后再保存");
        Map<Long, ProductionMilestonePreviewVO.Row> expectedUpdatedById = calcUpdated.stream()
                .collect(Collectors.toMap(ProductionMilestonePreviewVO.Row::getId, Function.identity()));
        Set<Long> seenUpdatedIds = new HashSet<>(reqUpdated.size());
        for (ProductionMilestonePreviewDTO.RescheduleRow actual : reqUpdated) {
            check(actual.getId() != null && seenUpdatedIds.add(actual.getId()),
                    "重排更新节点主键缺失或重复");
            ProductionMilestonePreviewVO.Row expected = expectedUpdatedById.get(actual.getId());
            check(expected != null
                            && Objects.equals(actual.getWorkflowRowId(), expected.getWorkflowRowId())
                            && Objects.equals(actual.getPlannedDate(), expected.getPlannedDate())
                            && (actual.getNodeId() == null || Objects.equals(actual.getNodeId(), expected.getNodeId())),
                    "排期依据或计算结果已变化，请重新按交期预览后再保存");
        }
    }

    /**
     * 按来源节点与来源流程的查询权、字段权和数据范围裁剪详情返回的周期节点来源信息。
     *
     * 执行流程：步骤一 -> 无节点明细或不含任何档案来源键时直接返回 ->
     * 步骤二 -> 核对节点查看权限与 APS_NODE 读范围，对不可见的绑定节点清空 nodeId、nodeName 与 workflowRowId ->
     * 步骤三 -> 核对流程查看权限与 APS_WORKFLOW 读范围，对不可见的来源流程行清空 workflowRowId。
     *
     * @param milestones 详情返回的周期节点视图列表
     */
    private void protectMilestones(List<ProductionMilestoneVO> milestones) {
        if (milestones == null || milestones.isEmpty()) {
            return;
        }
        Set<Long> nodeIds = milestones.stream()
                .map(ProductionMilestoneVO::getNodeId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Set<Long> workflowRowIds = milestones.stream()
                .map(ProductionMilestoneVO::getWorkflowRowId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (nodeIds.isEmpty() && workflowRowIds.isEmpty()) {
            return;
        }
        SourceVisibility visibility = resolveSourceVisibility(nodeIds, workflowRowIds);
        for (ProductionMilestoneVO vo : milestones) {
            if (vo.getNodeId() != null && !visibility.visibleNodeIds().contains(vo.getNodeId())) {
                vo.setNodeId(null);
                vo.setNodeName(null);
                vo.setWorkflowRowId(null);
                continue;
            }
            if (vo.getWorkflowRowId() != null && !visibility.visibleWorkflowRowIds().contains(vo.getWorkflowRowId())) {
                vo.setWorkflowRowId(null);
            }
        }
    }

    /**
     * 从实体列表提取来源键并解析当前用户对生产节点与流程行的可见集合，复用当前周期已验可见集合避免冗余查询。
     *
     * 执行流程：步骤一 -> 收集当前周期已验证可见的节点与流程行主键 ->
     * 步骤二 -> 筛出工作行中不属于当前周期的其余历史来源主键 ->
     * 步骤三 -> 仅对历史其他来源调用 resolveSourceVisibility 并与当前周期可见集合合并返回。
     *
     * @param rows       周期节点实体列表
     * @param periodRows 已通过 queryForOrder 校验完整可见的当前周期流程行列表
     * @return 节点与流程行的完整来源可见集合
     */
    private SourceVisibility resolveMilestoneSourceVisibility(List<ProductionMilestoneEntity> rows,
                                                              List<ApsPeriodRowVO> periodRows) {
        if (rows == null || rows.isEmpty()) {
            return new SourceVisibility(Set.of(), Set.of());
        }
        Set<Long> knownVisibleNodes = new HashSet<>();
        Set<Long> knownVisibleWorkflowRows = new HashSet<>();
        if (periodRows != null) {
            for (ApsPeriodRowVO periodRow : periodRows) {
                if (periodRow.getNodeId() != null) {
                    knownVisibleNodes.add(periodRow.getNodeId());
                }
                if (periodRow.getWorkflowRowId() != null) {
                    knownVisibleWorkflowRows.add(periodRow.getWorkflowRowId());
                }
            }
        }
        Set<Long> extraNodeIds = rows.stream()
                .map(ProductionMilestoneEntity::getNodeId)
                .filter(id -> id != null && !knownVisibleNodes.contains(id))
                .collect(Collectors.toSet());
        Set<Long> extraWorkflowRowIds = rows.stream()
                .map(ProductionMilestoneEntity::getWorkflowRowId)
                .filter(id -> id != null && !knownVisibleWorkflowRows.contains(id))
                .collect(Collectors.toSet());
        if (extraNodeIds.isEmpty() && extraWorkflowRowIds.isEmpty()) {
            return new SourceVisibility(knownVisibleNodes, knownVisibleWorkflowRows);
        }
        SourceVisibility extra = resolveSourceVisibility(extraNodeIds, extraWorkflowRowIds);
        knownVisibleNodes.addAll(extra.visibleNodeIds());
        knownVisibleWorkflowRows.addAll(extra.visibleWorkflowRowIds());
        return new SourceVisibility(knownVisibleNodes, knownVisibleWorkflowRows);
    }

    /**
     * 按操作权限、字段查看权与数据范围批量解析可见的生产节点 ID 与流程行 ID 集合。
     *
     * 执行流程：步骤一 -> 校验 aps:node:query 与 apsNode.name 查看权并在 APS_NODE 读范围内批量查询有效节点 ->
     * 步骤二 -> 校验 aps:workflow:query、apsWorkflow.rows 与 apsWorkflowRow.nodeId 查看权，
     * 通过参数化 EXISTS 查出 APS_WORKFLOW 读范围内包含目标流程行的流程并汇总其有效行主键。
     *
     * @param nodeIds        待核验的生产节点主键集合
     * @param workflowRowIds 待核验的生产流程行主键集合
     * @return 可见的生产节点与流程行主键集合
     */
    private SourceVisibility resolveSourceVisibility(Set<Long> nodeIds, Set<Long> workflowRowIds) {
        Set<Long> visibleNodes = Set.of();
        if (!nodeIds.isEmpty()
                && hasPermission(ApsNodeEntity.PERM_QUERY)
                && fields.canView(ApsNodeEntity.RESOURCE, "name")) {
            if (apsNodeDao != null && scopes != null) {
                var query = Wrappers.lambdaQuery(ApsNodeEntity.class)
                        .select(ApsNodeEntity::getId)
                        .in(ApsNodeEntity::getId, nodeIds);
                visibleNodes = apsNodeDao.selectList(scopes.read(
                                query, DataScopeTypeEnum.APS_NODE, ApsNodeEntity::getDepartmentId))
                        .stream()
                        .map(ApsNodeEntity::getId)
                        .collect(Collectors.toSet());
            } else if (apsNodeService != null) {
                visibleNodes = apsNodeService.queryReferences(new ArrayList<>(nodeIds), null)
                        .stream()
                        .map(ApsNodeVO::getId)
                        .collect(Collectors.toSet());
            }
        }

        Set<Long> visibleWorkflowRows = Set.of();
        if (!workflowRowIds.isEmpty()
                && apsWorkflowDao != null
                && scopes != null
                && hasPermission(ApsWorkflowEntity.PERM_QUERY)
                && fields.canView(ApsWorkflowEntity.RESOURCE, "rows")
                && fields.canView(ApsWorkflowEntity.RESOURCE_ROW, "nodeId")) {
            List<Long> idList = new ArrayList<>(workflowRowIds);
            StringJoiner placeholders = new StringJoiner(",");
            for (int i = 0; i < idList.size(); i++) {
                placeholders.add("{" + i + "}");
            }
            var wfQuery = Wrappers.lambdaQuery(ApsWorkflowEntity.class)
                    .select(ApsWorkflowEntity::getId)
                    .exists("SELECT 1 FROM aps_workflow_row wr WHERE wr.workflow_id = aps_workflow.id"
                            + " AND wr.deleted = 0 AND wr.id IN (" + placeholders + ")", idList.toArray());
            List<ApsWorkflowEntity> visibleWorkflows = apsWorkflowDao.selectList(
                    scopes.read(wfQuery, DataScopeTypeEnum.APS_WORKFLOW, ApsWorkflowEntity::getDepartmentId));
            Set<Long> collected = new HashSet<>();
            for (ApsWorkflowEntity wf : visibleWorkflows) {
                List<ApsWorkflowDao.RowRecord> wfRows = apsWorkflowDao.queryRows(wf.getId());
                if (wfRows != null) {
                    for (ApsWorkflowDao.RowRecord rowRecord : wfRows) {
                        if (workflowRowIds.contains(rowRecord.getId())) {
                            collected.add(rowRecord.getId());
                        }
                    }
                }
            }
            visibleWorkflowRows = collected;
        }
        return new SourceVisibility(visibleNodes, visibleWorkflowRows);
    }

    /** 判断节点名称去首尾空白后是否为“出厂”或“交货”两类专用节点（“下线”属于普通节点）。 */
    private static boolean isSpecialNode(String nodeName) {
        String trimmed = StringUtils.trimToEmpty(nodeName);
        return SPECIAL_NODE_EX_FACTORY.equals(trimmed) || SPECIAL_NODE_DELIVERY.equals(trimmed);
    }

    /** 查找工作集中尚未分类且与目标周期节点同 nodeId 或同名疑似重合的行下标集合。 */
    private static List<Integer> findOverlapRowIndexes(List<ProductionMilestoneEntity> workingRows,
                                                       Set<Integer> classifiedIndexes,
                                                       CalculatedNode calc) {
        String targetName = StringUtils.trimToEmpty(calc.nodeName());
        List<Integer> matched = new ArrayList<>();
        for (int i = 0; i < workingRows.size(); i++) {
            if (classifiedIndexes.contains(i)) {
                continue;
            }
            ProductionMilestoneEntity row = workingRows.get(i);
            boolean sameNode = row.getNodeId() != null && Objects.equals(row.getNodeId(), calc.nodeId());
            boolean sameName = !targetName.isEmpty()
                    && targetName.equals(StringUtils.trimToEmpty(row.getNodeName()));
            if (sameNode || sameName) {
                matched.add(i);
            }
        }
        return matched;
    }

    /** 将工作行转换为预览返回项，严格不包含实际完成日期并裁剪不可见历史来源键。 */
    private static ProductionMilestonePreviewVO.Row toPreviewRow(ProductionMilestoneEntity entity,
                                                                 LocalDate previousPlannedDate,
                                                                 Integer sortOrder,
                                                                 String reason,
                                                                 SourceVisibility visibility) {
        ProductionMilestonePreviewVO.Row out = new ProductionMilestonePreviewVO.Row();
        out.setId(entity.getId());
        boolean nodeVisible = entity.getNodeId() == null || visibility.visibleNodeIds().contains(entity.getNodeId());
        if (nodeVisible) {
            out.setNodeId(entity.getNodeId());
            out.setNodeName(entity.getNodeName());
            if (entity.getWorkflowRowId() != null
                    && visibility.visibleWorkflowRowIds().contains(entity.getWorkflowRowId())) {
                out.setWorkflowRowId(entity.getWorkflowRowId());
            }
        }
        out.setPreviousPlannedDate(previousPlannedDate);
        out.setPlannedDate(entity.getPlannedDate());
        out.setSortOrder(sortOrder);
        out.setManualAdjustedFlag(entity.getManualAdjustedFlag() == null
                ? ProductionMilestoneEntity.MANUAL_ADJUSTED_NO
                : entity.getManualAdjustedFlag());
        out.setReason(reason);
        return out;
    }

    /** 判断当前登录用户是否具备指定操作权限码（超级管理员直通）。 */
    private static boolean hasPermission(String permissionCode) {
        var user = RequestUtil.getRequestUser();
        if (user != null && Boolean.TRUE.equals(user.getAdministratorFlag())) {
            return true;
        }
        UserPermission grants = RequestUtil.getUserPermission();
        return grants != null && grants.getPermissionList() != null
                && grants.getPermissionList().contains(permissionCode);
    }

    /** 单个流程节点的试算结果载体。 */
    private record CalculatedNode(Long workflowRowId, Long nodeId, String nodeName,
                                  Integer sortOrder, LocalDate plannedDate) {
    }

    /** 人工差异合并后的内部结果载体。 */
    private record ManualMergeResult(List<ProductionMilestoneEntity> rows,
                                     List<DetailColumn> detailColumns,
                                     List<Long> oldKeys,
                                     Set<Long> removedWorkflowRowIds) {
    }

    /** 预览与锁内重算共用的结果载体。 */
    private record PreviewComputation(ProductionMilestonePreviewVO preview,
                                      List<ProductionMilestoneEntity> mergedRows,
                                      List<DetailColumn> detailColumns,
                                      List<Long> oldKeys) {
    }

    /** 生产节点与流程行的来源可见性集合载体。 */
    private record SourceVisibility(Set<Long> visibleNodeIds, Set<Long> visibleWorkflowRowIds) {
    }

    /** 保留原动态列值或占位自动新增行的空动态列载体。 */
    private static final class EmptyDetailColumn implements DetailColumn {
        @Override
        public Map<String, List<String>> getRowExtensions() {
            return null;
        }

        @Override
        public void setRowExtensions(Map<String, List<String>> values) {
        }
    }

    /** 仅承接同一款号的授权行，清除原行键、原价及跟单备注，不挪用子款领料归属。 */
    TradeOrderVO sameStyle(TradeOrderEntity order, Long itemId) {
        check(refs.items(Set.of(itemId), false).containsKey(itemId), "来源款号不可用");
        var result = new TradeOrderVO();
        result.setOrderNo(order.getOrderNo());
        result.setVersion(order.getVersion());
        if (fields.canView("fabricPurchase", "productionBom")
                && List.of("itemId", "materialId", "quantity", "po", "usageName", "specName", "colorNumber", "styleColor", "styleSize")
                .stream().allMatch(key -> fields.canView("productionOrderBom", key))) {
            var eligible = sectionProductionBom.load(order.getId()).stream()
                    .filter(row -> itemId.equals(row.getItemId()) && row.getChildItemId() == null)
                    .filter(row -> {
                        var resource = MaterialArchive.of(row.getAccessoryFlag()).resource;
                        // 被字段权限裁掉的限定条件不能变成“适用全部颜色、尺码或规格”。
                        return (StringUtils.isBlank(row.getStyleColor()) || fields.canView("productItem", "colors"))
                                && (StringUtils.isBlank(row.getStyleSize()) || fields.canView("productItem", "sizes"))
                                && (StringUtils.isBlank(row.getSpecName()) || fields.canView(resource, "specifications"))
                                && (StringUtils.isBlank(row.getColorNumber()) || fields.canView(resource, "colors"))
                                && (StringUtils.isBlank(row.getUnitName()) || fields.canView(resource, "processUnitId")
                                    && fields.canView("productionOrderBom", "unitName"));
                    }).toList();
            var entries = BeanUtil.copyList(eligible, ProductionBomVO.class);
            for (var row : entries) {
                row.setId(null);
                row.setPrice(null);
                row.setRemark(null);
            }
            result.setProductionBom(entries);
        }
        if (fields.canView("fabricPurchase", "measurements") && fields.canView("fabricPurchase", "sizeUnit")
                && fields.canView("productionOrderMeasurement", "itemId") && fields.canView("productionOrderMeasurement", "value")) {
            var eligible = sectionMeasurements.load(order.getId()).stream().filter(row -> itemId.equals(row.getItemId())).toList();
            var entries = BeanUtil.copyList(eligible, ProductionMeasurementVO.class);
            for (var row : entries) {
                row.setId(null);
                row.setRemark(null);
            }
            result.setSizeUnit(order.getSizeUnit());
            result.setMeasurements(entries);
        }
        protect(result, null);
        if (result.getProductionBom() != null)
            result.setProductionBom(result.getProductionBom().stream().filter(row -> row.getMaterialId() != null).toList());
        return result;
    }

    /** 仅预填客户选择的款号，物料为当前有效档案，款号用量与尺寸取自其已保存的快照。 */
    TradeOrderVO options(Long itemId) {
        // 主档预填只读取整套共用料及尺寸。
        return options(itemId, null);
    }

    /**
     * 执行流程：校验主款和来源权限 -> 若选择子款，核实归属并换算 -> 批量校验物料后生成预填资料。
     * @param itemId 订单款号
     * @param childItemId 领料子款，未指定时仍带入主档用料和尺寸
     * @return 新建订单用料草稿，档案和原单不受影响
     */
    TradeOrderVO options(Long itemId, Long childItemId) {
        // 仅提供有权带入的分组。
        var result = new TradeOrderVO();
        boolean bom = fields.canView("fabricPurchase", "productionBom") && fields.canView("productItem", "materials")
                && fields.canView("productionOrderBom", "itemId") && fields.canView("productionOrderBom", "materialId");
        boolean sizes = fields.canView("fabricPurchase", "measurements") && fields.canView("productItem", "measurements")
                && fields.canView("productionOrderMeasurement", "itemId");
        check(bom || sizes, "无权带入款号物料或尺寸");
        var itemCode = refs.items(Set.of(itemId), true).get(itemId).getItemCode();
        var source = products.queryDetail(itemId, null);
        // 保留套装档案，限定色码需反查归属本组成的套装规格。
        var owner = source;
        // 仅从当前可见的已保存组成中选择，不能由客户端指定倍数和归属。
        ProductSetPartVO part = null;
        if (childItemId != null) {
            check(bom && fields.canView("productItem", "parts") && fields.canView("productItem", "code")
                    && fields.canView("productItem", "colors") && fields.canView("productItem", "sizes")
                    && fields.canView("productItem", "disabledFlag")
                    && List.of("childItemId", "quantity", "styleColor", "styleSize", "specName", "colorNumber", "usageName")
                    .stream().allMatch(key -> fields.canView("productionOrderBom", key)), "请核对套装组成、款色、款码与领料子款权限");
            // 开放应用只读订单权限不足以查询两份档案。
            RequestUtil.requireOpenRoute("GET /openapi/product/item/{id}");
            part = rows(owner.getParts()).stream().filter(row -> childItemId.equals(row.getChildItemId())).findFirst().orElse(null);
            check(part != null && part.getQuantity() != null && part.getQuantity() > 0
                    && (part.getOwnerSetId() == null || itemId.equals(part.getOwnerSetId())), "子款不属于当前套装或不可访问");
            // 引用独立款时不伪造归属，内建款使用所属套装作为访问边界。
            source = products.queryDetail(childItemId, part.getOwnerSetId());
            check(Boolean.FALSE.equals(source.getDisabledFlag()), "子款停用或不可访问");
            sizes = false;
        }
        if (bom) {
            var ids = new HashSet<Long>();
            rows(source.getMaterials()).forEach(v -> ids.add(v.getMaterialId()));
            var valid = materialRows(ids, false);
            var entries = new ArrayList<ProductionBomVO>();
            for (var line : rows(source.getMaterials())) {
                var material = valid.get(line.getMaterialId());
                if (part != null) {
                    // 授权裁剪后的空条件不能扩大用料适用范围。
                    check(material != null && Boolean.FALSE.equals(material.getDisabledFlag()) && line.getSnapshot() != null,
                            "子款存在停用或不可访问的用料，未带入任何行");
                    var resource = MaterialArchive.of(material.getAccessoryFlag()).resource;
                    check(fields.canView(resource, "colors") && fields.canView(resource, "specifications"),
                            "请核对子款用料的物料色号和规格查看权限");
                }
                if (material == null || Boolean.TRUE.equals(material.getDisabledFlag())) continue;
                var entry = BeanUtil.copy(line, ProductionBomVO.class);
                entry.setId(null);
                entry.setItemId(itemId);
                entry.setItemCode(itemCode);
                entry.setMaterialCode(material.getCode());
                entry.setMaterialName(material.getName());
                entry.setSourceVersion(material.getVersion());
                entry.setAccessoryFlag(material.getAccessoryFlag());
                var snapshot = line.getSnapshot();
                if (snapshot != null) {
                    entry.setUnitName(snapshot.getProcessUnit());
                    if (StringUtils.isNotBlank(snapshot.getPurchasePrice()))
                        entry.setPrice(new BigDecimal(snapshot.getPurchasePrice()));
                }
                if (part == null) {
                    entries.add(entry);
                } else {
                    // 保留本套装、子件和色码三者的明确对应。
                    entries.addAll(childRows(entry, part, owner, source));
                    check(entries.size() <= 200, "按色码展开后用料超过 200 行，请分组核对");
                }
            }
            result.setProductionBom(entries);
        }
        if (sizes) {
            result.setMeasurements(rows(source.getMeasurements()).stream().map(v -> {
                var entry = BeanUtil.copy(v, ProductionMeasurementVO.class);
                entry.setItemId(itemId);
                entry.setItemCode(itemCode);
                entry.setValue(v.getLength());
                return entry;
            }).toList());
        }
        return result;
    }

    /**
     * 子款档案记录每件单耗，订单与制单按套数计算。限定色码时只按实际套装对照反查。
     * 执行流程：换算并核对精度 -> 通用料直接返回 -> 限定料按启用规格展开 -> 拒绝品牌歧义及缺失对照。
     * @param entry 子款用料草稿
     * @param part 当前套装组成
     * @param owner 所属套装
     * @param source 子款详情
     * @return 一行通用料或逐个适用套装色码的用料
     */
    List<ProductionBomVO> childRows(ProductionBomVO entry, ProductSetPartVO part, ProductItemVO owner, ProductItemVO source) {
        // 使用每套件数，不预乘订单数量或损耗。
        check(positive(entry.getQuantity()), "请先补齐子款用料正数单耗");
        var perSet = entry.getQuantity().multiply(BigDecimal.valueOf(part.getQuantity()));
        check(perSet.scale() <= 8 && perSet.precision() - perSet.scale() <= 12, "换算后每套单耗超出订单精度");
        // 子款编码来自可见组成，禁止覆写订单上的主款号。
        var prepared = BeanUtil.copy(entry, ProductionBomVO.class);
        prepared.setQuantity(perSet);
        prepared.setChildItemId(part.getChildItemId());
        prepared.setChildItemCode(part.getChildCode());
        if (StringUtils.isBlank(entry.getStyleColor()) && StringUtils.isBlank(entry.getStyleSize())) return List.of(prepared);
        // 不能将子款编码直接当成整套编码，规格对照不全时明确拒绝。
        check(fields.canView("productItem", "mappings") && fields.canView("productItem", "skus")
                        && fields.canView("productSku", "disabledFlag"),
                "限定色码的子款用料需要套装对照、货品规格和规格停用状态查看权限");
        // 仅允许当前组成的对应关系，一条套装规格只能指向一个子规格。
        var mapping = rows(owner.getMappings()).stream().filter(link -> part.getId().equals(link.getPartId()))
                .collect(Collectors.toMap(ProductSetSkuVO::getSetSkuId, ProductSetSkuVO::getChildSkuId));
        // 按款色、款码和规格身份分别取值，不依赖同名猜测。
        var children = rows(source.getSkus()).stream().filter(sku -> Boolean.FALSE.equals(sku.getDisabledFlag()))
                .collect(Collectors.toMap(ProductSkuVO::getId, Function.identity()));
        var childColors = rows(source.getColors()).stream().collect(Collectors.toMap(ProductItemColorVO::getId, ProductItemColorVO::getCode));
        var childSizes = rows(source.getSizes()).stream().collect(Collectors.toMap(ProductItemSizeVO::getId, ProductItemSizeVO::getCode));
        var colors = rows(owner.getColors()).stream().collect(Collectors.toMap(ProductItemColorVO::getId, ProductItemColorVO::getCode));
        var sizes = rows(owner.getSizes()).stream().collect(Collectors.toMap(ProductItemSizeVO::getId, ProductItemSizeVO::getCode));
        // 生产用料没有品牌维度，同一套装色码的多品牌必须得到相同适用结论。
        var pairs = new LinkedHashMap<List<String>, Boolean>();
        for (var sku : rows(owner.getSkus())) {
            if (!Boolean.FALSE.equals(sku.getDisabledFlag())) continue;
            // 禁止缺少子规格时错误生成无限定的用料。
            var child = children.get(mapping.get(sku.getId()));
            check(child != null && childColors.containsKey(child.getItemColorId()) && childSizes.containsKey(child.getItemSizeId())
                    && colors.containsKey(sku.getItemColorId()) && sizes.containsKey(sku.getItemSizeId()), "请先补齐套装与子款规格对照");
            // 同时满足两个限定，空白维度不设限制。
            boolean applies = (StringUtils.isBlank(entry.getStyleColor()) || entry.getStyleColor().equals(childColors.get(child.getItemColorId())))
                    && (StringUtils.isBlank(entry.getStyleSize()) || entry.getStyleSize().equals(childSizes.get(child.getItemSizeId())));
            var key = List.of(colors.get(sku.getItemColorId()), sizes.get(sku.getItemSizeId()));
            check(pairs.putIfAbsent(key, applies) == null || pairs.get(key) == applies, "同色同码的不同品牌对应不同子款用料，请逐行核对");
        }
        // 每个适用的套装色码只生成一次单耗。
        var result = new ArrayList<ProductionBomVO>();
        pairs.forEach((key, applies) -> {
            if (applies) {
                // 复制预填值并以整套色码替换子款限定。
                var row = BeanUtil.copy(prepared, ProductionBomVO.class);
                row.setStyleColor(key.get(0));
                row.setStyleSize(key.get(1));
                result.add(row);
            }
        });
        check(!result.isEmpty(), "子款用料没有对应的启用套装色码，请先核对套装对照");
        return result;
    }
}
