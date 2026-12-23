package com.diluxue.diplus.boot.module.business.material.conversion.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.module.support.dict.service.DictService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.material.conversion.domain.dto.MaterialConversionAddDTO;
import com.diluxue.diplus.boot.module.business.material.conversion.domain.dto.MaterialConversionUpdateDTO;
import com.diluxue.diplus.boot.module.business.material.conversion.domain.dto.query.MaterialConversionQueryDTO;
import com.diluxue.diplus.boot.module.business.material.conversion.domain.entity.MaterialConversionEntity;
import com.diluxue.diplus.boot.module.business.material.conversion.domain.vo.MaterialConversionVO;
import java.math.BigDecimal;

/**
 * 单位换算服务契约。
 *
 * @author Codex
 * @since 2026/12/23
 */
public interface MaterialConversionService extends IService<MaterialConversionEntity>, DictService.ReferenceGuard {

    /**
     * 分页查询单位换算。
     *
     * @param query 分页与筛选条件
     * @return 仅返回授权范围内的记录及其总数
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    PageResult<MaterialConversionVO> queryPage(MaterialConversionQueryDTO query);

    /**
     * 查询单位换算详情。
     *
     * @param id 待查询主键
     * @return 范围内的档案
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    MaterialConversionVO queryDetail(Long id);

    /**
     * 新增单位换算。
     *
     * @param input 新增资料
     * @return 新增或恢复的档案主键
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    String create(MaterialConversionAddDTO input);

    /**
     * 编辑单位换算。
     *
     * @param input 原版本及本次提交字段
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void update(MaterialConversionUpdateDTO input);

    /**
     * 删除单位换算。
     *
     * @param input 档案标识及原版本
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void delete(MaterialConversionUpdateDTO input);

    /**
     * 单位换算启停。
     *
     * @param input 档案标识、版本及目标停用状态
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void updateStatus(MaterialConversionUpdateDTO.Status input);

    /** 按已启用的换算关系计算。缺少换算参数或查看权时拒绝。
     * @param input 目标方向、数量及面料参数
     * @return 目标单位数量
     */
    BigDecimal calculate(MaterialConversionQueryDTO.Trial input);

    /** 在物料建档事务内核对换算关系，单位或公式失效时拒绝。
     * @param purchase 采购单位
     * @param process 工艺单位
     * @param weight 克重
     * @param width 幅宽
     */
    void verifyPair(Long purchase, Long process, BigDecimal weight, BigDecimal width);
    /** 等量采购与工艺基数，供多单位换算保留中间精度。 */
    record Ratio(BigDecimal purchase, BigDecimal process) {}

    /** 按物料实际方向取得公共换算关系。 */
    Ratio ratio(Long purchase, Long process, BigDecimal weight, BigDecimal width);
}
