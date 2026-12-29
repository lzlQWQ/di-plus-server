package com.diluxue.diplus.boot.module.business.stock.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.mps.domain.entity.MpsLine;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockLine;
import java.util.Collection;
import java.math.BigDecimal;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 库存明细持久层，业务服务按单头类别、建档部门及创建人校验范围。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Mapper
public interface StockLineDao extends BaseMapper<StockLine> {
    /**
     * 已锁交接行查实占。跨部门合并，不输出未授权记录。
     * @param dispatch 已锁定交接键
     * @param except 自身若已存在则排除
     * @return 草稿、审核及过账累计件数
     */
    BigDecimal receiptUsage(@Param("dispatch") Long dispatch, @Param("except") Long except);

    /**
     * 批量投影安全库存设置的物料条码。授权后按明细定位，同一档案和规格只有一个有效条码。
     * @param ids 已通过仓库、单据、物料及明细字段权限核对的行
     * @return 仅含安全库存行主键和物料规格条码
     */
    List<StockLine> safetyBarcodes(@Param("ids") Collection<Long> ids);

    /** 制单撤审、作废或删除前核对全部仓库及部门的成品来源，删除还需保护作废历史。 */
    boolean inUseByMps(@Param("mpsId") Long mpsId, @Param("deleting") boolean deleting);

    /**
     * 执行流程：授权报工的制单行 -> 核对单头和行的子款归属 -> 限定可继续入库的制单状态。
     * @param ids 已经制单与生产单范围裁剪的行主键
     * @param active 正向选单或执行时只允许已审核制单
     * @return 库存核量与规格所需的配码信息，不直接输出
     */
    List<MpsLine> progressMps(@Param("ids") Collection<Long> ids, @Param("active") boolean active);

    /**
     * 执行流程：按来源行限定下游 -> 排除正在修改的整单 -> 汇总草稿、审核和过账数量。
     * @param ids 已授权且非空的配货或销售行集合
     * @param exclude 当前编辑单，空时计入所有有效占用
     * @return 每个来源行的累计占用，数据库异常交外层事务回滚
     */
    List<StockLine> sourceUsed(@Param("ids") Collection<Long> ids, @Param("exclude") Long exclude);

    /**
     * 执行流程：按已锁定的配货单定位原行 -> 跨部门核查待过账销售。
     * @param document 当前配货单主键
     * @return 是否仍有占用预留但未正式出库的销售单
     */
    boolean pendingSale(@Param("document") Long document);

    /**
     * 执行流程：在条码服务核准规格后 -> 以旧批次仅存的款号及色码名称核查是否存在歧义。
     * @param itemId 授权条码对应的款号
     * @param color 原款色名称
     * @param size 原款码名称
     * @param barcode 经授权的完整条码
     * @return 仅当历史和当前数据中只有一个匹配规格，且仍为本次授权条码时为真
     */
    boolean uniqueVariant(@Param("itemId") Long itemId, @Param("color") String color,
                          @Param("size") String size, @Param("barcode") String barcode);

    /**
     * 执行流程：按报工主键升序锁定 -> 仅返回未删除报工，调用方随后重读状态和范围。
     * @param ids 已对照建档范围的报工主键
     * @return 持锁的报工主键，若缺失则拒绝入库
     */
    List<Long> lockProgress(@Param("ids") Collection<Long> ids);

    /**
     * 执行流程：按报工限定有效入库行 -> 排除正在修改的整单 -> 汇总各报工已占量。
     * @param ids 已授权的报工主键
     * @param exclude 正在改动的单据主键，新增候选查询传空，编辑候选仅排除已核权的当前草稿
     * @return 每个报工的占用数，仅作核量，不返回其他部门的入库单
     */
    List<StockLine> progressUsed(@Param("ids") Collection<Long> ids, @Param("exclude") Long exclude);

    /**
     * 执行流程：按配货单定位原行 -> 沿承接关系查销售流水 -> 保留已冲销、已作废销售的原行主键。
     * @param document 已在原授权范围内锁定的配货单
     * @return 所有产生过实存流水的配货来源行，查询失败由外层事务回滚
     */
    List<Long> shippedLines(@Param("document") Long document);

    /**
     * 全历史检查卷匹条码，删除或作废后仍不可复用。
     * 执行流程：排除本行 -> 在全局唯一索引中核对条码占用。查询失败时向上抛出并回滚。
     *
     * @param id 本次编辑的明细主键
     * @param barcode 已去除前后空格的卷匹码
     * @return 其他行占用该条码时为真
     */
    boolean hasBarcode(@Param("id") Long id, @Param("barcode") String barcode);

    /**
     * 批次的下游单据逐行检查，不允许不同单据互相抵消后冲销上游入库。
     * 执行流程：按批次过滤 -> 排除原始入库 -> 按下游行汇总净变动。查询失败时向上抛出并回滚。
     *
     * @param lot 已锁定的目标批次
     * @return 存在未撤回的下游变动时为真
     */
    boolean hasMovement(@Param("lot") Long lot);

    /**
     * 防止冲销重录时篡改历史出入库行及批次身份。
     * 执行流程：按明细主键定位 -> 查询该行关联的库存事件。查询失败时向上抛出并回滚。
     *
     * @param line 当前单据中待核对的明细主键
     * @return 存在历史流水时为真，包括随后已冲销的明细
     */
    boolean hasLineHistory(@Param("line") Long line);

    /**
     * 有流水的单据保留历史，包含已被逻辑删除的行。
     * 执行流程：锁定单据后按行关联流水 -> 判断是否存在历史记录。查询失败时向上抛出并回滚。
     *
     * @param document 已校验范围的库存单据
     * @return 单据曾记入库存流水时为真
     */
    boolean hasHistory(@Param("document") Long document);
}
