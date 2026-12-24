package com.diluxue.diplus.boot.module.business.basic.deliverycategory.service;

import com.diluxue.diplus.boot.module.business.basic.deliverycategory.domain.vo.BasicDeliveryCategoryExcelVO;
import java.util.List;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.basic.deliverycategory.domain.dto.BasicDeliveryCategoryAddDTO;
import com.diluxue.diplus.boot.module.business.basic.deliverycategory.domain.dto.BasicDeliveryCategoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.deliverycategory.domain.dto.query.BasicDeliveryCategoryQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.deliverycategory.domain.entity.BasicDeliveryCategoryEntity;
import com.diluxue.diplus.boot.module.business.basic.deliverycategory.domain.vo.BasicDeliveryCategoryVO;

/**
 * 送货公司分类服务契约。
 *
 * @author Codex
 * @since 2026/12/24
 */
public interface BasicDeliveryCategoryService extends IService<BasicDeliveryCategoryEntity> {

    /**
     * 分页查询送货公司分类。
     *
     * @param query 分页与筛选条件
     * @return 仅返回授权范围内的记录及其总数
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    PageResult<BasicDeliveryCategoryVO> queryPage(BasicDeliveryCategoryQueryDTO query);

    /**
     * 查询送货公司分类详情。
     *
     * @param id 待查询主键
     * @return 范围内的档案
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    BasicDeliveryCategoryVO queryDetail(Long id);

    /**
     * 新增送货公司分类。
     *
     * @param input 新增资料
     * @return 新增的档案主键
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    String create(BasicDeliveryCategoryAddDTO input);

    /**
     * 编辑送货公司分类。
     *
     * @param input 原版本及本次提交字段
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void update(BasicDeliveryCategoryUpdateDTO input);

    /**
     * 删除送货公司分类。
     *
     * @param input 档案标识及原版本
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void delete(BasicDeliveryCategoryUpdateDTO input);

    /**
     * 送货公司分类启停。
     *
     * @param input 档案标识、版本及目标停用状态
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void updateStatus(BasicDeliveryCategoryUpdateDTO.Status input);

    /** 查询下拉选项，仅返回当前可见内容。 */
    List<SelectOptionVO> queryOptions();

    /** 返回当前权限下完整分类树的平铺节点。 */
    List<BasicDeliveryCategoryVO> queryList();

    List<BasicDeliveryCategoryExcelVO> exportRows(BasicDeliveryCategoryQueryDTO query);

    void saveImported(List<BasicDeliveryCategoryAddDTO> prepared);
}
