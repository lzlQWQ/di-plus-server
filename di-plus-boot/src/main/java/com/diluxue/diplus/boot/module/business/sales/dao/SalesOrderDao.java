package com.diluxue.diplus.boot.module.business.sales.dao;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Constants;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductCustomerPriceDao.Visibility;
import com.diluxue.diplus.boot.module.business.sales.domain.entity.SalesOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 销售订单，查询与写入统一由服务层附加建档范围。 */
@Mapper
public interface SalesOrderDao extends BaseMapper<SalesOrder> {
    /**
     * 使用每张销售单的完整规格可见性筛选和排序，在计数、分页、导出前隐藏受限合计。
     *
     * @param page 当前分页或导出上限
     * @param query 仅由销售服务构建的记录范围、筛选及排序
     * @param scope 款号来源范围
     * @param visibility 品牌和子款查看权限
     * @return 已按可见合计和原始销售范围分页的单头，无匹配时为空页，查询失败上抛
     */
    Page<SalesOrder> selectScopedPage(Page<SalesOrder> page,
            @Param(Constants.WRAPPER) LambdaQueryWrapper<SalesOrder> query,
            @Param("scope") ResolvedDataScope scope, @Param("visibility") Visibility visibility);
}
