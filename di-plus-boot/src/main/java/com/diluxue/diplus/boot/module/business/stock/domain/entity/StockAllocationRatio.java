package com.diluxue.diplus.boot.module.business.stock.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import lombok.Getter;
import lombok.Setter;

/**
 * 一组配比的一条配货来源。配比替换只新增和逻辑删除，在原单锁内按原单版本控制。
 *
 * @author DiPlus
 * @since 2027/01/01
 */
@Getter
@Setter
@TableName("stock_allocation_ratio")
public class StockAllocationRatio extends BaseEntity {
    /** 独立明细主键。 */
    @TableId
    private Long id;
    /** 配货单主键。 */
    private Long documentId;
    /** 本次配比写入后原单的版本，后续审核和转出继续推进原单版本。 */
    private Integer documentVersion;
    /** 同款同色同码的不同批次或销售行仍分别指向原配货行。 */
    private Long sourceLineId;
    /** 选用时原行版本。 */
    private Integer sourceLineVersion;
    /** 显式分组次序，从一开始。 */
    private Integer groupNo;
    /** 本组相同箱数。 */
    private Integer boxCount;
    /** 每一箱中此原行的件数。 */
    private Integer unitsPerBox;
    /** 尾包单独计一箱。 */
    private Boolean tail;
    /** 旧方案保留历史，生成列不参与实体写入。 */
    @TableLogic
    private Boolean deleted;
}
