package com.diluxue.diplus.boot.module.business.aps.workflow.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.dto.ApsWorkflowActionDTO;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.dto.ApsWorkflowAddDTO;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.dto.ApsWorkflowUpdateDTO;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.dto.query.ApsWorkflowQueryDTO;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.entity.ApsWorkflowEntity;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.vo.ApsWorkflowExcelVO;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.vo.ApsWorkflowVO;

import java.util.List;

/**
 * 排产档案生产流程业务服务接口。
 *
 * <p>提供流程主档分页、详情、下拉候选、新建、编辑、批量删除，以及流程节点行与子流程维护、
 * 相邻调序、推算目标与参与项设置、生成默认推算、受控导出、明细工作簿读取及供生产周期复用的完整结构加锁查询。</p>
 *
 * @author lzl
 * @since 2026/12/28
 */
public interface ApsWorkflowService extends IService<ApsWorkflowEntity> {

    /**
     * 分页查询生产流程主档列表（数据范围隔离、动态字段筛选与表头过滤排序同源）。
     *
     * @param query 查询与分页参数
     * @return 生产流程分页视图结果
     */
    PageResult<ApsWorkflowVO> queryPage(ApsWorkflowQueryDTO query);

    /**
     * 查询单条生产流程详情（含版本号、主档动态字段、授权节点行与子项、审计人姓名）。
     *
     * @param id 生产流程主键 ID
     * @return 生产流程详情视图对象
     */
    ApsWorkflowVO queryDetail(Long id);

    /**
     * 查询生产流程下拉候选选项（支持按订单类型及是否包含主排产节点过滤，按数据范围与名称查看权裁剪）。
     *
     * @param query 候选筛选条件
     * @return 防泄露下拉选项列表
     */
    List<SelectOptionVO> queryOptions(ApsWorkflowQueryDTO query);

    /**
     * 新建生产流程主档（允许保存空流程，自动补齐业务默认口径、同公司名称唯一及动态必填校验）。
     *
     * @param input 经过字段权限过滤的新增请求参数
     * @return 新建生产流程雪花主键 ID
     */
    Long create(ApsWorkflowAddDTO input);

    /**
     * 编辑生产流程主档（锁行核验版本与范围、合并有权差异、修改订单类型时重验全部行与子行及大货周期订单引用）。
     *
     * @param input 经过字段权限过滤的编辑请求参数
     */
    void update(ApsWorkflowUpdateDTO input);

    /**
     * 批量逻辑删除生产流程（锁后检查周期主档/参数/子项及订单里程碑引用，任一冲突整批拒绝）。
     *
     * @param input 批量删除定位与版本号配对列表
     */
    void delete(ApsWorkflowActionDTO input);

    /**
     * 导出指定生产流程当前筛选条件下的流程节点列表（上限 10,000 行，空集或超限抛业务异常）。
     *
     * @param query 必须携带 {@code workflowId}，可附带 {@code nodeId} / {@code nodeName} 筛选
     * @return 服务端转换可读文本后的导出行列表
     */
    List<ApsWorkflowExcelVO> queryExport(ApsWorkflowQueryDTO query);

    /**
     * 查询指定生产流程的节点行及子流程节点（返回父主档及版本号，空流程亦返回版本）。
     *
     * @param query 必须携带 {@code workflowId}，可选 {@code nodeId} / {@code nodeName} 筛选
     * @return 包含父版本号与流程行列表的视图对象
     */
    ApsWorkflowVO queryRows(ApsWorkflowQueryDTO query);

    /**
     * 保存流程节点行及类型 7 子流程节点增改删差异（执行主行/最末唯一、双重有向环、来源兼容与动态列全量校验）。
     *
     * @param input 携带父流程 ID、版本号、页面设计版本与变动行列表的动作入参
     */
    void saveRows(ApsWorkflowActionDTO input);

    /**
     * 明确删除流程行或子流程节点（锁后检查周期、订单及本流程前后/控制/推算引用，并重验剩余结构完整性）。
     *
     * @param input 携带父流程 ID、版本号与待删除 {@code rowIds}/{@code childIds} 的动作入参
     */
    void deleteRows(ApsWorkflowActionDTO input);

    /**
     * 相邻上下移调整流程节点序号（锁父流程按全序核对真实相邻行，撞号按最短连续段顺延并推进一次父版本）。
     *
     * @param input 携带父流程 ID、父版本号、目标行 ID、相邻行 ID 与方向的动作入参
     */
    void moveOrder(ApsWorkflowActionDTO input);

    /**
     * 查询指定生产流程的推算目标与参与周期节点（支持按起点类别与起点行筛选，同次返回父版本与完整流程行）。
     *
     * @param query 必须携带 {@code workflowId}，可选 {@code startType} 与 {@code startRowId}
     * @return 包含父版本、流程行与推算列表的视图对象
     */
    ApsWorkflowVO queryCalculations(ApsWorkflowQueryDTO query);

    /**
     * 保存推算目标与参与周期节点的增改删差异（核验起点目标有向无环、同组去重、操作与动态列权限）。
     *
     * @param input 携带父流程 ID、版本号、页面设计版本与推算增改删差异的动作入参
     */
    void saveCalculations(ApsWorkflowActionDTO input);

    /**
     * 按当前流程节点全序生成默认推算（顺排累加、倒排逆序扣减；保留匹配旧行 ID 与动态值；
     * 新行缺可填必填动态字段时整笔回滚并在响应数据中返回授权缺项及定位业务键）。
     *
     * @param input 携带父流程 ID、版本号及可选补填动态值与设计版本的动作入参
     */
    void restoreDefaults(ApsWorkflowActionDTO input);

    /**
     * 查询指定生产流程完整四组明细及动态列数据，供平台 {@code PageWorkbook} 导出与导入草稿预览复用。
     *
     * @param id 生产流程主键 ID
     * @return 填充 {@code rows}、{@code children}、{@code calculations}、{@code terms} 及其动态值的流程视图
     */
    ApsWorkflowVO queryWorkbookDetail(Long id);

    /**
     * 供 T5 生产周期与生产订单复用的流程完整结构读取与可选加锁方法。
     *
     * <p>按当前用户 {@code APS_WORKFLOW} 数据范围校验访问权；{@code lock=true} 时在事务内对
     * {@code aps_workflow} 加排他锁；返回主档版本及按全序排列的完整流程行、子流程节点与来源节点基础元数据。</p>
     *
     * @param workflowId 生产流程主键 ID
     * @param lock       是否加行级排他锁（周期建档/改绑定/保存时传 {@code true}）
     * @return 包含版本号与完整行、子行结构的生产流程视图
     */
    ApsWorkflowVO queryStructure(Long workflowId, boolean lock);
}
