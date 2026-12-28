package com.diluxue.diplus.boot.module.business.partner.supplier.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 供应商付款方式明细输出视图对象，同时承载 {@code partnerSupplierPayType} 字段权限定义。
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
@FieldResource(value = "partnerSupplierPayType", name = "供应商付款方式", purpose = FieldResource.Purpose.OUTPUT)
public class PartnerSupplierPayTypeVO implements com.diluxue.diplus.boot.module.system.design.PartnerRows.Item {

    /** 已按所属档案和明细列权限裁剪。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private java.util.Map<String, java.util.List<String>> rowExtensions;

    /** 付款方式明细主键 ID。 */
    @Schema(description = "付款方式明细 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 所属供应商档案主键 ID。 */
    @Schema(description = "所属供应商 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long supplierId;

    /** 明细行级乐观锁版本号。 */
    @Schema(description = "行乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 序号。 */
    @Schema(description = "序号")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "序号", editable = true, order = 1)
    private Integer sortOrder;

    /** 付款方式名称。 */
    @Schema(description = "付款方式名称")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "付款方式名称", editable = true, order = 2)
    private String name;

    /**
     * 是否默认付款方式：0 非默认、1 默认。
     *
     * @see PartnerArchiveEnum#FLAG_NO
     * @see PartnerArchiveEnum#FLAG_YES
     */
    @Schema(description = "是否默认：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "是否默认", editable = true, order = 3)
    private Integer isDefault;

    /** 手填付款备注。 */
    @Schema(description = "付款备注")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "付款备注", editable = true, order = 4)
    private String remark;

    /** 创建时间（只读）。 */
    @Schema(description = "创建时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 5)
    private LocalDateTime createTime;

    /** 更新时间（只读）。 */
    @Schema(description = "更新时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 6)
    private LocalDateTime updateTime;
}
