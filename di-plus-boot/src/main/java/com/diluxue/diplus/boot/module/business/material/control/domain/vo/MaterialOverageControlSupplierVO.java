package com.diluxue.diplus.boot.module.business.material.control.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 物料超数控制「供应商」模式下左侧供应商摘要视图对象。
 *
 * <p>跨资源复用 {@code partnerSupplier.code}、{@code partnerSupplier.name} 与 {@code partnerSupplier.status}
 * 的字段查看权，未授权字段在响应序列化时整键省略。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@FieldResource(purpose = FieldResource.Purpose.OUTPUT)
public class MaterialOverageControlSupplierVO {

    /** 供应商主键 ID（定位键，不单独受字段权限控制）。 */
    @Schema(description = "供应商 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 供应商编码（跨资源复用 {@code partnerSupplier.code} 查看权）。 */
    @Schema(description = "供应商编码")
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "partnerSupplier", value = "code")
    private String code;

    /** 供应商名称（跨资源复用 {@code partnerSupplier.name} 查看权）。 */
    @Schema(description = "供应商名称")
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "partnerSupplier", value = "name")
    private String name;

    /**
     * 供应商启停状态编码（0 停用、1 启用，跨资源复用 {@code partnerSupplier.status} 查看权）。
     *
     * @see PartnerArchiveEnum#STATUS_DISABLED
     * @see PartnerArchiveEnum#STATUS_ENABLED
     */
    @Schema(description = "启停状态：0停用、1启用")
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "partnerSupplier", value = "status")
    private Integer status;
}
