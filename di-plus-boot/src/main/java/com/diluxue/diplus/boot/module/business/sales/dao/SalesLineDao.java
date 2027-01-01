package com.diluxue.diplus.boot.module.business.sales.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductCustomerPriceDao.Visibility;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductCustomerPriceVO;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesLine;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.Collection;
import java.util.List;

/** 订单行与上下游关系查询。每批均在已核实的单头范围内使用。 */
@Mapper
public interface SalesLineDao extends BaseMapper<SalesLine> {
    /** 已有资料按可见性回显，新增或流转时额外校验启用并持有共享锁。 */
    List<ProductCustomerPriceVO> skus(@Param("scope") ResolvedDataScope scope,
        @Param("visibility") Visibility visibility, @Param("ids") Collection<Long> ids,
        @Param("keyword") String keyword, @Param("active") boolean active, @Param("lock") boolean lock,
        @Param("barcode") boolean barcode, @Param("name") boolean name, @Param("exact") boolean exact);

    /** 精确按款取历史可见规格，不使用选项接口的前百条限制。 */
    List<Long> usageSkus(@Param("scope") ResolvedDataScope scope, @Param("visibility") Visibility visibility,
                         @Param("styleId") Long styleId);

    /** 已关闭配货仅保留已发量，配货转销售不再占用第二次。 */
    List<SalesLine> occupied(@Param("ids") Collection<Long> ids, @Param("exclude") Long exclude);

    /** 核实是否存在未作废的下游，包括未发但已关闭的配货。 */
    boolean hasDownstream(@Param("orderId") Long orderId);

    /** 整单审核时在销售头锁下读取仍被生产单占用的原始销售行，避免重复转产。 */
    List<Long> activeProductionLines(@Param("salesId") Long salesId);

    /** 在销售头锁下检查选中销售行的有效下达，作废记录保留追溯。 */
    boolean hasProduction(@Param("salesId") Long salesId, @Param("ids") Collection<Long> ids);

    /** 仅定位候选库存单键。后续按原库存业务授权投影，不得把候选主键直接对外提供。 */
    List<Long> deliveryDocuments(@Param("kind") String kind, @Param("direct") Collection<Long> direct,
                                 @Param("sources") Collection<Long> sources);

    /** 仅查仍生效且生产行、生产单同时对应的转产关系；销售数据随后按原范围读取。 */
    List<com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesProduction> productionSources(
            @Param("ids") Collection<Long> ids);

    /** 在销售锁内定位唯一有效关联，返回前还须按目标生产订单操作范围授权。 */
    com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesProduction activeProduction(
            @Param("salesId") Long salesId, @Param("lineId") Long lineId);
}
