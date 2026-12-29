package com.diluxue.diplus.boot.module.business.srm.selection.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import java.time.LocalDateTime;
import lombok.Data;
import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;

/**
 * 选商受控导出，排除人员及业务关联主键。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = "srmSelection", purpose = FieldResource.Purpose.EXPORT)
public class SrmSelectionExcelVO {
    /** 选商场景。 */
    @ExcelProperty("选商场景")
    @FieldProperty
    private String scene;

    /** 选商事件。 */
    @ExcelProperty("选商事件")
    @FieldProperty
    private String event;

    /** 来源编号。 */
    @ExcelProperty("来源编号")
    @FieldProperty
    private String sourceNo;

    /** 物料编码。 */
    @ExcelProperty("物料编码")
    @FieldProperty
    private String itemCode;

    /** 物料名称。 */
    @ExcelProperty("物料名称")
    @FieldProperty
    private String itemName;

    /** 供方编码。 */
    @ExcelProperty("供方编码")
    @FieldProperty
    private String archiveCode;

    /** 供方名称。 */
    @ExcelProperty("供方名称")
    @FieldProperty
    private String archiveName;

    /** 主分类。 */
    @ExcelProperty("主分类")
    @FieldProperty
    private String mainName;

    /** 一级分类。 */
    @ExcelProperty("一级分类")
    @FieldProperty
    private String firstName;

    /** 二级分类。 */
    @ExcelProperty("二级分类")
    @FieldProperty
    private String categoryName;

    /** 生效等级。 */
    @ExcelProperty("生效等级")
    @FieldProperty
    private String grade;

    /** 合作状态。 */
    @ExcelProperty("合作状态")
    @FieldProperty
    private String state;

    /** 选择人。 */
    @ExcelProperty("选择人")
    @FieldProperty
    private String operatorName;

    /** 选择部门。 */
    @ExcelProperty("选择部门")
    @FieldProperty
    private String departmentName;

    /** 发生或统计时间。 */
    @ExcelProperty("发生或统计时间")
    @FieldProperty
    private LocalDateTime occurTime;

    /** 选用理由。 */
    @ExcelProperty("选用理由")
    @FieldProperty
    private String reason;

    /** 已确认。 */
    @ExcelProperty("已确认")
    @FieldProperty
    private String confirmed;

    /** 可选优质供方数。 */
    @ExcelProperty("可选优质供方数")
    @FieldProperty
    private Integer qualityCount;

    /** 异常说明。 */
    @ExcelProperty("异常说明")
    @FieldProperty
    private String exception;

    /** 评分版本。 */
    @ExcelProperty("评分版本")
    @FieldProperty
    private Integer scoreVersion;

    /** 重要性。 */
    @ExcelProperty("重要性")
    @FieldProperty
    private Integer importance;

    /** 有效选择数。 */
    @ExcelProperty("有效选择数")
    @FieldProperty
    private Integer totalCount;

    /** 未选优质数。 */
    @ExcelProperty("未选优质数")
    @FieldProperty
    private Integer missedCount;

    /** 可改善数。 */
    @ExcelProperty("可改善数")
    @FieldProperty
    private Integer improvableCount;

    /** 未定级数。 */
    @ExcelProperty("未定级数")
    @FieldProperty
    private Integer unratedCount;

    /** 未选比例。 */
    @ExcelProperty("未选比例")
    @FieldProperty
    private String ratio;

    /** 分类等级家数。 */
    @ExcelProperty("分类等级家数")
    @FieldProperty
    private Integer supplierCount;

    /** 跨类去重家数。 */
    @ExcelProperty("跨类去重家数")
    @FieldProperty
    private Integer uniqueCount;
}
