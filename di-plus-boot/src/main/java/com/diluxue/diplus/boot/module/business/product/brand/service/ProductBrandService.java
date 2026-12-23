package com.diluxue.diplus.boot.module.business.product.brand.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.product.brand.domain.dto.ProductBrandAddDTO;
import com.diluxue.diplus.boot.module.business.product.brand.domain.dto.ProductBrandUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.brand.domain.dto.query.ProductBrandQueryDTO;
import com.diluxue.diplus.boot.module.business.product.brand.domain.entity.ProductBrandEntity;
import com.diluxue.diplus.boot.module.business.product.brand.domain.vo.ProductBrandVO;

import java.util.List;

/**
 * 品牌档案服务契约。
 *
 * @author Codex
 * @since 2026/12/22
 */
public interface ProductBrandService extends IService<ProductBrandEntity> {

    /**
     * 分页查询品牌档案。
     *
     * @param query 分页与筛选条件
     * @return 仅返回授权范围内的记录及其总数
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    PageResult<ProductBrandVO> queryPage(ProductBrandQueryDTO query);

    /**
     * 查询品牌档案列表。
     *
     * @param query 筛选条件
     * @return 范围内的有序档案
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    List<ProductBrandVO> queryList(ProductBrandQueryDTO query);

    /**
     * 查询品牌档案详情。
     *
     * @param id 待查询主键
     * @return 范围内的档案
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    ProductBrandVO queryDetail(Long id);

    /**
     * 新增品牌档案。
     *
     * @param input 新增资料
     * @return 新增或恢复的档案主键
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    String create(ProductBrandAddDTO input);

    /** 保存已完成整批校验的基础资料，任何失败回滚整批。 */
    void saveImported(java.util.List<ProductBrandAddDTO> rows);

    /**
     * 编辑品牌档案。
     *
     * @param input 原版本及本次提交字段
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void update(ProductBrandUpdateDTO input);

    /**
     * 删除品牌档案。
     *
     * @param input 档案标识及原版本
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void delete(ProductBrandUpdateDTO input);

    /**
     * 查询品牌档案可选项。
     *
     * @return 按字段权限拼接的可选项
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    List<SelectOptionVO> queryOptions();

    /**
     * 品牌档案启停。
     *
     * @param input 档案标识、版本及目标停用状态
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void updateStatus(ProductBrandUpdateDTO.Status input);
}
