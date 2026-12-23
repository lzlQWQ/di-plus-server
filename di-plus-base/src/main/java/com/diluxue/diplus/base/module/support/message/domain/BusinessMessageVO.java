package com.diluxue.diplus.base.module.support.message.domain;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.message.constant.BusinessMessageBusinessTypeEnum;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.common.swagger.SchemaEnum;
import com.diluxue.diplus.base.module.support.message.constant.BusinessMessageChannelEnum;

import java.time.LocalDateTime;

/**
 * 消息
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
public class BusinessMessageVO {
    /** 消息标识，以字符串传输。 */
    @SerializeAsString

    private Long id;

    /** 消息渠道，对应 {@link BusinessMessageChannelEnum}。 */
    @SchemaEnum(value = BusinessMessageChannelEnum.class)
    private Integer messageChannel;

    /** 消息业务类型，对应 {@link BusinessMessageBusinessTypeEnum}。 */
    private Integer businessType;

    /** 接收者类型，对应 {@link UserTypeEnum}。 */
    @SchemaEnum(value = UserTypeEnum.class)
    private Integer receiverUserType;

    /** 已核对账号类型、员工姓名权和范围的接收人。 */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String receiverUserName;

    /** 历史或当前业务关联标识，不驱动页面跳转。 */
    @Schema(description = "相关业务id")
    private String dataId;

    /** 展示标题。 */
    @Schema(description = "消息标题")
    private String title;

    /** 消息正文。 */
    @Schema(description = "消息内容")
    private String content;

    /** 当前是否已读。 */
    @Schema(description = "是否已读")
    private Boolean readFlag;

    /** 首次阅读时间。 */
    @Schema(description = "已读时间")
    private LocalDateTime readTime;

    /** 消息生成时间。 */
    @Schema(description = "创建时间")
    private LocalDateTime createTime;
}
