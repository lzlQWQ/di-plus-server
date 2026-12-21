package com.diluxue.diplus.base.module.support.message.domain;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.message.constant.BusinessMessageBusinessTypeEnum;

import com.diluxue.diplus.base.common.domain.BaseEntity;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.module.support.message.constant.BusinessMessageChannelEnum;

import java.time.LocalDateTime;

/**
 * 消息实体
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
@NoArgsConstructor
@SuperBuilder
@TableName("business_message")
public class BusinessMessageEntity extends BaseEntity {

    /** 消息雪花主键。 */
    @TableId
    @SerializeAsString
    private Long id;

    /**
     * 消息渠道
     *
     * @see BusinessMessageChannelEnum
     */
    private Integer messageChannel;

    /** 消息业务类型，对应 {@link BusinessMessageBusinessTypeEnum}。 */
    private Integer businessType;
    /**
     * 接收者类型
     *
     * @see UserTypeEnum
     */
    private Integer receiverUserType;

    /**
     * 接收者id
     */
    @SerializeAsString
    private Long receiverUserId;

    /**
     * 相关业务id
     */
    private String dataId;

    /**
     * 消息标题
     */
    private String title;

    /**
     * 消息内容
     */
    private String content;

    /**
     * 是否已读
     */
    private Boolean readFlag;

    /**
     * 已读时间
     */
    private LocalDateTime readTime;

    /**
     * 逻辑删除标记，0 表示有效，1 表示已删除。
     */
    private Integer deleted;


}
