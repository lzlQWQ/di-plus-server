package com.diluxue.diplus.boot.module.business.pieces.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import lombok.Getter;
import lombok.Setter;

/**
 * 裁片与半成品专账，单张工票为收发与追溯的最小单位。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@Setter
@TableName("piece_stock")
public class PieceEntity extends BaseEntity {
    /** 主键。 */
    @TableId
    private Long id;
    /** 专账单号。 */
    private String number;
    /** 业务类型。 */
    private String kind;
    /** 状态。 */
    private String status;
    /** 建档部门。 */
    private Long departmentId;
    /** 工票。 */
    private Long ticketId;
    /** 工票版本。 */
    private Integer ticketVersion;
    /** 入库时记录的实箱标签，按原文保留前导零。 */
    private String boxCode;
    /** 配码行。 */
    private Long mpsLineId;
    /** 仓库。 */
    private Long warehouseId;
    /** 调入仓。 */
    private Long targetWarehouseId;
    /** 原入库单。 */
    private Long sourceId;
    /** 委外加工厂。 */
    private Long factoryId;
    /** 业务件数。 */
    private Integer quantity;
    /** 账面件数。 */
    private Integer bookQty;
    /** 盘点时流水条数。 */
    private Integer flowCount;
    /** 收发变动。 */
    private Integer deltaQty;
    /** 备注。 */
    private String remark;
    /** 版本。 */
    @Version
    private Integer version;
    /** 逻辑删除。 */
    @TableLogic
    private Boolean deleted;
}
