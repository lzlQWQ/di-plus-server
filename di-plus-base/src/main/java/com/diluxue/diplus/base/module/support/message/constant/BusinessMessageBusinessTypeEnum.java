package com.diluxue.diplus.base.module.support.message.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 消息业务分类；编码仅接受已登记项目。 @author lzl @since 2026/09/22
 */
@Getter
@AllArgsConstructor
public enum BusinessMessageBusinessTypeEnum implements BaseEnum {
    /**
     * 手工及历史未分类消息。
     */
    GENERAL(0, "通用消息"),
    /** 订单任务站内提醒，跳转后重新校验任务权限。 */
    ORDER_TASK(1, "订单任务"),
    /** 仅供收件人查阅抄送列表，不能据此获得审核或原单权限。 */
    APPROVAL_COPY(2, "订单审批抄送"),
    /** 经办人按权限查看当前已催复采购行，不携带原单或人员信息。 */
    PURCHASE_REMINDER(3, "采购站内催复");
    /**
     * 稳定持久化编码。
     */
    private final Integer value;
    /**
     * 面向用户的业务名称。
     */
    private final String desc;

    /**
     * 按精确编码解析。执行流程：遍历登记项 -> 匹配返回，否则返回空。 @param value 编码 @return 已定义类型或空
     */
    public static BusinessMessageBusinessTypeEnum fromValue(Integer value) {
        // 仅匹配已定义项，不能凭号段接受未知类型。
        for (BusinessMessageBusinessTypeEnum type : values()) {
            // 比较稳定枚举编码。
            if (type.value.equals(value)) {
                return type;
            }
        }
        return null;
    }
}
