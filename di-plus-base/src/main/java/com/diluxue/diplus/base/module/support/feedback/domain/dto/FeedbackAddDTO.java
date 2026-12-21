package com.diluxue.diplus.base.module.support.feedback.domain.dto;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import com.diluxue.diplus.base.common.json.deserializer.FileKeyVoDeserializer;
import com.diluxue.diplus.base.common.json.serializer.FileKeyVoSerializer;

/**
 * 意见反馈 添加表单
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
public class FeedbackAddDTO {

    @Schema(description = "反馈内容")
    @NotBlank(message = "反馈内容不能为空")
    private String feedbackContent;

    @Schema(description = "反馈图片")
    @JsonSerialize(using = FileKeyVoSerializer.class)
    @JsonDeserialize(using = FileKeyVoDeserializer.class)
    private String feedbackAttachment;

}
