package com.diluxue.diplus.boot.module.business.process.group.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.boot.module.business.process.group.domain.dto.ProcessGroupActionDTO;
import com.diluxue.diplus.boot.module.business.process.group.domain.dto.ProcessGroupAddDTO;
import com.diluxue.diplus.boot.module.business.process.group.domain.dto.ProcessGroupOrderMoveDTO;
import com.diluxue.diplus.boot.module.business.process.group.domain.dto.ProcessGroupUpdateDTO;
import com.diluxue.diplus.boot.module.business.process.group.domain.dto.query.ProcessGroupQueryDTO;
import com.diluxue.diplus.boot.module.business.process.group.domain.entity.ProcessGroupEntity;
import com.diluxue.diplus.boot.module.business.process.group.domain.vo.ProcessGroupExcelVO;
import com.diluxue.diplus.boot.module.business.process.group.domain.vo.ProcessGroupLogVO;
import com.diluxue.diplus.boot.module.business.process.group.domain.vo.ProcessGroupVO;

import java.util.List;

/**
 * 工序组档案业务服务接口。
 *
 * @author lzl
 * @since 2026/12/24
 */
public interface ProcessGroupService extends IService<ProcessGroupEntity> {

    /**
     * 分页查询工序组档案列表（全量无数据权限，按字段查看权裁剪响应）。
     *
     * @param query 分页、筛选及表头过滤排序参数
     * @return 工序组分页视图结果
     */
    PageResult<ProcessGroupVO> queryPage(ProcessGroupQueryDTO query);

    /**
     * 查询单条工序组档案详情。
     *
     * @param id 工序组主键 ID
     * @return 工序组详情视图
     */
    ProcessGroupVO queryDetail(Long id);

    /**
     * 新建工序组档案（编码留空自动发 PG 码并锁定）。
     *
     * @param input 经过字段权限过滤的新增请求参数
     * @return 新建工序组雪花主键 ID
     */
    Long create(ProcessGroupAddDTO input);

    /**
     * 编辑工序组档案（差异更新、自动编码锁定与乐观锁校验）。
     *
     * @param input 经过字段权限过滤的编辑请求参数
     */
    void update(ProcessGroupUpdateDTO input);

    /**
     * 同级上移或下移调整工序组排序号（默认序校验，撞号按最小连续行段重排）。
     *
     * @param input 调序请求参数
     */
    void moveOrder(ProcessGroupOrderMoveDTO input);

    /**
     * 批量逻辑删除工序组（事务锁内逐条校验版本、无工序及外发工序引用）。
     *
     * @param input 批量删除定位参数
     */
    void delete(ProcessGroupActionDTO input);

    /**
     * 按当前筛选与排序跨页全量查询导出数据（上限 10,000 行，空数据抛业务异常）。
     *
     * @param query 筛选与排序参数
     * @return 服务端转换后的受控导出模型列表
     */
    List<ProcessGroupExcelVO> queryExport(ProcessGroupQueryDTO query);

    /**
     * 查询工序组下拉选项列表（仅拼接有查看权的编码与名称，均无权回退主键 ID）。
     *
     * @return 下拉选项列表
     */
    List<SelectOptionVO> queryOptions();

    /**
     * 分页查询指定工序组的受控变更摘要日志（强制绑定业务类型 406 与路径主键）。
     *
     * @param id    工序组主键 ID
     * @param query 日志分页筛选参数
     * @return 受控变更摘要日志分页结果
     */
    PageResult<ProcessGroupLogVO> queryLogs(Long id, DataChangeLogQueryDTO query);
}
