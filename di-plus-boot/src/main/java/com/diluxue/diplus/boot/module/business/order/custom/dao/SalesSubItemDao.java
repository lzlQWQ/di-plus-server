package com.diluxue.diplus.boot.module.business.order.custom.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductCustomerPriceDao.Visibility;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductCustomerPriceVO;
import com.diluxue.diplus.boot.module.business.order.custom.domain.entity.SalesSubItem;
import java.util.Collection;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 销售订单子款明细。由所属单据负责范围和版本校验。 */
@Mapper
public interface SalesSubItemDao extends BaseMapper<SalesSubItem> {
    /**
     * 按销售来源已授权的套装与组成查询内建子款，普通规格候选不允许内建款。
     * @param scope 款号可操作范围
     * @param visibility 品牌与子款号字段权限
     * @param ids 由规格映射或历史子款主键集取得的目标规格
     * @param lock 写入时检查当前启用状态并锁定
     * @return 当前可见的子款规格，缺失授权的行不返回
     */
    List<ProductCustomerPriceVO> children(@Param("scope") ResolvedDataScope scope,
            @Param("visibility") Visibility visibility, @Param("ids") Collection<Long> ids, @Param("lock") boolean lock);
}
