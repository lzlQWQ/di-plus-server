package com.diluxue.diplus.boot.module.business.basic.deliveryaddress.service;

import com.diluxue.diplus.boot.module.business.basic.deliveryaddress.domain.vo.BasicDeliveryAddressExcelVO;
import java.util.List;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.basic.deliveryaddress.domain.dto.BasicDeliveryAddressAddDTO;
import com.diluxue.diplus.boot.module.business.basic.deliveryaddress.domain.dto.BasicDeliveryAddressUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.deliveryaddress.domain.dto.query.BasicDeliveryAddressQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.deliveryaddress.domain.entity.BasicDeliveryAddressEntity;
import com.diluxue.diplus.boot.module.business.basic.deliveryaddress.domain.vo.BasicDeliveryAddressVO;

/**
 * 送货地址档案服务契约。
 *
 * @author Codex
 * @since 2026/12/24
 */
public interface BasicDeliveryAddressService extends IService<BasicDeliveryAddressEntity> {

    /**
     * 分页查询送货地址档案。
     *
     * @param query 分页与筛选条件
     * @return 仅返回授权范围内的记录及其总数
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    PageResult<BasicDeliveryAddressVO> queryPage(BasicDeliveryAddressQueryDTO query);

    /**
     * 查询送货地址档案详情。
     *
     * @param id 待查询主键
     * @return 范围内的档案
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    BasicDeliveryAddressVO queryDetail(Long id);

    /**
     * 新增送货地址档案。
     *
     * @param input 新增资料
     * @return 新增的档案主键
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    String create(BasicDeliveryAddressAddDTO input);

    /**
     * 编辑送货地址档案。
     *
     * @param input 原版本及本次提交字段
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void update(BasicDeliveryAddressUpdateDTO input);

    /**
     * 删除送货地址档案。
     *
     * @param input 档案标识及原版本
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void delete(BasicDeliveryAddressUpdateDTO input);

    /**
     * 送货地址档案启停。
     *
     * @param input 档案标识、版本及目标停用状态
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void updateDefault(BasicDeliveryAddressUpdateDTO input);

    /** 调整启停状态，须先取消默认标记。 */
    void updateStatus(BasicDeliveryAddressUpdateDTO.Status input);

    /** 查询下拉选项，仅返回当前可见内容。 */
    List<SelectOptionVO> queryOptions();

    List<BasicDeliveryAddressExcelVO> exportRows(BasicDeliveryAddressQueryDTO query);

    void saveImported(List<BasicDeliveryAddressAddDTO> prepared);
}
