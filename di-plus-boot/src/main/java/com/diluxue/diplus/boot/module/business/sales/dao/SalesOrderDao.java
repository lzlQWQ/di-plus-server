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

import java.math.BigDecimal;

/** 销售订单，查询与写入统一由服务层附加建档范围。 */
@Mapper
public interface SalesOrderDao extends BaseMapper<SalesOrder> {
    /**
     * 库存事务已持仓库或配货锁，按操作范围立即尝试锁定销售单，避免等待持单的结案事务。
     *
     * @param query 仅由销售服务按单头主键及操作范围构造
     * @return 当前销售单，不可操作时为空，行锁冲突由服务转为重试提示
     */
    SalesOrder lockForStock(@Param(Constants.WRAPPER) LambdaQueryWrapper<SalesOrder> query);

    /**
     * 在客户行锁内核对该客户的公司授信，只允许对已授权的当前销售单作业务约束检查。
     * @param customerId 从锁定销售单读取的客户
     * @param orderId 需要排除旧金额的本单
     * @param orderAmount 审核或调整后的全单本币金额
     * @param increment 对应收余额新增的本币金额
     * @param creditLimit 锁内读取的正数授信额度
     * @return 任一口径超过额度时返回真，不返回其他部门的单据或金额，查询失败上抛
     */
    boolean exceedsCredit(@Param("customerId") Long customerId, @Param("orderId") Long orderId,
                          @Param("orderAmount") BigDecimal orderAmount, @Param("increment") BigDecimal increment,
                          @Param("creditLimit") BigDecimal creditLimit);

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
