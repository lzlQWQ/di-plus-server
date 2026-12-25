package com.diluxue.diplus.boot.module.business.material.control.domain.dto.query;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.validator.enumeration.CheckEnum;
import com.diluxue.diplus.boot.module.business.material.control.constant.MaterialOverageControlEnums;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import jakarta.validation.groups.Default;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 物料超数控制规则分页列表与跨页全量导出共用查询参数。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(
        resource = MaterialOverageControlEnums.RESOURCE_MATERIAL_CONTROL,
        value = {
                "providerCode:providerId",
                "providerName:providerId",
                "materialCode:materialId",
                "materialName:materialId",
                "categoryCode:categoryId",
                "categoryName:categoryId",
                "dataType",
                "superNumberType",
                "sortOrder",
                "minQty",
                "maxQty",
                "controlType",
                "overRate",
                "overQty",
                "overLimit",
                "remark",
                "checkState",
                "checkByName:checkBy",
                "checkTime",
                "createByName:createBy",
                "createTime",
                "updateByName:updateBy",
                "updateTime"
        }
)
public class MaterialOverageControlQueryDTO extends com.diluxue.diplus.boot.module.system.design.ExtensionQuery {

    /**
     * 控制主体编码（必填）：1 供应商、2 物料。
     *
     * @see MaterialOverageControlEnums.BillType
     */
    @Schema(description = "控制主体：1供应商、2物料", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(groups = {Default.class, PageParam.Filter.class}, message = "控制主体不能为空")
    @CheckEnum(value = MaterialOverageControlEnums.BillType.class, groups = {Default.class, PageParam.Filter.class}, message = "控制主体取值不合法")
    private Integer billType;

    /**
     * 物料维度编码（留空默认 1 按物料）：1 按物料、2 按物料分类。
     *
     * @see MaterialOverageControlEnums.MateType
     */
    @Schema(description = "物料维度：1按物料、2按物料分类")
    @CheckEnum(value = MaterialOverageControlEnums.MateType.class, groups = {Default.class, PageParam.Filter.class}, message = "物料维度取值不合法")
    private Integer mateType;

    /** 供应商主键 ID（控制主体为 1 供应商时必填且为正数）。 */
    @Schema(description = "供应商 ID")
    @SerializeAsString
    @PositiveOrZero(groups = {Default.class, PageParam.Filter.class}, message = "供应商 ID 不能为负数")
    private Long providerId;

    /**
     * 审核状态筛选（留空查全部）：0 待审核、1 已审核。
     *
     * @see MaterialOverageControlEnums.CheckState
     */
    @Schema(description = "审核状态：0待审核、1已审核")
    @CheckEnum(value = MaterialOverageControlEnums.CheckState.class, groups = {Default.class, PageParam.Filter.class}, message = "审核状态取值不合法")
    private Integer checkState;

    /** 综合模糊关键词（匹配供应商、物料、分类的编码或名称及备注）。 */
    @Schema(description = "模糊搜索关键词")
    @Size(max = 100, groups = {Default.class, PageParam.Filter.class}, message = "关键词最多 100 字符")
    private String keyword;
}
