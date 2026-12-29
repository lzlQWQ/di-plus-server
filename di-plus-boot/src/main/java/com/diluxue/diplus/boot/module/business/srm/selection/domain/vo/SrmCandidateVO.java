package com.diluxue.diplus.boot.module.business.srm.selection.domain.vo;

import java.util.List;
import java.time.LocalDateTime;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

/**
 * 多来源选商交集与冲突，候选权限按档案身份和原业务字段单独复核。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@AllArgsConstructor
public class SrmCandidateVO {
    /** 当前场景启用。 */
    private boolean enabled;

    /** 强制确认提示。 */
    private boolean strict;

    /** 可见候选交集。 */
    private List<Candidate> candidates;

    /** 无交集时逐行说明。 */
    private List<String> conflicts;

    /** 仅经原档案与分类权限校验后组装，未取得网址查看权时不赋值。 */
    @Data
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class Candidate {
        /** 供方档案。 */
        @SerializeAsString
        private Long archiveId;

        /** 供方编码。 */
        private String code;

        /** 供方名称。 */
        private String name;

        /** 联系网址。 */
        private String website;

        /** 最弱等级。 */
        private String grade;

        /** 存在受限行。 */
        private boolean limited;

        /** 存在正式合作低等级行。 */
        private boolean warning;

        /** 所有行按顺序生成的复核摘要。 */
        private String stamp;

        /** 逐行依据。 */
        private List<Line> lines;
    }

    /** 逐类投影，内部版本仅用于比对和保存历史，不随页面返回。 */
    @Data
    @NoArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class Line {
        /** 当前状态生效时间，受组合时间字段保护。 */
        private LocalDateTime stateTime;

        /** 当前限制合作的已批申请理由，仅申请可见时返回。 */
        private String restrictionReason;

        /** 单据行次。 */
        private Integer lineNo;

        /** 物料档案。 */
        @SerializeAsString
        private Long itemId;

        /** 规范分类标识。 */
        @SerializeAsString
        private Long categoryId;

        /** 主类。 */
        private String mainName;

        /** 一级分类。 */
        private String firstName;

        /** 二级分类。 */
        private String categoryName;

        /** 当前生效等级。 */
        private String grade;

        /** 合作状态。 */
        private String state;

        /** 当前定级依据。 */
        private String explanation;

        /** 本行复核摘要。 */
        private String stamp;

        /** 供方档案。 */
        @JsonIgnore
        @SerializeAsString
        private Long archiveId;

        /** 供方编码。 */
        @JsonIgnore
        private String code;

        /** 供方名称。 */
        @JsonIgnore
        private String name;

        /** 供方网址。 */
        @JsonIgnore
        private String website;

        /** 生效规则。 */
        @JsonIgnore
        @SerializeAsString
        private Long ruleId;

        /** 原节点。 */
        @JsonIgnore
        @SerializeAsString
        private Long nodeId;

        /** 评分版本。 */
        @JsonIgnore
        private Integer scoreVersion;

        /** 组合版本。 */
        @JsonIgnore
        private Integer relationVersion;
    }
}
