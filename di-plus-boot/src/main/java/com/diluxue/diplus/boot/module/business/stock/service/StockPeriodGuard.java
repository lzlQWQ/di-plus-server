package com.diluxue.diplus.boot.module.business.stock.service;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.boot.module.business.stock.dao.StockMonthDao;
import java.time.LocalDate;
import java.util.Objects;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import static com.diluxue.diplus.boot.module.business.stock.service.StockReportSources.require;

/**
 * 采购、生产、外协与库存单公用的期间锁。只依赖仓库与封账状态，不反向依赖业务单据。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
public class StockPeriodGuard {
    private final BasicWarehouseDao warehouses;
    private final StockMonthDao months;

    /** 送货按填单日期关期，不借用下游实际入库仓。锁持有到原写事务结束。 */
    public void requireDeliveryOpen(LocalDate date) {
        // 与月结共用单例行，先取得当前读再检查首个开放日。
        var state = months.delivery(false);
        if (state == null || date == null) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "请检查送货月结初始化和业务日期");
        }
        if (state.latest != null && date.isBefore(state.latest.plusMonths(1))) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "送货期间已月结，请先反月结");
        }
    }

    /** 成品过账或冲销前，在原事务内复核实际仓、目标仓的成品期间。 */
    public void requireOpen(Long warehouseId, Long targetWarehouseId, LocalDate date) {
        // 成品锁期与物料隔离。
        checkPeriod(warehouseId, targetWarehouseId, date, false);
    }

    /** 物料过账或冲销前，在原事务内复核实际仓、目标仓的物料期间。 */
    public void requireMaterialOpen(Long warehouseId, Long targetWarehouseId, LocalDate date) {
        // 领料、退料与调拨、拆卷共用同一边界。
        checkPeriod(warehouseId, targetWarehouseId, date, true);
    }

    /** 先按仓库主键升序加共享锁，再当前读封账边界，持有仓锁直至整单提交或回滚。 */
    private void checkPeriod(Long warehouseId, Long targetWarehouseId, LocalDate date, boolean material) {
        String name = material ? "物料" : "成品";
        if (warehouseId == null || date == null) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, name + "记账需要有效仓库和单据日期");
        }
        // 双向调拨也按同一顺序获取两侧仓库。
        var ids = Stream.of(warehouseId, targetWarehouseId).filter(Objects::nonNull).distinct().sorted().toList();
        require(warehouses.shareByIds(ids).size() == ids.size());
        // 晚于两侧最后封账月份才能记账，既防回填旧单，也防实际记账日落在封账期。
        var latest = material ? months.latestMaterial(ids) : months.latest(ids);
        if (latest == null) return;
        var open = latest.plusMonths(1);
        if (date.isBefore(open) || DateUtil.today().isBefore(open)) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, name + "库存期间已月结，请先反月结");
        }
    }
}
