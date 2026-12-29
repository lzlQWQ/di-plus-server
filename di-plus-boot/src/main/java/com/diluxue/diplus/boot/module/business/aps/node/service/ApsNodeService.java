package com.diluxue.diplus.boot.module.business.aps.node.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.boot.module.business.aps.node.domain.dto.ApsNodeActionDTO;
import com.diluxue.diplus.boot.module.business.aps.node.domain.dto.ApsNodeAddDTO;
import com.diluxue.diplus.boot.module.business.aps.node.domain.dto.ApsNodeUpdateDTO;
import com.diluxue.diplus.boot.module.business.aps.node.domain.dto.query.ApsNodeQueryDTO;
import com.diluxue.diplus.boot.module.business.aps.node.domain.entity.ApsNodeEntity;
import com.diluxue.diplus.boot.module.business.aps.node.domain.vo.ApsNodeExcelVO;
import com.diluxue.diplus.boot.module.business.aps.node.domain.vo.ApsNodeVO;

import java.util.List;

/**
 * 排产档案生产节点业务服务接口。
 *
 * <p>提供生产节点分页、详情、下拉候选、跨模块引用查询、新建、差异编辑、相邻调序、批量删除及受控导出能力。</p>
 *
 * @author lzl
 * @since 2026/12/28
 */
public interface ApsNodeService extends IService<ApsNodeEntity> {

    /**
     * 分页查询生产节点列表（按数据范围、动态字段与表头条件同源过滤排序，批量回显授权关联名称）。
     *
     * @param query 分页与筛选查询参数
     * @return 生产节点分页视图结果
     */
    PageResult<ApsNodeVO> queryPage(ApsNodeQueryDTO query);

    /**
     * 查询单条生产节点详情（核验数据范围并批量补齐多选关联、来源回显名称、动态字段与审计人姓名）。
     *
     * @param id 生产节点主键 ID
     * @return 生产节点详情视图对象
     */
    ApsNodeVO queryDetail(Long id);

    /**
     * 查询生产节点下拉候选选项（支持适用订单类型过滤与排除子流程类型 7，按数据范围及名称查看权裁剪）。
     *
     * @param query 候选查询条件（可传 {@code applicableOrderType}、{@code excludeSubProcess}、{@code name}）
     * @return 防泄露下拉选项列表
     */
    List<SelectOptionVO> queryOptions(ApsNodeQueryDTO query);

    /**
     * 新建生产节点（事务内按固定表序锁定来源并校验 53 种来源条件、名称唯一性、动态必填与建档部门）。
     *
     * @param input 经过字段权限过滤的新增请求参数
     * @return 新建生产节点雪花主键 ID
     */
    Long create(ApsNodeAddDTO input);

    /**
     * 编辑生产节点（事务内按固定表序锁定来源与目标节点，合并有权差异、校验来源切换清除权、改型改适用范围引用兼容及乐观锁）。
     *
     * @param input 经过字段权限过滤的编辑请求参数
     */
    void update(ApsNodeUpdateDTO input);

    /**
     * 批量逻辑删除生产节点（事务锁内逐条核验范围、版本、工厂/流程/子流程/订单引用，任一冲突整批拒绝）。
     *
     * @param input 批量删除定位与版本号配对列表
     */
    void delete(ApsNodeActionDTO input);

    /**
     * 按完整筛选与排序条件跨页全量查询导出数据（上限 10,000 行，空数据或超限抛业务异常）。
     *
     * @param query 筛选与排序参数
     * @return 服务端转换可读文本后的导出行列表
     */
    List<ApsNodeExcelVO> queryExport(ApsNodeQueryDTO query);

    /**
     * 相邻上下移调整生产节点序号（锁全序校验真实相邻行、双方版本、操作者数据范围与序号修改权，撞号按最短受影响段重排）。
     *
     * @param input 相邻调序参数（含双方 ID、版本与移动方向）
     */
    void moveOrder(ApsNodeActionDTO input);

    /**
     * 供加工厂、生产流程及生产订单按主键集合及可选适用订单类型查询当前范围内有效生产节点引用。
     *
     * @param ids       生产节点主键集合
     * @param orderType 可选适用订单类型（为非空时按通用或同类型过滤）
     * @return 当前用户可见且符合条件的生产节点视图列表
     */
    List<ApsNodeVO> queryReferences(List<Long> ids, Integer orderType);
}
