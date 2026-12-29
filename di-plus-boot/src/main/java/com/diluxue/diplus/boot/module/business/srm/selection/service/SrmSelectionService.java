package com.diluxue.diplus.boot.module.business.srm.selection.service;

import java.util.List;
import java.util.Map;
import java.util.Set;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.TradeOrderEntity;
import com.diluxue.diplus.boot.module.business.order.domain.entity.OrderLineEntity;
import com.diluxue.diplus.boot.module.business.srm.selection.domain.dto.SrmCandidateQueryDTO;
import com.diluxue.diplus.boot.module.business.srm.selection.domain.dto.SrmSelectionQueryDTO;
import com.diluxue.diplus.boot.module.business.srm.selection.domain.vo.SrmSelectionVO;
import com.diluxue.diplus.boot.module.business.srm.selection.domain.vo.SrmSelectionEditionVO;
import com.diluxue.diplus.boot.module.business.srm.selection.domain.vo.SrmSelectionExcelVO;
import com.diluxue.diplus.boot.module.business.srm.selection.domain.vo.SrmCandidateVO;

/**
 * 物料、采购与内部询价共用的选商与追溯边界。
 * @author Codex
 * @since 2026/12/29
 */

public interface SrmSelectionService {
    /**
     * 按公司及场景读取开关。权限或资格失效时中断业务。
     * @param scene 入口
     * @return 按公司及场景读取开关的结果
     */
    boolean enabled(String scene);

    /**
     * 校验导入或编辑的物料组合，不产生选商事实。权限或资格失效时中断业务。
     * @param item 已核实的物料
     * @param confirmed 已执行低等级确认
     * @param reason 选用理由
     * @param stamp 页面复核摘要
     */
    void validateMaterial(MaterialItemEntity item, Boolean confirmed, String reason, String stamp);

    /**
     * 在建档事务内追加物料首存或改选事实。权限或资格失效时中断业务。
     * @param item 已核实的物料
     * @param first 是否首存
     * @param confirmed 已执行低等级确认
     * @param reason 选用理由
     * @param stamp 页面复核摘要
     */
    void material(MaterialItemEntity item, boolean first, Boolean confirmed, String reason, String stamp);

    /**
     * 在订单事务内复核并追加逐行事件，反向不依赖当前供货资格。权限或资格失效时中断业务。
     * @param order 采购单
     * @param lines 可信明细
     * @param event 保存或审批事件
     * @param confirmed 已执行低等级确认
     * @param reason 选用理由
     */
    void purchase(TradeOrderEntity order, List<OrderLineEntity> lines, String event, Boolean confirmed, String reason);

    /**
     * 校验逐行申购建议，不写选商事实。权限或资格失效时中断业务。
     * @param row 申购单
     * @param lines 可信明细
     */
    void suggest(TradeOrderEntity row, List<OrderLineEntity> lines);

    /**
     * 按物料批量查可见的唯一供方，无匹配时缺键。权限或资格失效时中断业务。
     * @param itemIds 物料标识集合
     * @return 按物料批量查可见的唯一供方，无匹配时缺键的结果
     */
    Map<Long, Long> uniqueSuppliers(Set<Long> itemIds);

    /**
     * 列出指定供方当前可接单的物料分类节点。权限或资格失效时中断业务。
     * @param archiveId 供方档案
     * @return 列出指定供方当前可接单的物料分类节点的结果
     */
    List<Long> purchasableNodes(Long archiveId);

    /**
     * 按工艺或材料分类校验内部询价供方。权限或资格失效时中断业务。
     * @param categoryId 规范分类
     * @param archiveId 供方档案
     * @param confirmed 已执行低等级确认
     * @param reason 选用理由
     */
    void bid(Long categoryId, Long archiveId, Boolean confirmed, String reason);

    /**
     * 按业务入口计算所有物料可见候选交集。权限或资格失效时中断业务。
     * @param query 试算或报表条件
     * @return 按业务入口计算所有物料可见候选交集的结果
     */
    SrmCandidateVO candidates(SrmCandidateQueryDTO query);

    /**
     * 按来源授权查询历史或实时汇总。权限或资格失效时中断业务。
     * @param query 试算或报表条件
     * @return 按来源授权查询历史或实时汇总的结果
     */
    PageResult<SrmSelectionVO> queryPage(SrmSelectionQueryDTO query);

    /**
     * 只允许基于已授权实时查询生成个人版本，空集、超限或撤权时拒绝。
     * @param query 报表条件，忽略当前页
     * @return 新版本主键
     */
    Long seal(SrmSelectionQueryDTO query);

    /**
     * 查看本人同一入口的近期版本。无对应报表授权时拒绝。
     * @param query 报表及场景
     * @return 本人版本选择项，不含业务行或总数
     */
    List<SrmSelectionEditionVO> queryEditions(SrmSelectionQueryDTO query);

    /**
     * 按完整筛选导出授权明细或汇总。权限或资格失效时中断业务。
     * @param query 试算或报表条件
     * @return 按完整筛选导出授权明细或汇总的结果
     */
    List<SrmSelectionExcelVO> exportRows(SrmSelectionQueryDTO query);

    /**
     * 为已核验的报表选择适用列，最终可见性由 ExcelUtil 再次校验。
     * @param query 当前报表
     * @return 有序的导出字段名，报表类型非法由入口校验拒绝
     */
    List<String> exportColumns(SrmSelectionQueryDTO query);
}
