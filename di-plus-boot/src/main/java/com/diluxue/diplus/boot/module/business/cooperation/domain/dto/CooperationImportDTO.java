package com.diluxue.diplus.boot.module.business.cooperation.domain.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/**
 * 外协单据导入原文。关联列只接收用户能看到的标签或业务编码。
 * @author Codex
 * @since 2026/12/28
 */
@Getter
@Setter
public class CooperationImportDTO {
    /** 分组号。 */
    @Size(max = 100, message = "分组号过长")
    private String groupKey;

    /** 开单日期。 */
    @NotBlank(message = "开单日期必填")
    @Size(max = 1000, message = "开单日期过长")
    private String date;

    /** 供应商，不接收系统主键。 */
    @Size(max = 1000, message = "供应商过长")
    private String supplierId;

    /** 加工厂，不接收系统主键。 */
    @Size(max = 1000, message = "加工厂过长")
    private String factoryId;

    /** 交期。 */
    @Size(max = 1000, message = "交期过长")
    private String dueDate;

    /** 生产单号，不接收系统主键。 */
    @Size(max = 1000, message = "生产单号过长")
    private String productionId;

    /** 制单号，仅接受本生产订单的已审来源。 */
    @Size(max = 100, message = "制单号过长")
    private String mpsId;

    /** 外发工序，不接收系统主键。 */
    @Size(max = 1000, message = "外发工序过长")
    private String processId;

    /** 跟单员姓名，不接收系统主键。 */
    @Size(max = 1000, message = "跟单员姓名过长")
    private String employeeId;

    /** 合同条款，不接收系统主键。 */
    @Size(max = 1000, message = "合同条款过长")
    private String contractId;

    /** 其他费用。 */
    @Size(max = 1000, message = "其他费用过长")
    private String extraFee;

    /** 来源单号，不接收系统主键。 */
    @Size(max = 1000, message = "来源单号过长")
    private String sourceId;

    /** 仓库，不接收系统主键。 */
    @Size(max = 1000, message = "仓库过长")
    private String warehouseId;

    /** 备注。 */
    @Size(max = 1000, message = "备注过长")
    private String remark;

    /** 行类型。 */
    @NotBlank(message = "行类型必填")
    @Size(max = 1000, message = "行类型过长")
    private String lineType;

    /** 来源明细，不接收系统主键。 */
    @Size(max = 1000, message = "来源明细过长")
    private String sourceLineId;

    /** 生产明细，不接收系统主键。 */
    @Size(max = 1000, message = "生产明细过长")
    private String productionLineId;

    /** 款号，不接收系统主键。 */
    @Size(max = 1000, message = "款号过长")
    private String styleId;
    /** 货品规格，使用授权的完整标签。 */
    @Size(max = 1000, message = "货品规格过长")
    private String skuId;

    /** PO。 */
    @Size(max = 1000, message = "PO过长")
    private String po;

    /** 颜色。 */
    @Size(max = 1000, message = "颜色过长")
    private String color;

    /** 尺码。 */
    @Size(max = 1000, message = "尺码过长")
    private String size;

    /** 物料编码，不接收系统主键。 */
    @Size(max = 1000, message = "物料编码过长")
    private String materialId;

    /** 规格。 */
    @Size(max = 1000, message = "规格过长")
    private String spec;

    /** 库存批次，不接收系统主键。 */
    @Size(max = 1000, message = "库存批次过长")
    private String stockId;

    /** 入库仓下的库位编码或完整名称。 */
    @Size(max = 1000, message = "入库库位过长")
    private String binId;

    /** 用料核销行中单列的损耗。 */
    @Size(max = 1000, message = "损耗数量过长")
    private String lossQuantity;

    /** 数量。 */
    @NotBlank(message = "数量必填")
    @Size(max = 1000, message = "数量过长")
    private String quantity;

    /** 实收匹数独立于件数，空值不推测。 */
    @Size(max = 19, message = "实收匹数过长")
    private String rollCount;

    /** 联动销售出库客户。 */
    @Size(max = 1000, message = "关联名称过长")
    private String customerId;

    /** 单价。 */
    @Size(max = 1000, message = "单价过长")
    private String price;

    /** 明细备注。 */
    @Size(max = 1000, message = "明细备注过长")
    private String lineRemark;

    /** 单头动态字段。 */
    @Size(max = 32767, message = "单头动态字段过长")
    private String extensions;

    /** 明细动态字段。 */
    @Size(max = 32767, message = "明细动态字段过长")
    private String rowExtensions;

    /** 执行流程：识别模板契约之外的属性 -> 拒绝伪造系统字段。 */
    @JsonAnySetter
    public void rejectUnknown(String key, Object value) {
        throw new IllegalArgumentException("导入字段未在模板中登记");
    }
}
