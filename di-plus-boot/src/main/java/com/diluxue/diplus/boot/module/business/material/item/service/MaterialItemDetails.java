package com.diluxue.diplus.boot.module.business.material.item.service;

import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemSeasonDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemSeasonEntity;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemUnitDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemUnitEntity;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemSpecDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemSpecEntity;
import com.diluxue.diplus.base.module.support.dict.dao.DictDataDao;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemElementDao;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemAttributeDao;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemRiskDao;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemFileNoteDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemElementEntity;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemAttributeEntity;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemRiskEntity;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemFileNoteEntity;
import com.diluxue.diplus.boot.module.business.material.item.domain.bo.MaterialItemParts;
import com.diluxue.diplus.boot.module.business.material.item.domain.dto.MaterialItemUpdateDTO;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialDetailEntity;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.material.item.domain.vo.MaterialItemVO;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemLocationDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemLocationEntity;
import com.diluxue.diplus.boot.module.business.basic.location.dao.BasicLocationDao;
import com.diluxue.diplus.boot.module.business.basic.location.domain.entity.BasicLocationEntity;
import jakarta.annotation.Resource;
import com.diluxue.diplus.base.handler.SnowflakeIdGenerator;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

/** 明细没有独立入口。调用者先取得授权主档，写操作持有主档行锁并共用主档版本。 */
@Component
@RequiredArgsConstructor
public class MaterialItemDetails {
    @org.springframework.beans.factory.annotation.Autowired
    private com.diluxue.diplus.boot.module.system.design.PageDesignService pageFields;
    private final MaterialItemSpecDao specDao;
    private final MaterialItemUnitDao unitDao;
    private final MaterialItemSeasonDao seasonDao;
    private final MaterialItemElementDao elementDao;
    private final MaterialItemAttributeDao attributeDao;
    private final MaterialItemRiskDao riskDao;
    private final MaterialItemFileNoteDao fileNoteDao;
    private final DictDataDao dictionaries;
    private final MaterialItemDao items;
    private final FieldAccess fields;
    @Resource
    private MaterialItemLocationDao bindings;
    @Resource
    private BasicLocationDao locations;
    @Resource
    private DataScopeResolver resolver;
    @Resource
    private SnowflakeIdGenerator colorIds;

