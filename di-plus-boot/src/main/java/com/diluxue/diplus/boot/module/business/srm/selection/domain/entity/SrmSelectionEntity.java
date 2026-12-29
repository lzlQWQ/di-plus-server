package com.diluxue.diplus.boot.module.business.srm.selection.domain.entity;

import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.Version;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 只追加的选商事件，首存、变更、生效与反向事实独立留存。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("partner_srm_selection")
public class SrmSelectionEntity extends BaseEntity {
    /** 事实主键。 */
    @TableId
    private Long id;

    /** 选商场景。 */
    private String scene;

    /** 选商事件。 */
    private String event;

    /** 来源单据。 */
    private Long sourceId;

    /** 来源编号。 */
    private String sourceNo;

    /** 来源行。 */
    private Long lineId;

    /** 物料档案。 */
    private Long itemId;

    /** 物料编码。 */
    private String itemCode;

    /** 物料名称。 */
    private String itemName;

    /** 供方档案。 */
    private Long archiveId;

    /** 供方编码。 */
    private String archiveCode;

    /** 供方名称。 */
    private String archiveName;

    /** 规范末级标识。 */
    private Long categoryId;

    /** 主分类。 */
    private String mainName;

    /** 一级分类。 */
    private String firstName;

    /** 二级分类。 */
    private String categoryName;

    /** 生效等级。 */
    private String grade;

    /** 合作状态。 */
    private String state;

    /** 选择者与审核事件操作人分开记录。 */
    private Long operatorId;

    /** 选择人。 */
    private String operatorName;

    /** 选择部门。 */
    private String departmentName;

    /** 发生或统计时间。 */
    private LocalDateTime occurTime;

    /** 选用理由。 */
    private String reason;

    /** 已确认。 */
    private Boolean confirmed;

    /** 可选优质供方数。 */
    private Integer qualityCount;

    /** 异常说明。 */
    private String exception;

    /** 规则版本。 */
    private Long ruleId;

    /** 评分版本。 */
    private Integer scoreVersion;

    /** 订单公司。 */
    private Long companyId;

    /** 操作人部门。 */
    private Long departmentId;

    /** 来源建档部门。 */
    private Long sourceDepartmentId;

    /** 来源创建人。 */
    private Long sourceCreatorId;

    /** 辅料业务。 */
    private Boolean accessoryFlag;

    /** 来源版本。 */
    private Integer sourceVersion;

    /** 组合版本。 */
    private Integer relationVersion;

    /** 采购行单价。 */
    private BigDecimal price;

    /** 事件行版本。 */
    @Version
    private Integer version;
}
