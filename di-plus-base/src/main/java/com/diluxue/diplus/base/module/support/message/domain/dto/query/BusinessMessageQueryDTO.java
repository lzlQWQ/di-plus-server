package com.diluxue.diplus.base.module.support.message.domain.dto.query;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.swagger.SchemaEnum;
import com.diluxue.diplus.base.common.validator.enumeration.CheckEnum;
import com.diluxue.diplus.base.module.support.message.constant.BusinessMessageChannelEnum;
import org.hibernate.validator.constraints.Length;

import java.time.LocalDate;

/**
 * 消息查询form
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
@PageParam.Headers(value = {"businessType", "messageChannel", "title", "content", "receiverUserName", "readFlag", "readTime", "createTime"})
public class BusinessMessageQueryDTO extends PageParam {
    /** 按标题或正文检索的关键词。 */
    @Schema(description = "搜索词")
    @Length(max = 50, message = "搜索词最多50字符")
    private String searchWord;

    /** 消息渠道。 @see BusinessMessageChannelEnum */
    @SchemaEnum(value = BusinessMessageChannelEnum.class)
    @CheckEnum(value = BusinessMessageChannelEnum.class, message = "消息渠道")
    private Integer messageChannel;

    /** 按阅读状态筛选。 */
    @Schema(description = "是否已读")
    private Boolean readFlag;

    /** 包含边界的起始日期。 */
    @Schema(description = "查询开始时间")
    private LocalDate startDate;

    /** 包含边界的结束日期。 */
    @Schema(description = "查询结束时间")
    private LocalDate endDate;

    /** 接收者主键，个人查询会被服务覆盖。 */
    @Schema(description = "接收人")
    @SerializeAsString
    private Long receiverUserId;

    /** 接收者类型，个人查询会被服务覆盖。 */
    @Schema(description = "接收人类型")
    private Integer receiverUserType;
}
