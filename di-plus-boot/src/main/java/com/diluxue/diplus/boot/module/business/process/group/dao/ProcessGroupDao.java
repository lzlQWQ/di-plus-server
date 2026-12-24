package com.diluxue.diplus.boot.module.business.process.group.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.boot.module.business.process.group.domain.dto.query.ProcessGroupQueryDTO;
import com.diluxue.diplus.boot.module.business.process.group.domain.entity.ProcessGroupEntity;
import com.diluxue.diplus.boot.module.business.process.group.domain.vo.ProcessGroupVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 工序组档案数据访问接口。
 *
 * <p>提供分页与导出同源筛选排序查询、悲观锁行读取、排序段锁定及删除前跨表引用核验。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Mapper
public interface ProcessGroupDao extends BaseMapper<ProcessGroupEntity> {

    /**
     * 按筛选条件、表头过滤与排序分页查询未删除工序组列表。
     *
     * @param page  MyBatis-Plus 分页对象
     * @param query 工序组查询条件
     * @return 当前页工序组视图列表
     */
    List<ProcessGroupVO> queryPage(Page<?> page, @Param("query") ProcessGroupQueryDTO query);

    /**
     * 按筛选条件与排序跨页全量查询导出列表（由调用方传入 limit = MAX_EXPORT_ROWS + 1 判界）。
     *
     * @param query 工序组查询条件
     * @param limit 最大返回条数上限
     * @return 工序组视图列表
     */
    List<ProcessGroupVO> queryExportList(@Param("query") ProcessGroupQueryDTO query, @Param("limit") int limit);

    /**
     * 悲观锁定单条未删除工序组记录。
     *
     * @param id 工序组主键 ID
     * @return 锁定的工序组实体，不存在或已删除返回 {@code null}
     */
    ProcessGroupEntity selectForUpdate(@Param("id") Long id);

    /**
     * 按主键升序悲观锁定多条未删除工序组记录，避免并发死锁。
     *
     * @param ids 待锁定的工序组主键集合
     * @return 按主键升序返回的锁定实体列表
     */
    List<ProcessGroupEntity> selectByIdsForUpdate(@Param("ids") List<Long> ids);

    /**
     * 查询当前未删除工序组的最大排序号。
     *
     * @return 最大排序号，空表返回 {@code null}
     */
    Integer selectMaxSortOrder();

    /**
     * 按默认展示序悲观锁定全部未删除工序组（用于同级上下移邻接校验与撞号最小段重排）。
     *
     * @return 按 {@code sort_order ASC, create_time DESC, id DESC} 排序的锁定列表
     */
    List<ProcessGroupEntity> selectListForOrderMove();

    /**
     * 统计是否仍存在引用目标工序组的未删除工序档案。
     *
     * @param groupId 工序组主键 ID
     * @return 存在引用返回 {@code true}
     */
    boolean existsOperationRef(@Param("groupId") Long groupId);

    /**
     * 统计是否仍存在引用目标工序组的未删除外发工序（基于 {@code process_outsource.group_ids} JSON 数组）。
     *
     * @param groupId 工序组主键 ID
     * @return 存在引用返回 {@code true}
     */
    boolean existsOutsourceRef(@Param("groupId") Long groupId);

    /**
     * 带乐观锁版本号条件更新工序组排序号。
     *
     * @param id              工序组主键 ID
     * @param sortOrder       新排序号
     * @param expectedVersion 期望的旧乐观锁版本号
     * @param updateBy        更新人用户 ID
     * @param updateTime      更新时间
     * @return 影响行数（1 表示成功）
     */
    int updateSortOrder(@Param("id") Long id,
                        @Param("sortOrder") Integer sortOrder,
                        @Param("expectedVersion") Integer expectedVersion,
                        @Param("updateBy") Long updateBy,
                        @Param("updateTime") LocalDateTime updateTime);

    /**
     * 带乐观锁版本号条件执行工序组逻辑删除。
     *
     * @param id              工序组主键 ID
     * @param expectedVersion 期望的旧乐观锁版本号
     * @param updateBy        更新人用户 ID
     * @param updateTime      更新时间
     * @return 影响行数（1 表示成功）
     */
    int softDeleteByIdAndVersion(@Param("id") Long id,
                                 @Param("expectedVersion") Integer expectedVersion,
                                 @Param("updateBy") Long updateBy,
                                 @Param("updateTime") LocalDateTime updateTime);
}
