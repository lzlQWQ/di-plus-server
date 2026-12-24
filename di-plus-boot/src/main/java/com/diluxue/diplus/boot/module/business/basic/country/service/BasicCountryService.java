package com.diluxue.diplus.boot.module.business.basic.country.service;

import com.diluxue.diplus.boot.module.business.basic.country.domain.vo.BasicCountryExcelVO;
import java.util.List;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.basic.country.domain.dto.BasicCountryAddDTO;
import com.diluxue.diplus.boot.module.business.basic.country.domain.dto.BasicCountryUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.country.domain.dto.query.BasicCountryQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.country.domain.entity.BasicCountryEntity;
import com.diluxue.diplus.boot.module.business.basic.country.domain.vo.BasicCountryVO;

/**
 * 国家地区档案服务契约。
 *
 * @author Codex
 * @since 2026/12/23
 */
public interface BasicCountryService extends IService<BasicCountryEntity> {

    /**
     * 分页查询国家地区档案。
     *
     * @param query 分页与筛选条件
     * @return 仅返回授权范围内的记录及其总数
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    PageResult<BasicCountryVO> queryPage(BasicCountryQueryDTO query);

    /**
     * 查询国家地区档案详情。
     *
     * @param id 待查询主键
     * @return 范围内的档案
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    BasicCountryVO queryDetail(Long id);

    /**
     * 新增国家地区档案。
     *
     * @param input 新增资料
     * @return 新增的档案主键
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    String create(BasicCountryAddDTO input);

    /**
     * 编辑国家地区档案。
     *
     * @param input 原版本及本次提交字段
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void update(BasicCountryUpdateDTO input);

    /**
     * 删除国家地区档案。
     *
     * @param input 档案标识及原版本
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void delete(BasicCountryUpdateDTO input);

    /** 查询下拉选项，仅返回当前可见内容。 */
    List<SelectOptionVO> queryOptions();

    /** 查询树形列表，仅返回当前可见内容。 */
    List<BasicCountryVO> queryList(BasicCountryQueryDTO query);
    /** 移动同级相邻记录。 */
    void updatePosition(BasicCountryUpdateDTO.Position input);

    List<BasicCountryExcelVO> exportRows(BasicCountryQueryDTO query);
}
