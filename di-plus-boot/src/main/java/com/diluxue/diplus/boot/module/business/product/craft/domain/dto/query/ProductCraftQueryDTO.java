package com.diluxue.diplus.boot.module.business.product.craft.domain.dto.query;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.boot.module.business.product.common.constant.ProductArchiveEnums;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import jakarta.validation.groups.Default;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 工艺说明分页与导出共用查询参数。
 *
 * <p>表头筛选与排序通过 {@link PageParam.Headers} 登记静态白名单并联动 {@code productCraft} 字段查看权；
 * 传入 {@code categoryId} 时服务端自动展开该分类及全部未删除子孙分类。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(
        resource = ProductArchiveEnums.RESOURCE_CRAFT,
        value = {
                "categoryName:categoryId",
                "code",
                "name",
                "description",
                "remark",
                "createByName:createBy",
                "createTime",
                "updateByName:updateBy",
                "updateTime"
        }
)
public class ProductCraftQueryDTO extends com.diluxue.diplus.boot.module.system.design.ExtensionQuery {

    /** 所属工艺说明分类 ID（查询时展开含全部子孙分类）。 */
    @Schema(description = "所属工艺说明分类 ID")
    @SerializeAsString
    @Positive(groups = {Default.class, PageParam.Filter.class}, message = "分类 ID 必须为正数")
    private Long categoryId;

    /** 综合模糊关键词（匹配编码、名称、工艺描述）。 */
    @Schema(description = "关键词")
    @Size(max = 100, groups = {Default.class, PageParam.Filter.class}, message = "关键词最多 100 字符")
    private String keyword;

    /** 工艺说明编码模糊筛选。 */
    @Schema(description = "工艺说明编码")
    @Size(max = 50, groups = {Default.class, PageParam.Filter.class}, message = "工艺说明编码最多 50 字符")
    private String code;

    /** 工艺说明名称模糊筛选。 */
    @Schema(description = "工艺说明名称")
    @Size(max = 100, groups = {Default.class, PageParam.Filter.class}, message = "工艺说明名称最多 100 字符")
    private String name;
}
