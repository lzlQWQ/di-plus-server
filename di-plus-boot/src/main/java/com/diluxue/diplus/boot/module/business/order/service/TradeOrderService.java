package com.diluxue.diplus.boot.module.business.order.service;

import com.diluxue.diplus.boot.module.business.order.domain.entity.*;
import com.diluxue.diplus.boot.module.business.order.domain.dto.*;
import com.diluxue.diplus.boot.module.business.order.domain.dto.query.TradeOrderQueryDTO;
import com.diluxue.diplus.boot.module.business.order.domain.vo.*;
import com.diluxue.diplus.boot.module.business.order.dao.*;
import com.diluxue.diplus.boot.module.business.order.service.*;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.util.*;
import java.util.*;

/** 单据业务边界，类型始终来自命中的控制器。 */
public interface TradeOrderService {
    PageResult<TradeOrderVO> queryPage(TradeOrderQueryDTO query);
    TradeOrderVO queryDetail(Long id);
    /** 常规范围内的已审生产订单，按目标制单权限返回最小来源快照。 */
    TradeOrderVO transferPreview(Long id, Integer version, String target);
    /** 按已选款号带出可复制的物料和尺寸明细。 */
    TradeOrderVO productionSnapshots(Long itemId);
    String create(TradeOrderAddDTO input);
    void update(TradeOrderUpdateDTO input);
    void delete(OrderActionDTO input);
    /** 依生产订单现有权限分页查询审批轨迹。 */
    PageResult<AdjustmentHistoryVO> adjustmentHistory(Long id, long pageNum, long pageSize);
    void applyAdjustment(ProductionAdjustmentDTO input);
    void reviewAdjustment(OrderActionDTO input, boolean accept);
    /** 仅由已授权的销售调整服务传入已核实的生产单及其行键。 */
    void synchronizeSale(OrderActionDTO input, Long lineId, java.math.BigDecimal value, boolean quantity);
    void transition(OrderActionDTO input, String action);
    List<TradeOrderExcelVO> exportRows(TradeOrderQueryDTO query);
    List<OrderHistoryVO> history(Long id);
    void saveImported(List<TradeOrderAddDTO> rows);
}
