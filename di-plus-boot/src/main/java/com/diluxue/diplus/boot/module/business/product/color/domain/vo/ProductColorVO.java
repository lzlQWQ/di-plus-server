package com.diluxue.diplus.boot.module.business.product.color.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 颜色档案展示数据。
 *
 * @author Codex
 * @since 2026/12/22
 */
@Data
@FieldResource(value = "productColor", name = "颜色档案", purpose = FieldResource.Purpose.OUTPUT)
public class ProductColorVO {

    /** 主键 ID。 */
    @Schema(description = "主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 乐观锁版本号。 */
    @Schema(description = "乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 颜色分类 ID。 */
    @Schema(description = "颜色分类 ID")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色分类 ID", editable = true, order = 3)
    private Long categoryId;

    /** 颜色编码。 */
    @Schema(description = "颜色编码")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色编码", editable = true, order = 4)
    private String code;

    /** 由服务端发号的编码存档后只读。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "code")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Boolean autoCode;

    /** 颜色名称。 */
    @Schema(description = "颜色名称")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色名称", editable = true, order = 5)
    private String name;

    /** 英文名。 */
    @Schema(description = "英文名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "英文名", editable = true, order = 6)
    private String nameEn;

    /** 繁体中文名。 */
    @Schema(description = "繁体中文名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "繁体中文名", editable = true, order = 7)
    private String nameTw;

    /** 越南语名。 */
    @Schema(description = "越南语名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "越南语名", editable = true, order = 8)
    private String nameVi;

    /** 日文名。 */
    @Schema(description = "日文名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "日文名", editable = true, order = 9)
    private String nameJa;

    /** 客户色号。 */
    @Schema(description = "客户色号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "客户色号", editable = true, order = 10)
    private String customerColorCode;

    /** 客户色名。 */
    @Schema(description = "客户色名")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "客户色名", editable = true, order = 11)
    private String customerColorName;

    /** 色图文件 ID。 */
    @Schema(description = "色图文件 ID")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "色图文件 ID", editable = true, order = 12)
    private Long imageFileId;

    /** 常用色标记。 */
    @Schema(description = "常用色标记")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "常用色标记", editable = true, order = 13)
    private Boolean commonFlag;

    /** 排序号。 */
    @Schema(description = "排序号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "排序号", editable = true, order = 14)
    private Integer sortOrder;

    /** 颜色审核状态。 */
    @Schema(description = "颜色审核状态")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色审核状态", editable = true, order = 15)
    private Boolean approvedFlag;

    /** 审核人 ID。 */
    @Schema(description = "审核人 ID")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审核人 ID", editable = false, order = 16)
    private Long approvedBy;

    /** 审核时间。 */
    @Schema(description = "审核时间")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "审核时间", editable = false, order = 17)
    private LocalDateTime approvedTime;

    /** 停用状态。 */
    @Schema(description = "停用状态")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "停用状态", editable = true, order = 18)
    private Boolean disabledFlag;

    /** 色图展示信息。 */
    @Schema(description = "色图展示信息")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "imageFileId")
    private FileVO imageFile;

    /** 创建人。 */
    @Schema(description = "创建人")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 20)
    private Long createBy;

    /** 创建时间。 */
    @Schema(description = "创建时间")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 21)
    private LocalDateTime createTime;

    /** 更新人。 */
    @Schema(description = "更新人")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 22)
    private Long updateBy;

    /** 更新时间。 */
    @Schema(description = "更新时间")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 23)
    private LocalDateTime updateTime;
}
