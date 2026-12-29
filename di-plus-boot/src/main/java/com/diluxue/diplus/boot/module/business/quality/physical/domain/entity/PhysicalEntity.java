package com.diluxue.diplus.boot.module.business.quality.physical.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.RequiredArgsConstructor;

/** 一次独立物测只对应一个受控来源。明细与单头同版本、同事务。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "quality_physical", autoResultMap = true)
public class PhysicalEntity extends BaseEntity implements PageDesignService.Row {
    /** 仅用于通用动态列工作簿，实际存储由页面设计服务负责。 */
    @TableField(exist = false)
    private Map<String, List<String>> extensions;
    /** 单据主键。 */
    @TableId
    private Long id;
    /** 统一编号。 */
    private String number;
    /** 送检建档部门。 */
    private Long departmentId;
    /** 来源类型，见 {@link Source}。 */
    private String sourceType;
    /** 采购、送货、检验、入库主键，或生产订单色行、制单配码的真实明细键。 */
    private Long sourceId;
    /** 原单版本，转单及审核时核对。 */
    private Integer sourceVersion;
    /** 送检时的来源编号及配码。 */
    private String sourceNumber;
    /** 报告状态，见 {@link State}。 */
    private String status;
    /** 项目实测，行权限和扩展在服务层处理。 */
    @TableField(typeHandler = JacksonTypeHandler.class)
    private List<Test> tests;
    /** 项目均满足上下限才合格，未测完留空。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Boolean passed;
    /** 送检说明。 */
    private String remark;
    /** 关联的预缩盘点单。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long countId;
    /** 单据并发版本。 */
    @Version
    private Integer version;

    /** 受支持且具备独立权限校验的单据来源。 */
    @RequiredArgsConstructor
    public enum Source {
        FabricPurchase("面料采购明细"), AccessoryPurchase("辅料采购明细"),
        FabricDelivery("面料送货"), AccessoryDelivery("辅料送货"), FabricQuality("面料检验"),
        AccessoryQuality("辅料检验"), Inbound("采购入库"), MpsLine("成品制单配码"), OrderColor("生产订单色行");
        /** 导出中文类型。 */
        public final String title;
    }

    /** 待转、报告与审核共用一个状态，不能同时关闭和送审。 */
    @RequiredArgsConstructor
    public enum State {
        WAIT("待转"), RETURNED("已退回"), CLOSED("已关闭"), DRAFT("待检测"),
        SUBMITTED("已提交"), APPROVED("已审核"), VOID("已作废");
        /** 导出中文状态。 */
        public final String title;
    }

    /** 受控存储的理化实测项目。扩展列只通过统一设计服务读取和写入。 */
    @Data
    public static class Test implements DetailColumn {
        /** 服务端分配的行主键。 */
        @SerializeAsString
        private Long rowKey;
        /** 统一明细读取接口 -> 返回同一稳定行主键。 */
        @JsonIgnore
        public Long getId() {
            return rowKey;
        }
        /** 检测项目名称。 */
        private String testName;
        /** 默认项目来自检验参数，仅用于内部追溯，不接受客户端指定。 */
        @SerializeAsString
        private Long criterionId;
        /** 取值时的项目版本。后续在报告中调整界限不回写参数。 */
        private Integer criterionVersion;
        /** 最小允许值，含端点。 */
        private BigDecimal lowerLimit;
        /** 最大允许值，含端点。 */
        private BigDecimal upperLimit;
        /** 实测值，允许负缩水率。 */
        private BigDecimal measured;
        /** 本项目关联的报告图片文件键。 */
        private List<Long> reportImages;
        /** 当前事务提交的扩展值，不写入业务 JSON。 */
        @JsonIgnore
        private Map<String, List<String>> rowExtensions;
    }
}
