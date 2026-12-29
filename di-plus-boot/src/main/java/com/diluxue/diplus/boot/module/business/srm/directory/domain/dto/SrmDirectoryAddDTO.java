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
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * 供货分类新增输入。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "srmDirectory", purpose = FieldResource.Purpose.CREATE)
public class SrmDirectoryAddDTO {

    /** 规范二级编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "srmDirectoryCreate")
    @Size(max = 60, message = "请检查规范二级编码")
    private String code;

    /** 主分类，见 {@link SrmMainEnum}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "srmDirectoryCreate", requiredOnCreate = true)
    @NotBlank(message = "请检查主分类")
    @Pattern(regexp = "面料|辅料|加工厂", message = "请检查主分类")
    private String mainName;

    /** 一级分类。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "srmDirectoryCreate", requiredOnCreate = true)
    @NotBlank(message = "请检查一级分类")
    @Size(max = 100, message = "请检查一级分类")
    private String firstName;

    /** 二级分类。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "srmDirectoryCreate", requiredOnCreate = true)
    @NotBlank(message = "请检查二级分类")
    @Size(max = 100, message = "请检查二级分类")
    private String name;

    /** 重要性。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "srmDirectoryCreate", requiredOnCreate = true)
    @NotNull(message = "请检查重要性")
    @Min(value = 1, message = "请检查重要性")
    @Max(value = 3, message = "请检查重要性")
    private Integer importance;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "srmDirectoryCreate")
    @Size(max = 500, message = "请检查备注")
    private String remark;

    /** 物料节点。 */
    @SerializeElementsAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "srmDirectoryCreate")
    @Size(max = 200, message = "请检查物料节点")
    private List<@NotNull @Positive Long> materialCategoryIds;

    /** 工艺说明。 */
    @SerializeElementsAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "srmDirectoryCreate")
    @Size(max = 200, message = "请检查工艺说明")
    private List<@NotNull @Positive Long> craftIds;

    /** 分类别名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, resource = "srmDirectoryCreate")
    @Size(max = 200, message = "请检查分类别名")
    private List<@NotBlank @Size(max = 200) String> aliases;

    /** 逐键授权的动态字段。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String, List<String>> extensions;

    /** 粘贴预检批次，仅返回错误行信息，逐条独立校验。 */
    @Data
    public static class Batch {
        /** 未写入的候选规范类。 */
        @NotNull
        @Size(min = 1, max = 200)
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private List<@NotNull SrmDirectoryAddDTO> rows;
    }
}
