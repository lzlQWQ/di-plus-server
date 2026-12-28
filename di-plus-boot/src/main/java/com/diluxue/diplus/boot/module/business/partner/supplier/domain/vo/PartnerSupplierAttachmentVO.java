package com.diluxue.diplus.boot.module.business.partner.supplier.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.supplier.constant.PartnerSupplierEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 供应商附件列表输出视图对象，同时承载 {@code partnerSupplierAttachment} 字段权限定义。
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
@FieldResource(value = "partnerSupplierAttachment", name = "供应商附件列表", purpose = FieldResource.Purpose.OUTPUT)
public class PartnerSupplierAttachmentVO implements com.diluxue.diplus.boot.module.system.design.PartnerRows.Item {

    /** 已按所属档案和明细列权限裁剪。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private java.util.Map<String, java.util.List<String>> rowExtensions;

    /** 附件行主键 ID。 */
    @Schema(description = "附件明细 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 所属供应商档案 ID。 */
    @Schema(description = "所属供应商 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long supplierId;

    /**
     * 附件类别编码，供应商附件列表固定为 2。
     *
     * @see PartnerSupplierEnum#ATTACHMENT_FILE_TYPE_FILE
     */
    @Schema(description = "附件类别：2附件")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer fileType;

    /** 附件行级乐观锁版本号。 */
    @Schema(description = "行乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 列表序号。 */
    @Schema(description = "序号")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "序号", editable = true, order = 1)
    private Integer sortOrder;

    /** 登记名称。 */
    @Schema(description = "附件名称")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "附件名称", editable = true, order = 2)
    private String name;

    /** 公共文件表主键 ID。 */
    @Schema(description = "公共文件 ID")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "附件文件", editable = true, order = 3)
    private Long fileId;

    /** 公共文件原始名称，与 {@code fileId} 共用字段权限。 */
    @Schema(description = "原始文件名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "fileId")
    private String fileName;

    /** 公共文件对象键，与 {@code fileId} 共用字段权限。 */
    @Schema(description = "文件对象键")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "fileId")
    private String fileKey;

    /**
     * 图片竖向展示标志：0 否、1 是。
     *
     * @see PartnerArchiveEnum#FLAG_NO
     * @see PartnerArchiveEnum#FLAG_YES
     */
    @Schema(description = "是否竖向：0否、1是")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "图片竖向", editable = true, order = 4)
    private Integer isErect;

    /** 附件备注。 */
    @Schema(description = "备注")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 5)
    private String remark;

    /** 上传人用户 ID（只读）。 */
    @Schema(description = "上传人 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "上传人", editable = false, order = 6)
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private Long uploadBy;

    /** 上传人姓名（按所属业务审计字段授权）。 */
    @Schema(description = "上传人姓名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "uploadBy")
    private String uploadName;

    /** 上传时间（只读）。 */
    @Schema(description = "上传时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "上传时间", editable = false, order = 7)
    private LocalDateTime uploadTime;

    /** 来源附件行标识（只读）。 */
    @Schema(description = "来源附件行标识")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源附件行标识", editable = false, order = 8)
    private String sourceId;

    /** 创建时间（只读）。 */
    @Schema(description = "创建时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 9)
    private LocalDateTime createTime;

    /** 更新时间（只读）。 */
    @Schema(description = "更新时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 10)
    private LocalDateTime updateTime;
}
