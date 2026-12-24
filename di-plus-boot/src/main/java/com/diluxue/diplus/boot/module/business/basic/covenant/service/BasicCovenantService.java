package com.diluxue.diplus.boot.module.business.basic.covenant.service;

import com.diluxue.diplus.boot.module.business.basic.covenant.domain.vo.BasicCovenantExcelVO;
import java.util.List;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.basic.covenant.domain.dto.BasicCovenantAddDTO;
import com.diluxue.diplus.boot.module.business.basic.covenant.domain.dto.BasicCovenantUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.covenant.domain.dto.query.BasicCovenantQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.covenant.domain.entity.BasicCovenantEntity;
import com.diluxue.diplus.boot.module.business.basic.covenant.domain.vo.BasicCovenantVO;

/**
 * 合同条款档案服务契约。
 *
 * @author Codex
 * @since 2026/12/24
 */
public interface BasicCovenantService extends IService<BasicCovenantEntity> {

    /** 旧版编号按原系统顺序转换，存储和显示统一使用中文名称。 */
    static String importType(String raw) {
        if (raw == null) return null;
        return switch (raw.strip()) {
            case "1", "面料采购单" -> "面料采购单";
            case "2", "辅料采购单" -> "辅料采购单";
            case "3", "预付款单" -> "预付款单";
            case "4", "外协加工单" -> "外协加工单";
            default -> null;
        };
    }

    /**
     * 分页查询合同条款档案。
     *
     * @param query 分页与筛选条件
     * @return 仅返回授权范围内的记录及其总数
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    PageResult<BasicCovenantVO> queryPage(BasicCovenantQueryDTO query);

    /**
     * 查询合同条款档案详情。
     *
     * @param id 待查询主键
     * @return 范围内的档案
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    BasicCovenantVO queryDetail(Long id);

    /**
     * 新增合同条款档案。
     *
     * @param input 新增资料
     * @return 新增的档案主键
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    String create(BasicCovenantAddDTO input);

    /**
     * 编辑合同条款档案。
     *
     * @param input 原版本及本次提交字段
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void update(BasicCovenantUpdateDTO input);

    /**
     * 删除合同条款档案。
     *
     * @param input 档案标识及原版本
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void delete(BasicCovenantUpdateDTO input);

    /**
     * 合同条款档案启停。
     *
     * @param input 档案标识、版本及目标停用状态
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void updateStatus(BasicCovenantUpdateDTO.Status input);

    /** 查询下拉选项，仅返回当前可见内容。 */
    List<SelectOptionVO> queryOptions();

    /** 返回供应商地址可带入的合同名称快照。 */
    SelectOptionVO queryReference(Long id);

    List<BasicCovenantExcelVO> exportRows(BasicCovenantQueryDTO query);

    void saveImported(List<BasicCovenantAddDTO> prepared);
}
