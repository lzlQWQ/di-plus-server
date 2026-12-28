package com.diluxue.diplus.boot.module.business.product.item.service;

import com.diluxue.diplus.boot.module.business.material.item.domain.bo.MaterialItemParts;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.module.support.dict.dao.DictDataDao;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.dto.MaterialBatchDTO;
import com.diluxue.diplus.boot.module.business.material.item.service.MaterialItemService;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemMaterialDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemTechLineDao;
import com.diluxue.diplus.boot.module.business.sample.service.SampleService;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductMaterialDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemMaterialEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductMaterialVO;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.math.BigDecimal;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;

/** 款号与面辅料之间的复制边界。来源版本只用于识别差异，打开款号不查实时面料。 */
@Service
@RequiredArgsConstructor
public class ProductMaterialService {
    @org.springframework.beans.factory.annotation.Autowired
    private com.diluxue.diplus.boot.module.system.design.PageDesignService pageFields;
    @org.springframework.beans.factory.annotation.Autowired
    private ProductItemTechLineDao techLines;
    private final ProductItemMaterialDao links;
    private final ProductItemDao styles;
    private final ObjectProvider<ProductItemService> service;
    private final MaterialItemService materials;
    private final MaterialItemDao sources;
    private final DictDataDao dictionaries;
    private final DataScopeResolver resolver;
    private final FieldAccess fields;
    private final ProductItemPolicyService policy;
    private final SampleService samples;

    private static void require(boolean valid, String message) {
        if (!valid) throw new BusinessException(UserErrorCode.PARAM_ERROR, message);
    }

    private static boolean allowed(String permission) {
        return StpAdminUtil.hasPermission(permission);
    }

    private List<ProductItemMaterialEntity> rows(Long itemId) {
        return links.selectList(Wrappers.lambdaQuery(ProductItemMaterialEntity.class)
                .eq(ProductItemMaterialEntity::getItemId, itemId).orderByAsc(ProductItemMaterialEntity::getSortOrder));
    }

    /** 已验证款号归属，快照只按原始字段授权裁剪。 */
    public List<ProductMaterialVO> read(Long itemId) {
        var values = BeanUtil.copyList(rows(itemId), ProductMaterialVO.class);
        for (var value : values) {
            value.setFromLineId(value.getId());
            var copy = value.getSnapshot();
            var archive = MaterialArchive.of(copy.getAccessory());
            var resource = archive.resource;
            if (!fields.canView("productItem", "colors")) value.setStyleColor(null);
            if (!fields.canView("productItem", "sizes")) value.setStyleSize(null);
            if (!fields.canView(resource, "colors")) value.setColorNumber(null);
            if (!fields.canView(resource, "specifications")) value.setSpecName(null);
            if (!fields.canView(resource, "purchasePrice")) copy.setPurchasePrice(null);
            if (!fields.canView(resource, "name")) copy.setName(null);
            if (!fields.canView(resource, "code")) copy.setCode(null);
            if (!fields.canView(resource, "specifications")) copy.setSpecs(null);
            else if (copy.getSpecs() != null) {
                for (var spec : copy.getSpecs()) {
                    if (!fields.canView(resource, "defaultSpec")) spec.setDefaultSpec(null);
                    if (!fields.canView(resource, "specPrice")) spec.setSpecPrice(null);
                    if (!fields.canView(resource, "specWeight")) spec.setSpecWeight(null);
                    if (!fields.canView(resource, "specLength")) spec.setSpecLength(null);
                    if (!fields.canView(resource, "specWidth")) spec.setSpecWidth(null);
                    if (!fields.canView(resource, "specHeight")) spec.setSpecHeight(null);
                    if (!fields.canView(resource, "specDiameter")) spec.setSpecDiameter(null);
                    if (!fields.canView(resource, "specThickness")) spec.setSpecThickness(null);
                    if (!fields.canView(resource, "innerDiameter")) spec.setInnerDiameter(null);
                    if (!fields.canView(resource, "holeDiameter")) spec.setHoleDiameter(null);
                    if (!fields.canView(resource, "webbingHole")) spec.setWebbingHole(null);
                    if (!fields.canView(resource, "specNameJa")) spec.setSpecNameJa(null);
                }
            }
            if (!fields.canView(resource, "colors")) copy.setColors(null);
            if (!fields.canView(resource, "units")) copy.setUnits(null);
            if (!fields.canView(resource, "seasons")) copy.setSeasons(null);
            if (!fields.canView(resource, "composition")) copy.setComposition(null);
            if (!fields.canView(resource, "purchaseUnitId")) {
                copy.setPurchaseUnit(null);
                copy.setUnits(null);
            }
            if (!fields.canView(resource, "processUnitId")) copy.setProcessUnit(null);
            if (!fields.canView(resource, "gramWeight")) copy.setGramWeight(null);
            if (!fields.canView(resource, "fabricWidth")) copy.setFabricWidth(null);
        }
        return values;
    }

