package com.diluxue.diplus.boot.module.business.srm.profile.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.srm.profile.constant.ProfileEnum.State;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;
import java.util.List;
import java.util.Map;

/**
 * 办理、撤回或修改主档说明字段，各接口只接受对应动作。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "srmProfileChange", purpose = FieldResource.Purpose.UPDATE)
public class ProfileUpdateDTO {
    /** 操作主键。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull
    @Positive
    @SerializeAsString
    private Long id;
    /** 原版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull
    private Integer version;
    /** 档案身份。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer archiveType;
    /** 审批结果。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private State decision;
    /** 审批意见。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 1000)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String opinion;
    /** 动态字段。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String,List<String>> extensions;
}
