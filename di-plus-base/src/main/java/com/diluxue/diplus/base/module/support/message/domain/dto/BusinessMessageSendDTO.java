package com.diluxue.diplus.base.module.support.message.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.message.constant.BusinessMessageBusinessTypeEnum;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.common.swagger.SchemaEnum;
import com.diluxue.diplus.base.module.support.message.constant.BusinessMessageChannelEnum;
/**
 * 消息发送form
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
public class BusinessMessageSendDTO {

    /** 消息渠道，对应 {@link BusinessMessageChannelEnum}。 */
    @SchemaEnum(value = BusinessMessageChannelEnum.class, desc = "消息渠道")
    @NotNull(message = "消息渠道不能为空")
    private Integer messageChannel;

    /** 消息业务类型，对应 {@link BusinessMessageBusinessTypeEnum}。 */
    @NotNull(message = "业务类型不能为空")
    private Integer businessType;

    /** 接收者类型，对应 {@link UserTypeEnum}。 */
    @SchemaEnum(value = UserTypeEnum.class, desc = "接收者类型")
    @NotNull(message = "接收者类型不能为空")
    private Integer receiverUserType;

    /** 接收者用户标识。 */
    @Schema(description = "接收者id")
    @NotNull(message = "接收者id不能为空")
    @SerializeAsString
    private Long receiverUserId;

    /** 非空消息标题。 */
    @Schema(description = "标题")
    @NotBlank(message = "标题")
    private String title;

    /** 非空消息正文。 */
    @Schema(description = "内容")
    @NotBlank(message = "内容")
    private String content;

    /**
     * 相关业务id | 可选
     */
    @SerializeAsString
    private Long dataId;

}
