package com.diluxue.diplus.boot.module.business.stock.service;

import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductCustomerPriceDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductCustomerPriceDao.Visibility;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductBarcodeVO;
import com.diluxue.diplus.boot.module.business.stock.dao.StockSkuDao;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;
import org.springframework.stereotype.Service;

/**
 * 对外购、外协、自制和其他入库使用同一规格选择和核对规则。
 * @author DiPlus
 * @since 2026/12/28
 */
@Service
@RequiredArgsConstructor
public class StockSkuCatalog {
    /** 关键词在完整同款候选中匹配后才应用入库选项上限。 */
    private static final int OPTION_LIMIT = 100;
    private final StockSkuDao dao;
    private final FieldAccess fields;
    private final DataScopeResolver scopes;
    private final ProductCustomerPriceDao products;

    /** 内部使用，向客户端返回前还须复核单据字段权限。 */
    public record Entry(Long id, Long styleId, String brandName, String subItemCode,
                        String subItemName, String color, String size) {
        /** 隐藏的属性不能进入 Excel 和选择器标签。 */
        public String label() {
            return Stream.of(brandName, subItemCode, subItemName, color, size)
                    .filter(StringUtils::isNotBlank).collect(Collectors.joining(" · "));
        }

        /** 款号和具体款色码均要匹配，禁止从其他款借用 SKU。 */
        boolean matches(Long style, String colorName, String sizeName) {
            return Objects.equals(styleId, style) && (StringUtils.isBlank(colorName) || Objects.equals(color, colorName))
                    && (StringUtils.isBlank(sizeName) || Objects.equals(size, sizeName));
        }
    }

    /** 所有来源接口共用最小可识别字段。 */
    public boolean allowed() {
        return StpAdminUtil.hasPermission("product:item:query") && StpAdminUtil.hasPermission("product:barcode:query")
                && Stream.of("code", "name", "colors", "sizes", "skus").allMatch(f -> fields.canView("productItem", f))
                && Stream.of("itemId", "itemColorId", "itemSizeId").allMatch(f -> fields.canView("productBarcode", f));
    }

    /** 报表单列筛选与回显复核源列，品牌另按档案授权。 */
    public boolean canRead(String field) {
        return allowed() && switch (field) {
            case "skuId" -> true;
            case "brandName" -> fields.canView("productBarcode", "itemBrandId") && fields.canView("productItem", "brands")
                    && StpAdminUtil.hasPermission("product:brand:query") && fields.canView("productBrand", "name");
            case "subItemCode", "subItemName" -> fields.canView("productBarcode", field);
            default -> false;
        };
    }

    /** 根据用途选择只读或实际操作范围；空查询从不扫描档案。 */
    private List<Entry> select(Collection<Long> ids, Long style, boolean active, boolean lock, String barcode,
                               Map<Long, Long> owners) {
        if (ids != null && ids.isEmpty() || !allowed()) return List.of();
        var brand = canRead("brandName") ? scopes.resolve(DataScopeTypeEnum.PRODUCT_BRAND) : null;
        var visibility = new Visibility(brand, canRead("subItemCode"));
        // 候选、扫码与锁定按实际操作范围核验，已保存规格的只读回显保留关联查看范围。
        var scope = active || lock ? scopes.resolve(DataScopeTypeEnum.PRODUCT_ITEM) : scopes.read(DataScopeTypeEnum.PRODUCT_ITEM);
        // 内建款仅允许精确键回显，正向执行还必须匹配从制单复核得到的所属套装。
        boolean embedded = (barcode != null || ids != null && (!lock || !owners.isEmpty())) && canReadSet();
        return dao.list(ids, style, scope, visibility, canRead("subItemName"), active, lock, barcode, embedded, owners);
    }

    /** 套装组成与映射均为来源，授权不完整时只读取原有独立款。 */
    private boolean canReadSet() {
        return Stream.of("setFlag", "parts", "mappings").allMatch(field -> fields.canView("productItem", field));
    }

    /** 已核权报工、存货和流水的精确款号标签，不能作为独立款号候选。 */
    List<ProductItemEntity> embeddedStyles(Collection<Long> ids, boolean active) {
        if (ids.isEmpty() || !allowed() || !canReadSet()) return List.of();
        return dao.embeddedStyles(ids, scopes.resolve(DataScopeTypeEnum.PRODUCT_ITEM), active);
    }

    /** 按原单的实际键查历史规格。停用不抹去显示，未分账不推断。 */
    public Map<Long, Entry> labels(Collection<Long> ids) {
        return select(ids, null, false, false, null, Map.of()).stream().collect(Collectors.toMap(Entry::id, Function.identity()));
    }

    /** 制单样衣按真实批次键挑选在用规格，归属及色码另以原制单逐行比对。 */
    Map<Long, Entry> sampleLabels(Collection<Long> ids) {
        return select(ids, null, true, false, null, Map.of()).stream()
                .collect(Collectors.toMap(Entry::id, Function.identity()));
    }

    /** 批量核对报工来源的可用子款规格，选择时不锁定，保存及审核另行锁定复核。 */
    Map<Long, Entry> activeLabels(Map<Long, Long> owners) {
        return select(owners.keySet(), null, true, false, null, owners).stream()
                .collect(Collectors.toMap(Entry::id, Function.identity()));
    }

