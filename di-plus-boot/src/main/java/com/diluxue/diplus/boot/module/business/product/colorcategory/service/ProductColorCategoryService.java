package com.diluxue.diplus.boot.module.business.product.colorcategory.service;

import com.diluxue.diplus.boot.module.business.product.common.domain.dto.ProductDispatchDTO;
import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.product.colorcategory.domain.dto.ProductColorCategoryAddDTO;
import com.diluxue.diplus.boot.module.business.product.colorcategory.domain.dto.ProductColorCategoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.colorcategory.domain.dto.query.ProductColorCategoryQueryDTO;
import com.diluxue.diplus.boot.module.business.product.colorcategory.domain.entity.ProductColorCategoryEntity;
import com.diluxue.diplus.boot.module.business.product.colorcategory.domain.vo.ProductColorCategoryVO;

import java.util.List;

/**
 * 颜色分类服务契约。
 *
 * @author Codex
 * @since 2026/12/22
 */
public interface ProductColorCategoryService extends IService<ProductColorCategoryEntity> {

    /**
     * 分页查询颜色分类。
     *
     * @param query 分页与筛选条件
     * @return 仅返回授权范围内的记录及其总数
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    PageResult<ProductColorCategoryVO> queryPage(ProductColorCategoryQueryDTO query);

    /**
     * 查询颜色分类列表。
     *
     * @param query 筛选条件
     * @return 范围内的有序档案
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    List<ProductColorCategoryVO> queryList(ProductColorCategoryQueryDTO query);

    /**
     * 查询颜色分类详情。
     *
     * @param id 待查询主键
     * @return 范围内的档案
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    ProductColorCategoryVO queryDetail(Long id);

    /**
     * 新增颜色分类。
     *
     * @param input 新增资料
     * @return 新增或恢复的档案主键
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    String create(ProductColorCategoryAddDTO input);

    /** 保存已完成整批校验的基础资料，任何失败回滚整批。 */
    void saveImported(java.util.List<ProductColorCategoryAddDTO> rows);

    /**
     * 编辑颜色分类。
     *
     * @param input 原版本及本次提交字段
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void update(ProductColorCategoryUpdateDTO input);

    /**
     * 删除颜色分类。
     *
     * @param input 档案标识及原版本
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void delete(ProductColorCategoryUpdateDTO input);

    /**
     * 颜色分类调整同级顺序。
     *
     * @param input 档案标识、版本及目标方向
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void updatePosition(ProductColorCategoryUpdateDTO.Position input);

    /**
     * 模拟外部操作，任何来源或版本不符时拒绝。
     * @param input 原记录版本与模拟目标
     * @param dispatch 仅发送需填写接收方
     * @return 可处理条数，不产生外部请求
     */
    int previewTransfer(ProductDispatchDTO input,boolean dispatch);
}
