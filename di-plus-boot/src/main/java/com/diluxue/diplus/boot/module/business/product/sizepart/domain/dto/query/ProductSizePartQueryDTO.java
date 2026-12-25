package com.diluxue.diplus.boot.module.business.product.sizepart.domain.dto.query;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.validator.enumeration.CheckEnum;
import com.diluxue.diplus.boot.module.business.product.common.constant.ProductArchiveEnums;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import jakarta.validation.groups.Default;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 尺寸部位档案汇总分页、矩阵筛选与导出共用查询参数。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(
        resource = ProductArchiveEnums.RESOURCE_SIZE_PART,
        value = {
                "categoryName:categoryId",
                "code",
                "name",
                "unit",
                "measureMethod",
                "errorText",
                "permissibleTolerance",
                "locationRemark",
                "status",
                "sortOrder",
                "createByName:createBy",
                "createTime",
                "updateByName:updateBy",
                "updateTime"
        }
)
public class ProductSizePartQueryDTO extends com.diluxue.diplus.boot.module.system.design.ExtensionQuery {

    /** 所属尺寸部位分类 ID（矩阵查询必填，汇总分页与导出可选）。 */
    @Schema(description = "所属尺寸部位分类 ID")
    @SerializeAsString
    @Positive(groups = {Default.class, PageParam.Filter.class}, message = "分类 ID 必须为正数")
    private Long categoryId;

    /** 综合模糊关键词（匹配编码、名称、测量方法）。 */
    @Schema(description = "关键词")
    @Size(max = 100, groups = {Default.class, PageParam.Filter.class}, message = "关键词最多 100 字符")
    private String keyword;

    /** 尺寸部位编码模糊筛选。 */
    @Schema(description = "尺寸部位编码")
    @Size(max = 50, groups = {Default.class, PageParam.Filter.class}, message = "尺寸部位编码最多 50 字符")
    private String code;

    /** 尺寸部位名称模糊筛选。 */
    @Schema(description = "尺寸部位名称")
    @Size(max = 100, groups = {Default.class, PageParam.Filter.class}, message = "尺寸部位名称最多 100 字符")
    private String name;

    /**
     * 启用状态精确筛选（0 停用、1 启用）。
     *
     * @see ProductArchiveEnums.EnableStatus
     */
    @Schema(description = "启用状态：0停用、1启用")
    @CheckEnum(value = ProductArchiveEnums.EnableStatus.class, groups = {Default.class, PageParam.Filter.class}, message = "启用状态取值不合法")
    private Integer status;
}
