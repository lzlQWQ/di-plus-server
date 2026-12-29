package com.diluxue.diplus.boot.module.business.srm.selection.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import java.util.List;
import lombok.Data;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Pattern;

/**
 * 选商交集试算输入，物料和采购使用不同的分类来源。
 * @author Codex
 * @since 2026/12/29
 */
@Data
public class SrmCandidateQueryDTO {
    /** 入口场景。 */
    @NotNull
    @Pattern(regexp="MATERIAL|PURCHASE|BID")
    private String scene;

    /** 原物料节点。 */
    @SerializeAsString
    private Long materialCategoryId;

    /** 规范末级分类。 */
    @SerializeAsString
    private Long categoryId;

    /** 采购明细物料顺序。 */
    @Size(max=2000)
    @SerializeElementsAsString
    private List<@NotNull Long> itemIds;

    /** 可选的指定供方。 */
    @SerializeAsString
    private Long archiveId;

    /** 供方编码或名称。 */
    @Size(max=128)
    private String keyword;

    /** 最弱等级筛选。 */
    @Size(max=16)
    private String grade;

    /** 合作状态筛选。 */
    @Size(max=32)
    private String state;

    /** 组内排序字段。 */
    @Pattern(regexp="code|name|grade|state")
    private String sort;

    /** 组内倒序。 */
    private Boolean desc;
}
