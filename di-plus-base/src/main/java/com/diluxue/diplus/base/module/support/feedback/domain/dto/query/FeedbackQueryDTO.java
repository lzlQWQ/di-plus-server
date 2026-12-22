package com.diluxue.diplus.base.module.support.feedback.domain.dto.query;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import com.diluxue.diplus.base.common.domain.PageParam;
import org.hibernate.validator.constraints.Length;

import java.time.LocalDate;

/**
 * 意见反馈 查询
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
@PageParam.Headers(value = {"id", "feedbackContent", "feedbackAttachment", "userName", "userType", "createTime"})
public class FeedbackQueryDTO extends PageParam {

    @Schema(description = "搜索词")
    @Length(max = 25, message = "搜索词最多25字符")
    private String searchWord;

    @Schema(description = "开始时间", example = "2021-02-14")
    private LocalDate startDate;

    @Schema(description = "截止时间", example = "2022-10-15")
    private LocalDate endDate;
}
