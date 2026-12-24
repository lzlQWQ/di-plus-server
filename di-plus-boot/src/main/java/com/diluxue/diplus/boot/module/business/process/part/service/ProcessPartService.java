package com.diluxue.diplus.boot.module.business.process.part.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.boot.module.business.process.part.domain.bo.ProcessPartPreparedBO;
import com.diluxue.diplus.boot.module.business.process.part.domain.dto.ProcessPartAddDTO;
import com.diluxue.diplus.boot.module.business.process.part.domain.dto.ProcessPartBatchDTO;
import com.diluxue.diplus.boot.module.business.process.part.domain.dto.ProcessPartMoveDTO;
import com.diluxue.diplus.boot.module.business.process.part.domain.dto.ProcessPartOrderMoveDTO;
import com.diluxue.diplus.boot.module.business.process.part.domain.dto.ProcessPartUpdateDTO;
import com.diluxue.diplus.boot.module.business.process.part.domain.dto.query.ProcessPartQueryDTO;
import com.diluxue.diplus.boot.module.business.process.part.domain.entity.ProcessPartEntity;
import com.diluxue.diplus.boot.module.business.process.part.domain.vo.ProcessPartExcelVO;
import com.diluxue.diplus.boot.module.business.process.part.domain.vo.ProcessPartLogVO;
import com.diluxue.diplus.boot.module.business.process.part.domain.vo.ProcessPartVO;

import java.util.List;

/**
 * 部位档案业务服务接口。
 *
 * @author lzl
 * @since 2026/12/24
 */
public interface ProcessPartService extends IService<ProcessPartEntity> {

    /**
     * 按部位类型查询多级树表（支持条件过滤并保留命中分支祖先链）。
     *
     * @param query 部位类型（必填）与筛选条件
     * @return 顶级部位节点列表（子节点挂载在 {@code children} 中）
     */
    List<ProcessPartVO> queryTree(ProcessPartQueryDTO query);

    /**
     * 查询单条部位档案详情（含默认工序跨资源码名）。
     *
     * @param id 部位主键 ID
     * @return 部位详情视图
     */
    ProcessPartVO queryDetail(Long id);

    /**
     * 新建部位档案（留空发 PT 码锁码，按 (partType, code) 与同类型同级 name 查重；默认工序不反写关联表）。
     *
     * @param input 经过字段权限过滤的新增请求参数
     * @return 新建部位主键 ID
     */
    Long create(ProcessPartAddDTO input);

    /**
     * 编辑部位档案（禁止改 partType，差异更新、防环、自动编码锁定；默认工序不反写关联表）。
     *
     * @param input 经过字段权限过滤的编辑请求参数
     */
    void update(ProcessPartUpdateDTO input);

    /**
     * 批量启用或停用部位档案（前置状态不符整批拒绝）。
     *
     * @param input        批量定位参数
     * @param targetStatus 目标启停状态（0 停用、1 启用）
     */
    void changeStatus(ProcessPartBatchDTO input, int targetStatus);

    /**
     * 同类型同级上移或下移调整部位排序号。
     *
     * @param input 调序请求参数
     */
    void moveOrder(ProcessPartOrderMoveDTO input);

    /**
     * 同类型内跨级子树移动部位（禁止跨类型、禁止成环，移入后排目标上级末尾）。
     *
     * @param input 移动请求参数
     */
    void move(ProcessPartMoveDTO input);

    /**
     * 批量逻辑删除部位档案（锁检无批外子部位且无 process_operation_part 有效关联）。
     *
     * @param input 批量删除定位参数
     */
    void delete(ProcessPartBatchDTO input);

    /**
     * 按当前部位类型与筛选条件按树形展示序展平全量导出（上限 10,000 行，空数据抛业务异常）。
     *
     * @param query 部位类型与筛选条件
     * @return 受控导出模型列表
     */
    List<ProcessPartExcelVO> queryExport(ProcessPartQueryDTO query);

    /**
     * 查询部位下拉选项列表（仅拼接有查看权的编码与名称，均无权回退主键 ID）。
     *
     * @param partType    可选部位类型过滤
     * @param onlyEnabled 是否仅返回启用态部位
     * @param excludeId   可选排除部位 ID
     * @return 下拉选项列表
     */
    List<SelectOptionVO> queryOptions(Integer partType, Boolean onlyEnabled, Long excludeId);

    /**
     * 分页查询指定部位档案的受控变更摘要日志（强制绑定业务类型 404）。
     *
     * @param id    部位主键 ID
     * @param query 日志分页筛选参数
     * @return 受控变更摘要日志分页结果
     */
    PageResult<ProcessPartLogVO> queryLogs(Long id, DataChangeLogQueryDTO query);

    /**
     * 在单个本地事务中按父子拓扑顺序整批保存 11 列仅新增导入预检结果。
     *
     * @param prepared 预检全部通过的准备对象列表
     */
    void saveImported(List<ProcessPartPreparedBO> prepared);
}
