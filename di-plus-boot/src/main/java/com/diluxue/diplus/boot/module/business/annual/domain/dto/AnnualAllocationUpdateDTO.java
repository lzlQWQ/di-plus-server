package com.diluxue.diplus.boot.module.business.annual.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import java.util.Map;
import lombok.Data;


/**
 * 企划分配的稀疏写入。已存在的明细须保留行主键或显式提交删除清单。
 * @author DiPlus
 * @since 2026/12/31
 */
@Data
public class AnnualAllocationUpdateDTO {
    /** 已有单据的主键。 */
    @Positive @SerializeAsString
    private Long id;
    /** 已有单据的版本。 */
    @PositiveOrZero
    private Integer version;
    /** 仅随导入后实际变动的已保存明细列传递，表示确认工作簿时的页面发布版本。 */
    @PositiveOrZero @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer rowImportRevision;
    /** 年度企划。 */
    @Positive @SerializeAsString
    private Long planId;
    /** 备注。 */
    @Size(max = 500) @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String remark;
    /** 所选已审企划的版本。 */
    @PositiveOrZero
    private Integer planVersion;
    /** 完整明细清单，未提交时保留原有行。 */
    @Size(min = 1, max = 50) @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<@NotNull @Valid Line> lines;
    /** 显式移除已核对的草稿行，不能用少交行隐式删除。 */
    @Size(max = 50) @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<@NotNull @Positive Long> removedIds;
    /** 仅提交本次有权编辑的公司扩展。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;

    /** 拒绝额外来源文字、状态、审计账号和主键替换。 */
    @JsonAnySetter
    public void unknown(String key, Object value) {
        throw new IllegalArgumentException("企划分配存在未定义字段");
    }

    /** 原始行由主单限定，新增行不得自带外部主键。 */
    @Data
    public static class Line {
        /** 原始行主键。 */
        @Positive @SerializeAsString
        private Long id;
        /** 企划额度行。 */
        @Positive @SerializeAsString
        private Long quotaId;
        /** 设计师。 */
        @Positive @SerializeAsString
        private Long designerId;
        /** 企划款名。 */
        @Size(max = 160) @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String itemName;
        /** 项目名称。 */
        @Size(max = 160) @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String projectName;
        /** 明细备注。 */
        @Size(max = 500) @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String lineRemark;
        /** 行级公司扩展值。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Map<String, List<String>> rowExtensions;
        /** 禁止把只读的来源标签或引用扩展写回。 */
        @JsonAnySetter
        public void unknown(String key, Object value) {
            throw new IllegalArgumentException("设计师分配行存在未定义字段");
        }
    }

    /** 仅针对一个已读取的版本执行状态动作。 */
    public record Action(@NotNull @Positive @SerializeAsString Long id, @NotNull @PositiveOrZero Integer version) {}

    /** 完整核对本批名额后一次生成，每个名额一款。 */
    public record Generate(@NotNull @Positive @SerializeAsString Long id, @NotNull @PositiveOrZero Integer version,
                           @NotNull @Size(min = 1, max = 50) List<@NotNull @Positive Long> lineIds) {}
}
