package com.diluxue.diplus.boot.module.business.basic.company.service;

import com.diluxue.diplus.boot.module.business.basic.company.domain.vo.BasicCompanyExcelVO;
import java.util.List;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.basic.company.domain.dto.BasicCompanyAddDTO;
import com.diluxue.diplus.boot.module.business.basic.company.domain.dto.BasicCompanyUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.company.domain.dto.query.BasicCompanyQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.company.domain.entity.BasicCompanyEntity;
import com.diluxue.diplus.boot.module.business.basic.company.domain.vo.BasicCompanyVO;

/**
 * 公司档案服务契约。
 *
 * @author Codex
 * @since 2026/12/23
 */
public interface BasicCompanyService extends IService<BasicCompanyEntity> {

    /**
     * 分页查询公司档案。
     *
     * @param query 分页与筛选条件
     * @return 仅返回授权范围内的记录及其总数
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    PageResult<BasicCompanyVO> queryPage(BasicCompanyQueryDTO query);

    /**
     * 查询公司档案详情。
     *
     * @param id 待查询主键
     * @return 范围内的档案
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    BasicCompanyVO queryDetail(Long id);

    /**
     * 新增公司档案。
     *
     * @param input 新增资料
     * @return 新增的档案主键
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    String create(BasicCompanyAddDTO input);

    /**
     * 编辑公司档案。
     *
     * @param input 原版本及本次提交字段
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void update(BasicCompanyUpdateDTO input);

    /**
     * 删除公司档案。
     *
     * @param input 档案标识及原版本
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void delete(BasicCompanyUpdateDTO input);

    /**
     * 公司档案启停。
     *
     * @param input 档案标识、版本及目标停用状态
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void updateStatus(BasicCompanyUpdateDTO.Status input);

    /** 查询下拉选项，仅返回当前可见内容。 */
    List<SelectOptionVO> queryOptions();

    List<BasicCompanyExcelVO> exportRows(BasicCompanyQueryDTO query);

    void saveImported(List<BasicCompanyAddDTO> prepared);
}
