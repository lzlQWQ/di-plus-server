package com.diluxue.diplus.boot.module.business.stock.incoming.domain.entity;

import com.diluxue.diplus.boot.module.business.stock.incoming.constant.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.math.BigDecimal;
import java.util.Map;
import java.util.List;
import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import lombok.Getter;
import lombok.Setter;

/**
 * 客供来料加工单据。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@Setter
@TableName("stock_incoming")
public class IncomingEntity extends BaseEntity {
    /** 主键。 */
    @TableId
    private Long id;
    /** 单号。 */
    private String number;
    /** 单据类别，见 {@link IncomingKind}。 */
    private IncomingKind kind;
    /** 状态，见 {@link IncomingStatus}。 */
    private IncomingStatus status;
    /** 做板部门。 */
    private Long departmentId;
    /** 做板创建人。 */
    private Long ownerId;
    /** 做板单主键。 */
    private Long boardId;
    /** 板号。 */
    private String boardNumber;
    /** 来源单据。 */
    private Long sourceId;
    /** 来源单号。 */
    private String sourceNumber;
    /** 客户。 */
    private Long customerId;
    /** 客户名称。 */
    private String customerName;
    /** 保管仓库。 */
    private Long warehouseId;
    /** 仓库名称。 */
    private String warehouseName;
    /** 本厂外发工序。 */
    private Long processId;
    /** 本厂工序名称。 */
    private String processName;
    /** 公司必填与授权合并使用的有序工序键，持久化只走来料关联表。 */
    @TableField(exist = false)
    private List<Long> incomingProcessIds;
    /** 业务日期。 */
    @TableField("biz_date")
    private LocalDate date;
    /** 客户款号。 */
    private String customerItem;
    /** 单位。 */
    private String unit;
    /** 合同号。 */
    private String contractNo;
    /** 工艺说明。 */
    private String processRemark;
    /** 部位。 */
    private String part;
    /** 色号。 */
    private String colorCode;
    /** 尺码。 */
    private String sizeCode;
    /** 收货条码。 */
    private String barcode;
    /** 单据数量。 */
    private BigDecimal quantity;
    /** 加工单价。 */
    private BigDecimal price;
    /** 加工金额。 */
    private BigDecimal amount;
    /** 已占用。 */
    private BigDecimal reserved;
    /** 已执行。 */
    private BigDecimal used;
    /** 剩余可转。 */
    private BigDecimal available;
    /** 退货占用。 */
    private BigDecimal returnReserved;
    /** 已退货。 */
    private BigDecimal returned;
    /** 备注。 */
    private String remark;
    /** 乐观锁版本。 */
    @Version
    private Integer version;
    /** 删除标记。 */
    @TableLogic
    private Boolean deleted;
}
