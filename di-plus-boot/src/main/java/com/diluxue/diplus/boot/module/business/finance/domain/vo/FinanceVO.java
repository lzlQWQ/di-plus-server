package com.diluxue.diplus.boot.module.business.finance.domain.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonValue;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 对外使用经权限裁剪的入口专属投影，未授权的属性不生成键。
 * @author DiPlus
 * @since 2026/12/28
 */
public record FinanceVO(@JsonValue Map<String,Object> fields) {
    /** 来源行展示标签包含行序，原额与可用额保留十进制文本。sourceDocumentId 仅供管理端按单头读取扩展列。 */
    public record Origin(String sourceType, String sourceId, String sourceLabel, Integer sourceVersion,
                         String sourceAmount, String sourceRemaining,
                         @JsonInclude(JsonInclude.Include.NON_EMPTY) String installmentDates,
                         @Schema(hidden = true) @JsonProperty(access = JsonProperty.Access.READ_ONLY)
                         @JsonInclude(JsonInclude.Include.NON_NULL) String sourceDocumentId) {
        /** 单头来源使用原主键 -> 仅按授权回填采购分期，不额外公开关联键。 */
        public Origin(String sourceType, String sourceId, String sourceLabel, Integer sourceVersion,
                      String sourceAmount, String sourceRemaining, String installmentDates) {
            this(sourceType, sourceId, sourceLabel, sourceVersion, sourceAmount, sourceRemaining, installmentDates, null);
        }

        /** 非采购候选、不可见或未配置分期时不输出该列。 */
        public Origin(String sourceType, String sourceId, String sourceLabel, Integer sourceVersion,
                      String sourceAmount, String sourceRemaining) {
            this(sourceType, sourceId, sourceLabel, sourceVersion, sourceAmount, sourceRemaining, null);
        }
    }

    /** 已授权记录及总数。 */
    public record Listing(long total, List<FinanceVO> list) {}

    /** 经财务单与来源两侧授权的默认凭证科目。 */
    public record Subject(String subjectId, String subjectName) {}

    /** 双向核销记录和当前单据可用额。 */
    public record MatchPage(Integer version, String remaining, List<Match> list) {}

    /** 金额与主键按精确字符串传输。候选只返回目标和双边版本。 */
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    public record Match(String id, Integer version,
                        String sourceId, String sourceKind, String sourceNumber, Integer sourceVersion,
                        String targetId, String targetKind, String targetNumber, Integer targetVersion,
                        String amount, String sourceRemaining, String remaining, String status, String remark,
                        LocalDateTime createTime, LocalDateTime updateTime) {}

    /** 受控操作摘要，禁止附带操作者主键、价格、备注及变更前后原文。 */
    public record History(LocalDateTime occurTime, String operation) {}
}
