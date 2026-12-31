package com.diluxue.diplus.boot.module.business.supply.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.cost.domain.bo.CostSourceBO;
import com.diluxue.diplus.boot.module.business.material.control.domain.entity.MaterialOverageControlEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.schedule.domain.bo.ScheduleLineBO;
import com.diluxue.diplus.boot.module.business.supply.domain.bo.MaterialMovementBO;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.SupplyRecord;
import com.diluxue.diplus.boot.module.business.supply.domain.dto.InspectionSearchDTO;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 行锁和只供服务内部使用的跨部门占用合计。 */
@Mapper
public interface SupplyDao extends BaseMapper<SupplyRecord> {
    /**
     * 物测来源仅接受唯一定位且获授权的采购指定仓。执行流程：限定实际采购范围 -> 全部业务仓判歧义 -> 核对仓库查询范围。
     * @param accessory 面料和辅料采购分别限定
     * @param ids 原物测查询已核验且指定了非空仓库的采购单头
     * @param purchase 原采购单数据范围
     * @param warehouse 仓库查询范围
     * @return 同时满足两项范围的采购单头主键，候选为空、范围无效或仓库重名时不命中
     */
    List<Long> physicalWarehouseOrders(@Param("accessory") boolean accessory, @Param("ids") Set<Long> ids,
            @Param("purchase") ResolvedDataScope purchase, @Param("warehouse") ResolvedDataScope warehouse);

    /**
     * 查询同类型且采购和物料同时有权的物测来源，返回前由服务复核采购指定仓。
     * @param accessory 是否为辅料采购
     * @param purchase 采购操作范围
     * @param material 物料操作范围
     * @param subset 已引用行的主键，未指定时按单号搜索候选
     * @param keyword 采购单号关键字
     * @param active 新送检及正向流转必须有有效采购行，历史查看与解除允许停用
     * @return 按采购单倒序、原行号升序展示的最小采购明细投影
     */
    List<OrderLineEntity> physicalPurchases(@Param("accessory") boolean accessory,
            @Param("purchase") ResolvedDataScope purchase, @Param("material") ResolvedDataScope material,
            @Param("subset") List<Long> subset, @Param("keyword") String keyword, @Param("active") boolean active);

    /**
     * 已锁定收货主单后按当前版本及有效状态占码，冲突由唯一键拒绝。
     * @param row 已写入的收货记录
     * @return 成功时为一，状态变化时为零
     */
    int bindReceiptBarcode(@Param("row") SupplyRecord row);

    /**
     * 释放本次已锁定收货单原有的条码占用，保留原单据历史。
     * @param id 收货主键
     * @param barcode 原始条码
     * @return 匹配原占用时为一，否则为零
     */
    int releaseReceiptBarcode(@Param("id") Long id, @Param("barcode") String barcode);

    /**
     * 以有效占码表的唯一索引精确查找，结果只作为后续仓库和部门范围查询的条件。
     * @param barcode 供应商框码
     * @return 占用中的收货主键，无占用时为空
     */
    Long receiptForBarcode(@Param("barcode") String barcode);

    /**
     * 原单已锁，查询通过内部送货转单入口生成的有效下游，禁止用普通手工关联单替代。
     * @param source 送货或质检主键
     * @param target 采购收货或采购入库
     * @return 候选主键，写入前仍须按目标权限锁定核验
     */
    List<Long> generatedDeliveryTargets(@Param("source") Long source, @Param("target") String target);

    /** 按零版本事件辨认由本次入库生成的有效目标。手动转拨须单独反拨。 */
    List<Long> generatedReservationTargets(@Param("source") Long source);

    /**
     * 采购单加锁后，按持久化供应商、品类和本行数量选取一条已审核的入库超数规则。
     * @param purchase 已通过单头、行和物料范围的采购行主键
     * @return 内部限量计算参数，未匹配返回空
     */
    MaterialOverageControlEntity deliveryRule(@Param("purchase") Long purchase);

    /**
     * 汇总同一采购单内同色同单位数量，仅用于固定超量和上限分摊。
     * @param purchase 服务端复核的采购行主键
     * @param category 按分类合计，否则按物料明细汇总
     * @return 分摊分母，不向前端返回其他行信息
     */
    BigDecimal deliveryGroupQuantity(@Param("purchase") Long purchase, @Param("category") boolean category);

    /**
     * 读取公司共享的每日排产总数，不暴露其他部门单据明细。
     * @param line 已核验可见的产线
     * @param start 起日，含当日
     * @param end 止日，含当日
     * @return 只包含日期、有效占用合计和现有产能，访问失败抛出数据异常
     */
    List<SupplyRecord> scheduleUsage(@Param("line") Long line, @Param("start") LocalDate start,
                                     @Param("end") LocalDate end);

    /**
     * 按已通过部门和建档人权限的排产单批量读取有效的工厂及产线标签。
     * @param ids 服务端核定的排产单主键，非空
     * @return 仍满足关联条件的记录和名称，不可用产线名称为空
     */
    List<ScheduleLineBO> scheduleLabels(@Param("ids") List<Long> ids);

