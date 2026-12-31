package com.diluxue.diplus.boot.module.business.product.color.service;

import com.diluxue.diplus.boot.module.business.product.common.domain.dto.ProductDispatchDTO;
import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.product.color.domain.dto.ProductColorAddDTO;
import com.diluxue.diplus.boot.module.business.product.color.domain.dto.ProductColorUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.color.domain.dto.query.ProductColorQueryDTO;
import com.diluxue.diplus.boot.module.business.product.color.domain.entity.ProductColorEntity;
import com.diluxue.diplus.boot.module.business.product.color.domain.vo.ProductColorVO;

import java.util.List;

/**
 * 颜色档案服务契约。
 *
 * @author Codex
 * @since 2026/12/22
 */
public interface ProductColorService extends IService<ProductColorEntity> {

    /**
     * 分页查询颜色档案。
     *
     * @param query 分页与筛选条件
     * @return 仅返回授权范围内的记录及其总数
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    PageResult<ProductColorVO> queryPage(ProductColorQueryDTO query);

    /**
     * 查询颜色档案列表。
     *
     * @param query 筛选条件
     * @return 范围内的有序档案
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    List<ProductColorVO> queryList(ProductColorQueryDTO query);

    /**
     * 查询颜色档案详情。
     *
     * @param id 待查询主键
     * @return 范围内的档案
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    ProductColorVO queryDetail(Long id);

    /**
     * 新增颜色档案。
     *
     * @param input 新增资料
     * @return 新增或恢复的档案主键
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    String create(ProductColorAddDTO input);

    /** 保存已完成整批校验的基础资料，任何失败回滚整批。 */
    void saveImported(java.util.List<ProductColorAddDTO> rows);

    /**
     * 编辑颜色档案。
     *
     * @param input 原版本及本次提交字段
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void update(ProductColorUpdateDTO input);

    /**
     * 删除颜色档案。
     *
     * @param input 档案标识及原版本
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void delete(ProductColorUpdateDTO input);

    /**
     * 查询颜色档案可选项。
     *
     * @return 按字段权限拼接的可选项
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    List<SelectOptionVO> queryOptions();

    /**
     * 颜色档案调整审核状态。
     *
     * @param input 档案标识、版本及目标颜色审核状态
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void updateApproval(ProductColorUpdateDTO.Approval input);

    /** 从已核实的来源接收审核人和时间。 */
    void updateSourceApproval(ProductColorUpdateDTO.Approval input, Long reviewer, java.time.LocalDateTime time);

    /**
     * 颜色档案启停。
     *
     * @param input 档案标识、版本及目标停用状态
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void updateStatus(ProductColorUpdateDTO.Status input);

    /**
     * 模拟外部操作，任何来源或版本不符时拒绝。
     * @param input 原记录版本与模拟目标
     * @param dispatch 仅发送需填写接收方
     * @return 可处理条数，不产生外部请求
     */
    int previewTransfer(ProductDispatchDTO input,boolean dispatch);
}
