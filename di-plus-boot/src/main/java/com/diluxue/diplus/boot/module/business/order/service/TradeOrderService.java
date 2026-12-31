package com.diluxue.diplus.boot.module.business.order.service;

import com.diluxue.diplus.boot.module.business.order.domain.entity.*;
import com.diluxue.diplus.boot.module.business.order.domain.dto.*;
import com.diluxue.diplus.boot.module.business.order.domain.dto.query.TradeOrderQueryDTO;
import com.diluxue.diplus.boot.module.business.order.domain.dto.query.AdjustmentHistoryQueryDTO;
import com.diluxue.diplus.boot.module.business.order.domain.vo.*;
import com.diluxue.diplus.boot.module.business.order.dao.*;
import com.diluxue.diplus.boot.module.business.order.service.*;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.util.*;
import java.util.*;
import java.math.BigDecimal;

/** 单据业务边界，类型始终来自命中的控制器。 */
public interface TradeOrderService {
    PageResult<TradeOrderVO> queryPage(TradeOrderQueryDTO query);
    TradeOrderVO queryDetail(Long id);
    /**
     * 按明细供应商分批转采购。执行流程：锁定申购 -> 校验余量 -> 分组建草稿。
     * @param input 原单版本和本次选择
     * @return 按供应商首次出现顺序排列的采购单主键
     */
    List<String> purchaseBySupplier(RequisitionPurchaseDTO input);
    /** 常规范围内的已审生产订单，按目标制单权限返回最小来源快照。 */
    TradeOrderVO transferPreview(Long id, Integer version, String target);
    /** 按已选款号带出可复制的物料和尺寸明细。 */
    TradeOrderVO productionSnapshots(Long itemId);
    /**
     * 按本单款号及指定子款读取档案快照。
     * @param itemId 订单上的款号
     * @param childItemId 可选领料子款，未传时使用主档
     * @return 可带入的每套单耗和适用条件
     * @throws BusinessException 归属、范围或换算不合法时拒绝
     */
    TradeOrderVO productionSnapshots(Long itemId, Long childItemId);
    /** 按同款历史生产单号查询授权用料与尺寸快照。 */
    TradeOrderVO sameStyle(String orderNo, Long itemId);
    /** 分区审核及提交下发均按原生产单授权和版本。 */
    void reviewProduction(OrderActionDTO input, String action);
    /** 同批下发按主键顺序复核各自版本、范围、客户和工厂。 */
    void releaseProduction(ProductionReleaseDTO input);
    /** 隔离模拟取数，禁止向外部发出请求。 */
    TradeOrderVO productionSandbox(Long id);
    /**
     * 按订单交期与所选生产周期试算预览生产订单周期节点计划完成日期（仅生产订单可用，不写库、不发号）。
     *
     * @param input 未落库单头草稿、周期 ID 及人工节点差异
     * @return 按新增、更新、保留分组的预览视图与来源版本依据
     */
    ProductionMilestonePreviewVO previewMilestones(ProductionMilestonePreviewDTO input);
    String create(TradeOrderAddDTO input);

    /**
     * 直接从生产订单页面或开放接口建单，所有配码共用用户选定的一个主款。
     * @param input 已按生产订单及行字段权限过滤的正文
     * @return 新建草稿主键
     */
    String createManualProduction(TradeOrderAddDTO input);

    /**
     * 按已审样品订单转一张有效生产草稿。来源变动、重复转单或权限不足整笔回滚。
     * @param sampleOrderId 样品订单主键
     * @param sampleOrderVersion 预览时版本
     * @param input 经生产订单字段授权的新增正文
     * @return 生产订单主键
     */
    String createFromSample(Long sampleOrderId, Integer sampleOrderVersion, TradeOrderAddDTO input);

    /**
     * 按已审样单的可选技术组转产，未选择的资料仍由用户按生产订单权限填写。
     * @param sampleOrderId 样品订单主键
     * @param sampleOrderVersion 预览时版本
     * @param input 生产订单新增正文
     * @param sampleSections 英文逗号分隔的技术组，不带资料时省略
     * @return 已绑定来源的生产草稿主键
     */
    String createFromSample(Long sampleOrderId, Integer sampleOrderVersion, TradeOrderAddDTO input, String sampleSections);

    /** 以独立制单正文反建新生产订单并同步审核两张单据。 */
    String createWithMps(TradeOrderAddDTO input);
    void update(TradeOrderUpdateDTO input);
    void delete(OrderActionDTO input);
    /**
     * 依生产订单现有权限分页查询审批轨迹。
     * 执行流程：核对原单 -> 校验表头权限 -> 筛选排序后分页。
     * @param id 生产订单主键
     * @param query 表头与分页条件
     * @return 调整轨迹分页结果
     */
    PageResult<AdjustmentHistoryVO> adjustmentHistory(Long id, AdjustmentHistoryQueryDTO query);
    void applyAdjustment(ProductionAdjustmentDTO input);
    /** 仅调整既有用料行并同步变化的制单草稿。 */
    int adjustBom(ProductionAdjustmentDTO.Bom input);
    /** 以当前生产订单为准刷新制单草稿用料。 */
    int refreshBom(OrderActionDTO input);
    void reviewAdjustment(OrderActionDTO input, boolean accept);
    /** 仅由已授权的销售调整服务传入已核实的生产单及其行键。 */
    void synchronizeSale(OrderActionDTO input, Long lineId, java.math.BigDecimal value, boolean quantity);
    void transition(OrderActionDTO input, String action);
    /**
     * 仅在成品过账事务中调用。生产订单锁定后按原版本重新核实状态，失败随库存回滚。
     * @param input 生产单和当前持锁版本
     * @param action 达量结案或撤销自动结案
     * @param channel 达量依据
     * @param ratio 触发时百分比
     */
    void transitionAfterStock(OrderActionDTO input, String action, String channel, BigDecimal ratio);

    /**
     * 调整已审采购单的原币单价。
     * @param input 原单版本、原因和本次调价的明细
     * @throws com.diluxue.diplus.base.common.exception.BusinessException 越权、存在下游占用或单据版本冲突时拒绝整笔
     */
    void updatePrices(PurchasePriceDTO input);
    /** 按单据筛选及当前授权返回固定行与对齐的公司动态列，超过导出上限时拒绝整批。 */
    TradeOrderExcelVO.Sheet exportRows(TradeOrderQueryDTO query);
    List<OrderHistoryVO> history(Long id);
    void saveImported(List<TradeOrderAddDTO> rows);
}
