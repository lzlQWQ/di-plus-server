package com.diluxue.diplus.boot.module.business.basic.freight.service;

import com.diluxue.diplus.boot.module.business.basic.freight.domain.vo.BasicFreightExcelVO;
import java.util.List;
import com.diluxue.diplus.base.common.util.ExcelUtil.DynamicColumn;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.basic.freight.domain.dto.BasicFreightAddDTO;
import com.diluxue.diplus.boot.module.business.basic.freight.domain.dto.BasicFreightUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.freight.domain.dto.query.BasicFreightQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.freight.domain.entity.BasicFreightEntity;
import com.diluxue.diplus.boot.module.business.basic.freight.domain.vo.BasicFreightVO;

/**
 * 分段运价服务契约。
 *
 * @author Codex
 * @since 2026/12/29
 */
public interface BasicFreightService extends IService<BasicFreightEntity> {

    /**
     * 分页查询分段运价。
     *
     * @param query 分页与筛选条件
     * @return 仅返回授权范围内的记录及其总数
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    PageResult<BasicFreightVO> queryPage(BasicFreightQueryDTO query);

    /**
     * 查询分段运价详情。
     *
     * @param id 待查询主键
     * @return 范围内的档案
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    BasicFreightVO queryDetail(Long id);

    /**
     * 新增分段运价。
     *
     * @param input 新增资料
     * @return 新增的档案主键
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    String create(BasicFreightAddDTO input);

    /**
     * 编辑分段运价。
     *
     * @param input 原版本及本次提交字段
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void update(BasicFreightUpdateDTO input);

    /**
     * 删除分段运价。
     *
     * @param input 档案标识及原版本
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void delete(BasicFreightUpdateDTO input);

    /**
     * 分段运价启停。
     *
     * @param input 档案标识、版本及目标停用状态
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    void updateStatus(BasicFreightUpdateDTO.Status input);

    /** 查询下拉选项，仅返回当前可见内容。 */
    List<SelectOptionVO> queryOptions();

    /** 业务筛选结果与同一批记录的授权动态列按相同顺序返回。 */
    record Sheet(List<BasicFreightExcelVO> rows, List<DynamicColumn> dynamic) {}

    /** 不分页，复用列表的主表字段、来源和扩展条件。 */
    Sheet exportRows(BasicFreightQueryDTO query);

    void saveImported(List<BasicFreightAddDTO> prepared);

    /** 审核运价。 */
    void review(BasicFreightUpdateDTO.Review input, boolean approve);

    /** 匹配有效运价。 */
    BasicFreightVO match(BasicFreightQueryDTO.Match input);

    /** 查询已审运价快照。 */
    List<BasicFreightVO> history(Long input);

    /** 选择运价供应商。 */
    List<SelectOptionVO> supplierOptions();

    /** 已校验输入的事务插入，仅供服务内批量保存调用。 */
    String insertPrepared(BasicFreightAddDTO input);
}
