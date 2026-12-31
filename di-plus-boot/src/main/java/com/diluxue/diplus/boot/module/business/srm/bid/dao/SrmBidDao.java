package com.diluxue.diplus.boot.module.business.srm.bid.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.srm.bid.domain.entity.SrmBidEntity;
import com.diluxue.diplus.boot.module.business.srm.bid.domain.vo.SrmBidLineVO;
import com.diluxue.diplus.boot.module.business.srm.bid.domain.vo.SrmBidQuoteVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.Collection;
import java.util.List;

/**
 * 询价主单及跨域关联只读投影。仅限可见主单和已核准的明细键。
 * @author DiPlus
 * @since 2026/12/29
 */
@Mapper
public interface SrmBidDao extends BaseMapper<SrmBidEntity> {
    /**
     * 锁定已审核样单和当前所指款号，防止提交前撤审、换款或转款。
     * @param sampleId 已获授权的样单
     * @param styleId 读取该样单时确认的款号
     * @param sampleScope 样单操作范围
     * @param scope 款号操作范围和阶段
     * @return 匹配的样单主键，不可见或已变化时返回空
     */
    Long lockApprovedSample(@Param("sampleId") Long sampleId, @Param("styleId") Long styleId,
                            @Param("sampleScope") ResolvedDataScope sampleScope, @Param("scope") ResolvedDataScope scope);

    /**
     * 批量获取分类名称。
     * @param ids 已校验分类
     * @param lock 创建时通过共享锁保持分类有效性
     * @return 存在的分类，缺失不补造
     */
    List<SrmBidLineVO> categories(@Param("ids") Collection<Long> ids, @Param("lock") boolean lock);

    /**
     * 获取当前供货组合和等级，禁用组合不推断当前状态。
     * @param bidId 已授权需求
     * @return 以报价主键对应的授权前投影，缺数据返回空
     */
    List<SrmBidQuoteVO> grades(@Param("bidId") Long bidId);

    /**
     * 核对可用分类与实际物料的映射。
     * @param categoryId 规范分类
     * @param materialCategoryId 物料节点
     * @return 未匹配返回零
     */
    int mappings(@Param("categoryId") Long categoryId, @Param("materialCategoryId") Long materialCategoryId);
}
