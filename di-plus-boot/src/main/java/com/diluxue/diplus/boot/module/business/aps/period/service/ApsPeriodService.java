package com.diluxue.diplus.boot.module.business.aps.period.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.boot.module.business.aps.period.domain.dto.ApsPeriodActionDTO;
import com.diluxue.diplus.boot.module.business.aps.period.domain.dto.ApsPeriodAddDTO;
import com.diluxue.diplus.boot.module.business.aps.period.domain.dto.ApsPeriodUpdateDTO;
import com.diluxue.diplus.boot.module.business.aps.period.domain.dto.query.ApsPeriodQueryDTO;
import com.diluxue.diplus.boot.module.business.aps.period.domain.entity.ApsPeriodEntity;
import com.diluxue.diplus.boot.module.business.aps.period.domain.vo.ApsPeriodExcelVO;
import com.diluxue.diplus.boot.module.business.aps.period.domain.vo.ApsPeriodVO;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 排产档案生产周期业务服务接口。
 *
 * <p>提供生产周期主档分页、详情、下拉候选、新建、差异编辑、批量删除、启禁用状态流转、
 * 周期明细与子流程汇总/主节点相差天数查询与保存、受控导出、明细工作簿读取，
 * 以及供生产订单选方案、重排预览与导入复用的 {@link #queryForOrder(Long, boolean)} 和
 * {@link #matchNames(Collection)} 稳定契约。</p>
 *
 * @author lzl
 * @since 2026/12/28
 */
public interface ApsPeriodService extends IService<ApsPeriodEntity> {

    /**
     * 分页查询生产周期主档列表（数据范围、动态字段、来源流程类型与状态及表头条件同源过滤排序）。
     *
     * @param query 查询与分页参数
     * @return 生产周期分页视图结果
     */
    PageResult<ApsPeriodVO> queryPage(ApsPeriodQueryDTO query);

    /**
     * 查询单条生产周期主档详情（含版本号、来源流程版本、授权款号分类回显、主档动态字段、授权周期明细与审计人姓名）。
     *
     * @param id 生产周期主键 ID
     * @return 生产周期详情视图对象
     */
    ApsPeriodVO queryDetail(Long id);

    /**
     * 查询生产周期下拉候选选项（支持按名称、来源流程适用订单类型及仅启用状态过滤，按数据范围与名称查看权裁剪）。
     *
     * @param query 候选筛选条件
     * @return 防泄露下拉选项列表
     */
    List<SelectOptionVO> queryOptions(ApsPeriodQueryDTO query);

    /**
     * 新建生产周期（锁来源流程核验版本与含主排产行、绑定可见款号分类、自动按 0/1/0 与类型 7 并行及子项默认勾选初始化全部行参数）。
     *
     * @param input 经过字段权限过滤的新增请求参数
     * @return 新建生产周期雪花主键 ID
     */
    Long create(ApsPeriodAddDTO input);

    /**
     * 编辑生产周期主档（拒绝禁用周期；按增删差异维护款号分类；已有参数配置或订单引用时禁止更换流程）。
     *
     * @param input 经过字段权限过滤的编辑请求参数
     */
    void update(ApsPeriodUpdateDTO input);

    /**
     * 批量逻辑删除生产周期（按主键升序锁行并核验版本与生产订单引用，任一引用或冲突整批回滚）。
     *
     * @param input 待删除周期主键与版本配对列表
     */
    void delete(ApsPeriodActionDTO input);

    /**
     * 导出指定生产周期当前筛选条件下的节点列表（基于完整结构先算汇总与相差天数后再筛选，上限 10,000 行）。
     *
     * @param query 必须携带 {@code periodId}，可选 {@code nodeId} / {@code nodeName}
     * @return 服务端转换可读文本后的导出行列表
     */
    List<ApsPeriodExcelVO> queryExport(ApsPeriodQueryDTO query);

    /**
     * 查询指定生产周期的节点明细与子流程参数（含父版本与来源流程版本；当 {@code forOrder = true} 时委托 {@link #queryForOrder(Long, boolean)}）。
     *
     * @param query 必须携带 {@code periodId}，可选 {@code nodeId}、{@code nodeName} 或 {@code forOrder}
     * @return 包含周期版本、流程版本与计算后明细行的视图对象
     */
    ApsPeriodVO queryRows(ApsPeriodQueryDTO query);

    /**
     * 保存周期节点参数及类型 7 子流程子节点参数（校验启用态、周期版本、来源流程版本、禁用只读计算列与动态列权限）。
     *
     * @param input 携带周期 ID、周期版本、来源流程版本、设计版本与变动行列表的动作入参
     */
    void saveRows(ApsPeriodActionDTO input);

    /**
     * 切换生产周期启禁用状态（按目标状态复核启用/停用操作权与 {@code disabledFlag} 修改权，带前置状态与版本条件更新）。
     *
     * @param input 携带周期 ID、版本号、原禁用状态与目标禁用状态的动作入参
     */
    void changeStatus(ApsPeriodActionDTO input);

    /**
     * 查询已保存周期明细与子节点动态列工作簿详情（供平台 {@code PageWorkbook} 导出与导入草稿预览复用，不含尚未落库的待填行）。
     *
     * @param id 生产周期主键 ID
     * @return 填充已落库 {@code rows} 与 {@code children} 及其动态值的视图对象
     */
    ApsPeriodVO queryWorkbookDetail(Long id);

    /**
     * 查询已保存周期明细与子节点动态列工作簿详情，导入模式额外拦截已禁用周期。
     *
     * @param id        生产周期主键 ID
     * @param forImport 是否用于明细工作簿导入预览（为 {@code true} 时拒绝已禁用周期）
     * @return 填充已落库 {@code rows} 与 {@code children} 及其动态值的视图对象
     */
    ApsPeriodVO queryWorkbookDetail(Long id, boolean forImport);

    /**
     * 供生产订单选方案、按交期预览与整单保存复用的完整大货周期读取与可选加锁方法。
     *
     * <p>强校验订单排产权限、三档来源查询权限及全部必需字段查看权；校验周期已启用、来源流程为大货（0）且含有效主排产行；
     * 逐行核对来源流程及每一个生产节点均在当前用户数据范围内，任一节点或流程缺失即整次拒绝，绝不返回裁剪子集。
     * {@code lock = true} 时在事务内按固定表序锁定所涉节点、流程与周期，防止并发禁用、改序或删除。</p>
     *
     * @param id   生产周期主键 ID
     * @param lock 是否在事务内加排他锁（订单预览与展开传 {@code false}，整单保存传 {@code true}）
     * @return 仅包含订单所需投影（周期/流程版本、订单类型与全序完整节点行）的视图对象
     */
    ApsPeriodVO queryForOrder(Long id, boolean lock);

    /**
     * 按去首尾空白的名称批量匹配当前用户有权使用、在数据范围内且已启用的大货生产周期，供生产订单导入复用。
     *
     * @param names 待匹配周期名称集合
     * @return 去首尾空白后的周期名称到周期主键 ID 的映射（无权或未命中项不出现在结果中）
     */
    Map<String, Long> matchNames(Collection<String> names);
}
