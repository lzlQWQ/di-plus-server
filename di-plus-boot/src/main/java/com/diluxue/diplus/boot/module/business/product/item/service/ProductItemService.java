package com.diluxue.diplus.boot.module.business.product.item.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemActionDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemAddDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemQueryDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemVO;

/**
 * 款号聚合，所有款内明细由所属款号控制权限与并发版本。
 *
 * @author Codex
 * @since 2026/12/22
 */
public interface ProductItemService extends IService<ProductItemEntity> {

    /**
     * 查询款号分页。
     *
     * @param query 筛选和分页条件
     * @return 权限范围内的款号页
     * @throws BusinessException 数据不可见或不符合款号约束
     */
    PageResult<ProductItemVO> queryPage(ProductItemQueryDTO query);

    /**
     * 读取款号档案。
     *
     * @param id 待查款号
     * @param ownerSetId 内建款限定的套装 ID
     * @return 授权范围内的款号详情
     * @throws BusinessException 数据不可见或不符合款号约束
     */
    ProductItemVO queryDetail(Long id, Long ownerSetId);

    /**
     * 新增款号。
     *
     * @param input 本次新增款号请求
     * @return 新增款号 ID
     * @throws BusinessException 数据不可见或不符合款号约束
     */
    String create(ProductItemAddDTO input);

    /**
     * 编辑款号。
     *
     * @param input 本次编辑款号请求
     * @throws BusinessException 数据不可见或不符合款号约束
     */
    void update(ProductItemUpdateDTO input);

    /**
     * 删除款号。
     *
     * @param input 本次删除款号请求
     * @throws BusinessException 数据不可见或不符合款号约束
     */
    void delete(ProductItemActionDTO input);

    /**
     * 切换款号启停。
     *
     * @param input 本次切换款号启停请求
     * @throws BusinessException 数据不可见或不符合款号约束
     */
    void updateStatus(ProductItemActionDTO input);

    /**
     * 生成缺失规格。
     *
     * @param input 本次生成缺失规格请求
     * @return 实际影响的规格数
     * @throws BusinessException 数据不可见或不符合款号约束
     */
    Integer generateSkus(ProductItemActionDTO input);

    /**
     * 切换规格启停。
     *
     * @param input 本次切换规格启停请求
     * @throws BusinessException 数据不可见或不符合款号约束
     */
    void updateSkuStatus(ProductItemActionDTO input);

    /**
     * 按默认价刷新未审规格。
     *
     * @param input 本次按默认价刷新未审规格请求
     * @return 实际影响的规格数
     * @throws BusinessException 数据不可见或不符合款号约束
     */
    Integer updatePrices(ProductItemActionDTO input);

    /**
     * 变更规格价格审核状态。
     *
     * @param input 本次变更规格价格审核状态请求
     * @throws BusinessException 数据不可见或不符合款号约束
     */
    void approvePrice(ProductItemActionDTO input);

    /**
     * 维护套装规格对照。
     *
     * @param input 本次维护套装规格对照请求
     * @throws BusinessException 数据不可见或不符合款号约束
     */
    void updateMappings(ProductItemActionDTO input);
}
