package com.diluxue.diplus.boot.module.business.sample.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.boot.module.business.sample.service.SampleStockActionEnum;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 样品订单的逐件仓库流水。追加后不再改写，沿用订单的乐观锁。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sample_stock_event")
public class SampleStockEntity extends BaseEntity {
    /** 固定流水主键。 */
    @TableId
    private Long id;
    /** 归属样品订单。 */
    private Long sourceId;
    /** 同码按已提交的源单版本排序。 */
    private Integer sourceVersion;
    /** 过账时所属颜色尺码行。 */
    private Long sourceLineId;
    /** 原单号、行序及件序确定唯一身份。 */
    private String pieceCode;
    /** 收发时的颜色。 */
    private String color;
    /** 收发时的尺码。 */
    private String bizSize;
    /** 实物所在或发出的专仓。 */
    private Long warehouseId;
    /** 记账方向和业务类型，见 {@link SampleStockActionEnum}。 */
    private SampleStockActionEnum actionCode;
    /** 增加或减少一件。 */
    private Integer delta;
    /** 当前件实存，仅零或一。 */
    private Integer balance;
    /** 前一笔流水，唯一约束防止出现分支。 */
    private Long previousId;
    /** 非手工操作对应的借样单。 */
    private Long loanId;
    /** 归还、撤审必须核对原借样行。 */
    private Long loanLineId;
}
