package com.diluxue.diplus.boot.module.business.basic.trade.service;

import com.diluxue.diplus.boot.module.business.basic.trade.domain.vo.BasicTradeExcelVO;
import java.util.List;
import com.diluxue.diplus.base.common.util.ExcelUtil.DynamicColumn;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.basic.trade.domain.dto.BasicTradeAddDTO;
import com.diluxue.diplus.boot.module.business.basic.trade.domain.dto.BasicTradeUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.trade.domain.dto.query.BasicTradeQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.trade.domain.entity.BasicTradeEntity;
import com.diluxue.diplus.boot.module.business.basic.trade.domain.vo.BasicTradeVO;

/**
 * 港口与进出口费用服务契约。
 *
 * @author Codex
 * @since 2026/12/29
 */
public interface BasicTradeService extends IService<BasicTradeEntity> {

    /**
     * 分页查询港口与进出口费用。
     *
     * @param query 分页与筛选条件
     * @return 仅返回授权范围内的记录及其总数
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    PageResult<BasicTradeVO> queryPage(BasicTradeQueryDTO query);

    /**
     * 查询港口与进出口费用详情。
     *
     * @param id 待查询主键
     * @return 范围内的档案
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    BasicTradeVO queryDetail(Long id);

    /**
     * 新增港口与进出口费用。
     *
     * @param input 新增资料
     * @return 新增的档案主键
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    String create(BasicTradeAddDTO input);

    /**
     * 编辑港口与进出口费用。
     *
     * @param input 原版本及本次提交字段
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void update(BasicTradeUpdateDTO input);

    /**
     * 删除港口与进出口费用。
     *
     * @param input 档案标识及原版本
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void delete(BasicTradeUpdateDTO input);

    /**
     * 港口与进出口费用启停。
     *
     * @param input 档案标识、版本及目标停用状态
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void updateStatus(BasicTradeUpdateDTO.Status input);

    /** 查询下拉选项，仅返回当前可见内容。 */
    List<SelectOptionVO> queryOptions();

    /** 仅取费用目录结构。 */
    List<BasicTradeVO> queryTree();

    /** 业务筛选结果与同一批记录的授权动态列按相同顺序返回。 */
    record Sheet(List<BasicTradeExcelVO> rows, List<DynamicColumn> dynamic) {}

    /** 不分页，复用列表的主表字段、来源和扩展条件。 */
    Sheet exportRows(BasicTradeQueryDTO query);

    /** 费用单引用时复核业务类别和价格权限并锁定来源。 */
    BasicTradeVO reference(Long id, String kind);
}
