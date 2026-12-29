package com.diluxue.diplus.boot.module.business.material.conversion.domain.dto.query;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import java.util.Map;
import java.math.BigDecimal;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.material.conversion.domain.entity.MaterialConversionEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.apache.commons.lang3.StringUtils;

/**
 * 单位换算查询条件，搜索词仅在当前数据范围内匹配。
 *
 * @author Codex
 * @since 2026/12/23
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "materialConversion", value = {"id:", "name", "purchaseUnitId", "processUnitId", "byWeight", "purchaseQty", "processQty", "remark", "disabledFlag", "sortOrder", "createByName:createBy", "createTime", "updateByName:updateBy", "updateTime"})
public class MaterialConversionQueryDTO extends com.diluxue.diplus.boot.module.system.design.ExtensionQuery {

    /** 单位换算表头与 DictLabel、布尔显示一致，固定表达式由服务端生成。 */
    private static final Map<String, String> DISPLAY_COLUMNS = Map.of(
            "purchaseUnitId", unitLabel("material_conversion.purchase_unit_id"),
            "processUnitId", unitLabel("material_conversion.process_unit_id"),
            "byWeight", "CASE material_conversion.by_weight WHEN 1 THEN '是' ELSE '否' END");

    /** 面辅料档案共用相同单位字典，限定外层表名，避免主键与其他字典误配。 */
    public static final Map<String, String> ITEM_UNIT_COLUMNS = Map.of(
            "purchaseUnitId", unitLabel("material_item.purchase_unit_id"),
            "processUnitId", unitLabel("material_item.process_unit_id"));

    /**
     * 步骤一 -> 仅关联计量单位字典未删除的项，停用项保留历史名称 -> 步骤二 -> 失效引用按界面占位显示。
     *
     * @param column 仅限本类预置的表名和列名
     * @return 供授权后的筛选、排序共用的显示名称表达式
     */
    private static String unitLabel(String column) {
        // 两个业务表的采购、工艺单位均非空，历史失效时不可回退为主键。
        return "COALESCE((SELECT u.data_label FROM dict_data u JOIN dict d ON d.id=u.dict_id "
                + "WHERE d.dict_code='product_unit' AND d.deleted=0 AND u.deleted=0 AND u.id=" + column + "), '已失效')";
    }

    /** 档案资料模糊查询词。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 200, message = "搜索词最多 200 字符")
    private String keyword;

    /** 停用状态。 */
    @Schema(description = "停用状态")
    private Boolean disabledFlag;

    /**
     * 构造单表查询，调用方必须再应用数据范围。
     *
     * 执行流程：步骤一 -> 去除首尾空白，空词不筛选 -> 步骤二 -> 组合业务过滤与稳定排序。
     *
     * @return 尚未附加数据范围的查询条件
     */
    public LambdaQueryWrapper<MaterialConversionEntity> toWrapper() {
        // 避免空查询构造无意义的全列模糊搜索。
        String term = StringUtils.stripToNull(keyword);
        // 精确筛选与表头使用同一查看权限，禁止通过计数判断隐藏字段。
        var fields = FieldAccess.current();
        if ((disabledFlag != null && !fields.canView("materialConversion", "disabledFlag"))) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "无权使用此筛选条件");
        }
        LambdaQueryWrapper<MaterialConversionEntity> wrapper = Wrappers.lambdaQuery(MaterialConversionEntity.class)
                .eq(disabledFlag != null, MaterialConversionEntity::getDisabledFlag, disabledFlag);
        // 关键字和表头共用列映射，只拼接当前账号可见的文本列。
        var columns = Map.<String, SFunction<MaterialConversionEntity, ?>>ofEntries(
                Map.entry("id", MaterialConversionEntity::getId),
                Map.entry("name", MaterialConversionEntity::getName),
                Map.entry("purchaseQty", MaterialConversionEntity::getPurchaseQty),
                Map.entry("processQty", MaterialConversionEntity::getProcessQty),
                Map.entry("remark", MaterialConversionEntity::getRemark),
                Map.entry("disabledFlag", MaterialConversionEntity::getDisabledFlag),
                Map.entry("sortOrder", MaterialConversionEntity::getSortOrder),
                Map.entry("createTime", MaterialConversionEntity::getCreateTime),
                Map.entry("updateTime", MaterialConversionEntity::getUpdateTime));
        if (term != null) {
            var visible = java.util.List.of("name", "remark").stream()
                    .filter(key -> fields.canView("materialConversion", key)).map(columns::get).toList();
            // 没有可搜索字段时返回空集，避免空条件退化成全量查询。
            if (visible.isEmpty()) wrapper.isNull(MaterialConversionEntity::getId);
            else wrapper.and(group -> visible.forEach(column -> group.or().like(column, term)));
        }
        // 仅允许页面公开列参与筛选和主排序，默认顺序继续参与同值排序。
        return PageUtil.applyHeaders(this, wrapper, columns, DISPLAY_COLUMNS)
                .orderByAsc(fields.canView("materialConversion", "sortOrder"), MaterialConversionEntity::getSortOrder)
                .orderByDesc(MaterialConversionEntity::getCreateTime, MaterialConversionEntity::getId);
    }

    /** 试算只允许指定已保存规则、数量及布料参数，隔离规则维护入口。 */
    @Data
    public static class Trial {
        /** 已保存的换算主键。 */
        @NotNull @Positive
        @SerializeAsString
        private Long id;
        /** 输入单位数量。 */
        @NotNull @PositiveOrZero @Digits(integer = 14, fraction = 8)
        private BigDecimal quantity;
        /** 为真时工艺单位转采购单位。 */
        @NotNull
        private Boolean reverse;
        /** 克每平方米。 */
        @Digits(integer = 14, fraction = 8)
        private BigDecimal gramWeight;
        /** 幅宽厘米数。 */
        @Digits(integer = 14, fraction = 8)
        private BigDecimal fabricWidth;
    }
}
