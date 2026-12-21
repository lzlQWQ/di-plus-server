package com.diluxue.diplus.base.module.support.config.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import jakarta.validation.constraints.Size;
import lombok.ToString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import org.hibernate.validator.constraints.Length;

/**
 * 配置更新表单
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
public class ConfigUpdateDTO {

    @Schema(description = "参数key")
    @NotBlank(message = "参数key不能为空")
    @Length(max = 255, message = "参数key最多255个字符")
    private String configKey;

    @Schema(description = "参数的值")
    @NotBlank(message = "参数的值不能为空")
    @Size(max = 65535, message = "参数值最多65535个字符")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @ToString.Exclude
    private String configValue;

    @Schema(description = "参数名称")
    @NotBlank(message = "参数名称不能为空")
    @Length(max = 255, message = "参数名称最多255个字符")
    private String configName;

    @Schema(description = "备注")
    @Length(max = 255, message = "备注最多255个字符")
    private String remark;

    @Schema(description = "id")
    @NotNull(message = "id不能为空")
    @SerializeAsString
    private Long id;
}
