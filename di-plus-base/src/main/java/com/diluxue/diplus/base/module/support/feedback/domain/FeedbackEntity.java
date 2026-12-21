package com.diluxue.diplus.base.module.support.feedback.domain;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;

import com.diluxue.diplus.base.common.domain.BaseEntity;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 意见反馈 表
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
@NoArgsConstructor
@SuperBuilder
@TableName("feedback")
public class FeedbackEntity extends BaseEntity {
    /**
     * 主键
     */
    @TableId
    @SerializeAsString
    private Long id;

    /**
     * 反馈内容
     */
    private String feedbackContent;

    /**
     * 反馈附件
     */
    private String feedbackAttachment;

    /**
     * 创建人id
     */
    @SerializeAsString
    private Long userId;

    /**
     * 用户类型
     */
    private Integer userType;

    /**
     * 创建人姓名
     */
    private String userName;

    /**
     * 逻辑删除标记，0 表示有效，1 表示已删除。
     */
    private Integer deleted;

    /**
     * 更新时间
     */

    /**
     * 创建时间
     */
}
