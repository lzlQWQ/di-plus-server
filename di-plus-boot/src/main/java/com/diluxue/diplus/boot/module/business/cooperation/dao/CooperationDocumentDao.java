package com.diluxue.diplus.boot.module.business.cooperation.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationDocument;
import com.diluxue.diplus.boot.module.business.cooperation.domain.entity.CooperationLine;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 外协单据持久层，业务服务按单头类别、建档部门及创建人校验范围。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Mapper
public interface CooperationDocumentDao extends BaseMapper<CooperationDocument> {
    /**
     * 按已核验范围的单据主键取得事务锁，串行处理来源占用、释放与冲销。
     *
     * @param id 业务服务在授权范围内查得的单据主键
     * @return 锁定的单据主键，若单据已不存在则返回 null，调用方须终止本次操作
     */
    Long lock(@Param("id") Long id);
    /**
     * 单头锁内查询曾产生库存流水的明细，仅返回需保留的批次和来源维度。
     *
     * @param id 已授权并锁定的外协单头主键
     * @return 曾过账明细，含已冲销的历史，查不到时为空列表，查询失败则回滚
     */
    List<CooperationLine> inventoryHistory(@Param("id") Long id);

    /** 原工单一旦产生领料库存流水，冲销和作废后仍须保留其工厂及用料行。 */
    boolean hasIssueHistory(@Param("id") Long id);

    /**
     * 生产单锁内检查是否仍有外协引用，仅返回跨部门占用标志，不返回关联单号。
     *
     * @param id 已授权并锁定的生产单
     * @param deleting 删除生产单时保留作废历史关系，反审、调整等仅检查有效占用
     * @return 有匹配关系则拒绝当前操作，查询失败向上抛出并回滚
     */
    boolean referencesProduction(@Param("id") Long id, @Param("deleting") boolean deleting);
}
