package com.diluxue.diplus.boot.module.business.basic.warehouse.domain.dto.query;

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
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.basic.warehouse.domain.entity.BasicWarehouseRuleEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.apache.commons.lang3.StringUtils;

/**
 * 默认仓库规则查询条件，搜索词仅在当前数据范围内匹配。
 *
 * @author Codex
 * @since 2026/12/28
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "basicWarehouseRule", value = {"id:", "name", "business", "priority", "remark", "disabledFlag", "createTime", "updateTime", "createByName:createBy", "updateByName:updateBy"})
public class BasicWarehouseRuleQueryDTO extends com.diluxue.diplus.boot.module.system.design.ExtensionQuery {

    /** 档案资料模糊查询词。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 200, message = "搜索词最多 200 字符")
    private String keyword;

    /** 业务类别。 */
    @Size(max = 32)
    private String business;
    /** 默认仓库。 */
    @SerializeAsString
    private Long warehouseId;
    /** 匹配部门。 */
    @SerializeAsString
    private Long departmentId;
    /** 匹配物料分类。 */
    @SerializeAsString
    private Long categoryId;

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
    public LambdaQueryWrapper<BasicWarehouseRuleEntity> toWrapper() {
        // 避免空查询构造无意义的全列模糊搜索。
        String term = StringUtils.stripToNull(keyword);
        // 精确筛选与表头使用同一查看权限，禁止通过计数判断隐藏字段。
        var fields = FieldAccess.current();
        if (disabledFlag != null && !fields.canView("basicWarehouseRule", "disabledFlag")
                || business != null && !fields.canView("basicWarehouseRule", "business")) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "无权使用此筛选条件");
        }
        LambdaQueryWrapper<BasicWarehouseRuleEntity> wrapper = Wrappers.lambdaQuery(BasicWarehouseRuleEntity.class)
                .eq(disabledFlag != null, BasicWarehouseRuleEntity::getDisabledFlag, disabledFlag)
                .eq(StringUtils.isNotBlank(business), BasicWarehouseRuleEntity::getBusiness, business)
                .eq(warehouseId != null, BasicWarehouseRuleEntity::getWarehouseId, warehouseId)
                .eq(departmentId != null, BasicWarehouseRuleEntity::getDepartmentId, departmentId)
                .eq(categoryId != null, BasicWarehouseRuleEntity::getCategoryId, categoryId);
        // 关键字和表头共用列映射，只拼接当前账号可见的文本列。
        var columns = Map.<String, SFunction<BasicWarehouseRuleEntity, ?>>ofEntries(
                Map.entry("id", BasicWarehouseRuleEntity::getId),
                Map.entry("name", BasicWarehouseRuleEntity::getName),
                Map.entry("business", BasicWarehouseRuleEntity::getBusiness),
                Map.entry("priority", BasicWarehouseRuleEntity::getPriority),
                Map.entry("remark", BasicWarehouseRuleEntity::getRemark),
                Map.entry("disabledFlag", BasicWarehouseRuleEntity::getDisabledFlag),
                Map.entry("createTime", BasicWarehouseRuleEntity::getCreateTime),
                Map.entry("updateTime", BasicWarehouseRuleEntity::getUpdateTime));
        if (term != null) {
            var visible = java.util.List.of("name", "remark").stream()
                    .filter(key -> fields.canView("basicWarehouseRule", key)).map(columns::get).toList();
            // 没有可搜索字段时返回空集，避免空条件退化成全量查询。
            if (visible.isEmpty()) wrapper.isNull(BasicWarehouseRuleEntity::getId);
            else wrapper.and(group -> visible.forEach(column -> group.or().like(column, term)));
        }
        // 仅允许页面公开列参与筛选和主排序，默认顺序继续参与同值排序。
        return PageUtil.applyHeaders(this, wrapper, columns)
                .orderByDesc(BasicWarehouseRuleEntity::getCreateTime, BasicWarehouseRuleEntity::getId);
    }

    /** 选项仅允许固定三类来源，缺少业务类别时也可作筛选。 */
    @Data
    public static class Options {
        /** 仓库、分类或部门字段。 */
        @jakarta.validation.constraints.NotBlank
        @jakarta.validation.constraints.Pattern(regexp = "warehouseId|departmentId|categoryId")
        private String field;
        /** 查询筛选沿用可查看范围，包含历史已停用档案，不用于建档写入。 */
        private Boolean filter;
        /** 选仓与分类联动依据。 */
        @Size(max = 32)
        private String business;
        /** 选仓时按所选分类核验物料用途。 */
        @jakarta.validation.constraints.Positive
        @SerializeAsString
        private Long categoryId;
        /** 回显所选项，不受搜索页数量限制。 */
        @jakarta.validation.constraints.Positive
        @SerializeAsString
        private Long selectedId;
        /** 选项搜索词。 */
        @Size(max = 100)
        private String keyword;
    }

    /** 推荐参数不接收部门，分类由服务端从真实来源推导。 */
    @Data
    public static class Recommendation {
        /** 单据业务标识。 */
        @jakarta.validation.constraints.NotBlank
        @Size(max = 32)
        private String business;
        /** 可选面辅料。 */
        @jakarta.validation.constraints.Positive
        @SerializeAsString
        private Long materialId;
        /** 可选已审核采购行。 */
        @jakarta.validation.constraints.Positive
        @SerializeAsString
        private Long purchaseId;
        /** 还未选择具体商品时的用途范围。 */
        @jakarta.validation.constraints.Pattern(regexp = "fabric|accessory|finished")
        private String goods;
    }
}
