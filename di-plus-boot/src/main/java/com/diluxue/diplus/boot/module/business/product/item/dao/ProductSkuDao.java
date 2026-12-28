package com.diluxue.diplus.boot.module.business.product.item.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.query.ProductSkuQueryDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductSkuEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductBarcodeVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductPriceVO;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 货品规格持久化访问，由所属款号锁统一控制范围和并发。
 *
 * @author Codex
 * @since 2026/12/22
 */
@Mapper
public interface ProductSkuDao extends BaseMapper<ProductSkuEntity> {

    /**
     * 查询已生成的规格条码或当前仍可分配的款色码组合，不返回金额。
     *
     * @param page 分页或导出上限，按规格主键查询详情时为空
     * @param query 已校验字段权限的筛选条件
     * @param scope 所属款号的记录范围，缺失时拒绝所有行
     * @param candidates 为真仅返回尚未发号的有效组合
     * @param brandScope 品牌档案独立范围，越界品牌不显示且不可选
     * @return 授权范围内的匹配行，未命中返回空列表
     */
    List<ProductBarcodeVO> queryBarcodes(@Param("page") Page<?> page,
            @Param("query") ProductSkuQueryDTO query,
            @Param("scope") ResolvedDataScope scope,
            @Param("candidates") boolean candidates,
            @Param("brandScope") ResolvedDataScope brandScope);

    /**
     * 查询已维护的规格价格或尚未定价的有效规格，零元视为已定价。
     *
     * @param page 分页或导出上限，按规格主键查询详情时为空
     * @param query 已校验字段权限的筛选条件
     * @param scope 所属款号的记录范围，缺失时拒绝所有行
     * @param candidates 为真仅返回未审核且三种价格均为空的规格
     * @param brandScope 品牌档案独立范围，越界品牌不显示且不可选
     * @return 授权范围内的匹配行，未命中返回空列表
     */
    List<ProductPriceVO> queryPrices(@Param("page") Page<?> page,
            @Param("query") ProductSkuQueryDTO query,
            @Param("scope") ResolvedDataScope scope,
            @Param("candidates") boolean candidates,
            @Param("brandScope") ResolvedDataScope brandScope);

    /**
     * 判断已锁定的规格是否已有未删除的客户定价，防止更换子款、款色或尺码后历史定价串用。
     *
     * @param id 已核对来源范围的规格主键
     * @return 存在定价时为真
     */
    boolean hasCustomerPrice(@Param("id") Long id);

    /**
     * 执行流程：锁定来源规格后，检查未删除的销售、库存或外协单是否引用该规格。
     *
     * @param id 已核对来源范围并锁定的规格主键
     * @return 存在引用时为真，禁止改配
     */
    boolean hasDocumentReferences(@Param("id") Long id);
}