    /** 仅供已通过条码、审核状态及相关列权限核验的扫码接口调用。 */
    Long scan(String barcode) {
        var matches = select(null, null, true, false, barcode, Map.of());
        return matches.size() == 1 ? matches.getFirst().id : null;
    }

    /** 入库、复核及退回均按实际操作范围校验。 */
    public Map<Long, Entry> lock(Collection<Long> ids, boolean active) {
        return lock(ids, active, Map.of());
    }

    /** 已核权制单配码 -> 核对子件规格与所属套装 -> 锁定实际使用的规格，手工单不得传入映射。 */
    public Map<Long, Entry> lock(Collection<Long> ids, boolean active, Map<Long, Long> owners) {
        return select(ids, null, active, true, null, owners).stream().collect(Collectors.toMap(Entry::id, Function.identity()));
    }

    /** 整组校验所选规格，既有未拆账批次可继续以原维度流转。 */
    public static void verify(Map<Long, Entry> entries, Long skuId, Long styleId, String color, String size) {
        if (skuId != null) {
            var target = entries.get(skuId);
            StockService.check(target != null && target.matches(styleId, color, size), "货品规格不可用或与款号、颜色和尺码不一致");
        }
    }

    /** 预约转单按同款全部授权规格核对颜色尺码，不能把候选前一百条当作唯一性依据。 */
    public Long appointmentSku(Long style, String color, String size) {
        // 只返回唯一精确匹配键，最终由自制入库保存时加锁校验。
        if (style == null) return null;
        var matches = select(null, style, true, false, null, Map.of()).stream()
                .filter(row -> Objects.equals(StringUtils.defaultString(row.color()), StringUtils.defaultString(color))
                        && Objects.equals(StringUtils.defaultString(row.size()), StringUtils.defaultString(size)))
                .limit(2).toList();
        return matches.size() == 1 ? matches.getFirst().id() : null;
    }

    /**
     * 执行流程：缺少款号或基础权限时返回空集合 -> 在授权款号、品牌范围内查询可选规格
     * -> 只检索可见资料 -> 返回含编码的选项和可用于历史导入的完整规格名。
     * @param style 选中的独立款号
     * @param keyword 款号、可见条码或规格文字
     * @return 库存、外购及外协入库共用的候选，不包含价格和原始档案
     */
    public List<Map<String, Object>> options(Long style, String keyword) {
        // 规格不得脱离所属款号检索，来源权限缺失时不访问任何候选。
        if (style == null || !allowed()) return List.of();
        // 品牌和非空子款号分别限定可参与选择的规格集合。
        var brand = canRead("brandName") ? scopes.resolve(DataScopeTypeEnum.PRODUCT_BRAND) : null;
        var visibility = new Visibility(brand, canRead("subItemCode"));
        // 可选字段按来源逐列授权，不用主条码的查看权推断外部码可见。
        var columns = Stream.of("subItemName", "barcode", "externalBarcode")
                .filter(field -> fields.canView("productBarcode", field)).collect(Collectors.toSet());
        // 完整码值优先，保留前导零和编码中的分隔符。
        var term = StringUtils.stripToNull(keyword);
        // 查询只取同款启用组合，按已授权编码精确命中优先，扫码的审核要求另行校验。
        var rows = products.queryStockOptions(style, scopes.resolve(DataScopeTypeEnum.PRODUCT_ITEM), visibility, columns, term);
        // 有权候选先做模糊筛选，避免首百项以外的目标规格丢失。
        var result = new ArrayList<Map<String, Object>>();
        for (var row : rows) {
            // 原规格名供旧表格完整匹配，不能将只有颜色或局部条码的输入当成唯一键。
            var name = new Entry(row.getId(), style, row.getBrandName(), row.getSubItemCode(),
                    columns.contains("subItemName") ? row.getSubItemName() : null, row.getColorName(), row.getSizeName()).label();
            // 只在选项中展示可见编码，历史单据、台账和报表保持原字段边界。
            var label = optionLabel(row, columns, name);
            // 款号已在上游确定，只接受完整款号，单字母尺码不能因碰巧命中款号而返回全部规格。
            if (term != null && !Strings.CI.equals(row.getItemCode(), term) && !Strings.CI.contains(label, term)) continue;
            // 主键仅用于内部选择，用户所见文字由已核权的业务字段生成。
            result.add(Map.of("label", label, "skuName", name, "value", row.getId().toString(),
                    "color", StringUtils.defaultString(row.getColorName()), "size", StringUtils.defaultString(row.getSizeName())));
            if (result.size() == OPTION_LIMIT) break;
        }
        return result;
    }

    /** 执行流程：逐列核对条码权限 -> 去除空值和重复编码 -> 与原规格名组装可检索标签。 */
    private static String optionLabel(ProductBarcodeVO row, Set<String> columns, String name) {
        // 子款号已经在原标签内，主条码与外部码相同也只显示一次。
        var codes = Stream.of(columns.contains("barcode") ? row.getBarcode() : null,
                        columns.contains("externalBarcode") ? row.getExternalBarcode() : null)
                .filter(StringUtils::isNotBlank).filter(code -> !code.equals(row.getSubItemCode())).distinct()
                .collect(Collectors.joining(" · "));
        // 无编码读权时保留原有颜色尺码搜索及导入能力。
        return Stream.of(name, codes).filter(StringUtils::isNotBlank).collect(Collectors.joining(" · "));
    }
}
