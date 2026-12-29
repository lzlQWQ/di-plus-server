package com.diluxue.diplus.boot.module.business.order.service.impl;

import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.material.item.service.MaterialItemService;
import com.diluxue.diplus.boot.module.business.order.dao.*;
import com.diluxue.diplus.boot.module.business.order.domain.dto.*;
import com.diluxue.diplus.boot.module.business.order.domain.entity.*;
import com.diluxue.diplus.boot.module.business.order.domain.vo.*;
import com.diluxue.diplus.boot.module.business.order.service.OrderReferences;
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
import java.math.BigDecimal;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;
import static com.diluxue.diplus.boot.module.business.order.service.OrderReferences.check;

/** 生产订单专属明细按单头范围读写，款号与物料变化不回写本单。 */
@Component
class ProductionSnapshots {
    private final FieldAccess fields;
    private final OrderReferences refs;
    private final MaterialItemService materials;
    private final ProductItemService products;
    private final DataScopeOperations scopes;
    private final ProductionSection<ProductionBomEntity, ProductionBomUpdateDTO> sectionProductionBom;
    private final ProductionSection<ProductionMeasurementEntity, ProductionMeasurementUpdateDTO> sectionMeasurements;
    private final ProductionSection<ProductionRatioPlanEntity, ProductionRatioPlanUpdateDTO> sectionRatioPlans;
    private final ProductionSection<ProductionMilestoneEntity, ProductionMilestoneUpdateDTO> sectionMilestones;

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
        sectionMilestones = new ProductionSection<>(milestones, fields, "milestones", "productionOrderMilestone", "nodeName",
                ProductionMilestoneEntity.class, ProductionMilestoneUpdateDTO.class,
                List.of("nodeName", "plannedDate", "actualDate", "workMinutes", "remark"));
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

    /** 新增或复制只接收本单可写的业务值。 */
    void create(TradeOrderEntity row, TradeOrderAddDTO input, boolean production) {
        row.setProductionBom(sectionProductionBom.create(input.getProductionBom(), production));
        row.setMeasurements(sectionMeasurements.create(input.getMeasurements(), production));
        row.setRatioPlans(sectionRatioPlans.create(input.getRatioPlans(), production));
        row.setMilestones(sectionMilestones.create(input.getMilestones(), production));
    }

    /** 未提交的组不改已有数据。 */
    void update(TradeOrderEntity row, TradeOrderEntity old, TradeOrderUpdateDTO input, boolean production) {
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
                && !java.util.Objects.equals(old.getSizeUnit(), row.getSizeUnit())) {
            var existing = old.getMeasurements() == null ? sectionMeasurements.load(old.getId()) : old.getMeasurements();
            check(existing.isEmpty() || row.getMeasurements() != null && row.getMeasurements().isEmpty(),
                    "已有分码尺寸，请先移除或完成单位换算后再更改尺寸单位");
        }
        row.setRatioPlans(null);
        if (sectionRatioPlans.editing(input, input.getRatioPlans(), production)) {
            old.setRatioPlans(sectionRatioPlans.load(old.getId()));
            row.setRatioPlans(sectionRatioPlans.merge(input.getRatioPlans(), old.getRatioPlans()));
        }
        row.setMilestones(null);
        if (sectionMilestones.editing(input, input.getMilestones(), production)) {
            old.setMilestones(sectionMilestones.load(old.getId()));
            row.setMilestones(sectionMilestones.merge(input.getMilestones(), old.getMilestones()));
        }
    }

    /** 单头版本占用成功后落表。 */
    void save(TradeOrderEntity row, TradeOrderEntity old) {
        sectionProductionBom.save(row.getId(), row.getProductionBom(), old == null ? null : old.getProductionBom());
        sectionMeasurements.save(row.getId(), row.getMeasurements(), old == null ? null : old.getMeasurements());
        sectionRatioPlans.save(row.getId(), row.getRatioPlans(), old == null ? null : old.getRatioPlans());
        sectionMilestones.save(row.getId(), row.getMilestones(), old == null ? null : old.getMilestones());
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
