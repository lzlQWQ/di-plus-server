package com.diluxue.diplus.boot.module.business.material.development.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import jakarta.validation.constraints.*;
import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * 由临时来源批选生成明细，只收标识和版本，不接收客户端复制的来源值。
 * @author Codex
 * @since 2026/12/30
 */
@Data
@FieldResource(value = "materialDevelopmentCreate", purpose = FieldResource.Purpose.CREATE)
public class DevelopmentLineAddDTO implements DetailColumn {
    /** 选中临时档案的主键。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    @NotNull
    @Positive
    private Long temporaryId;
    /** 待开发面料的当前版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull
    @PositiveOrZero
    private Integer temporaryVersion;
    /** 原组授权下新增或修改的动态值。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String, List<String>> rowExtensions;
}
