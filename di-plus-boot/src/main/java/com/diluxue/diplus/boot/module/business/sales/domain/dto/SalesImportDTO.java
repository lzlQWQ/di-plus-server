package com.diluxue.diplus.boot.module.business.sales.domain.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * 销售订单导入原文。单头只在每组首行必填，逐行保留条码前导零及用户输入精度。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Getter
@Setter
public class SalesImportDTO {
    /** 仅用于本次文件合单，留空逐行创建。 */
    @Size(max = 100, message = "分组号过长")
    private String groupKey;
    /** 开单日期。 */
    @Size(max = 10, message = "开单日期过长")
    private String date;
    /** 授权范围内唯一的客户名称。 */
    @Schema(description = "填写完整客户名称，系统按授权范围反查，不填主键")
    @Size(max = 500, message = "客户名称过长")
    private String customerId;
    /** 店铺。 */
    @Size(max = 120, message = "店铺过长")
    private String shop;
    /** 交货日期。 */
    @Size(max = 10, message = "交货日期过长")
    private String dueDate;
    /** 单头备注。 */
    @Size(max = 500, message = "备注过长")
    private String remark;
    /** 单头动态字段。 */
    @Size(max = 32767, message = "单头动态字段过长")
    private String extensions;
    /** 授权范围内唯一的款色码条码。 */
    @Schema(description = "填写规格条码原文，保留前导零，不填主键")
    @NotBlank(message = "规格条码必填")
    @Size(max = 500, message = "规格条码过长")
    private String skuId;
    /** PO 保留原文。 */
    @Size(max = 100, message = "PO 过长")
    private String po;
    /** 订单数量。 */
    @NotBlank(message = "订单数量必填")
    @Size(max = 30, message = "订单数量过长")
    private String quantity;
    /** 销售单价可选，留空时由销售单服务默认零。 */
    @Size(max = 30, message = "销售单价过长")
    private String price;
    /** 明细备注。 */
    @Size(max = 500, message = "明细备注过长")
    private String lineRemark;
    /** 明细动态字段。 */
    @Size(max = 32767, message = "明细动态字段过长")
    private String rowExtensions;

    /** 执行流程：拒绝额外属性 -> 防止纠错时夹带单号、主键、状态或金额。 */
    @JsonAnySetter
    public void rejectUnknown(String key, Object value) {
        // 不回显输入值。
        throw new IllegalArgumentException("销售订单导入字段未在模板中登记");
    }
}
