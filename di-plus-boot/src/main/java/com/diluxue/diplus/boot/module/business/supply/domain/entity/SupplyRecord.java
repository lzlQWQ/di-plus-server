package com.diluxue.diplus.boot.module.business.supply.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.boot.module.business.supply.constant.InspectionType;
import com.diluxue.diplus.boot.module.business.supply.constant.InspectionSource;
import com.diluxue.diplus.boot.module.business.supply.constant.InboundMode;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 一次业务分批记录，来源及批次维度由服务端确定，实体不直接用作响应。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("supply_record")
public class SupplyRecord extends BaseEntity {
    /** 加工入库过账形成的内部物料批次，不能作为采购入库单直接修改。 */
    public static final String PROCESSED_LOT = "CooperationLot";

    /** 其他入库、调拨和卷匹登记生成的内部物料批次，来源行与批次共用主键。 */
    public static final String STOCK_LOT = "StockLot";

    /**
     * 判断是否为内部库存批次，避免将内部来源当成可直接编辑的供货单。
     * @param kind 供货记录类型
     * @return 加工入库或库存业务形成的内部批次返回真
     */
    public static boolean internalLot(String kind) {
        return PROCESSED_LOT.equals(kind) || STOCK_LOT.equals(kind);
    }

    /** 主键 */
    @TableId
    public Long id;
    /** 业务类型 */
    public String kind;
    /** 编号 */
    public String number;
    /** 状态 */
    public String status;
    /** 提交后仍为占量草稿，撤回前不可编辑。 */
    public Boolean submitted;
    /** 面料提交或审核时计算的扣分判定，撤回清空。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String scoreResult;
    /** 自动退单的原检验单，手工转单不会写入。 */
    public Long autoReturnOf;
    /** 建档部门 */
    public Long departmentId;
    /** 业务日期 */
    public LocalDate bizDate;
    /** 名称 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String name;
    /** 直属业务仓库，引用 basic_warehouse。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long warehouseId;
    /** 批次所在库位，引用 basic_location。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long binId;
    /** 科目类别 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String category;
    /** 采购单 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long purchaseOrderId;
    /** 采购明细 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long purchaseId;
    /** 批次 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String batch;
    /** 供应商卷码或辅料整框码，作为文本保留前导零。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String materialBarcode;
    /** 采购入库方式，空值按检验合格量转入。见 {@link InboundMode}。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String inboundMode;
    /** 财审独立于审核和过账，不能通过通用补丁直接改变。 */
    public Boolean financeChecked;
    /** 已审单卷复检转出的盘点单，只由专门动作写入。 */
    public Long inspectionCountId;
    /** 供应商送货卷号，同一采购明细内有效记录不能重复。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String rollNumber;
    /** 送货卷匹码，作废后也不重复使用。 */
    public String deliveryBarcode;
    /** 送货和收货实物数量中的赠量，不增加采购可收上限。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public BigDecimal giftQuantity;
    /** 送货图片只保留文件管理主键。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String deliveryImages;
    /** 审核并入库后签收的实际批次。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long signedLotId;
    /** 签收联动的调拨草稿，撤签时按主键和初始版本撤销。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long signedTransferId;
    /** 代工厂直送领料草稿，不能与调拨重复占用同一批。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long signedIssueId;
    /** 供应商原送货单号。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String supplierNo;
    /** 送货毛重，单位千克。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public BigDecimal grossWeight;
    /** 送货净重，单位千克。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public BigDecimal netWeight;
    /** 数量 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public BigDecimal quantity;
    /** 来源单据 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long sourceId;
    /** 检验来源，见 {@link InspectionSource}。历史空值按收货处理。 */
    public String sourceType;
    /** 不合格数 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public BigDecimal rejected;
    /** 缺陷说明 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String defect;
    /** 按展示顺序保存的文件管理主键，不存储临时访问地址。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String defectImages;
    /** 系统员工主键，读取姓名时复核员工范围。 */
    public Long inspectorId;
    /** 全检、抽检或分类免检，见 {@link InspectionType}。 */
    public String inspectionType;
    /** 检验委托客户，查看与选择复核客户档案范围。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long qualityCustomerId;
    /** 送检日锁定的已发布方案。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long qualityPlanId;
    /** 仅抽检时记录实抽量，全检按批次数计算。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public BigDecimal sampleQuantity;
    /** 辅料抽样水平。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String samplingLevel;
    /** 接收质量限。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String qualityLevel;
    /** 选档时的应抽数量。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Integer aqlSample;
    /** 选档时的接收上限。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Integer aqlAc;
    /** 选档时的拒收下限。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Integer aqlRe;
    /** 该批次检验项目与实测记录，保留换行。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String inspectionItems;
    /** 已确认抵扣 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long reservationId;
    /** 生产明细 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long productionId;
    /** 排产与外发选择的制单配码行，报工与验收只能继承。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long mpsLineId;
    /** 生产单 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long orderId;
    /** 用料行 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long bomId;
    /** 需求款色行 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long styleLineId;
    /** 领料与补料可指定生产制单，退料继承原领补料的制单。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long mpsId;
    /** 原因 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String reason;
    /** 款号 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long styleId;
    /** 原物料 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long originalId;
    /** 物料 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long materialId;
    /** 外发工序 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long processId;
    /** 加工厂 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long factoryId;
    /** 单价 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public BigDecimal price;
    /** 生产线 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long lineId;
    /** 当日产能 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public BigDecimal capacity;
    /** 生产排产独立锁定标记，与审批状态分开，不能通过普通表单写入。 */
    public Boolean scheduleLocked;
    /** 交期 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public LocalDate dueDate;
    /** 凭证科目 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long subjectId;
    /** 本方银行账号 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long accountId;
    /** 金额 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public BigDecimal amount;
    /** 备注 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String remark;
    /** 单位 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String unit;
    /** 规格 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String spec;
    /** 颜色色号 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String color;
    /** 往来单位 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long partyId;
    /** 币种 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long currencyId;
    /** 采购价格 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public BigDecimal unitCost;
    /** 入库批次 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public Long lotId;
    /** 仅采购预留池快照使用，实存减外协和库存草稿后的余量，不落库、不对外。 */
    @TableField(exist = false)
    public BigDecimal beforeSupply;
    /** 版本用料 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    public String revision;
    /** 版本 */
    @Version
    public Integer version;
    /** 删除标识 */
    @TableLogic
    public Boolean deleted;
}
