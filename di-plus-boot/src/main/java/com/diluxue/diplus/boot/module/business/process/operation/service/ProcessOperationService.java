package com.diluxue.diplus.boot.module.business.process.operation.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.boot.module.business.process.operation.domain.bo.ProcessOperationPreparedBO;
import com.diluxue.diplus.boot.module.business.process.operation.domain.dto.ProcessOperationAddDTO;
import com.diluxue.diplus.boot.module.business.process.operation.domain.dto.ProcessOperationBatchDTO;
import com.diluxue.diplus.boot.module.business.process.operation.domain.dto.ProcessOperationOrderMoveDTO;
import com.diluxue.diplus.boot.module.business.process.operation.domain.dto.ProcessOperationUpdateDTO;
import com.diluxue.diplus.boot.module.business.process.operation.domain.dto.query.ProcessOperationQueryDTO;
import com.diluxue.diplus.boot.module.business.process.operation.domain.entity.ProcessOperationEntity;
import com.diluxue.diplus.boot.module.business.process.operation.domain.vo.ProcessOperationExcelVO;
import com.diluxue.diplus.boot.module.business.process.operation.domain.vo.ProcessOperationLogVO;
import com.diluxue.diplus.boot.module.business.process.operation.domain.vo.ProcessOperationVO;

import java.util.List;

/**
 * 工序档案业务服务接口。
 *
 * @author lzl
 * @since 2026/12/24
 */
public interface ProcessOperationService extends IService<ProcessOperationEntity> {

    /**
     * 同源分页查询工序档案（支持分类含子孙、工序组集合、部位反查及表头过滤排序）。
     *
     * @param query 分页筛选排序参数
     * @return 工序分页视图结果
     */
    PageResult<ProcessOperationVO> queryPage(ProcessOperationQueryDTO query);

    /**
     * 查询单条工序档案详情（含关联部位有序明细与跨资源名称）。
     *
     * @param id 工序主键 ID
     * @return 工序详情视图
     */
    ProcessOperationVO queryDetail(Long id);

    /**
     * 新建工序档案（留空发 PO 码锁码、计算只读工序单价、校验 4 标志互斥与组末唯一、写入部位关系）。
     *
     * @param input 经过字段权限过滤的新增请求参数
     * @return 新建工序主键 ID
     */
    Long create(ProcessOperationAddDTO input);

    /**
     * 编辑工序档案（已审核锁定、差异合并、自动编码锁定、服务端重算工序单价、同步部位关系）。
     *
     * @param input 经过字段权限过滤的编辑请求参数
     */
    void update(ProcessOperationUpdateDTO input);

    /**
     * 批量启用或停用工序档案（前置状态不符整批拒绝，不改变审核状态）。
     *
     * @param input        批量定位参数
     * @param targetStatus 目标启停状态（0 停用、1 启用）
     */
    void changeStatus(ProcessOperationBatchDTO input, int targetStatus);

    /**
     * 批量单级审核或撤销审核（0 ↔ 1，写/清审核人与审核时间，任一不符整批拒绝）。
     *
     * @param input   批量定位参数
     * @param approve {@code true} 审核，{@code false} 撤销审核
     */
    void changeAudit(ProcessOperationBatchDTO input, boolean approve);

    /**
     * 同分类上下移调整工序排序号（遇已审核行拒绝，撞号按最小连续行段重排）。
     *
     * @param input 调序请求参数
     */
    void moveOrder(ProcessOperationOrderMoveDTO input);

    /**
     * 批量移动工序至目标未删除分类（全部目标未审核且不破坏目标分类同组组末唯一）。
     *
     * @param input 移动分类请求参数
     */
    void moveCategory(ProcessOperationBatchDTO input);

    /**
     * 按默认序生成前置工序（支持勾选子集或整分类全部工序，遇已审核整批拒绝）。
     *
     * @param input 前置工序生成参数
     */
    void generatePre(ProcessOperationBatchDTO input);

    /**
     * 批量逻辑删除工序（锁内核验未审核及无前置工序/部位默认工序/外发工序引用，同步软删部位关联）。
     *
     * @param input 批量删除定位参数
     */
    void delete(ProcessOperationBatchDTO input);

    /**
     * 按 CURRENT 或 ALL 范围全量导出工序档案（上限 10,000 行，空数据抛业务异常）。
     *
     * @param query 导出筛选与范围参数
     * @return 服务端转换后的受控导出模型列表
     */
    List<ProcessOperationExcelVO> queryExport(ProcessOperationQueryDTO query);

    /**
     * 查询工序下拉选项列表（仅拼接有查看权的编码与名称，均无权回退主键 ID）。
     *
     * @param onlyEnabled 是否仅返回启用态工序
     * @param groupId     可选按所属工序组过滤
     * @param excludeId   可选排除指定工序 ID
     * @return 下拉选项列表
     */
    List<SelectOptionVO> queryOptions(Boolean onlyEnabled, Long groupId, Long excludeId);

    /**
     * 分页查询指定工序档案的受控变更摘要日志（强制绑定业务类型 403）。
     *
     * @param id    工序主键 ID
     * @param query 日志分页筛选参数
     * @return 受控变更摘要日志分页结果
     */
    PageResult<ProcessOperationLogVO> queryLogs(Long id, DataChangeLogQueryDTO query);

    /**
     * 在单个本地事务中整批保存 19 列导入预检结果（按序锁行核验版本/审核状态/唯一约束，任一失败整批回滚）。
     *
     * @param prepared 预检通过的准备对象列表
     */
    void saveImported(List<ProcessOperationPreparedBO> prepared);
}
