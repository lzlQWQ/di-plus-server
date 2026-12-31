package com.diluxue.diplus.boot.module.business.product.item.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 款图或技术附件行审核凭据。与正文保存隔离，审核方向由受控路径决定。
 *
 * @author Codex
 * @since 2026/12/31
 */
@Data
public class ProductItemFileReviewDTO {

    /** 已保存的款号主键。 */
    @NotNull @Positive @SerializeAsString
    private Long id;

    /** 本次选择时的款号版本。 */
    @NotNull @PositiveOrZero
    private Integer version;

    /** 内建款须同时提供所属套装。 */
    @Positive @SerializeAsString
    private Long ownerSetId;

    /** 本款同一文件组中选中的行。 */
    @Valid @NotEmpty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<@NotNull FileReviewRow> rows;

    /** 审核接口不能夹带可编辑内容或调用方填写的状态。 */
    @JsonAnySetter
    public void rejectUnknown(String name, Object value) {
        throw new IllegalArgumentException("文件行审核请求含不支持的参数");
    }

    /** 同一文件可用于多个款号和资料组，必须在实际归属内匹配。 */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FileReviewRow {

        /** 款图必填图片关系主键，技术附件省略。 */
        @Positive @SerializeAsString
        @JsonSetter(nulls = Nulls.FAIL)
        private Long imageId;

        /** 原文件主键。 */
        @NotNull @Positive @SerializeAsString
        private Long fileId;

        /** 原关联行版本。 */
        @NotNull @PositiveOrZero
        private Integer version;

        /** 行审核不接收用途、排序、审计信息和扩展值。 */
        @JsonAnySetter
        public void rejectUnknown(String name, Object value) {
            throw new IllegalArgumentException("文件行含不支持的审核参数");
        }
    }
}
