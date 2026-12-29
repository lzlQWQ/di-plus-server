package com.diluxue.diplus.boot.module.business.product.size.service;

import com.diluxue.diplus.boot.module.business.product.common.domain.dto.ProductDispatchDTO;
import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.product.size.domain.dto.ProductSizeAddDTO;
import com.diluxue.diplus.boot.module.business.product.size.domain.dto.ProductSizeUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.size.domain.dto.query.ProductSizeQueryDTO;
import com.diluxue.diplus.boot.module.business.product.size.domain.entity.ProductSizeEntity;
import com.diluxue.diplus.boot.module.business.product.size.domain.vo.ProductSizeVO;

import java.util.List;

/**
 * 尺码档案服务契约。
 *
 * @author Codex
 * @since 2026/12/22
 */
public interface ProductSizeService extends IService<ProductSizeEntity> {

    /**
     * 分页查询尺码档案。
     *
     * @param query 分页与筛选条件
     * @return 仅返回授权范围内的记录及其总数
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    PageResult<ProductSizeVO> queryPage(ProductSizeQueryDTO query);

    /**
     * 查询尺码档案列表。
     *
     * @param query 筛选条件
     * @return 范围内的有序档案
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    List<ProductSizeVO> queryList(ProductSizeQueryDTO query);

    /**
     * 查询尺码档案详情。
     *
     * @param id 待查询主键
     * @return 范围内的档案
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    ProductSizeVO queryDetail(Long id);

    /**
     * 新增尺码档案。
     *
     * @param input 新增资料
     * @return 新增或恢复的档案主键
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    String create(ProductSizeAddDTO input);

    /** 保存已完成整批校验的基础资料，任何失败回滚整批。 */
    void saveImported(java.util.List<ProductSizeAddDTO> rows);

    /**
     * 编辑尺码档案。
     *
     * @param input 原版本及本次提交字段
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void update(ProductSizeUpdateDTO input);

    /**
     * 删除尺码档案。
     *
     * @param input 档案标识及原版本
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void delete(ProductSizeUpdateDTO input);

    /**
     * 尺码档案启停。
     *
     * @param input 档案标识、版本及目标停用状态
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void updateStatus(ProductSizeUpdateDTO.Status input);

    /**
     * 模拟外部操作，任何来源或版本不符时拒绝。
     * @param input 原记录版本与模拟目标
     * @param dispatch 仅发送需填写接收方
     * @return 可处理条数，不产生外部请求
     */
    int previewTransfer(ProductDispatchDTO input,boolean dispatch);
}
