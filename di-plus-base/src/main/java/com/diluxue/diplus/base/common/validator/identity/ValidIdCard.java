package com.diluxue.diplus.base.common.validator.identity;

import com.diluxue.diplus.base.common.util.VerificationUtil;
import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.*;

/**
 * 居民身份证格式约束；空值交给业务必填注解。
 * @author Codex
 * @since 2026/09/16
 */
@Documented
@Constraint(validatedBy = IdCardValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.ANNOTATION_TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidIdCard {
    /** @return 不含原始号码的统一错误提示 */
    String message() default VerificationUtil.ID_CARD_MESSAGE;
    /** @return 约束所属分组 */
    Class<?>[] groups() default {};
    /** @return 校验元数据载荷 */
    Class<? extends Payload>[] payload() default {};
}
