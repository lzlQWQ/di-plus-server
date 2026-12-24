package com.diluxue.diplus.boot.module.business.basic.transport.service;

import com.diluxue.diplus.boot.module.business.basic.transport.domain.vo.BasicTransportExcelVO;
import java.util.List;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.basic.transport.domain.dto.BasicTransportAddDTO;
import com.diluxue.diplus.boot.module.business.basic.transport.domain.dto.BasicTransportUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.transport.domain.dto.query.BasicTransportQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.transport.domain.entity.BasicTransportEntity;
import com.diluxue.diplus.boot.module.business.basic.transport.domain.vo.BasicTransportVO;

/**
 * 运输方式档案服务契约。
 *
 * @author Codex
 * @since 2026/12/24
 */
public interface BasicTransportService extends IService<BasicTransportEntity> {

    /**
     * 分页查询运输方式档案。
     *
     * @param query 分页与筛选条件
     * @return 仅返回授权范围内的记录及其总数
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    PageResult<BasicTransportVO> queryPage(BasicTransportQueryDTO query);

    /**
     * 查询运输方式档案详情。
     *
     * @param id 待查询主键
     * @return 范围内的档案
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    BasicTransportVO queryDetail(Long id);

    /**
     * 新增运输方式档案。
     *
     * @param input 新增资料
     * @return 新增的档案主键
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    String create(BasicTransportAddDTO input);

    /**
     * 编辑运输方式档案。
     *
     * @param input 原版本及本次提交字段
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void update(BasicTransportUpdateDTO input);

    /**
     * 删除运输方式档案。
     *
     * @param input 档案标识及原版本
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void delete(BasicTransportUpdateDTO input);

    /**
     * 运输方式档案启停。
     *
     * @param input 档案标识、版本及目标停用状态
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void updateStatus(BasicTransportUpdateDTO.Status input);

    /** 查询下拉选项，仅返回当前可见内容。 */
    List<SelectOptionVO> queryOptions();

    List<BasicTransportExcelVO> exportRows(BasicTransportQueryDTO query);

    void saveImported(List<BasicTransportAddDTO> prepared);
}
