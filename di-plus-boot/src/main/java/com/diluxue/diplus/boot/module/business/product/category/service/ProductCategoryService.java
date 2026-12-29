package com.diluxue.diplus.boot.module.business.product.category.service;

import com.diluxue.diplus.boot.module.business.product.common.domain.dto.ProductDispatchDTO;
import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.product.category.domain.dto.ProductCategoryAddDTO;
import com.diluxue.diplus.boot.module.business.product.category.domain.dto.ProductCategoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.category.domain.dto.query.ProductCategoryQueryDTO;
import com.diluxue.diplus.boot.module.business.product.category.domain.entity.ProductCategoryEntity;
import com.diluxue.diplus.boot.module.business.product.category.domain.vo.ProductCategoryVO;

import java.util.List;

/**
 * 款号分类服务契约。
 *
 * @author Codex
 * @since 2026/12/22
 */
public interface ProductCategoryService extends IService<ProductCategoryEntity> {

    /**
     * 分页查询款号分类。
     *
     * @param query 分页与筛选条件
     * @return 仅返回授权范围内的记录及其总数
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    PageResult<ProductCategoryVO> queryPage(ProductCategoryQueryDTO query);

    /**
     * 查询款号分类列表。
     *
     * @param query 筛选条件
     * @return 范围内的有序档案
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    List<ProductCategoryVO> queryList(ProductCategoryQueryDTO query);

    /**
     * 查询款号分类详情。
     *
     * @param id 待查询主键
     * @return 范围内的档案
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    ProductCategoryVO queryDetail(Long id);

    /**
     * 新增款号分类。
     *
     * @param input 新增资料
     * @return 新增或恢复的档案主键
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    String create(ProductCategoryAddDTO input);

    /** 保存已完成整批校验的基础资料，任何失败回滚整批。 */
    void saveImported(java.util.List<ProductCategoryAddDTO> rows);

    /**
     * 编辑款号分类。
     *
     * @param input 原版本及本次提交字段
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void update(ProductCategoryUpdateDTO input);

    /**
     * 删除款号分类。
     *
     * @param input 档案标识及原版本
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void delete(ProductCategoryUpdateDTO input);

    /**
     * 查询款号分类可选项。
     *
     * @return 按字段权限拼接的可选项
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    List<SelectOptionVO> queryOptions();

    /**
     * 款号分类调整同级顺序。
     *
     * @param input 档案标识、版本及目标方向
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void updatePosition(ProductCategoryUpdateDTO.Position input);

    /**
     * 模拟外部操作，任何来源或版本不符时拒绝。
     * @param input 原记录版本与模拟目标
     * @param dispatch 仅发送需填写接收方
     * @return 可处理条数，不产生外部请求
     */
    int previewTransfer(ProductDispatchDTO input,boolean dispatch);
}
