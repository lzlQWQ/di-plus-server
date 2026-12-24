package com.diluxue.diplus.boot.module.business.process.part.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.process.part.domain.entity.ProcessPartEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 部位档案数据访问接口。
 *
 * <p>提供按部位类型隔离的树查询、行悲观锁、同类型全树锁与同级锁、条件启停/调序/移动/软删，
 * 以及删除前批外子部位和 {@code process_operation_part} 有效关联检查。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Mapper
public interface ProcessPartDao extends BaseMapper<ProcessPartEntity> {

    /**
     * 查询指定部位类型下的全部未删除部位（按同级排序号升序、创建时间与主键降序）。
     *
     * @param partType 部位类型编码（1/2/3/5）
     * @return 按稳定树序排列的部位实体列表
     */
    List<ProcessPartEntity> selectTreeList(@Param("partType") Integer partType);

    /**
     * 悲观锁定单条未删除部位记录。
     *
     * @param id 部位主键 ID
     * @return 锁定的部位实体，不存在返回 {@code null}
     */
    ProcessPartEntity selectForUpdate(@Param("id") Long id);

    /**
     * 按主键升序悲观锁定多条未删除部位记录。
     *
     * @param ids 待锁定部位主键列表
     * @return 按主键升序返回的锁定实体列表
     */
    List<ProcessPartEntity> selectByIdsForUpdate(@Param("ids") List<Long> ids);

    /**
     * 按主键升序悲观锁定指定部位类型下的全部未删除部位（用于防环移动）。
     *
     * @param partType 部位类型编码
     * @return 该类型全部未删除部位列表
     */
    List<ProcessPartEntity> selectAllByTypeForUpdate(@Param("partType") Integer partType);

    /**
     * 按默认展示序悲观锁定指定部位类型及上级下的全部同级未删除部位。
     *
     * @param partType 部位类型编码
     * @param parentId 上级部位 ID（0 为顶级）
     * @return 按 {@code sort_order ASC, create_time DESC, id DESC} 排序的同级部位列表
     */
    List<ProcessPartEntity> selectSiblingsForUpdate(@Param("partType") Integer partType,
                                                    @Param("parentId") Long parentId);

    /**
     * 查询指定部位类型及上级下未删除部位的最大排序号。
     *
     * @param partType 部位类型编码
     * @param parentId 上级部位 ID（0 为顶级）
     * @return 最大排序号，无同级记录返回 {@code null}
     */
    Integer selectMaxSortOrder(@Param("partType") Integer partType, @Param("parentId") Long parentId);

    /**
     * 校验是否存在未被本次批量删除覆盖的未删除子部位。
     *
     * @param parentId   待删部位 ID
     * @param excludeIds 本次同批删除的部位 ID 集合
     * @return 存在批外子部位返回 {@code true}
     */
    boolean existsChildExcludingBatch(@Param("parentId") Long parentId,
                                      @Param("excludeIds") List<Long> excludeIds);

    /**
     * 校验指定部位是否存在有效的工序-部位关联（{@code process_operation_part.deleted = 0}）。
     *
     * @param partId 部位主键 ID
     * @return 存在有效工序关联返回 {@code true}
     */
    boolean existsOperationPartRef(@Param("partId") Long partId);

    /**
     * 带前置状态与乐观锁版本号条件更新部位启停状态。
     *
     * @param id              部位主键 ID
     * @param expectedStatus  期望旧状态
     * @param targetStatus    目标状态
     * @param expectedVersion 期望旧版本号
     * @param updateBy        更新人用户 ID
     * @param updateTime      更新时间
     * @return 影响行数
     */
    int updateStatusByIdAndVersion(@Param("id") Long id,
                                   @Param("expectedStatus") Integer expectedStatus,
                                   @Param("targetStatus") Integer targetStatus,
                                   @Param("expectedVersion") Integer expectedVersion,
                                   @Param("updateBy") Long updateBy,
                                   @Param("updateTime") LocalDateTime updateTime);

    /**
     * 带乐观锁版本号条件更新部位排序号。
     *
     * @param id              部位主键 ID
     * @param sortOrder       新排序号
     * @param expectedVersion 期望旧版本号
     * @param updateBy        更新人用户 ID
     * @param updateTime      更新时间
     * @return 影响行数
     */
    int updateSortOrder(@Param("id") Long id,
                        @Param("sortOrder") Integer sortOrder,
                        @Param("expectedVersion") Integer expectedVersion,
                        @Param("updateBy") Long updateBy,
                        @Param("updateTime") LocalDateTime updateTime);

    /**
     * 带乐观锁版本号条件同类型跨级移动部位并置于目标上级末尾。
     *
     * @param id              部位主键 ID
     * @param parentId        新上级部位 ID（0 为顶级）
     * @param sortOrder       新排序号
     * @param expectedVersion 期望旧版本号
     * @param updateBy        更新人用户 ID
     * @param updateTime      更新时间
     * @return 影响行数
     */
    int updateParentAndSortOrder(@Param("id") Long id,
                                 @Param("parentId") Long parentId,
                                 @Param("sortOrder") Integer sortOrder,
                                 @Param("expectedVersion") Integer expectedVersion,
                                 @Param("updateBy") Long updateBy,
                                 @Param("updateTime") LocalDateTime updateTime);

    /**
     * 带乐观锁版本号条件逻辑删除部位档案。
     *
     * @param id              部位主键 ID
     * @param expectedVersion 期望旧版本号
     * @param updateBy        更新人用户 ID
     * @param updateTime      更新时间
     * @return 影响行数
     */
    int softDeleteByIdAndVersion(@Param("id") Long id,
                                 @Param("expectedVersion") Integer expectedVersion,
                                 @Param("updateBy") Long updateBy,
                                 @Param("updateTime") LocalDateTime updateTime);
}
