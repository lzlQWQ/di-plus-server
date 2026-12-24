package com.diluxue.diplus.base.constant;

/**
 * redis key 常量类
 *
 * @author lzl
 * @date 2026-08-19
 */
public class RedisKeyConst {
    /** 模板应用在 Redis 中的固定根命名空间。 */
    public static final String APPLICATION_NAMESPACE = "di-plus";
    /** 管理员特殊会话索引；业务键为真实账号标识。 */
    public static final String SPECIAL_SESSIONS = "auth:admin:special-sessions:";

    /** 账号登录缓存代次键前缀，完整形态为 {项目}:{环境}:login-generation:{id}。 */
    public static final String LOGIN_GENERATION = "login-generation:";

    public static final String SEPARATOR = ":";

    public static class Support {

        public static final String FILE_PRIVATE_VO = "file:private:";

        public static final String SERIAL_NUMBER_LAST_INFO = "serial-number:last-info";

        public static final String SERIAL_NUMBER = "serial-number:";

        public static final String CAPTCHA = "auth:admin:captcha:login:";

        public static final String LOGIN_VERIFICATION_CODE = "auth:admin:verification-code:login:";

        /** 业务工单唯一单号占位键前缀，value 无语义仅为占位。 */
        public static final String BIZ_NO = "biz-no:";

        /** 防重前缀，网页后接 {userId}:{servletPath}，开放平台后接 api:{accountId}:{requestId}。 */
        public static final String REPEAT_SUBMIT = "repeat-submit:";

    }
}
