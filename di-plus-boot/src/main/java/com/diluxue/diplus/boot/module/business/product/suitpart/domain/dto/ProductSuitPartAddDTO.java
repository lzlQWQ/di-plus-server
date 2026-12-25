package com.diluxue.diplus.boot.module.business.product.suitpart.domain.dto;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.product.common.constant.ProductArchiveEnums;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 套装部位档案新增请求参数。
 *
 * <p>仅 {@code name} 为新建必填项（{@code requiredOnCreate = true}）；{@code code} 留空自动发 {@code SP} 编号，
 * 不强制要求编码修改权；四语种名称不自动复制中文名称。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@FieldResource(value = ProductArchiveEnums.RESOURCE_SUIT_PART, purpose = FieldResource.Purpose.CREATE)
public class ProductSuitPartAddDTO {
    /** 随本次创建在相同事务内按动态字段新增权逐项校验。 */
    @com.diluxue.diplus.base.common.permission.FieldProperty(kind = com.diluxue.diplus.base.common.permission.FieldProperty.Kind.PLAIN)
    @com.diluxue.diplus.base.module.support.audit.security.AuditField(policy = com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy.IGNORE)
    private java.util.Map<String,java.util.List<String>> extensions;


    /** 套装部位编码（留空自动发 SP 码，手填按原文去首尾空白保存）。 */
    @Schema(description = "套装部位编码（留空自动生成 SP 编号）")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 50, message = "套装部位编码最多 50 字符")
    private String code;

    /** 套装部位名称（必填）。 */
    @Schema(description = "套装部位名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotBlank(message = "套装部位名称不能为空")
    @Size(max = 100, message = "套装部位名称最多 100 字符")
    private String name;

    /** 英文名称。 */
    @Schema(description = "英文名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 200, message = "英文名称最多 200 字符")
    private String nameEn;

    /** 繁体名称。 */
    @Schema(description = "繁体名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 200, message = "繁体名称最多 200 字符")
    private String nameTw;

    /** 越南名称。 */
    @Schema(description = "越南名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 200, message = "越南名称最多 200 字符")
    private String nameVi;

    /** 日本名称。 */
    @Schema(description = "日本名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 200, message = "日本名称最多 200 字符")
    private String nameJa;

    /** 备注。 */
    @Schema(description = "备注")
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, message = "备注最多 500 字符")
    private String remark;
}