    /**
     * 汇总可见生产行的已排数量，只有具备全部排产范围时允许请求此值。
     * @param ids 通过来源范围及字段授权的生产行，非空
     * @return 各生产行草稿与已审核合计，不返回具体排产单
     */
    List<SupplyRecord> scheduledQuantities(@Param("ids") List<Long> ids);

    /** 制单已加锁后复核配码行及领退料引用。删除时保留已作废记录的历史追溯。 */
    boolean inUseByMps(@Param("mpsId") Long mpsId, @Param("deleting") boolean deleting);

    /**
     * 锁定生产订单后，检查是否已有整套排产或外发占用，避免另行下达子款制单。
     * @param productionLineIds 服务端确认的来源生产行主键
     * @return 只返回是否占用，不返回其他部门的单号和数量
     */
    boolean inUseWithoutMps(@Param("productionLineIds") Set<Long> productionLineIds);

    /**
     * 按不同来源实际范围筛选非收货检验。
     * @param accessory 是否辅料
     * @param access 服务端可见的物料、采购及入库范围
     * @param documents 限定的检验主键，空集合代表不额外限制
     * @return 仅已通过对应来源校验的主键
     */
    List<Long> independentInspections(@Param("accessory") boolean accessory,
                                      @Param("access") Map<String, ResolvedDataScope> access,
                                      @Param("documents") List<Long> documents);

    /**
     * 只在授权部门和仓库中查询有效候选，余额统一扣掉所有部门的占用。
     * @param accessory 是否辅料
     * @param access 按来源裁剪的业务范围，仓库同时需要操作权
     * @param filter 查询条件
     * @param showName 能否按物料编码和名称检索
     * @return 来源键、可见标签、批次、建议上限和物料主键
     */
    List<SupplyRecord> inspectionSources(@Param("accessory") boolean accessory,
                                         @Param("access") Map<String, ResolvedDataScope> access,
                                         @Param("filter") InspectionSearchDTO filter, @Param("showName") boolean showName);

    /** 按真实采购行和物料复核送货记录，两种来源均须落入授权范围。 */
    List<Long> deliveryReferences(@Param("accessory") boolean accessory, @Param("purchase") ResolvedDataScope purchase,
                                  @Param("material") ResolvedDataScope material, @Param("subset") List<Long> subset);

    /**
     * 批量确认启用物料的实际分类免检标志。
     * @param ids 已核权的物料
     * @param lock 保存或审核时加共享锁，以免校验后分类状态变化
     * @return 可免检物料，停用及缺失的分类不返回
     */
    List<Long> exemptMaterials(@Param("ids") Collection<Long> ids, @Param("lock") boolean lock);
    /**
     * 按收货、采购、物料三重范围取来源或检验单主键，任何范围缺失均不返回记录。
     * @param accessory 为真仅匹配辅料收货及其检验单
     * @param receipt 收货记录范围
     * @param purchase 同类别采购单范围
     * @param material 同类别物料范围
     * @param documents 空引用选收货，空集合选所有检验单，否则只取指定检验单
     * @return 来源实际可见的主键，仍由调用方追加目标单据和仓库范围
     */
    List<Long> inspectionReferences(@Param("accessory") boolean accessory,
                                    @Param("receipt") ResolvedDataScope receipt,
                                    @Param("purchase") ResolvedDataScope purchase,
                                    @Param("material") ResolvedDataScope material,
                                    @Param("documents") List<Long> documents);

    /**
     * 扣减同类下游有效占量后，取仍可入库或退货的质检记录，缺少记录及仓库范围时不返回。
     * @param target 仅限采购入库或不良退货
     * @param keyword 质检单号关键字
     * @param sources 以有权质检入口为键的单据写前读取范围
     * @param warehouses 必须同时具备的仓库查询和操作范围
     * @param documents 通过三重来源权限的面辅料检验单主键，不含原来料质检
     * @return 最多一百个批次，quantity 是当前目标单据可转的剩余量
     */
    List<SupplyRecord> qualityOptions(@Param("target") String target, @Param("keyword") String keyword,
                                      @Param("sources") Map<String, ResolvedDataScope> sources,
                                      @Param("warehouses") List<ResolvedDataScope> warehouses,
                                      @Param("documents") List<Long> documents);

    Long lock(@Param("id") Long id);
    Long lockLine(@Param("id") Long id, @Param("factory") Long factory);
    Long lockOrder(@Param("id") Long id);
    /** 批量计算生产行的自制入库及外协净入库占用，校验时排除本单。 */
    List<SupplyRecord> finishedUsedBatch(@Param("productionLineIds") Collection<Long> productionLineIds,
                                          @Param("exceptStockId") Long exceptStockId,
                                          @Param("exceptCoopId") Long exceptCoopId);

    /** 在已锁定的直接来源中，按外协加工或外协入库行追溯生产行，不向客户端输出。 */
    List<SupplyRecord> receiptSources(@Param("source") Long source, @Param("returning") boolean returning);

