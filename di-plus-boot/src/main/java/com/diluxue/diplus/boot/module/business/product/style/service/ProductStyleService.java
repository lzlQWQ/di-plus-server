package com.diluxue.diplus.boot.module.business.product.style.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.product.style.domain.dto.ProductStyleAddDTO;
import com.diluxue.diplus.boot.module.business.product.style.domain.dto.ProductStyleUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.style.domain.dto.query.ProductStyleQueryDTO;
import com.diluxue.diplus.boot.module.business.product.style.domain.entity.ProductStyleEntity;
import com.diluxue.diplus.boot.module.business.product.style.domain.vo.ProductStyleVO;

import java.util.List;

/**
 * 款式风格服务契约。
 *
 * @author Codex
 * @since 2026/12/22
 */
public interface ProductStyleService extends IService<ProductStyleEntity> {

    /**
     * 分页查询款式风格。
     *
     * @param query 分页与筛选条件
     * @return 仅返回授权范围内的记录及其总数
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    PageResult<ProductStyleVO> queryPage(ProductStyleQueryDTO query);

    /**
     * 查询款式风格列表。
     *
     * @param query 筛选条件
     * @return 范围内的有序档案
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    List<ProductStyleVO> queryList(ProductStyleQueryDTO query);

    /**
     * 查询款式风格详情。
     *
     * @param id 待查询主键
     * @return 范围内的档案
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    ProductStyleVO queryDetail(Long id);

    /**
     * 新增款式风格。
     *
     * @param input 新增资料
     * @return 新增或恢复的档案主键
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    String create(ProductStyleAddDTO input);

    /**
     * 编辑款式风格。
     *
     * @param input 原版本及本次提交字段
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void update(ProductStyleUpdateDTO input);

    /**
     * 删除款式风格。
     *
     * @param input 档案标识及原版本
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void delete(ProductStyleUpdateDTO input);

    /**
     * 查询款式风格可选项。
     *
     * @return 按字段权限拼接的可选项
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    List<SelectOptionVO> queryOptions();
}
