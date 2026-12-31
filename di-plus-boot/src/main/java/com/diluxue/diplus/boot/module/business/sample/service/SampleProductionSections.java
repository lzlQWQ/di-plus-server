package com.diluxue.diplus.boot.module.business.sample.service;

import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.order.domain.dto.TradeOrderAddDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemSizeEntity;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleDetail;
import java.math.BigDecimal;
import java.util.*;
import java.util.function.Predicate;
import static com.diluxue.diplus.boot.module.business.sample.service.SampleService.check;
import static com.diluxue.diplus.boot.module.business.sample.service.SampleService.require;

/**
 * 样单转产的可选技术资料。来源只取两端定义一致的固定列，生产专属列与动态列走新增校验。
 * 执行流程：选择整组 -> 双端字段授权 -> 生成预览 -> 提交时按相同规则重建并逐行核对。
 *
 * @author Codex
 * @since 2026/12/31
 */
final class SampleProductionSections {
    static final String BOM = "productionBom";
    static final String MEASUREMENTS = "measurements";
    static final Set<String> GROUPS = Set.of(BOM, MEASUREMENTS);
    private static final List<String> BOM_COLUMNS = List.of("itemId", "materialId", "quantity", "usageName",
            "specName", "lossRate", "remark");
    private static final List<String> SIZE_COLUMNS = List.of("itemId", "position", "sizeCode", "value", "tolerance", "remark");

    private SampleProductionSections() {}

    /** 只有省略参数才是旧调用，拒绝空项、重复项和未支持的资料组。 */
    static Set<String> selected(String sections) {
        if (sections == null) return Set.of();
        var result = new LinkedHashSet<String>();
        for (var key : sections.split(",", -1)) {
            check(GROUPS.contains(key) && result.add(key), "请重新选择样单用料或分码尺寸，每组只能选择一次");
        }
        return result;
    }

    /** 样单来源授权继承关联档案。生产单须可查看并能新增整组及全部对应列。 */
    static boolean canCarry(String group, FieldAccess fields, Predicate<String> sampleField) {
        if (!GROUPS.contains(group) || !writable(fields, "productionOrder", group)) return false;
        if (BOM.equals(group)) {
            return sampleField.test("materials") && SampleKind.order.sections().get("materials").stream().allMatch(sampleField)
                    && fields.canView("productionOrderBom", "materialCode") && fields.canView("productionOrderBom", "materialName")
                    && BOM_COLUMNS.stream().allMatch(key -> writable(fields, "productionOrderBom", key));
        }
        // 不读取或使用评审、打样时的实测尺寸。
        return List.of("measurements", "measurePart", "measureSize", "standardValue", "tolerance", "lineRemark", "size")
                .stream().allMatch(sampleField) && fields.canView("productItem", "sizes")
                && fields.canView("productItemSize", "disabledFlag") && writable(fields, "productionOrder", "sizeUnit")
                && SIZE_COLUMNS.stream().allMatch(key -> writable(fields, "productionOrderMeasurement", key));
    }

    /** 生产新增使用独立字段资源，不能只凭查看或后续修改权写入。 */
    private static boolean writable(FieldAccess fields, String resource, String key) {
        return fields.canView(resource, key) && fields.canEdit(resource + "Create", key);
    }

    /** 单耗与损耗率保留原值，不转换为生产批量。隐藏一项或无法完整保存时整组省略。 */
    static List<Map<String, String>> materials(Long itemId, List<SampleDetail> rows, Map<Long, String> labels) {
        if (rows.size() > 1000) return List.of();
        var result = new ArrayList<Map<String, String>>();
        for (var source : rows) {
            if (source.materialId == null || !labels.containsKey(source.materialId)
                    || !positive(source.quantity) || !nonnegative(source.lossRate)
                    || !fits(source.usageName, 120) || !fits(source.spec, 160) || !fits(source.lineRemark, 500)) {
                return List.of();
            }
            var target = new LinkedHashMap<String, String>();
            target.put("itemId", itemId.toString());
            target.put("materialId", source.materialId.toString());
            target.put("materialLabel", labels.get(source.materialId));
            target.put("quantity", decimal(source.quantity));
            put(target, "specName", source.spec);
            put(target, "usageName", source.usageName);
            put(target, "lossRate", decimal(source.lossRate));
            put(target, "remark", source.lineRemark);
            result.add(target);
        }
        return result;
    }

