package com.diluxue.diplus.boot.module.business.stock.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 库存单据持久层，业务服务按单头类别、建档部门及创建人校验范围。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Mapper
public interface StockDocumentDao extends BaseMapper<StockDocument> {
    /**
     * 查询当前已授权的盘点中受理化单保护的记录，仅供锁定和编辑状态校验。
     * @param ids 非空的已授权盘点主键
     * @return 被关联的主键，异常直接终止调用
     */
    List<Long> physicalCounts(@Param("ids") List<Long> ids);

    /**
     * 按已核验范围的单据主键取得事务锁，串行处理来源占用、释放与冲销。
     *
     * @param id 业务服务在授权范围内查得的单据主键
     * @return 锁定的单据主键，若单据已不存在则返回 null，调用方须终止本次操作
     */
    Long lock(@Param("id") Long id);

    /**
     * 通过唯一框码定位当前占用单，调用方必须再次校验仓库及单据范围。
     * @param code 原始框码
     * @return 占用者，未绑定时为空
     */
    Long frameOwner(@Param("code") String code);

    /**
     * 写入已授权库存单的排他占用，跨仓重复框码由唯一键拒绝。
     * @param id 持锁库存单主键
     * @param code 新框码
     * @param operator 当前操作者
     * @return 成功写入一条，否则回滚
     */
    int bindFrame(@Param("id") Long id, @Param("code") String code, @Param("operator") Long operator);

    /**
     * 释放由当前单持有的框码。
     * @param id 持锁库存单主键
     * @param code 原框码
     * @return 释放一条，找不到对应占用时须回滚
     */
    int releaseFrame(@Param("id") Long id, @Param("code") String code);

    /**
     * 按仓库串行审核安全库存配置，避免并发新增导致同仓同商品重复生效。
     * 执行流程：核验未删除的仓库 -> 取得事务锁，失败时终止审核。
     *
     * @param id 授权范围内的仓库主键
     * @return 被锁定的仓库主键，不存在时为空
     */
    Long lockWarehouse(@Param("id") Long id);

    /**
     * 查询其他单据是否已启用相同仓库和商品的预警配置，仅返回是否冲突。
     * 执行流程：锁定仓库后按已审核单据筛选 -> 核对有效行商品，失败时回滚。
     *
     * @param doc 当前单据主键
     * @param warehouse 当前锁定仓库
     * @param material 物料主键，和款号二选一
     * @param style 成品款号，和物料二选一
     * @param color 颜色，留空不区分
     * @param spec 规格，留空不区分
     * @return 已有其他有效配置时为真
     */
    boolean hasSafety(@Param("doc") Long doc, @Param("warehouse") Long warehouse,
                      @Param("material") Long material, @Param("style") Long style,
                      @Param("color") String color, @Param("spec") String spec);
}
