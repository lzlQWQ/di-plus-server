package com.diluxue.diplus.base.module.support.message.constant;
import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.AllArgsConstructor;
import lombok.Getter;
/** 通用通知模板。 @author lzl @since 2026/09/22 */
@Getter
@AllArgsConstructor
public enum BusinessMessageTemplateEnum implements BaseEnum {
    /** 通用通知正文由调用方提供，接收者仍由共享服务验证。 */
    GENERAL(0, "通用通知", BusinessMessageBusinessTypeEnum.GENERAL, "${content}");
    /** 模板稳定编号。 */
    private final Integer value;
    /** 消息标题。 */
    private final String desc;
    /** 模板绑定的业务类型。 @see BusinessMessageBusinessTypeEnum */
    private final BusinessMessageBusinessTypeEnum businessType;
    /** 正文模板，参数由可信服务调用方提供。 */
    private final String content;
}
