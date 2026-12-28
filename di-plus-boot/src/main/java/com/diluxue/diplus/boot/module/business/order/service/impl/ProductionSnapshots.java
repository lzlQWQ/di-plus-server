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
                List.of("itemId", "childItemId", "materialId", "usageName", "specName", "colorNumber", "styleColor", "styleSize", "po", "unitName", "quantity", "lossRate", "price", "remark"));
        sectionMeasurements = new ProductionSection<>(measurements, fields, "measurements", "productionOrderMeasurement", "value",
                ProductionMeasurementEntity.class, ProductionMeasurementUpdateDTO.class,
                List.of("itemId", "position", "method", "sizeCode", "value", "tolerance", "remark"));
        sectionRatioPlans = new ProductionSection<>(ratioPlans, fields, "ratioPlans", "productionOrderRatioPlan", "ratio",
                ProductionRatioPlanEntity.class, ProductionRatioPlanUpdateDTO.class,
                List.of("itemId", "planName", "po", "color", "sizeName", "ratio", "plannedQty", "packCount", "remark"));
        sectionMilestones = new ProductionSection<>(milestones, fields, "milestones", "productionOrderMilestone", "nodeName",
                ProductionMilestoneEntity.class, ProductionMilestoneUpdateDTO.class,
                List.of("nodeName", "plannedDate", "actualDate", "remark"));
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

    /** 仅预填客户选择的款号，物料为当前有效档案，款号用量与尺寸取自其已保存的快照。 */
    TradeOrderVO options(Long itemId) {
        var result = new TradeOrderVO();
        boolean bom = fields.canView("fabricPurchase", "productionBom") && fields.canView("productItem", "materials")
                && fields.canView("productionOrderBom", "itemId") && fields.canView("productionOrderBom", "materialId");
        boolean sizes = fields.canView("fabricPurchase", "measurements") && fields.canView("productItem", "measurements")
                && fields.canView("productionOrderMeasurement", "itemId");
        check(bom || sizes, "无权带入款号物料或尺寸");
        var itemCode = refs.items(Set.of(itemId), true).get(itemId).getItemCode();
        var source = products.queryDetail(itemId, null);
        if (bom) {
            var ids = new HashSet<Long>();
            rows(source.getMaterials()).forEach(v -> ids.add(v.getMaterialId()));
            var valid = materialRows(ids, false);
            var entries = new ArrayList<ProductionBomVO>();
            for (var line : rows(source.getMaterials())) {
                var material = valid.get(line.getMaterialId());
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
                entries.add(entry);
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
}
