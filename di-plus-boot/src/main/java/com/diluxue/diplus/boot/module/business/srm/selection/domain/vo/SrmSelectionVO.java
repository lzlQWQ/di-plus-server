package com.diluxue.diplus.boot.module.business.srm.selection.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 选商事件与统计的只读投影，人员主键不对外输出。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "srmSelection", name = "选商监控与等级分布", purpose = FieldResource.Purpose.OUTPUT, plain = "id")
public class SrmSelectionVO {
    /** 内部识别原档案的字段授权来源，永不对外输出。 */
    @JsonIgnore
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Boolean accessoryFlag;

    /** 事实主键。 */
    @SerializeAsString
    private Long id;

    /** 选商场景。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "选商场景", order = 1)
    private String scene;

    /** 选商事件。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "选商事件", order = 2)
    private String event;

    /** 来源单据。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源单据", order = 3)
    private Long sourceId;

    /** 来源编号。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源编号", order = 4)
    private String sourceNo;

    /** 来源行。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源行", order = 5)
    private Long lineId;

    /** 物料档案。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料档案", order = 6)
    private Long itemId;

    /** 物料编码。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料编码", order = 7)
    private String itemCode;

    /** 物料名称。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料名称", order = 8)
    private String itemName;

    /** 供方档案。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供方档案", order = 9)
    private Long archiveId;

    /** 供方编码。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供方编码", order = 10)
    private String archiveCode;

    /** 供方名称。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "供方名称", order = 11)
    private String archiveName;

    /** 规范末级标识。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规范末级标识", order = 12)
    private Long categoryId;

    /** 主分类。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "主分类", order = 13)
    private String mainName;

    /** 一级分类。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "一级分类", order = 14)
    private String firstName;

    /** 二级分类。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "二级分类", order = 15)
    private String categoryName;

    /** 生效等级。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生效等级", order = 16)
    private String grade;

    /** 合作状态。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "合作状态", order = 17)
    private String state;

    /** 选择人。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "选择人", order = 18)
    private String operatorName;

    /** 选择部门。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "选择部门", order = 19)
    private String departmentName;

    /** 发生或统计时间。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "发生或统计时间", order = 20)
    private LocalDateTime occurTime;

    /** 选用理由。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "选用理由", order = 21)
    private String reason;

    /** 已确认。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "已确认", order = 22)
    private Boolean confirmed;

    /** 可选优质供方数。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "可选优质供方数", order = 23)
    private Integer qualityCount;

    /** 异常说明。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "异常说明", order = 24)
    private String exception;

    /** 规则版本。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规则版本", order = 25)
    private Long ruleId;

    /** 评分版本。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "评分版本", order = 26)
    private Integer scoreVersion;

    /** 重要性。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "重要性", order = 27)
    private Integer importance;

    /** 有效选择数。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "有效选择数", order = 28)
    private Integer totalCount;

    /** 未选优质数。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "未选优质数", order = 29)
    private Integer missedCount;

    /** 可改善数。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "可改善数", order = 30)
    private Integer improvableCount;

    /** 未定级数。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "未定级数", order = 31)
    private Integer unratedCount;

    /** 未选比例。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "未选比例", order = 32)
    private String ratio;

    /** 分类等级家数。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "分类等级家数", order = 33)
    private Integer supplierCount;

    /** 跨类去重家数。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "跨类去重家数", order = 34)
    private Integer uniqueCount;
}
