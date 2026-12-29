package com.diluxue.diplus.boot.module.business.stock.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import lombok.Getter;
import lombok.Setter;

/** 成品批次变更仅追加。合并关联调整单，实际增减始终取原单流水。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@Setter
@TableName("stock_finished_change")
public class FinishedLotChange extends BaseEntity {
    /** 操作记录主键。 */
    @TableId
    public Long id;
    /** 原入库行。 */
    public Long lotId;
    /** 同批递增版本，防止批号改回后重放。 */
    public Long revision;
    /** 变更前显示值。 */
    public String oldBatch;
    /** 变更后显示值。 */
    public String newBatch;
    /** 调整单主键，仅合并存在。 */
    public Long documentId;
    /** 合并目标，包含目标自身的关联行。 */
    public Long targetLotId;
    /** 合并制单时的批次流水版本。 */
    public Long eventMark;
}
