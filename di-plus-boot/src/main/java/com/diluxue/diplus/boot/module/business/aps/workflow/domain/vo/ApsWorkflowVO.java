package com.diluxue.diplus.boot.module.business.aps.workflow.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.entity.ApsWorkflowEntity;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 排产档案生产流程主档列表、详情、行结构与工作簿共用视图对象，定义 {@code apsWorkflow} 完整字段权限目录。
 *
 * <p>包含 9 项主档可写字段、4 项明细父组可写权限（{@code rows}、{@code calculations}、{@code terms}、
 * {@code children}）及 4 项只读审计字段；主档同时承载平铺的 {@code children} 与 {@code terms} 列表，
 * 以兼容 {@code PageWorkbook} 对四组明细动态列的导出与草稿导入。</p>
 *
 * @author lzl
 * @since 2026/12/28
 */
@Data
@FieldResource(value = ApsWorkflowEntity.RESOURCE, name = "生产流程", purpose = FieldResource.Purpose.OUTPUT)
public class ApsWorkflowVO implements UserService.AuditRow, PageDesignService.Row {

    /** 主键 ID（定位属性，不单独授权）。 */
    @Schema(description = "主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 乐观锁版本号（空流程同样返回当前版本）。 */
    @Schema(description = "乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 已授权主档动态字段值映射。 */
    @Schema(description = "动态字段值")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String, List<String>> extensions;

    /** 流程名称（必填，公司内唯一）。 */
    @Schema(description = "流程名称")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "流程名称", editable = true, order = 1)
    private String name;

    /**
     * 适用订单类型（0 订单流程、1 样板流程、2 面料生产订单流程）。
     *
     * @see ApsWorkflowEntity.OrderType
     */
    @Schema(description = "适用订单类型")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "适用订单类型", editable = true, order = 2)
    private Integer orderType;

    /**
     * 倒排依据（0 出厂日期、1 交货日期）。
     *
     * @see ApsWorkflowEntity.ReverseDateType
     */
    @Schema(description = "倒排依据")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "倒排依据", editable = true, order = 3)
    private Integer reverseDateType;

    /**
     * 开始日期算法（0 减准备和生产周期、1 只减准备周期）。
     *
     * @see ApsWorkflowEntity.StartDateCalc
     */
    @Schema(description = "开始日期算法")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开始日期算法", editable = true, order = 4)
    private Integer startDateCalc;

    /** 订单类别（关联字典 {@code order_class}）。 */
    @Schema(description = "订单类别")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "订单类别", editable = true, order = 5)
    private String orderClass;

    /** 订单类别字典名称回显（与 {@code orderClass} 共用查看权）。 */
    @Schema(description = "订单类别名称")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "orderClass")
    private String orderClassName;

    /**
     * 单据标签（0 首单、1 返单）。
     *
     * @see ApsWorkflowEntity.BillTag
     */
    @Schema(description = "单据标签")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单据标签", editable = true, order = 6)
    private Integer billTag;

    /**
     * 汇报方式（1 按节点顺序、2 不限顺序）。
     *
     * @see ApsWorkflowEntity.ReportType
     */
    @Schema(description = "汇报方式")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "汇报方式", editable = true, order = 7)
    private Integer reportType;

    /**
     * 正排依据（1 开单日期、2 预计上线日、3 审核时间）。
     *
     * @see ApsWorkflowEntity.ForwardDateType
     */
    @Schema(description = "正排依据")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "正排依据", editable = true, order = 8)
    private Integer forwardDateType;

    /**
     * 延期天数口径（1 最新日期、2 最早日期）。
     *
     * @see ApsWorkflowEntity.DelayDayType
     */
    @Schema(description = "延期天数口径")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "延期天数口径", editable = true, order = 9)
    private Integer delayDayType;

    /** 流程节点明细行列表（定义 {@code apsWorkflow.rows} 父组权限）。 */
    @Schema(description = "流程节点列表")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "流程节点", editable = true, order = 10)
    private List<ApsWorkflowRowVO> rows;

    /** 推算目标列表（定义 {@code apsWorkflow.calculations} 父组权限）。 */
    @Schema(description = "推算目标列表")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "推算目标", editable = true, order = 11)
    private List<ApsWorkflowCalculationVO> calculations;

    /** 推算参与项平铺列表（定义 {@code apsWorkflow.terms} 父组权限并供明细工作簿直接读取）。 */
    @Schema(description = "推算参与项列表")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "推算参与项", editable = true, order = 12)
    private List<ApsWorkflowCalculationVO.Term> terms;

    /** 流程子节点平铺列表（定义 {@code apsWorkflow.children} 父组权限并供明细工作簿直接读取）。 */
    @Schema(description = "流程子节点列表")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "流程子节点", editable = true, order = 13)
    private List<ApsWorkflowRowVO.Child> children;

    /** 创建人 ID（仅超级管理员详情且有查看权时保留，普通视图由 {@code UserService.fillAuditNames} 清除）。 */
    @Schema(description = "创建人 ID")
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 14)
    private Long createBy;

    /** 创建人姓名（映射 {@code createBy} 只读查看权）。 */
    @Schema(description = "创建人姓名")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    /** 创建时间（只读审计字段）。 */
    @Schema(description = "创建时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 15)
    private LocalDateTime createTime;

    /** 更新人 ID（仅超级管理员详情且有查看权时保留）。 */
    @Schema(description = "更新人 ID")
    @SerializeAsString
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 16)
    private Long updateBy;

    /** 更新人姓名（映射 {@code updateBy} 只读查看权）。 */
    @Schema(description = "更新人姓名")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 更新时间（只读审计字段）。 */
    @Schema(description = "更新时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 17)
    private LocalDateTime updateTime;
}
