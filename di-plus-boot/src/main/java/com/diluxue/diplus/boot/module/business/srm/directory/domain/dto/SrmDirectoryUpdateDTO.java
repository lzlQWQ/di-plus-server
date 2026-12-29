package com.diluxue.diplus.boot.module.business.srm.directory.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.srm.directory.constant.SrmMainEnum;
import java.util.List;
import java.util.Map;
import lombok.Data;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * 供货分类修改输入。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "srmDirectory", purpose = FieldResource.Purpose.UPDATE)
public class SrmDirectoryUpdateDTO {

    /** 规范分类主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull
    private Long id;

    /** 规范二级编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 60, message = "请检查规范二级编码", groups = FieldAccess.Update.class)
    private String code;

    /** 主分类，见 {@link SrmMainEnum}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(message = "请检查主分类", groups = FieldAccess.Update.class)
    @Pattern(regexp = "面料|辅料|加工厂", message = "请检查主分类", groups = FieldAccess.Update.class)
    private String mainName;

    /** 一级分类。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(message = "请检查一级分类", groups = FieldAccess.Update.class)
    @Size(max = 100, message = "请检查一级分类", groups = FieldAccess.Update.class)
    private String firstName;

    /** 二级分类。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(message = "请检查二级分类", groups = FieldAccess.Update.class)
    @Size(max = 100, message = "请检查二级分类", groups = FieldAccess.Update.class)
    private String name;

    /** 重要性。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotNull(message = "请检查重要性", groups = FieldAccess.Update.class)
    @Min(value = 1, message = "请检查重要性", groups = FieldAccess.Update.class)
    @Max(value = 3, message = "请检查重要性", groups = FieldAccess.Update.class)
    private Integer importance;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, message = "请检查备注", groups = FieldAccess.Update.class)
    private String remark;

    /** 物料节点。 */
    @SerializeElementsAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 200, message = "请检查物料节点", groups = FieldAccess.Update.class)
    private List<@NotNull @Positive Long> materialCategoryIds;

    /** 工艺说明。 */
    @SerializeElementsAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 200, message = "请检查工艺说明", groups = FieldAccess.Update.class)
    private List<@NotNull @Positive Long> craftIds;

    /** 分类别名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 200, message = "请检查分类别名", groups = FieldAccess.Update.class)
    private List<@NotBlank @Size(max = 200) String> aliases;

    /** 并发版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull
    private Integer version;

    /** 逐键授权的动态字段。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String, List<String>> extensions;

    /** 独立启停不得附带可编辑的路径与映射。 */
    @Data
    public static class Status {
        /** 定位规范类。 */
        @NotNull
        @SerializeAsString
        private Long id;
        /** 原始版本。 */
        @NotNull
        private Integer version;
        /** 目标状态。 */
        @NotNull
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Boolean enabled;
    }
}
