package com.diluxue.diplus.boot.module.business.partner.supplieraddress.service;

import com.diluxue.diplus.boot.module.business.partner.supplieraddress.domain.vo.PartnerSupplierAddressExcelVO;
import java.util.List;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.partner.supplieraddress.domain.dto.PartnerSupplierAddressAddDTO;
import com.diluxue.diplus.boot.module.business.partner.supplieraddress.domain.dto.PartnerSupplierAddressUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.supplieraddress.domain.dto.query.PartnerSupplierAddressQueryDTO;
import com.diluxue.diplus.boot.module.business.partner.supplieraddress.domain.entity.PartnerSupplierAddressEntity;
import com.diluxue.diplus.boot.module.business.partner.supplieraddress.domain.vo.PartnerSupplierAddressVO;

/**
 * 供应商地址档案服务契约。
 *
 * @author Codex
 * @since 2026/12/24
 */
public interface PartnerSupplierAddressService extends IService<PartnerSupplierAddressEntity> {

    /**
     * 分页查询供应商地址档案。
     *
     * @param query 分页与筛选条件
     * @return 仅返回授权范围内的记录及其总数
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    PageResult<PartnerSupplierAddressVO> queryPage(PartnerSupplierAddressQueryDTO query);

    /**
     * 查询供应商地址档案详情。
     *
     * @param id 待查询主键
     * @return 范围内的档案
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    PartnerSupplierAddressVO queryDetail(Long id);

    /**
     * 新增供应商地址档案。
     *
     * @param input 新增资料
     * @return 新增的档案主键
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    String create(PartnerSupplierAddressAddDTO input);

    /**
     * 编辑供应商地址档案。
     *
     * @param input 原版本及本次提交字段
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void update(PartnerSupplierAddressUpdateDTO input);

    /**
     * 删除供应商地址档案。
     *
     * @param input 档案标识及原版本
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void delete(PartnerSupplierAddressUpdateDTO input);

    /**
     * 供应商地址档案启停。
     *
     * @param input 档案标识、版本及目标停用状态
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void updateStatus(PartnerSupplierAddressUpdateDTO.Status input);

    /** 查询下拉选项，仅返回当前可见内容。 */
    List<SelectOptionVO> queryOptions();

    List<PartnerSupplierAddressExcelVO> exportRows(PartnerSupplierAddressQueryDTO query);

    void saveImported(List<PartnerSupplierAddressAddDTO> prepared);
    /** 新关联只允许选择启用的供应商。 */
    List<SelectOptionVO> supplierOptions();
}