    /**
     * 步骤一 -> 锁仓、库位和原行 -> 步骤二 -> 合并可写列并校验全部组合 -> 步骤三 -> 按行写差异。
     * @param item 已取得主档锁的最终物料
     * @param submitted 未提交时仅校验，空列表仅清除可维护行
     * @return 是否实际改变了货位
     */
    public boolean saveLocations(MaterialItemEntity item, List<MaterialItemParts.Location> submitted) {
        var archive = MaterialArchive.of(item.getAccessoryFlag());
        String resource = archive.resource;
        if (submitted != null && (!canListLocations(fields, archive) || !fields.canEdit(resource, "locations"))) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION);
        }
        // 根和物料已锁，先确定待锁的来源集合，再按固定顺序取得当前读。
        var ids = new java.util.TreeSet<Long>();
        for (var row : bindings.selectList(Wrappers.lambdaQuery(MaterialItemLocationEntity.class)
                .eq(MaterialItemLocationEntity::getItemId, item.getId()))) ids.add(row.getLocationId());
        if (submitted != null) {
            for (var line : submitted) {
                if (line == null) throw invalid("货位行不能为空");
                if (line.getLocationId() != null) ids.add(line.getLocationId());
            }
        }
        var enabled = ids.isEmpty() ? List.<Long>of() : items.lockEnabledWarehouses(List.copyOf(ids));
        var sources = ids.isEmpty() ? List.<BasicLocationEntity>of() : locations.lockByIds(List.copyOf(ids));
        var scope = resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY);
        var visible = sources.stream().filter(source -> scope.kind() == ResolvedDataScope.Kind.ALL
                || scope.warehouseIds().contains(source.getWarehouseId()))
                .collect(Collectors.toMap(BasicLocationEntity::getId, source -> source));

        var previous = new LinkedHashMap<Long, MaterialItemLocationEntity>();
        for (var row : lockedLocations(item.getId())) previous.put(row.getId(), row);
        var kept = new HashSet<Long>();
        var rows = new ArrayList<MaterialItemLocationEntity>();
        boolean spec = fields.canEdit(resource, "locationSpecName") && fields.canView(resource, "specifications");
        boolean color = fields.canEdit(resource, "locationColorCode") && fields.canView(resource, "colors");
        boolean location = fields.canEdit(resource, "locationId");
        if (submitted != null) {
            for (var line : submitted) {
                var old = previous.get(line.getId());
                if (line.getId() != null && (old == null || !kept.add(line.getId()) || !visible.containsKey(old.getLocationId()))) {
                    throw invalid("货位已变化或不可维护，请刷新后重试");
                }
                var row = new MaterialItemLocationEntity();
                row.setItemId(item.getId());
                row.setId(line.getId());
                if (old != null) row.setVersion(old.getVersion());
                row.setSpecName(spec && line.getSpecName() != null ? line.getSpecName().strip() : old == null ? "" : old.getSpecName());
                row.setColorCode(color && line.getColorCode() != null ? line.getColorCode() : old == null ? "" : old.getColorCode());
                if (old == null || (location && line.getLocationId() != null && !line.getLocationId().equals(old.getLocationId()))) {
                    var source = visible.get(line.getLocationId());
                    if (!location || source == null || !source.getEnabled() || !enabled.contains(source.getWarehouseId())) {
                        throw invalid("请选择可用的库位");
                    }
                    row.setLocationId(source.getId());
                } else {
                    row.setLocationId(old.getLocationId());
                }
                rows.add(row);
            }
        }
        var removed = new ArrayList<MaterialItemLocationEntity>();
        for (var old : previous.values()) {
            if (kept.contains(old.getId())) continue;
            // 不能通过省略整行删除无权编辑的已有值。
            if (submitted != null && location && visible.containsKey(old.getLocationId())
                    && (spec || old.getSpecName().isEmpty()) && (color || old.getColorCode().isEmpty())) {
                removed.add(old);
            } else {
                rows.add(old);
            }
        }
        var combinations = new HashSet<List<String>>();
        for (var row : rows) {
            if (!(item.getSpecifications() == null ? row.getSpecName().isEmpty() : item.getSpecifications().contains(row.getSpecName()))
                    || !(item.getColors() == null ? row.getColorCode().isEmpty() : !row.getColorCode().isBlank()
                    && item.getColors().stream().filter(c -> row.getColorCode().equals(c.getCode())).count() == 1)
                    || !combinations.add(List.of(row.getSpecName(), row.getColorCode()))) {
                throw invalid("货位组合重复、规格不符或色号不能唯一确定颜色，请核对后保存");
            }
        }
        return writeLocations(previous, rows, removed);
    }

    /** 主档删除时解除全部自有引用，包括当前用户不可维护的行。 */
    public void clearLocations(Long itemId) {
        for (var row : lockedLocations(itemId)) updateLocation(row, true);
    }

    /** 根锁、物料主档锁之后，按主键顺序锁定关系。 */
    private List<MaterialItemLocationEntity> lockedLocations(Long itemId) {
        return bindings.selectList(Wrappers.lambdaQuery(MaterialItemLocationEntity.class)
                .eq(MaterialItemLocationEntity::getItemId, itemId).orderByAsc(MaterialItemLocationEntity::getId).last("FOR UPDATE"));
    }

    /** 先释放改动的组合，再恢复到原主键，允许同次保存互换组合。 */
    private boolean writeLocations(Map<Long, MaterialItemLocationEntity> previous, List<MaterialItemLocationEntity> rows,
                                   List<MaterialItemLocationEntity> removed) {
        var released = new ArrayList<MaterialItemLocationEntity>();
        var added = new ArrayList<MaterialItemLocationEntity>();
        boolean changed = !removed.isEmpty();
        for (var row : removed) updateLocation(row, true);
        for (var row : rows) {
            var old = previous.get(row.getId());
            if (old == null) {
                added.add(row);
            } else if (!old.getSpecName().equals(row.getSpecName()) || !old.getColorCode().equals(row.getColorCode())) {
                updateLocation(old, true);
                released.add(row);
            } else if (!old.getLocationId().equals(row.getLocationId())) {
                updateLocation(row, false);
                changed = true;
            }
        }
        for (var row : released) requireChanged(items.restoreCombination(row));
        for (var row : added) requireChanged(bindings.insert(row));
        return changed || !released.isEmpty() || !added.isEmpty();
    }

    /** 逻辑删除和仅改选库位均按主键、物料、未删除状态和原版本写入。 */
    private void updateLocation(MaterialItemLocationEntity row, boolean remove) {
        var patch = new MaterialItemLocationEntity();
        patch.setVersion(row.getVersion());
        var update = Wrappers.lambdaUpdate(MaterialItemLocationEntity.class)
                .eq(MaterialItemLocationEntity::getItemId, row.getItemId()).eq(MaterialItemLocationEntity::getId, row.getId());
        if (remove) update.set(MaterialItemLocationEntity::getDeleted, true);
        else update.set(MaterialItemLocationEntity::getLocationId, row.getLocationId());
        requireChanged(bindings.update(patch, update));
    }

    /** 未命中锁定版本时整个物料事务回滚。 */
    private static void requireChanged(int count) {
        if (count != 1) throw new BusinessException(UserErrorCode.AUTHORIZATION_CONFLICT, "物料明细已变化，请刷新后重试");
    }

    /**
     * 筛选、明细、汇总和导出共享的库位访问条件。
     * 步骤一 -> 复核当前资源的明细组和库位列 -> 步骤二 -> 确认来源查询权及库位名称可读。
     * @param access 当前字段目录
     * @param archive 实际物料入口
     * @return 是否可读取授权范围内的库位名称
     */
    public static boolean canListLocations(FieldAccess access, MaterialArchive archive) {
        // 不用物料查询权替代仓库和库位查询权。
        return access.canView(archive.resource, "locations") && access.canView(archive.resource, "locationId")
                && access.canView("basicLocation", "name")
                && StpAdminUtil.hasPermission("basic:warehouse:query")
                && StpAdminUtil.hasPermission("basic:location:query");
    }

    /** 按档案加载明细，图片和附件按服务端指定的分组分别读取。 */
    public MaterialItemUpdateDTO read(MaterialItemEntity item) {
        var result = new MaterialItemUpdateDTO();
        result.setSpecs(BeanUtil.copyList(specDao.selectList(
                Wrappers.lambdaQuery(MaterialItemSpecEntity.class)
                        .eq(MaterialItemSpecEntity::getItemId, item.getId())
                        .orderByAsc(MaterialItemSpecEntity::getSortOrder)), MaterialItemParts.Spec.class));
        result.setUnits(BeanUtil.copyList(unitDao.selectList(
                Wrappers.lambdaQuery(MaterialItemUnitEntity.class)
                        .eq(MaterialItemUnitEntity::getItemId, item.getId())
                        .orderByAsc(MaterialItemUnitEntity::getSortOrder)), MaterialItemParts.Unit.class));
        result.setSeasons(BeanUtil.copyList(seasonDao.selectList(
                Wrappers.lambdaQuery(MaterialItemSeasonEntity.class)
                        .eq(MaterialItemSeasonEntity::getItemId, item.getId())
                        .orderByAsc(MaterialItemSeasonEntity::getSortOrder)), MaterialItemParts.Season.class));
        result.setElements(BeanUtil.copyList(elementDao.selectList(
                Wrappers.lambdaQuery(MaterialItemElementEntity.class)
                        .eq(MaterialItemElementEntity::getItemId, item.getId())
                        .orderByAsc(MaterialItemElementEntity::getSortOrder)), MaterialItemParts.Element.class));
        result.setAttributes(BeanUtil.copyList(attributeDao.selectList(
                Wrappers.lambdaQuery(MaterialItemAttributeEntity.class)
                        .eq(MaterialItemAttributeEntity::getItemId, item.getId())
                        .orderByAsc(MaterialItemAttributeEntity::getSortOrder)), MaterialItemParts.Attribute.class));
        result.setRisks(BeanUtil.copyList(riskDao.selectList(
                Wrappers.lambdaQuery(MaterialItemRiskEntity.class)
                        .eq(MaterialItemRiskEntity::getItemId, item.getId())
                        .orderByAsc(MaterialItemRiskEntity::getSortOrder)), MaterialItemParts.Risk.class));
        result.setImageNotes(BeanUtil.copyList(fileNoteDao.selectList(
                Wrappers.lambdaQuery(MaterialItemFileNoteEntity.class)
                        .eq(MaterialItemFileNoteEntity::getItemId, item.getId())
                        .eq(MaterialItemFileNoteEntity::getImageFlag, true)
                        .orderByAsc(MaterialItemFileNoteEntity::getSortOrder)), MaterialItemParts.FileNote.class));
        result.setAttachmentNotes(BeanUtil.copyList(fileNoteDao.selectList(
                Wrappers.lambdaQuery(MaterialItemFileNoteEntity.class)
                        .eq(MaterialItemFileNoteEntity::getItemId, item.getId())
                        .eq(MaterialItemFileNoteEntity::getImageFlag, false)
                        .orderByAsc(MaterialItemFileNoteEntity::getSortOrder)), MaterialItemParts.FileNote.class));
        return result;
    }

    /** 详情才附加明细，分页和选择不展开子表。 */
    public void fill(MaterialItemEntity item, MaterialItemVO vo) {
        var data = read(item);
        vo.setSpecs(BeanUtil.copyList(data.getSpecs(), MaterialItemParts.SpecView.class));
        vo.setUnits(BeanUtil.copyList(data.getUnits(), MaterialItemParts.UnitView.class));
        vo.setSeasons(data.getSeasons());
        vo.setElements(data.getElements());
        vo.setAttributes(data.getAttributes());
        vo.setRisks(data.getRisks());
        vo.setImageNotes(data.getImageNotes());
        vo.setAttachmentNotes(data.getAttachmentNotes());

    }

    /** 将提交的值规范化并按层验证成分。旧系统只有成分文本时保留原值。 */
    public void prepare(MaterialItemUpdateDTO data, MaterialItemEntity item, MaterialItemUpdateDTO old) {
        variants(data, item, old);
        Map<String, BigDecimal> totals = new LinkedHashMap<>();
        var names = new HashSet<String>();
        data.setElements(rows(data.getElements()));
        for (var entry : data.getElements()) {
            entry.setLevelName(text(entry.getLevelName(), 60, "层次", true));
            entry.setName(text(entry.getName(), 80, "成分名称", true));
            entry.setNameEn(text(entry.getNameEn(), 140, "英文名称", false));
            entry.setRemark(text(entry.getRemark(), 300, "成分备注", false));
            BigDecimal ratio = entry.getRatio();
            if (ratio == null || ratio.signum() <= 0 || ratio.compareTo(BigDecimal.valueOf(100)) > 0
                    || ratio.stripTrailingZeros().scale() > 2) {
                throw invalid("成分占比须大于 0 且不超过 100，最多两位小数");
            }
            entry.setRatio(ratio.setScale(2));
            totals.merge(entry.getLevelName(), ratio, BigDecimal::add);
        }
        totals.forEach((level, sum) -> {
            if (sum.compareTo(BigDecimal.valueOf(100)) != 0) throw invalid("每层成分占比合计须为 100%");
        });
        if (!data.getElements().isEmpty()) {
            String summary = data.getElements().stream().map(e -> e.getLevelName() + " " + e.getName()
                    + e.getRatio().stripTrailingZeros().toPlainString() + "%").collect(Collectors.joining("、"));
            item.setComposition(text(summary, 200, "成分摘要", false));
        } else if (old != null && !old.getElements().isEmpty() && Objects.equals(old.getComposition(), item.getComposition())) {
            item.setComposition(null);
        }
        data.setAttributes(rows(data.getAttributes()));
        for (var entry : data.getAttributes()) {
            entry.setName(text(entry.getName(), 80, "属性名称", true));
            entry.setValueText(text(entry.getValueText(), 500, "属性值", true));
            if (!names.add(entry.getName())) throw invalid("扩展属性名称重复");
        }
        data.setRisks(rows(data.getRisks()));
        for (var entry : data.getRisks()) {
            entry.setRiskType(text(entry.getRiskType(), 80, "风险类型", true));
            entry.setContent(text(entry.getContent(), 500, "风险内容", true));
            entry.setAdvice(text(entry.getAdvice(), 500, "应对方案", false));
            entry.setRemark(text(entry.getRemark(), 300, "风险备注", false));
        }
        data.setImageNotes(notes(data.getImageNotes(), item.getImageIds(), old == null ? null : old.getImageIds()));
        data.setAttachmentNotes(notes(data.getAttachmentNotes(), item.getAttachmentIds(), old == null ? null : old.getAttachmentIds()));
    }

    /** 兼容仅提交旧规格名称的调用方。摘要只由明细生成，旧调用按名称保留已有编码和备注。 */
    private void variants(MaterialItemUpdateDTO data, MaterialItemEntity item, MaterialItemUpdateDTO old) {
        List<MaterialItemParts.Spec> specs = rows(data.getSpecs());
        if ((old == null && data.getSpecs() == null) || (old != null && Objects.equals(old.getSpecs(), data.getSpecs())
                && !Objects.equals(old.getSpecifications(), item.getSpecifications()))) {
            Map<String, MaterialItemParts.Spec> existing = new LinkedHashMap<>();
            for (var spec : specs) existing.put(spec.getName(), spec);
            specs = rows(item.getSpecifications()).stream().map(name -> {
                var spec = existing.getOrDefault(name, new MaterialItemParts.Spec());
                spec.setName(name);
                return spec;
            }).toList();
        }
        var names = new HashSet<String>();
        var codes = new HashSet<String>();
        var originalIds = new HashSet<Long>();
        int defaultSpecs = 0;
        for (var spec : specs) {
            spec.setName(text(spec.getName(), 100, "规格名称", true));
            spec.setCode(text(spec.getCode(), 80, "规格编码", false));
            spec.setRemark(text(spec.getRemark(), 300, "规格说明", false));
            var prior = old == null ? null : rows(old.getSpecs()).stream().filter(v -> spec.getId() != null
                    ? spec.getId().equals(v.getId()) : spec.getName().equals(v.getName())).findFirst().orElse(null);
            if (old != null && spec.getId() != null && prior == null) throw invalid("规格已变化，请刷新后重试");
            if (prior != null && prior.getId() != null && !originalIds.add(prior.getId())) throw invalid("同一规格不能重复提交");
            spec.setId(prior == null ? null : prior.getId());
            if (!spec.getSubmitted().contains("defaultSpec") || !fields.canEdit("materialItem", "defaultSpec")) {
                spec.setDefaultSpec(prior == null ? null : prior.getDefaultSpec());
            }
            if (spec.getSubmitted().contains("specPrice") && fields.canEdit("materialItem", "specPrice")) {
                spec.setSpecPrice(measure(spec.getSpecPrice(), 7, 4, "规格单价"));
            } else {
                spec.setSpecPrice(prior == null ? null : prior.getSpecPrice());
            }
            if (spec.getSubmitted().contains("specWeight") && fields.canEdit("materialItem", "specWeight")) {
                spec.setSpecWeight(measure(spec.getSpecWeight(), 6, 4, "规格克重"));
            } else {
                spec.setSpecWeight(prior == null ? null : prior.getSpecWeight());
            }
            if (spec.getSubmitted().contains("specLength") && fields.canEdit("materialItem", "specLength")) {
                spec.setSpecLength(text(spec.getSpecLength(), 50, "长", false));
            } else {
                spec.setSpecLength(prior == null ? null : prior.getSpecLength());
            }
            if (spec.getSubmitted().contains("specWidth") && fields.canEdit("materialItem", "specWidth")) {
                spec.setSpecWidth(text(spec.getSpecWidth(), 50, "宽", false));
            } else {
                spec.setSpecWidth(prior == null ? null : prior.getSpecWidth());
            }
            if (spec.getSubmitted().contains("specHeight") && fields.canEdit("materialItem", "specHeight")) {
                spec.setSpecHeight(text(spec.getSpecHeight(), 50, "高", false));
            } else {
                spec.setSpecHeight(prior == null ? null : prior.getSpecHeight());
            }
            if (spec.getSubmitted().contains("specDiameter") && fields.canEdit("materialItem", "specDiameter")) {
                spec.setSpecDiameter(text(spec.getSpecDiameter(), 50, "直径", false));
            } else {
                spec.setSpecDiameter(prior == null ? null : prior.getSpecDiameter());
            }
            if (spec.getSubmitted().contains("specThickness") && fields.canEdit("materialItem", "specThickness")) {
                spec.setSpecThickness(text(spec.getSpecThickness(), 50, "厚度", false));
            } else {
                spec.setSpecThickness(prior == null ? null : prior.getSpecThickness());
            }
            if (spec.getSubmitted().contains("innerDiameter") && fields.canEdit("materialItem", "innerDiameter")) {
                spec.setInnerDiameter(text(spec.getInnerDiameter(), 50, "内径", false));
            } else {
                spec.setInnerDiameter(prior == null ? null : prior.getInnerDiameter());
            }
            if (spec.getSubmitted().contains("holeDiameter") && fields.canEdit("materialItem", "holeDiameter")) {
                spec.setHoleDiameter(text(spec.getHoleDiameter(), 50, "孔径", false));
            } else {
                spec.setHoleDiameter(prior == null ? null : prior.getHoleDiameter());
            }
            if (spec.getSubmitted().contains("webbingHole") && fields.canEdit("materialItem", "webbingHole")) {
                spec.setWebbingHole(text(spec.getWebbingHole(), 50, "织带孔", false));
            } else {
                spec.setWebbingHole(prior == null ? null : prior.getWebbingHole());
            }
            if (spec.getSubmitted().contains("specNameJa") && fields.canEdit("materialItem", "specNameJa")) {
                spec.setSpecNameJa(text(spec.getSpecNameJa(), 500, "规格日文名", false));
            } else {
                spec.setSpecNameJa(prior == null ? null : prior.getSpecNameJa());
            }
            if (Boolean.TRUE.equals(spec.getDefaultSpec()) && ++defaultSpecs > 1) throw invalid("只能设置一个默认规格");
            if (!names.add(spec.getName()) || (spec.getCode() != null && !codes.add(spec.getCode()))) {
                throw invalid("同档规格名称和非空规格编码不能重复");
            }
        }
        data.setSpecs(specs);
        item.setSpecifications(specs.isEmpty() ? null : specs.stream().map(MaterialItemParts.Spec::getName).toList());
        prepareColors(item, old);
        var seen = new HashSet<Long>();
        int defaultUnits = 0;
        data.setUnits(rows(data.getUnits()));
        for (var unit : data.getUnits()) {
            if (unit.getUnitId() == null || !seen.add(unit.getUnitId()) || unit.getUnitId().equals(item.getPurchaseUnitId())
                    || unit.getUnitId().equals(item.getProcessUnitId())
                    || dictionaries.lockActiveLabel("product_unit", unit.getUnitId()) == null) {
                throw invalid("辅助单位须启用且不能与采购、工艺或其他辅助单位重复");
            }
            unit.setPurchaseQty(positive(unit.getPurchaseQty()));
            unit.setUnitQty(positive(unit.getUnitQty()));
            unit.setRemark(text(unit.getRemark(), 300, "单位说明", false));
            var prior = old == null ? null : rows(old.getUnits()).stream()
                    .filter(v -> unit.getUnitId().equals(v.getUnitId())).findFirst().orElse(null);
            if (!unit.getSubmitted().contains("defaultUnit") || !fields.canEdit("materialItem", "defaultUnit")) {
                unit.setDefaultUnit(prior == null ? null : prior.getDefaultUnit());
            }
            if (unit.getSubmitted().contains("clothWeight") && fields.canEdit("materialItem", "clothWeight")) {
                unit.setClothWeight(measure(unit.getClothWeight(), 6, 6, "整布重量"));
            } else {
                unit.setClothWeight(prior == null ? null : prior.getClothWeight());
            }
            if (unit.getSubmitted().contains("spaceDiff") && fields.canEdit("materialItem", "spaceDiff")) {
                unit.setSpaceDiff(measure(unit.getSpaceDiff(), 6, 6, "空差"));
            } else {
                unit.setSpaceDiff(prior == null ? null : prior.getSpaceDiff());
            }
            if (unit.getSubmitted().contains("paperPot") && fields.canEdit("materialItem", "paperPot")) {
                unit.setPaperPot(measure(unit.getPaperPot(), 6, 6, "纸筒"));
            } else {
                unit.setPaperPot(prior == null ? null : prior.getPaperPot());
            }
            if (Boolean.TRUE.equals(unit.getDefaultUnit()) && ++defaultUnits > 1) throw invalid("只能设置一个默认辅助单位");
        }
        var periods = new HashSet<String>();
        data.setSeasons(rows(data.getSeasons()));
        for (var period : data.getSeasons()) {
            if (period.getYearId() == null || period.getSeasonId() == null
                    || dictionaries.lockActiveLabel("material_year", period.getYearId()) == null
                    || dictionaries.lockActiveLabel("product_season", period.getSeasonId()) == null
                    || !periods.add(period.getYearId() + "/" + period.getSeasonId())) {
                throw invalid("请选择有效且不重复的年份季节组合");
            }
        }
    }

    private BigDecimal positive(BigDecimal number) {
        if (number == null || number.signum() <= 0 || number.stripTrailingZeros().scale() > 8
                || number.precision() - number.scale() > 12) throw invalid("单位基数须为正数，最多 12 位整数及 8 位小数");
        return number.setScale(8);
    }

    /** 说明只可指向本档已校验文件，移除文件时连带清理，顺序跟随主档。 */
    private List<MaterialItemParts.FileNote> notes(List<MaterialItemParts.FileNote> input, List<String> current, List<String> previous) {
        var files = rows(current);
        Map<String, MaterialItemParts.FileNote> indexed = new LinkedHashMap<>();
        for (var entry : rows(input)) {
            String id = String.valueOf(entry.getFileId());
            if (!files.contains(id)) {
                if (previous != null && previous.contains(id)) continue;
                throw invalid("图档说明必须关联当前档案中的文件");
            }
            if (indexed.put(id, entry) != null) throw invalid("同一个文件不能重复填写说明");
            entry.setName(text(entry.getName(), 160, "显示名称", false));
            entry.setRemark(text(entry.getRemark(), 500, "说明", false));
            entry.setNote(text(entry.getNote(), 300, "标注", false));
            entry.setPortrait(Boolean.TRUE.equals(entry.getPortrait()));
        }
        return files.stream().map(indexed::get).filter(Objects::nonNull).toList();
    }

    /** 校验行归属和完整色号、名称组合；仅本地重排时重编序号。 */
    void prepareColors(MaterialItemEntity item, MaterialItemUpdateDTO old) {
        var colors = rows(item.getColors());
        if (colors.isEmpty()) {
            item.setColors(null);
            return;
        }
        var owned = new LinkedHashMap<String, Integer>();
        if (old != null && old.getColors() != null) {
            for (var prior : old.getColors()) owned.put(prior.getId(), prior.getSortOrder());
        }
        var seen = new HashSet<String>();
        var pairs = new HashSet<List<String>>();
        long previous = Long.MIN_VALUE;
        boolean reorder = false;
        for (var color : colors) {
            String code = Objects.toString(color.getCode(), "");
            String name = Objects.toString(color.getName(), "");
            if (code.isBlank() && name.isBlank() || code.length() > 100 || name.length() > 100) {
                throw invalid("色号和颜色名称至少填一项，每项最多 100 个字符");
            }
            if (!pairs.add(List.of(code, name))) throw invalid("同一物料不能重复填写相同色号和颜色名称");
            color.setCode(code);
            color.setName(name);
            boolean added = color.getId() == null;
            if (added) color.setId(colorIds.nextLongId().toString());
            if (!seen.add(color.getId()) || !added && !color.isFromSource() && !owned.containsKey(color.getId())) {
                throw invalid("颜色行重复或不属于当前物料，请刷新后核对");
            }
            if (!color.isFromSource()) {
                Integer order = owned.get(color.getId());
                if (added && previous < Integer.MAX_VALUE) order = (int) Math.max(0, previous + 1);
                if (order == null || order < previous) reorder = true;
                color.setSortOrder(order);
            }
            if (color.getSortOrder() != null) previous = color.getSortOrder();
        }
        if (reorder) {
            for (int i = 0; i < colors.size(); i++) colors.get(i).setSortOrder(i);
        }
    }

    /** 校验行数与空行。 */
    private static <T> List<T> rows(List<T> values) {
        if (values == null) return List.of();
        if (values.size() > 100 || values.stream().anyMatch(Objects::isNull)) throw invalid("明细不能有空行，每组最多 100 行");
        return values;
    }

    /** 不截断有效小数，拒绝负值与超出存储范围的输入。 */
    private static BigDecimal measure(BigDecimal value, int integer, int scale, String label) {
        if (value == null) return null;
        var number = value.stripTrailingZeros();
        if (number.signum() < 0 || number.scale() > scale || number.precision() - number.scale() > integer) {
            throw invalid(label + "须为非负数，整数最多" + integer + "位，小数最多" + scale + "位");
        }
        return number.setScale(scale);
    }

    /** 统一空白和长度校验。 */
    private static String text(String input, int max, String label, boolean required) {
        String value = StringUtils.stripToNull(input);
        if (value == null && required) throw invalid("请填写" + label);
        if (value != null && value.length() > max) throw invalid(label + "最多 " + max + " 字");
        return value;
    }

    private static BusinessException invalid(String reason) {
        return new BusinessException(UserErrorCode.PARAM_ERROR, reason);
    }

    /** 独占明细以整个分组为保存单位。仅替换有变化的分组，失败随主档回滚。 */
    public boolean save(MaterialItemEntity item, MaterialItemUpdateDTO old, MaterialItemUpdateDTO next) {
        boolean changed = false;
        changed |= saveSpecs(item, old == null, old == null ? List.of() : old.getSpecs(),
                next == null ? List.of() : next.getSpecs());
        changed |= replaceRows(item, "units", old == null, unitDao, MaterialItemUnitEntity.class,
                old == null ? List.of() : old.getUnits(), next == null ? List.of() : next.getUnits());
        changed |= replaceRows(item, "seasons", old == null, seasonDao, MaterialItemSeasonEntity.class,
                old == null ? List.of() : old.getSeasons(), next == null ? List.of() : next.getSeasons());
        changed |= replaceRows(item, "elements", old == null, elementDao, MaterialItemElementEntity.class,
                old == null ? List.of() : old.getElements(), next == null ? List.of() : next.getElements());
        changed |= replaceRows(item, "attributes", old == null, attributeDao, MaterialItemAttributeEntity.class,
                old == null ? List.of() : old.getAttributes(), next == null ? List.of() : next.getAttributes());
        changed |= replaceRows(item, "risks", old == null, riskDao, MaterialItemRiskEntity.class,
                old == null ? List.of() : old.getRisks(), next == null ? List.of() : next.getRisks());
        changed |= replace(item, fileNoteDao, MaterialItemFileNoteEntity.class,
                old == null ? List.of() : old.getImageNotes(), next == null ? List.of() : next.getImageNotes(), true);
        changed |= replace(item, fileNoteDao, MaterialItemFileNoteEntity.class,
                old == null ? List.of() : old.getAttachmentNotes(), next == null ? List.of() : next.getAttachmentNotes(), false);
        return changed;
    }

    /**
     * 规格有独立来源对照，不能修改一条就整组重建主键。
     * 执行流程：按原行身份检查归属 -> 新行发号、旧行原位改写 -> 删除取消的行 -> 原行键交给动态列。
     * @param item 已锁定的物料
     * @param create 是否首次建档
     * @param before 原规格
     * @param after 已通过字段权限和业务校验的目标规格
     * @return 规格或其动态列是否变化
     */
    private boolean saveSpecs(MaterialItemEntity item, boolean create, List<MaterialItemParts.Spec> before,
                              List<MaterialItemParts.Spec> after) {
        var remaining = before.stream().collect(Collectors.toMap(MaterialItemParts.Spec::getId, row -> row));
        var previous = after.stream().map(row -> create ? null : row.getId()).toList();
        boolean changed = false;
        for (int i = 0; i < after.size(); i++) {
            var input = after.get(i);
            Long id = previous.get(i);
            var old = id == null ? null : remaining.remove(id);
            if (id != null && old == null) throw invalid("规格重复或不属于本档案");
            // 编辑页面不接收序号，普通编辑按界面顺序重排；同步行保留原始序号。
            if (input.getSortOrder() == null) input.setSortOrder(i);
            if (input.equals(old)) continue;
            changed = true;
            if (id == null) {
                var row = BeanUtil.copy(input, MaterialItemSpecEntity.class);
                row.setId(null);
                row.setItemId(item.getId());
                requireChanged(specDao.insert(row));
                input.setId(row.getId());
            } else {
                // 可选字段允许显式清空，不能由 ORM 跳过 null。
                var patch = Wrappers.lambdaUpdate(MaterialItemSpecEntity.class)
                        .eq(MaterialItemSpecEntity::getId, id).eq(MaterialItemSpecEntity::getItemId, item.getId())
                        .set(MaterialItemSpecEntity::getSortOrder, input.getSortOrder())
                        .set(MaterialItemSpecEntity::getName, input.getName())
                        .set(MaterialItemSpecEntity::getCode, input.getCode())
                        .set(MaterialItemSpecEntity::getRemark, input.getRemark())
                        .set(MaterialItemSpecEntity::getDefaultSpec, input.getDefaultSpec())
                        .set(MaterialItemSpecEntity::getSpecPrice, input.getSpecPrice())
                        .set(MaterialItemSpecEntity::getSpecWeight, input.getSpecWeight())
                        .set(MaterialItemSpecEntity::getSpecLength, input.getSpecLength())
                        .set(MaterialItemSpecEntity::getSpecWidth, input.getSpecWidth())
                        .set(MaterialItemSpecEntity::getSpecHeight, input.getSpecHeight())
                        .set(MaterialItemSpecEntity::getSpecDiameter, input.getSpecDiameter())
                        .set(MaterialItemSpecEntity::getSpecThickness, input.getSpecThickness())
                        .set(MaterialItemSpecEntity::getInnerDiameter, input.getInnerDiameter())
                        .set(MaterialItemSpecEntity::getHoleDiameter, input.getHoleDiameter())
                        .set(MaterialItemSpecEntity::getWebbingHole, input.getWebbingHole())
                        .set(MaterialItemSpecEntity::getSpecNameJa, input.getSpecNameJa())
                        .setIncrBy(MaterialItemSpecEntity::getVersion, 1);
                requireChanged(specDao.update(new MaterialItemSpecEntity(), patch));
            }
        }
        for (Long id : remaining.keySet()) {
            requireChanged(specDao.deleteById(id));
            changed = true;
        }
        boolean extras = pageFields.saveRows(MaterialArchive.of(item.getAccessoryFlag()).resource, item.getId(), "specs",
                after, previous, after.stream().map(MaterialItemParts.Spec::getId).toList(), create);
        return changed || extras;
    }

    /** 原明细按组重建，保留已授权原行与新分配主键的对应关系。 */
    private <E extends MaterialDetailEntity> boolean replaceRows(MaterialItemEntity item,String group, boolean create,
            BaseMapper<E> dao, Class<E> type, List<? extends MaterialItemParts.Identified> before,
            List<? extends MaterialItemParts.Identified> after) {
        var owned = before.stream().map(MaterialItemParts.Identified::getId).collect(Collectors.toSet());
        var previous = after.stream().map(r -> create ? null : r.getId()).toList();
        if (previous.stream().anyMatch(id -> id!=null && !owned.remove(id))) throw invalid("明细重复或不属于本档案");
        boolean changed = replace(item,dao,type,before,after,null);
        boolean extras = pageFields.saveRows(MaterialArchive.of(item.getAccessoryFlag()).resource,item.getId(),group,
                after,previous,after.stream().map(MaterialItemParts.Identified::getId).toList(),create);
        return changed || extras;
    }

    private <E extends MaterialDetailEntity> boolean replace(MaterialItemEntity item, BaseMapper<E> dao,
            Class<E> type, List<?> before, List<?> after, Boolean image) {
        if (before.equals(after)) return false;
        if (!before.isEmpty()) {
            var query = Wrappers.query(type).eq("item_id", item.getId());
            if (image != null) query.eq("image_flag", image);
            if (dao.delete(query) != before.size()) throw invalid("明细已变更，请刷新后重试");
        }
        var batch = new ArrayList<E>();
        for (Object input : after) {
            E row = BeanUtil.copy(input, type);
            row.setId(null);
            row.setItemId(item.getId());
            row.setSortOrder(batch.size());
            if (row instanceof MaterialItemFileNoteEntity note) note.setImageFlag(image);
            batch.add(row);
        }
        if (!batch.isEmpty()) {
            for (var result : dao.insert(batch)) {
                for (int count : result.getUpdateCounts()) {
                    if (count == 0 || count == java.sql.Statement.EXECUTE_FAILED) throw invalid("明细保存失败");
                }
            }
        }
        for (int i=0;i<after.size();i++) {
            if (after.get(i) instanceof MaterialItemParts.Identified input) input.setId(batch.get(i).getId());
        }
        return true;
    }
    /** 分批读取导出明细，避免每条档案逐表发起查询。 */
    public void fillAll(List<MaterialItemVO> rows) {
        var ids = rows.stream().map(MaterialItemVO::getId).toList();
        var specs = specDao.selectList(Wrappers.lambdaQuery(MaterialItemSpecEntity.class)
                .in(MaterialItemSpecEntity::getItemId, ids)
                .orderByAsc(MaterialItemSpecEntity::getSortOrder)).stream()
                .collect(Collectors.groupingBy(MaterialItemSpecEntity::getItemId));
        var units = unitDao.selectList(Wrappers.lambdaQuery(MaterialItemUnitEntity.class)
                .in(MaterialItemUnitEntity::getItemId, ids)
                .orderByAsc(MaterialItemUnitEntity::getSortOrder)).stream()
                .collect(Collectors.groupingBy(MaterialItemUnitEntity::getItemId));
        var seasons = seasonDao.selectList(Wrappers.lambdaQuery(MaterialItemSeasonEntity.class)
                .in(MaterialItemSeasonEntity::getItemId, ids)
                .orderByAsc(MaterialItemSeasonEntity::getSortOrder)).stream()
                .collect(Collectors.groupingBy(MaterialItemSeasonEntity::getItemId));
        var elements = elementDao.selectList(Wrappers.lambdaQuery(MaterialItemElementEntity.class)
                .in(MaterialItemElementEntity::getItemId, ids)
                .orderByAsc(MaterialItemElementEntity::getSortOrder)).stream()
                .collect(Collectors.groupingBy(MaterialItemElementEntity::getItemId));
        var attributes = attributeDao.selectList(Wrappers.lambdaQuery(MaterialItemAttributeEntity.class)
                .in(MaterialItemAttributeEntity::getItemId, ids)
                .orderByAsc(MaterialItemAttributeEntity::getSortOrder)).stream()
                .collect(Collectors.groupingBy(MaterialItemAttributeEntity::getItemId));
        var risks = riskDao.selectList(Wrappers.lambdaQuery(MaterialItemRiskEntity.class)
                .in(MaterialItemRiskEntity::getItemId, ids)
                .orderByAsc(MaterialItemRiskEntity::getSortOrder)).stream()
                .collect(Collectors.groupingBy(MaterialItemRiskEntity::getItemId));
        var imageNotes = fileNoteDao.selectList(Wrappers.lambdaQuery(MaterialItemFileNoteEntity.class)
                .in(MaterialItemFileNoteEntity::getItemId, ids)
                .eq(MaterialItemFileNoteEntity::getImageFlag, true)
                .orderByAsc(MaterialItemFileNoteEntity::getSortOrder)).stream()
                .collect(Collectors.groupingBy(MaterialItemFileNoteEntity::getItemId));
        var attachmentNotes = fileNoteDao.selectList(Wrappers.lambdaQuery(MaterialItemFileNoteEntity.class)
                .in(MaterialItemFileNoteEntity::getItemId, ids)
                .eq(MaterialItemFileNoteEntity::getImageFlag, false)
                .orderByAsc(MaterialItemFileNoteEntity::getSortOrder)).stream()
                .collect(Collectors.groupingBy(MaterialItemFileNoteEntity::getItemId));
        for (var row : rows) {
            row.setSpecs(BeanUtil.copyList(specs.getOrDefault(row.getId(), List.of()), MaterialItemParts.SpecView.class));
            row.setUnits(BeanUtil.copyList(units.getOrDefault(row.getId(), List.of()), MaterialItemParts.UnitView.class));
            row.setSeasons(BeanUtil.copyList(seasons.getOrDefault(row.getId(), List.of()), MaterialItemParts.Season.class));
            row.setElements(BeanUtil.copyList(elements.getOrDefault(row.getId(), List.of()), MaterialItemParts.Element.class));
            row.setAttributes(BeanUtil.copyList(attributes.getOrDefault(row.getId(), List.of()), MaterialItemParts.Attribute.class));
            row.setRisks(BeanUtil.copyList(risks.getOrDefault(row.getId(), List.of()), MaterialItemParts.Risk.class));
            row.setImageNotes(BeanUtil.copyList(imageNotes.getOrDefault(row.getId(), List.of()), MaterialItemParts.FileNote.class));
            row.setAttachmentNotes(BeanUtil.copyList(attachmentNotes.getOrDefault(row.getId(), List.of()), MaterialItemParts.FileNote.class));
        }
    }
}
