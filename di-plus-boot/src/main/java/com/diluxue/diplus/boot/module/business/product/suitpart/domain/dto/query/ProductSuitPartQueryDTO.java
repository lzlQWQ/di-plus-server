package com.diluxue.diplus.boot.module.business.product.suitpart.domain.dto.query;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.boot.module.business.product.common.constant.ProductArchiveEnums;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import jakarta.validation.groups.Default;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 套装部位档案分页与导出共用查询参数。
 *
 * <p>表头筛选与排序通过 {@link PageParam.Headers} 登记静态白名单并联动 {@code productSuitPart} 字段查看权。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(
        resource = ProductArchiveEnums.RESOURCE_SUIT_PART,
        value = {
                "code",
                "name",
                "nameEn",
                "nameTw",
                "nameVi",
                "nameJa",
                "remark",
                "createByName:createBy",
                "createTime",
                "updateByName:updateBy",
                "updateTime"
        }
)
public class ProductSuitPartQueryDTO extends com.diluxue.diplus.boot.module.system.design.ExtensionQuery {

    /** 综合模糊关键词（匹配编码、名称、英文名称）。 */
    @Schema(description = "关键词")
    @Size(max = 100, groups = {Default.class, PageParam.Filter.class}, message = "关键词最多 100 字符")
    private String keyword;

    /** 套装部位编码模糊筛选。 */
    @Schema(description = "套装部位编码")
    @Size(max = 50, groups = {Default.class, PageParam.Filter.class}, message = "套装部位编码最多 50 字符")
    private String code;

    /** 套装部位名称模糊筛选。 */
    @Schema(description = "套装部位名称")
    @Size(max = 100, groups = {Default.class, PageParam.Filter.class}, message = "套装部位名称最多 100 字符")
    private String name;
}
