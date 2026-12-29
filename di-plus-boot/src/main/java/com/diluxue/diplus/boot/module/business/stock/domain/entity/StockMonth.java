package com.diluxue.diplus.boot.module.business.stock.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import java.time.LocalDate;
import lombok.Getter;
import lombok.Setter;

/**
 * 实际仓库的月结状态。反月结不删除，重结时继续推进版本。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Getter
@Setter
@TableName("stock_month")
public class StockMonth extends BaseEntity {
    /** 状态变更审计的稳定目标。 */
    @TableId
    public Long id;
    /** 受查询及操作范围保护的实际仓库。 */
    public Long warehouseId;
    /** 业务域由服务端路由确定，成品与物料同仓也各自结账。 */
    public String stockType;
    /** 上海自然月第一天。 */
    public LocalDate periodStart;
    /** 本月是否仍然封账。 */
    public Boolean closed;
    /** 仅已结期间允许追加锁定，解锁仍维持封账。 */
    public Boolean locked;
    /** 首次月结为一，每次反结或重结递增。 */
    @Version
    public Integer version;
}
