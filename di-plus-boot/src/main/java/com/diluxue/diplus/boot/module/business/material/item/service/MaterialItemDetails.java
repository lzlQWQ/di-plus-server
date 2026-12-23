package com.diluxue.diplus.boot.module.business.material.item.service;

import com.diluxue.diplus.base.common.permission.FieldAccess;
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
        if (item.getColors() != null && items.lockColors(item.getColors()).size() != item.getColors().size()) {
            throw invalid("请选择颜色色号字典中的有效色号");
        }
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
        changed |= replace(item, specDao, MaterialItemSpecEntity.class,
                old == null ? List.of() : old.getSpecs(), next == null ? List.of() : next.getSpecs(), null);
        changed |= replace(item, unitDao, MaterialItemUnitEntity.class,
                old == null ? List.of() : old.getUnits(), next == null ? List.of() : next.getUnits(), null);
        changed |= replace(item, seasonDao, MaterialItemSeasonEntity.class,
                old == null ? List.of() : old.getSeasons(), next == null ? List.of() : next.getSeasons(), null);
        changed |= replace(item, elementDao, MaterialItemElementEntity.class,
                old == null ? List.of() : old.getElements(), next == null ? List.of() : next.getElements(), null);
        changed |= replace(item, attributeDao, MaterialItemAttributeEntity.class,
                old == null ? List.of() : old.getAttributes(), next == null ? List.of() : next.getAttributes(), null);
        changed |= replace(item, riskDao, MaterialItemRiskEntity.class,
                old == null ? List.of() : old.getRisks(), next == null ? List.of() : next.getRisks(), null);
        changed |= replace(item, fileNoteDao, MaterialItemFileNoteEntity.class,
                old == null ? List.of() : old.getImageNotes(), next == null ? List.of() : next.getImageNotes(), true);
        changed |= replace(item, fileNoteDao, MaterialItemFileNoteEntity.class,
                old == null ? List.of() : old.getAttachmentNotes(), next == null ? List.of() : next.getAttachmentNotes(), false);
        return changed;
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
