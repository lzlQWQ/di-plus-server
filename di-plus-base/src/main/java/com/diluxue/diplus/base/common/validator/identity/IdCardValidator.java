package com.diluxue.diplus.base.common.validator.identity;

import com.diluxue.diplus.base.common.util.VerificationUtil;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/**
 * 身份证校验适配，算法全部复用公共工具。
 * @author Codex
 * @since 2026/09/16
 */
public class IdCardValidator implements ConstraintValidator<ValidIdCard, String> {
    /**
     * 校验可选号码格式。执行流程：标准化 -> 空值放行 -> 非空执行完整身份解析。
     * @param value 原始号码
     * @param context Jakarta 校验上下文
     * @return 空值或合法身份证返回 true
     */
    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        // 不修改 DTO，只使用标准化副本判定空值。
        String normalized = VerificationUtil.normalizeIdCard(value);
        // 必填性由 NotBlank 声明，避免公共算法绑定具体业务。
        return normalized == null || normalized.isEmpty() || VerificationUtil.parseIdCard(normalized) != null;
    }
}