    /** 样单按尺码名保存，目标按编码保存。名称或编码不唯一、部位冲突时不猜测对应关系。 */
    static List<Map<String, String>> measurements(Long itemId, List<SampleDetail> rows, List<ProductItemSizeEntity> sizes) {
        if (rows.size() > 1000) return List.of();
        var codes = new HashMap<String, String>();
        var uses = new HashMap<String, Integer>();
        for (var size : sizes) {
            if (!itemId.equals(size.getItemId()) || !Boolean.FALSE.equals(size.getDisabledFlag())) continue;
            var code = text(size.getCode());
            codes.merge(text(size.getName()), code, (first, duplicate) -> "");
            uses.merge(code, 1, Integer::sum);
        }
        var seen = new HashSet<List<String>>();
        var result = new ArrayList<Map<String, String>>();
        for (var source : rows) {
            var code = codes.get(text(source.measureSize));
            var position = text(source.measurePart);
            if (text(source.measureSize).isEmpty() || code == null || code.isEmpty() || uses.get(code) != 1
                    || position.isEmpty() || position.length() > 100 || code.length() > 80 || !fits(source.lineRemark, 500)
                    || !seen.add(List.of(position, code)) || !positive(source.standardValue) || !nonnegative(source.tolerance)) {
                return List.of();
            }
            var target = new LinkedHashMap<String, String>();
            target.put("itemId", itemId.toString());
            target.put("position", position);
            target.put("sizeCode", code);
            target.put("value", decimal(source.standardValue));
            put(target, "tolerance", decimal(source.tolerance));
            put(target, "remark", source.lineRemark);
            result.add(target);
        }
        return result;
    }

    /** 数值必须可按订单明细精度无损保存。 */
    private static boolean positive(BigDecimal value) {
        return value != null && value.signum() > 0 && nonnegative(value);
    }

    /** 允差和损耗率可以留空或为零。 */
    private static boolean nonnegative(BigDecimal value) {
        return value == null || value.signum() >= 0 && value.scale() <= 8 && value.precision() - value.scale() <= 12;
    }

    /** 保留有效精度，避免使用浮点数或科学记数法输出。 */
    private static String decimal(BigDecimal value) {
        return value == null ? null : value.stripTrailingZeros().toPlainString();
    }

    /** 来源空白等同未填；保留内容中的分隔符、换行与空格。 */
    private static String text(String value) {
        return value == null ? "" : value.strip();
    }

    /** 不对超过目标长度的来源做静默截断。 */
    private static boolean fits(String value, int max) {
        return text(value).length() <= max;
    }

    /** 可选列不生成空字符串或空占位。 */
    private static void put(Map<String, String> target, String key, String value) {
        if (!text(value).isEmpty()) target.put(key, text(value));
    }

    /** 分别复核所选整组，组合提交时任一组失效均阻断新增。未选组不附加约束。 */
    static void verify(Set<String> selected, Map<String, List<Map<String, String>>> preview, TradeOrderAddDTO input) {
        require(preview.keySet().containsAll(selected));
        if (selected.contains(BOM)) verifyMaterials(preview.get(BOM), input);
        if (selected.contains(MEASUREMENTS)) verifyMeasurements(preview.get(MEASUREMENTS), input);
    }

    /** 按原顺序核对每行固定列；样单用料面向整款，不允许改绑到部分色码、PO 或子款。 */
    private static void verifyMaterials(List<Map<String, String>> source, TradeOrderAddDTO input) {
        var rows = input.getProductionBom();
        check(!source.isEmpty() && rows != null && rows.size() == source.size(), "请完整带入样单用料");
        for (int index = 0; index < source.size(); index++) {
            var expected = source.get(index);
            var actual = rows.get(index);
            check(actual != null && expected.get("itemId").equals(Objects.toString(actual.getItemId()))
                    && expected.get("materialId").equals(Objects.toString(actual.getMaterialId()))
                    && expected.get("quantity").equals(decimal(actual.getQuantity()))
                    && Objects.equals(expected.get("lossRate"), decimal(actual.getLossRate()))
                    && text(expected.get("usageName")).equals(text(actual.getUsageName()))
                    && text(expected.get("specName")).equals(text(actual.getSpecName()))
                    && text(expected.get("remark")).equals(text(actual.getRemark()))
                    && actual.getChildItemId() == null && text(actual.getPo()).isEmpty()
                    && text(actual.getStyleColor()).isEmpty() && text(actual.getStyleSize()).isEmpty(),
                    "样单用料已变化，请重新核对整组资料和适用范围");
        }
    }

    /** 样单未记录可确认的尺寸单位，转产时必须由制单人明确填写。 */
    private static void verifyMeasurements(List<Map<String, String>> source, TradeOrderAddDTO input) {
        var rows = input.getMeasurements();
        check(!source.isEmpty() && rows != null && rows.size() == source.size(), "请完整带入样单分码尺寸");
        check(!text(input.getSizeUnit()).isEmpty() && fits(input.getSizeUnit(), 50), "请核实并填写尺寸单位，最多 50 个字符");
        for (int index = 0; index < source.size(); index++) {
            var expected = source.get(index);
            var actual = rows.get(index);
            check(actual != null && expected.get("itemId").equals(Objects.toString(actual.getItemId()))
                    && expected.get("position").equals(text(actual.getPosition()))
                    && expected.get("sizeCode").equals(text(actual.getSizeCode()))
                    && expected.get("value").equals(decimal(actual.getValue()))
                    && Objects.equals(expected.get("tolerance"), decimal(actual.getTolerance()))
                    && text(expected.get("remark")).equals(text(actual.getRemark())),
                    "样单尺寸或款号尺码已变化，请重新核对整组资料");
        }
    }
}
