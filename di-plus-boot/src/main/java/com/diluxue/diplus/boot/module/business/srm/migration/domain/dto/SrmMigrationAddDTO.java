package com.diluxue.diplus.boot.module.business.srm.migration.domain.dto;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.srm.migration.constant.MigrationObject;
import com.diluxue.diplus.boot.module.business.srm.migration.constant.MigrationSource;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * 受控导入登记，按来源批次保持原始内容。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "srmMigrationCreate", purpose = FieldResource.Purpose.CREATE)
public class SrmMigrationAddDTO {

    /** 来源批次号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull
    @Size(max = 64)
    @Pattern(regexp = "[a-zA-Z0-9_.-]{1,64}", message = "批次号格式错误")
    private String batchNo;

    /** 源系统，见 {@link MigrationSource}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull
    private MigrationSource sourceSystem;

    /** 对象类型，见 {@link MigrationObject}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull
    private MigrationObject objectType;

    /** 模板版本。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull
    @Size(max = 16)
    @Pattern(regexp = "SRM-1", message = "模板版本不支持")
    private String templateVersion;

    /** 增量截止点。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull
    private LocalDateTime cutoffTime;

    /** 源记录。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, requiredOnCreate = true)
    @NotNull
    @Valid
    @Size(min = 1, max = 500)
    private List<@NotNull SrmMigrationLineAddDTO> lines;

    /** 公司动态字段。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String, List<String>> extensions;
}
