package com.diluxue.diplus.boot.module.business.material.category.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.module.support.dict.service.DictService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.material.category.domain.dto.MaterialCategoryAddDTO;
import com.diluxue.diplus.boot.module.business.material.category.domain.dto.MaterialCategoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.material.category.domain.dto.query.MaterialCategoryQueryDTO;
import com.diluxue.diplus.boot.module.business.material.category.domain.entity.MaterialCategoryEntity;
import com.diluxue.diplus.boot.module.business.material.category.domain.vo.MaterialCategoryVO;
import java.util.List;

/**
 * 物料分类服务契约。
 *
 * @author Codex
 * @since 2026/12/23
 */
public interface MaterialCategoryService extends IService<MaterialCategoryEntity>, DictService.ReferenceGuard {
    /** 在未筛选的同父级列表中移动一位。 */
    void updatePosition(MaterialCategoryUpdateDTO.Position input);

    /**
     * 分页查询物料分类。
     *
     * @param query 分页与筛选条件
     * @return 仅返回授权范围内的记录及其总数
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    PageResult<MaterialCategoryVO> queryPage(MaterialCategoryQueryDTO query);

    /**
     * 查询物料分类列表。
     *
     * @param query 筛选条件
     * @return 范围内的有序档案
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    List<MaterialCategoryVO> queryList(MaterialCategoryQueryDTO query);

    /**
     * 查询物料分类详情。
     *
     * @param id 待查询主键
     * @return 范围内的档案
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    MaterialCategoryVO queryDetail(Long id);

    /**
     * 新增物料分类。
     *
     * @param input 新增资料
     * @return 新增或恢复的档案主键
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    String create(MaterialCategoryAddDTO input);

    /** 保存已完成整批校验的基础资料，任何失败回滚整批。 */
    void saveImported(java.util.List<MaterialCategoryAddDTO> rows);

    /**
     * 编辑物料分类。
     *
     * @param input 原版本及本次提交字段
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void update(MaterialCategoryUpdateDTO input);

    /**
     * 删除物料分类。
     *
     * @param input 档案标识及原版本
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void delete(MaterialCategoryUpdateDTO input);

    /**
     * 物料分类启停。
     *
     * @param input 档案标识、版本及目标停用状态
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void updateStatus(MaterialCategoryUpdateDTO.Status input);

    /** 在物料建档事务内锁定所选分类和完整父链。
     * @param id 目标分类
     * @return 锁后记录
     * @throws BusinessException 父链成环、断开、跨类型或存在停用节点
     */
    MaterialCategoryEntity active(Long id);
}
