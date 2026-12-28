package com.diluxue.diplus.boot.module.business.product.item.service;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemTechUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemTechLineEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductMaterialVO;
import java.util.*;
import java.util.function.Predicate;
import java.math.BigDecimal;
import org.springframework.beans.BeanUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanWrapperImpl;

/** 分组白名单、差异合并及快照约束。仅用固定字段名读写属性，禁止把请求键当作属性路径。 */
final class ProductItemTechRules {
    private ProductItemTechRules() {}

    enum Group {
        CONSUMPTION("Consumption", "schemeName", "materialLineId", "styleColor", "styleSize", "colorNumber", "specName", "quantity", "lossRate", "price", "remark"),
        PACK("Pack", "name", "picture", "remark"),
        WASH("Wash", "code", "name", "country", "picture", "remark"),
        FEE("Fee", "name", "price", "remark");

        final String code;
        final String resource;
        final String section;
        final Set<String> keys;

        Group(String name, String... fields) {
            code = name.toLowerCase(Locale.ROOT);
            resource = "productItemTech" + name;
            section = "tech" + name;
            keys = Set.of(fields);
        }

        static Group of(String group) {
            for (var value : values()) if (value.code.equals(group)) return value;
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "款号技术资料分组无效");
        }
    }

    /** 方案、用料行、颜色及尺码共同标识配色方案的一格。 */
    record Cell(String scheme, Long material, String color, String size) {}

    private static final List<String> KEYS = Arrays.stream(Group.values()).flatMap(g -> g.keys.stream()).distinct().toList();

    static void check(boolean condition, String message) {
        if (!condition) throw new BusinessException(UserErrorCode.PARAM_ERROR, message);
    }

    static void permit(boolean granted) {
        if (!granted) throw new BusinessException(UserErrorCode.NO_PERMISSION);
    }

    /** 保留未传及无权字段。显式清空与写值执行同一权限校验，不能借清空修改隐藏字段。 */
    static ProductItemTechLineEntity merge(Group group, ProductItemTechUpdateDTO.Row input,
            ProductItemTechLineEntity old, Predicate<String> editable) {
        check(input.getId() == null ? old == null : old != null && input.getId().equals(old.getId()),
                "技术资料行重复或不属于当前款号与分组");
        var clear = input.getClearFields() == null ? List.<String>of() : input.getClearFields();
        check(new HashSet<>(clear).size() == clear.size() && group.keys.containsAll(clear), "清空字段重复或不属于当前分组");
        var entity = new ProductItemTechLineEntity();
        if (old != null) BeanUtils.copyProperties(old, entity);
        var from = new BeanWrapperImpl(input);
        var target = new BeanWrapperImpl(entity);
        for (String key : KEYS) {
            Object value = from.getPropertyValue(key);
            if (value == null && !clear.contains(key)) continue;
            check(group.keys.contains(key), "提交了不属于当前分组的字段");
            check(value == null || !clear.contains(key), "同一字段不能同时填写和清空");
            permit(editable.test(key));
            if (value instanceof String text) {
                value = StringUtils.stripToNull(text);
                check(value != null, "不能提交空白文本，请使用清空字段");
            }
            target.setPropertyValue(key, value);
        }
        if (group == Group.CONSUMPTION) {
            check(entity.getMaterialLineId() != null, "请选择已保存的款号用料");
            check(entity.getStyleColor() != null || entity.getStyleSize() != null, "请至少指定款色或款码");
        } else {
            check(entity.getName() != null, "请填写名称");
            if (group == Group.FEE) check(entity.getPrice() != null, "请填写费用金额");
        }
        return entity;
    }

    /** 比较业务值与排序，数字末尾零不构成实际变更。 */
    static boolean changed(Group group, ProductItemTechLineEntity old, ProductItemTechLineEntity next) {
        if (old == null || !Objects.equals(old.getSortOrder(), next.getSortOrder())) return true;
        var before = new BeanWrapperImpl(old);
        var after = new BeanWrapperImpl(next);
        for (var key : group.keys) {
            var a = before.getPropertyValue(key);
            var b = after.getPropertyValue(key);
            if (a instanceof BigDecimal first && b instanceof BigDecimal second && first.compareTo(second) == 0) continue;
            if (!Objects.equals(a,b)) return true;
        }
        return false;
    }

    /** 审核配色用料与副本的关联，不得拿当前档案替换历史快照。 */
    static void checkSnapshot(ProductItemTechLineEntity row, ProductMaterialVO.Snapshot snapshot) {
        check(snapshot != null, "配色分码引用的款号用料不存在，请先调整对应关系");
        check(row.getColorNumber() == null || snapshot.getColors() != null && snapshot.getColors().contains(row.getColorNumber()),
                "配色分码引用的物料色号无效，请先调整配色分码");
        check(row.getSpecName() == null || snapshot.getSpecs() != null
                        && snapshot.getSpecs().stream().anyMatch(spec -> row.getSpecName().equals(spec.getName())),
                "配色分码引用的物料规格无效，请先调整配色分码");
    }

    /** 款号修改和分组修改均核对与现有款色、款码的关系。 */
    static void checkVariant(ProductItemTechLineEntity row, Collection<String> colors, Collection<String> sizes) {
        check(row.getStyleColor() == null || colors.contains(row.getStyleColor()), "配色分码引用的款色无效，请先调整配色分码");
        check(row.getStyleSize() == null || sizes.contains(row.getStyleSize()), "配色分码引用的款码无效，请先调整配色分码");
    }
}
