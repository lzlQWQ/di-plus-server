package com.diluxue.diplus.boot.module.business.basic.country.domain.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 国家地区档案编辑输入。
 * @author Codex
 * @since 2026/12/23
 */
@Data
@FieldResource(value = "basicCountry", purpose = FieldResource.Purpose.UPDATE)
public class BasicCountryUpdateDTO {
    /** 动态字段仅凭独立修改权增量保存。忽略未提交项，空数组表示显式清空。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private java.util.Map<String, java.util.List<String>> extensions;


    /** 主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "请检查主键")
    @Positive(message = "请检查主键")
    private Long id;

    /** 国家地区名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(message = "请检查国家地区名称", groups = FieldAccess.Update.class)
    @Size(max = 120, message = "请检查国家地区名称", groups = FieldAccess.Update.class)
    private String name;

    /** 简称（短码）。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 48, message = "请检查简称（短码）", groups = FieldAccess.Update.class)
    private String shortCode;

    /** 英文名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 160, message = "请检查英文名称", groups = FieldAccess.Update.class)
    private String enName;

    /** 上级地区。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Positive(message = "请检查上级地区", groups = FieldAccess.Update.class)
    private Long parentId;

    /** 排序号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @PositiveOrZero(message = "请检查排序号", groups = FieldAccess.Update.class)
    private Integer sortOrder;

    /** 产地证名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 160, message = "请检查产地证名称", groups = FieldAccess.Update.class)
    private String gspFormName;

    /** 产地证号码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 80, message = "请检查产地证号码", groups = FieldAccess.Update.class)
    private String gspFormNo;

    /** 分类标识。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 80, message = "请检查分类标识", groups = FieldAccess.Update.class)
    private String categoryIdentification;

    /** 吊牌类别。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 80, message = "请检查吊牌类别", groups = FieldAccess.Update.class)
    private String tagCategory;

    /** 主唛。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 120, message = "请检查主唛", groups = FieldAccess.Update.class)
    private String mainLabel;

    /** 洗水唛。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 120, message = "请检查洗水唛", groups = FieldAccess.Update.class)
    private String washedLabel;

    /** 尺码唛。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 120, message = "请检查尺码唛", groups = FieldAccess.Update.class)
    private String sizeLabel;

    /** 吊牌。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 120, message = "请检查吊牌", groups = FieldAccess.Update.class)
    private String listingLabel;

    /** 英文名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 120, message = "请检查英文名", groups = FieldAccess.Update.class)
    private String nameEn;

    /** 繁体中文名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 120, message = "请检查繁体中文名", groups = FieldAccess.Update.class)
    private String nameTw;

    /** 日文名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 120, message = "请检查日文名", groups = FieldAccess.Update.class)
    private String nameJa;

    /** 越南语名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 120, message = "请检查越南语名", groups = FieldAccess.Update.class)
    private String nameVi;

    /** 版本号。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull(message = "请检查版本号")
    @PositiveOrZero(message = "请检查版本号")
    private Integer version;
    /** 同级位置变更。 */
    @Data
    @Schema(name = "BasicCountryPosition")
    public static class Position {

        /** 主键 ID。 */
        @Schema(description = "主键 ID")
        @SerializeAsString
        @NotNull(message = "主键 ID不能为空")
        @Positive(message = "主键 ID必须为正数")
        private Long id;

        /** 乐观锁版本号。 */
        @Schema(description = "乐观锁版本号")
        @NotNull(message = "乐观锁版本号不能为空")
        @PositiveOrZero(message = "乐观锁版本号不能小于零")
        private Integer version;

        /** 方向。 */
        @Schema(description = "方向")
        @NotBlank(message = "方向不能为空")
        @Pattern(regexp = "up|down", message = "方向仅支持 up 或 down")
        private String direction;
    }
}