    BigDecimal balance(@Param("id") Long id);
    /**
     * 按已核验批次汇总跨部门领料预占，已过账部分已计入余额。
     * @param lot 物料批次
     * @param except 外协整单重算时排除的原单，其他入口传空
     * @return 草稿与已审核未过账占用，没有时为零
     */
    BigDecimal cooperationPending(@Param("lot") Long lot, @Param("except") Long except);

    /**
     * 冲销前检查批次是否仍被有效外协领料行引用。
     * @param lot 已锁定的物料批次
     * @return 包含已过账的任何有效占用都阻止冲销
     */
    boolean cooperationUsed(@Param("lot") Long lot);

    /**
     * 按已核验的物料或成品批次汇总库存单据和已配库领料通知的负向预占。
     * @param lot 来源批次主键
     * @param except 重算中的库存单头主键，其他入口传空
     * @return 未过账的出库量、调减量、盘亏量和未转出的配库量之和，无占用返回零，查询失败终止业务
     */
    BigDecimal stockPending(@Param("lot") Long lot, @Param("except") Long except);

    /**
     * 核验批次是否仍有库存业务引用，包括未转出配库、不扣减实存的盘点和调增。
     * @param lot 已锁定的来源批次主键
     * @return 存在有效引用时返回真，查询失败拒绝冲销
     */
    boolean stockUsed(@Param("lot") Long lot);

    /**
     * 汇总外购及外协成品入库行对应的退货预占，已过账退货已计入实存。
     * @param lot 成品入库行主键
     * @param except 当前退货单主键，其他入口传空
     * @return 未过账的退货数量，无预占时返回零
     */
    BigDecimal finishedReturnPending(@Param("lot") Long lot, @Param("except") Long except);

    /**
     * 读取已验证物料的计量基准，只用于批次建账和单位匹配。
     * @param material 物料档案主键
     * @return 有效采购单位名称，档案或单位不存在时为空
     */
    String cooperationUnit(@Param("material") Long material);

    /**
     * 在外协入库行锁内查找本次过账形成的唯一有效库存批次。
     * @param line 外协入库行主键
     * @return 批次或空，若存在多个则由映射器拒绝
     */
    SupplyRecord lockProcessedLot(@Param("line") Long line);
    List<SupplyRecord> children(@Param("id") Long id);
    List<SupplyRecord> reservations(@Param("purchase") Long purchase);
    /**
     * 同一快照读取采购行的在途池、已入库批次实存和外部预占，防止过账中读到两份不同的占用状态。
     * @param purchase 采购明细主键
     * @param cooperationDoc 重算的外协单头，其他入口为空
     * @param stockDoc 重算的库存单头，其他入口为空
     * @return 供服务内部计算的有效记录，空结果无可用库存，查询失败则回滚
     */
    List<SupplyRecord> purchasePool(@Param("purchase") Long purchase, @Param("cooperationDoc") Long cooperationDoc,
                                    @Param("stockDoc") Long stockDoc);
    List<SupplyRecord> offsets(@Param("ids") java.util.Set<Long> ids, @Param("lock") boolean lock);
    List<SupplyRecord> references(@Param("type") String type, @Param("parent") Long parent,
                                  @Param("id") Long id, @Param("search") String search);
    boolean usedOrder(@Param("id") Long id);
    /** 科目释放前按 ID 检查各模块的有效引用，不返回无权查看的档案名称。 */
    boolean usedSubject(@Param("id") Long id);
    boolean usedRecord(@Param("id") Long id);
    /**
     * 批量核对工价草稿当前版本的提交事件。调用前已按工价单范围裁剪，写入时须先锁主单。
     * @param rows 非空的授权工价草稿，按主键和版本成对匹配
     * @return 已提交的草稿主键，不包含历史版本，查询失败中止当前操作
     */
    List<Long> submittedRates(@Param("rows") List<SupplyRecord> rows);
    int event(@Param("id") Long id, @Param("row") SupplyRecord row, @Param("action") String action,
              @Param("delta") BigDecimal delta, @Param("user") Long user, @Param("time") java.time.LocalDateTime time);
    List<java.util.Map<String,Object>> history(@Param("id") Long id, @Param("lot") boolean lot);

    /**
     * 执行流程：读取已授权批次的非零流水 -> 按动作定位原行 -> 返回候选类型，单号由各业务按原范围复核。
     * @param id 台账当前批次
     * @param materialId 当前批次实际物料，限制跨业务重号
     * @return 原顺序的流水，来源缺失时保留时间、动作和增减数
     */
    List<MaterialMovementBO> materialMovements(@Param("id") Long id, @Param("materialId") Long materialId);

    /**
     * 读取已过账领补退料及已审报工、验收。核算服务须逐笔复核原单、批次和价格权限，任何越界都不能少计成本。
     *
     * @param id 已核对生产订单、制单范围的制单主键
     * @return 核算依据，无来源时为空列表，查询失败则中止本次核算
     */
    List<CostSourceBO> costSources(@Param("id") Long id);
}
