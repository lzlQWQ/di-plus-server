package com.diluxue.diplus.boot.module.business.srm.selection.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.domain.PageParam;
import java.time.LocalDate;
import lombok.Data;
import lombok.EqualsAndHashCode;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.groups.Default;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * 选商事实历史与实时汇总筛选。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "srmSelection", value = {"archiveCode", "archiveName", "itemCode", "itemName",
        "sourceNo", "mainName", "firstName", "categoryName", "grade", "state"})
public class SrmSelectionQueryDTO extends PageParam {
    /** 查询报表。 */
    @NotNull(groups={Default.class,Filter.class})
    @Pattern(regexp="DETAIL|RATIO|DISTRIBUTION|PARTNERS|EXCEPTION|HISTORY",groups={Default.class,Filter.class})
    private String report;

    /** 封存版本，留空查询实时结果。不能据此跨报表或扩大原有来源范围。 */
    @SerializeAsString
    private Long editionId;

    /** 发生场景。 */
    @Pattern(regexp="MATERIAL|PURCHASE",groups={Default.class,Filter.class})
    private String scene;

    /** 比例分组。 */
    @Pattern(regexp="TOTAL|FIRST|CATEGORY",groups={Default.class,Filter.class})
    private String groupBy;

    /** 来源单据。 */
    @SerializeAsString
    private Long sourceId;

    /** 来源行。 */
    @SerializeAsString
    private Long lineId;

    /** 主分类。 */
    private String mainName;

    /** 一级分类。 */
    private String firstName;

    /** 二级分类。 */
    @SerializeAsString
    private Long categoryId;

    /** 事件发生时的二级分类全名，用于按原名精确下钻，防止同一分类更名后混入其他分组。 */
    private String categoryName;

    /** 供方档案。 */
    @SerializeAsString
    private Long archiveId;

    /** 生效等级。 */
    private String grade;

    /** 合作状态。 */
    private String state;

    /** 分类重要性。 */
    private Integer importance;

    /** 选择人部门。 */
    @SerializeAsString
    private Long departmentId;

    /** 业务起日。 */
    @DateTimeFormat(iso=DateTimeFormat.ISO.DATE)
    private LocalDate startDate;

    /** 业务止日含当天。 */
    @DateTimeFormat(iso=DateTimeFormat.ISO.DATE)
    private LocalDate endDate;
}
