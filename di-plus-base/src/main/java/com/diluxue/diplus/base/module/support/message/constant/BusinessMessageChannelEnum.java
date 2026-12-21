package com.diluxue.diplus.base.module.support.message.constant;


import lombok.AllArgsConstructor;
import lombok.Getter;
import com.diluxue.diplus.base.common.enumeration.BaseEnum;


/**
 * 消息渠道
 *
 * @author lzl
 * @date 2026-08-19
 */
@Getter
@AllArgsConstructor
public enum BusinessMessageChannelEnum implements BaseEnum {

    /** 当前可新发的站内信渠道。 */
    MAIL(1, "站内信"),

    ;

    /** 持久化渠道编码。 */
    private final Integer value;

    /** 渠道中文名称。 */
    private final String desc;
}
