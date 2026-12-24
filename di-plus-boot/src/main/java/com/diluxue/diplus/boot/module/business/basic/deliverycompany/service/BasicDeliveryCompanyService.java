package com.diluxue.diplus.boot.module.business.basic.deliverycompany.service;

import com.diluxue.diplus.boot.module.business.basic.deliverycompany.domain.vo.BasicDeliveryCompanyExcelVO;
import java.util.List;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.basic.deliverycompany.domain.dto.BasicDeliveryCompanyAddDTO;
import com.diluxue.diplus.boot.module.business.basic.deliverycompany.domain.dto.BasicDeliveryCompanyUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.deliverycompany.domain.dto.query.BasicDeliveryCompanyQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.deliverycompany.domain.entity.BasicDeliveryCompanyEntity;
import com.diluxue.diplus.boot.module.business.basic.deliverycompany.domain.vo.BasicDeliveryCompanyVO;

/**
 * 送货公司档案服务契约。
 *
 * @author Codex
 * @since 2026/12/24
 */
public interface BasicDeliveryCompanyService extends IService<BasicDeliveryCompanyEntity> {

    /**
     * 分页查询送货公司档案。
     *
     * @param query 分页与筛选条件
     * @return 仅返回授权范围内的记录及其总数
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    PageResult<BasicDeliveryCompanyVO> queryPage(BasicDeliveryCompanyQueryDTO query);

    /**
     * 查询送货公司档案详情。
     *
     * @param id 待查询主键
     * @return 范围内的档案
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    BasicDeliveryCompanyVO queryDetail(Long id);

    /**
     * 新增送货公司档案。
     *
     * @param input 新增资料
     * @return 新增的档案主键
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    String create(BasicDeliveryCompanyAddDTO input);

    /**
     * 编辑送货公司档案。
     *
     * @param input 原版本及本次提交字段
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void update(BasicDeliveryCompanyUpdateDTO input);

    /**
     * 删除送货公司档案。
     *
     * @param input 档案标识及原版本
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void delete(BasicDeliveryCompanyUpdateDTO input);

    /**
     * 送货公司档案启停。
     *
     * @param input 档案标识、版本及目标停用状态
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void updateStatus(BasicDeliveryCompanyUpdateDTO.Status input);

    /** 查询下拉选项，仅返回当前可见内容。 */
    List<SelectOptionVO> queryOptions();

    List<BasicDeliveryCompanyExcelVO> exportRows(BasicDeliveryCompanyQueryDTO query);

    void saveImported(List<BasicDeliveryCompanyAddDTO> prepared);
}