    private ProductMaterialVO.Snapshot snapshot(Long id, Integer version) {
        var archive = MaterialArchive.of(sources.accessory(id));
        var resource = archive.resource;
        if (!allowed(archive.permission + "query") || !fields.canView(resource, "name")) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION);
        }
        Integer locked = sources.lockVersion(id, resolver.resolve(archive.scope));
        require(locked != null && locked.equals(version), "来源面辅料已变更或不可访问，请重新选择");
        var source = materials.querySource(id, archive);
        require(version.equals(source.getVersion()) && !Boolean.TRUE.equals(source.getDisabledFlag()), "请重新选择有效面辅料");
        Map<Long, String> names = new HashMap<>();
        Map<String, String> colors = new HashMap<>();
        for (var option : dictionaries.getAll()) {
            names.put(option.getId(), option.getDataLabel());
            if ("material_color".equals(option.getDictCode())) colors.put(option.getDataValue(), option.getDataLabel());
        }
        var result = new ProductMaterialVO.Snapshot();
        result.setAccessory(archive.accessory());
        result.setName(source.getName());
        result.setCode(source.getCode());
        result.setComposition(source.getComposition());
        result.setGramWeight(decimal(source.getGramWeight()));
        result.setFabricWidth(decimal(source.getFabricWidth()));
        result.setPurchasePrice(decimal(source.getPurchasePrice()));
        result.setPurchaseUnit(names.get(source.getPurchaseUnitId()));
        result.setProcessUnit(names.get(source.getProcessUnitId()));
        result.setSpecs(BeanUtil.copyList(source.getSpecs(), MaterialItemParts.Spec.class));
        result.getSpecs().forEach(spec -> spec.setId(null));
        if (source.getColors() != null) result.setColors(source.getColors().stream()
                .map(v -> v.equals(colors.get(v)) ? v : colors.getOrDefault(v, "") + " (" + v + ")").toList());
        result.setUnits(source.getUnits().stream().map(u -> decimal(u.getPurchaseQty()) + result.getPurchaseUnit()
                + " = " + decimal(u.getUnitQty()) + names.get(u.getUnitId())
                + (u.getRemark() == null ? "" : " · " + u.getRemark())).toList());
        result.setSeasons(source.getSeasons().stream().map(s -> names.get(s.getYearId()) + " " + names.get(s.getSeasonId())).toList());
        return result;
    }

    /** 跨款复制取原行对应版本，目标款下另存。来源物料已改价时不得偷换成新价。 */
    private ProductMaterialVO.Snapshot historical(ProductMaterialDTO input) {
        if (!allowed("product:item:query") || !fields.canView("productItem", "materials")) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION);
        }
        var original = links.selectById(input.getFromLineId());
        require(original != null && styles.canCopyMaterial(original.getItemId(), resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM))
                && original.getMaterialId().equals(input.getMaterialId())
                && original.getSourceVersion().equals(input.getSourceVersion()), "原款用料已变更或不可访问，请重新复制");
        var archive = MaterialArchive.of(original.getSnapshot().getAccessory());
        if (!allowed(archive.permission + "query") || !fields.canView(archive.resource, "name")) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION);
        }
        var source = materials.querySource(input.getMaterialId(), archive);
        require(!Boolean.TRUE.equals(source.getDisabledFlag()), "原款用料已停用，请重新选料");
        return original.getSnapshot();
    }

    private static String decimal(BigDecimal n) {
        return n == null ? null : n.stripTrailingZeros().toPlainString();
    }

    /** 整组保存只替换款号自有列。新增用料收集主键，待本次款色、款码保存后再分码。 */
    public boolean save(Long itemId, List<ProductMaterialDTO> input, List<ProductItemMaterialEntity> defaults) {
        fields.requireEdit("productItem", "materials");
        boolean generate = input.stream().anyMatch(v -> v.getId() == null) && policy.defaultSizes();
        var missing = new HashSet<Long>();
        if (generate) {
            for (var row : input) {
                if (row.getId() == null && row.getQuantity() == null) missing.add(row.getMaterialId());
            }
        }
        Map<Long, BigDecimal> quoted = missing.isEmpty() ? Map.of() : samples.defaultMaterialUsage(itemId, missing);
        Map<Long, ProductItemMaterialEntity> existing = new HashMap<>();
        for (var row : rows(itemId)) existing.put(row.getId(), row);
        boolean changed = false;
        require(input.stream().filter(v -> Boolean.TRUE.equals(v.getPrimaryFlag())).count() <= 1, "每款最多指定一条主面料");
        int order = 0;
        var savedRows = new java.util.ArrayList<ProductItemMaterialEntity>();
        for (var form : input) {
            var old = form.getId() == null ? null : existing.remove(form.getId());
            require(form.getId() == null || old != null, "用料行重复或不属于本款号");
            var row = BeanUtil.copy(form, ProductItemMaterialEntity.class);
            savedRows.add(row);
            row.setPrimaryFlag(Boolean.TRUE.equals(form.getPrimaryFlag()));
            row.setItemId(itemId);
            row.setSortOrder(order++);
            var copy = old != null ? old.getSnapshot()
                    : form.getFromLineId() == null ? snapshot(form.getMaterialId(), form.getSourceVersion()) : historical(form);
            var archive = MaterialArchive.of(copy.getAccessory());
            require(!archive.accessory() || !row.getPrimaryFlag(), "辅料不能指定为主面料");
            if (!fields.canView(archive.resource, "colors")) row.setColorNumber(old == null ? null : old.getColorNumber());
            if (!fields.canView(archive.resource, "specifications")) row.setSpecName(old == null ? null : old.getSpecName());
            if (!fields.canView("productItem", "colors")) row.setStyleColor(old == null ? null : old.getStyleColor());
            if (!fields.canView("productItem", "sizes")) row.setStyleSize(old == null ? null : old.getStyleSize());
            verifySelection(row, copy);
            if (old == null) {
                row.setSnapshot(copy);
                policy.checkLoss(archive.accessory(), row.getLossRate());
                if (generate && row.getQuantity() == null) {
                    var quantity = quoted.get(row.getMaterialId());
                    if (quantity != null) {
                        require(quantity.signum() > 0 && quantity.scale() <= 8 && quantity.precision() - quantity.scale() <= 12,
                                "报价合计单耗超出用料精度，请手工指定");
                        row.setQuantity(quantity);
                    }
                }
                require(links.insert(row) == 1, "用料保存失败");
                if (generate && row.getQuantity() != null) defaults.add(row);
            } else {
                require(old.getMaterialId().equals(form.getMaterialId()) && old.getSourceVersion().equals(form.getSourceVersion()),
                        "来源或快照版本有误，请刷新款号");
                if (Objects.equals(row.getSpecName(), old.getSpecName()) && Objects.equals(row.getColorNumber(), old.getColorNumber())
                        && Objects.equals(row.getStyleColor(), old.getStyleColor()) && Objects.equals(row.getStyleSize(), old.getStyleSize())
                        && Objects.equals(decimal(row.getLossRate()), decimal(old.getLossRate()))
                        && row.getPrimaryFlag().equals(old.getPrimaryFlag())
                        && Objects.equals(row.getUsageName(), old.getUsageName()) && Objects.equals(row.getRemark(), old.getRemark())
                        && Objects.equals(decimal(row.getQuantity()), decimal(old.getQuantity()))
                        && row.getSortOrder().equals(old.getSortOrder())) continue;
                row.setVersion(old.getVersion());
                policy.checkLoss(archive.accessory(), row.getLossRate());
                require(links.updateById(row) == 1, "用料已变化，请刷新");
            }
            changed = true;
        }
        for (var row : existing.values()) {
            require(links.deleteById(row.getId()) == 1, "用料已变化，请刷新");
            changed = true;
        }
        changed |= pageFields.saveRows("productItem",itemId,"materials",input,input.stream().map(r -> r.getId()).toList(),
                savedRows.stream().map(r -> r.getId()).toList(), false);
        // 存在实际差异才拦截，含扩展列的写入由所属主档事务整体回滚。
        if (changed) policy.checkMutable(itemId);
        return changed;
    }

    /** 已选的规格或色号消失时拒绝同步，避免静默改配。 */
    private static void verifySelection(ProductItemMaterialEntity row, ProductMaterialVO.Snapshot copy) {
        require(row.getSpecName() == null || (copy.getSpecs() != null && copy.getSpecs().stream()
                .anyMatch(spec -> row.getSpecName().equals(spec.getName()))), "选用规格已失效，请先在款号调整用料");
        require(row.getColorNumber() == null || (copy.getColors() != null && copy.getColors().contains(row.getColorNumber())),
                "选用色号已失效，请先在款号调整用料");
    }

    /** 当前事务中以保存后的款色和款码核对所有用料，包括未提交的既有行。 */
    public void verifyVariants(Long id) {
        var values = rows(id);
        var variants = techLines.rows(id, "consumption");
        var sized = techLines.sizedRows(id);
        if (values.isEmpty() && variants.isEmpty() && sized.isEmpty()) return;
        var scope = resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM);
        var colors = styles.readColors(id, false, scope).stream().map(v -> v.getCode()).toList();
        var sizes = styles.readSizes(id, false, scope).stream().map(v -> v.getCode()).toList();
        for (var row : values) {
            require(row.getStyleColor() == null || colors.contains(row.getStyleColor()), "用料引用了不存在的款色，请检查款色对应");
            require(row.getStyleSize() == null || sizes.contains(row.getStyleSize()), "用料引用了不存在的款码，请检查款码对应");
        }
        require(sized.stream().allMatch(row -> sizes.contains(row.getStyleSize())), "尺寸、充绒或箱规正在引用款码，请先调整对应资料");
        // 独立保存的配色分码也引用本款用料行。禁止借删除、改码或重建行破坏引用。
        if (!variants.isEmpty()) {
            var active = new HashSet<>(values.stream().map(ProductItemMaterialEntity::getId).toList());
            for (var variant : variants) {
                require(active.contains(variant.getMaterialLineId()), "用料已被配色分码引用，请先调整配色分码");
                ProductItemTechRules.checkVariant(variant, colors, sizes);
            }
        }
    }

    private void checkSync() {
        if (!allowed("product:item:query") || !allowed("product:item:update")
                || !allowed(MaterialArchive.current().permission + "query") || !allowed(MaterialArchive.current().permission + "update")) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION);
        }
        fields.requireEdit("productItem", "materials");
    }

    /** 只展示来源与目标都可访问的旧快照。 */
    public List<ProductItemVO> targets(Long id) {
        checkSync();
        var source = materials.queryDetail(id);
        if (Boolean.TRUE.equals(source.getDisabledFlag())) return List.of();
        var result = new ArrayList<ProductItemVO>();
        for (var style : styles.materialTargets(id, source.getVersion(), resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM))) {
            // 选择目标仅需身份、版本和可见标题，不复制人员和其他详情字段。
            var option = new ProductItemVO();
            option.setId(style.getId());
            option.setVersion(style.getVersion());
            option.setCode(style.getCode());
            option.setName(style.getName());
            result.add(option);
        }
        return result;
    }

    /** 按款号有序加锁，任一目标过期时整个同步批次回滚。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void sync(MaterialBatchDTO.Sync request) {
        checkSync();
        var seen = new TreeMap<Long, Integer>();
        for (var row : request.getRows()) require(seen.put(row.getId(), row.getVersion()) == null, "选择的款号重复");
        var locked = styles.lockItems(seen.keySet(), resolver.resolve(DataScopeTypeEnum.PRODUCT_ITEM));
        require(locked.size() == seen.size(), "款号不存在或无权访问");
        materials.queryDetail(request.getMaterialId());
        var snapshot = snapshot(request.getMaterialId(), request.getSourceVersion());
        seen.forEach((id, version) -> service.getObject().syncMaterial(id, version, request.getMaterialId(),
                request.getSourceVersion(), snapshot));
    }

    /** 调用方已锁定款号与来源，保留部位、用量、备注和排序。 */
    public void refresh(Long itemId, Long materialId, Integer sourceVersion, ProductMaterialVO.Snapshot snapshot) {
        policy.checkMutable(itemId);
        int count = 0;
        var variants = techLines.rows(itemId, "consumption");
        for (var row : rows(itemId)) {
            if (row.getMaterialId().equals(materialId) && row.getSourceVersion() < sourceVersion) {
                verifySelection(row, snapshot);
                for (var variant : variants) {
                    if (row.getId().equals(variant.getMaterialLineId())) ProductItemTechRules.checkSnapshot(variant, snapshot);
                }
                row.setSnapshot(snapshot);
                row.setSourceVersion(sourceVersion);
                require(links.updateById(row) == 1, "用料已变化，请刷新");
                count++;
            }
        }
        require(count > 0, "对应款号已更新或不再引用该面辅料");
    }
}
