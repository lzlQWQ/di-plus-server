package com.diluxue.diplus.base.module.support.datachangelog.dao;

import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.base.module.support.datachangelog.domain.entity.DataChangeLogEntity;
import com.diluxue.diplus.base.module.support.datachangelog.domain.vo.DataChangeLogVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
 * 数据变更审计日志数据访问接口。
 *
 * @author lzl
 * @date 2026-08-19
 */
@Mapper
public interface DataChangeLogDao extends BaseMapper<DataChangeLogEntity> {

    /** 日志读取沿用面辅料主档的部门与创建人范围。 */
    boolean canReadMaterial(@Param("id") Long id, @Param("materialScope") ResolvedDataScope materialScope,
            @Param("accessoryScope") ResolvedDataScope accessoryScope);

    /** 按与列表相同的权限范围核验单条变更详情。 */
    boolean canReadItem(@Param("id") Long id, @Param("scope") ResolvedDataScope scope);

    /**
     * 按筛选条件与可见商户范围分页查询数据变更日志。
     *
     * @param page 分页参数对象
     * @param materialScope 面辅料档案授权范围
     * @param scope 服务端解析的款号记录范围，未授权时为空
     * @param queryDTO 查询筛选条件（含服务端注入的可见商户集合）
     * @return 当前页数据变更日志视图列表
     */
    List<DataChangeLogVO> queryPage(Page<?> page, @Param("query") DataChangeLogQueryDTO queryDTO,
            @Param("scope") ResolvedDataScope scope, @Param("materialScope") ResolvedDataScope materialScope,
            @Param("accessoryScope") ResolvedDataScope accessoryScope);

    /**
     * 按筛选条件与可见商户范围查询导出候选数据（SQL 侧限制最多返回 10001 条供服务层校验上限）。
     *
     * @param materialScope 面辅料档案授权范围
     * @param scope 服务端解析的款号记录范围，未授权时为空
     * @param queryDTO 查询筛选条件（含服务端注入的可见商户集合）
     * @return 导出候选数据变更日志视图列表
     */
    List<DataChangeLogVO> queryExport(@Param("query") DataChangeLogQueryDTO queryDTO,
            @Param("scope") ResolvedDataScope scope, @Param("materialScope") ResolvedDataScope materialScope,
            @Param("accessoryScope") ResolvedDataScope accessoryScope);

    /**
     * 按可信业务类型与目标数据主键分页查询受控操作摘要，不读取字段差异及原始前后快照。
     *
     * @param page 分页参数对象
     * @param queryDTO 业务服务覆盖目标业务类型与主键后的查询条件
     * @return 仅含受控摘要列的日志视图列表
     */
    List<DataChangeLogVO> queryByTarget(Page<?> page, @Param("query") DataChangeLogQueryDTO queryDTO);
}
