package com.diluxue.diplus.base.module.support.message.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.module.support.message.constant.BusinessMessageTemplateEnum;

import java.util.List;
import java.util.Map;

/**
 * 消息发送form
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
public class BusinessMessageTemplateSendDTO {
    /** 已登记消息模板，对应 {@link BusinessMessageTemplateEnum}。 */
    @NotNull(message = "消息子类型不能为空")
    private BusinessMessageTemplateEnum messageTemplateEnum;

    /** 接收者类型，对应 {@link UserTypeEnum}。 */
    @NotNull(message = "接收者类型不能为空")
    private UserTypeEnum receiverUserType;

    /** 单个消息接收者主键。 */
    @NotNull(message = "接收者id不能为空")
    @SerializeAsString
    private Long receiverUserId;

    /** 历史模板请求的接收者集合。 */
    @Schema(description = "接收者id")
    @NotEmpty(message = "接收者id不能为空")
    @SerializeElementsAsString
    private List<Long> receiverUserIdList;

    /**
     * 相关业务id | 可选
     * 仅保留业务关联，不用于页面跳转
     */
    @SerializeAsString
    private Long dataId;

    /**
     * 消息参数 | 可选
     * 例：订单号：【{orderId}】{time}所提交的对账单被作废，请核实信息重新提交~
     * {orderId} {time} 就是消息的参数变量
     * 发送消息时 需要在map中放入k->orderId k->time
     */
    private Map<String, Object> contentParam;
}
