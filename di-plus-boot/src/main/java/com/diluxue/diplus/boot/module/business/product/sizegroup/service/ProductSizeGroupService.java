package com.diluxue.diplus.boot.module.business.product.sizegroup.service;

import com.diluxue.diplus.boot.module.business.product.common.domain.dto.ProductDispatchDTO;
import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.product.sizegroup.domain.dto.ProductSizeGroupAddDTO;
import com.diluxue.diplus.boot.module.business.product.sizegroup.domain.dto.ProductSizeGroupUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.sizegroup.domain.dto.query.ProductSizeGroupQueryDTO;
import com.diluxue.diplus.boot.module.business.product.sizegroup.domain.entity.ProductSizeGroupEntity;
import com.diluxue.diplus.boot.module.business.product.sizegroup.domain.vo.ProductSizeGroupVO;

import java.util.List;

/**
 * 尺码组服务契约。
 *
 * @author Codex
 * @since 2026/12/22
 */
public interface ProductSizeGroupService extends IService<ProductSizeGroupEntity> {

    /**
     * 分页查询尺码组。
     *
     * @param query 分页与筛选条件
     * @return 仅返回授权范围内的记录及其总数
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    PageResult<ProductSizeGroupVO> queryPage(ProductSizeGroupQueryDTO query);

    /**
     * 查询尺码组列表。
     *
     * @param query 筛选条件
     * @return 范围内的有序档案
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    List<ProductSizeGroupVO> queryList(ProductSizeGroupQueryDTO query);

    /**
     * 查询尺码组详情。
     *
     * @param id 待查询主键
     * @return 范围内的档案
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    ProductSizeGroupVO queryDetail(Long id);

    /**
     * 新增尺码组。
     *
     * @param input 新增资料
     * @return 新增或恢复的档案主键
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    String create(ProductSizeGroupAddDTO input);

    /** 保存已完成整批校验的基础资料，任何失败回滚整批。 */
    void saveImported(java.util.List<ProductSizeGroupAddDTO> rows);

    /**
     * 编辑尺码组。
     *
     * @param input 原版本及本次提交字段
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void update(ProductSizeGroupUpdateDTO input);

    /**
     * 删除尺码组。
     *
     * @param input 档案标识及原版本
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void delete(ProductSizeGroupUpdateDTO input);

    /**
     * 查询尺码组可选项。
     *
     * @return 按字段权限拼接的可选项
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    List<SelectOptionVO> queryOptions();

    /**
     * 尺码组启停。
     *
     * @param input 档案标识、版本及目标停用状态
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void updateStatus(ProductSizeGroupUpdateDTO.Status input);

    /**
     * 模拟外部操作，任何来源或版本不符时拒绝。
     * @param input 原记录版本与模拟目标
     * @param dispatch 仅发送需填写接收方
     * @return 可处理条数，不产生外部请求
     */
    int previewTransfer(ProductDispatchDTO input,boolean dispatch);
}
