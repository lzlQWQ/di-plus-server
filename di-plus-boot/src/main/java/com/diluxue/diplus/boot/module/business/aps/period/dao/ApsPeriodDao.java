package com.diluxue.diplus.boot.module.business.aps.period.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.aps.period.domain.dto.query.ApsPeriodQueryDTO;
import com.diluxue.diplus.boot.module.business.aps.period.domain.entity.ApsPeriodEntity;
import com.diluxue.diplus.boot.module.business.aps.period.domain.vo.ApsPeriodVO;
import lombok.Data;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 排产档案生产周期主表及三张明细关联表数据访问接口。
 *
 * <p>集中承载主档分页与候选查询、导入名称批量匹配、排他锁行、启禁用条件更新、版本推进与删除，
 * 以及 {@code aps_period_category}、{@code aps_period_row}、{@code aps_period_child} 批量读写和
 * 款号分类反向删除引用校验。</p>
 *
 * @author lzl
 * @since 2026/12/28
 */
@Mapper
public interface ApsPeriodDao extends BaseMapper<ApsPeriodEntity> {

    /**
     * 按数据范围、动态字段、查询区与表头过滤排序分页查询未删除生产周期主档。
     *
     * @param page              MyBatis-Plus 分页对象
     * @param query             查询与表头参数
     * @param dataScope         当前用户周期读数据范围
     * @param workflowScope     当前用户来源流程读数据范围
     * @param canViewWorkflow   是否具备来源流程查询权
     * @return 当前页生产周期主档视图列表
     */
    List<ApsPeriodVO> queryPage(Page<?> page,
                                @Param("query") ApsPeriodQueryDTO query,
                                @Param("dataScope") ResolvedDataScope dataScope,
                                @Param("workflowScope") ResolvedDataScope workflowScope,
                                @Param("canViewWorkflow") boolean canViewWorkflow);

    /**
     * 按数据范围、来源流程类型与启用状态查询生产周期下拉候选基础列表。
     *
     * @param query         候选筛选参数
     * @param dataScope     当前用户周期读数据范围
     * @param workflowScope 当前用户来源流程读数据范围
     * @return 符合条件的生产周期实体列表
     */
    List<ApsPeriodEntity> queryOptions(@Param("query") ApsPeriodQueryDTO query,
                                       @Param("dataScope") ResolvedDataScope dataScope,
                                       @Param("workflowScope") ResolvedDataScope workflowScope);

    /**
     * 批量按去首尾空白后的名称查询当前用户有权使用、在数据范围内且已启用的大货生产周期（供生产订单导入匹配）。
     *
     * @param names         去首尾空白并去重后的周期名称集合
     * @param dataScope     当前用户周期读数据范围
     * @param workflowScope 当前用户来源流程读数据范围
     * @return 命中的有效大货生产周期（仅投影 id 与 name）
     */
    List<ApsPeriodEntity> queryEnabledBulkByNames(@Param("names") List<String> names,
                                                  @Param("dataScope") ResolvedDataScope dataScope,
                                                  @Param("workflowScope") ResolvedDataScope workflowScope);

    /**
     * 悲观锁定单条未删除生产周期主档（供编辑、行保存、启禁用与订单保存锁定复用）。
     *
     * @param id 生产周期主键 ID
     * @return 已加排他锁的生产周期实体，不存在或已删除返回 {@code null}
     */
    ApsPeriodEntity lockPeriod(@Param("id") Long id);

    /**
     * 按主键升序悲观锁定多条未删除生产周期主档，防止批量删除并发死锁。
     *
     * @param ids 按主键升序排列的生产周期主键列表
     * @return 已加排他锁的有效生产周期实体列表
     */
    List<ApsPeriodEntity> lockPeriods(@Param("ids") List<Long> ids);

    /**
     * 带前置状态、版本号与数据范围条件切换生产周期启禁用状态并递增版本。
     *
     * @param id                   生产周期主键 ID
     * @param expectedVersion      期望旧乐观锁版本号
     * @param expectedDisabledFlag 期望当前禁用标志（0 或 1）
     * @param targetDisabledFlag   目标禁用标志（0 或 1）
     * @param updateBy             更新人用户主键
     * @param updateTime           更新时间
     * @param dataScope            当前用户写数据范围
     * @return 影响行数（1 表示成功）
     */
    int updateStatusByIdAndVersion(@Param("id") Long id,
                                   @Param("expectedVersion") Integer expectedVersion,
                                   @Param("expectedDisabledFlag") Integer expectedDisabledFlag,
                                   @Param("targetDisabledFlag") Integer targetDisabledFlag,
                                   @Param("updateBy") Long updateBy,
                                   @Param("updateTime") LocalDateTime updateTime,
                                   @Param("dataScope") ResolvedDataScope dataScope);

    /**
     * 带版本号与数据范围条件推进一次生产周期主档乐观锁版本（行或子项参数变化时调用）。
     *
     * @param id              生产周期主键 ID
     * @param expectedVersion 期望旧版本号
     * @param updateBy        更新人用户主键
     * @param updateTime      更新时间
     * @param dataScope       当前用户写数据范围
     * @return 影响行数（1 表示成功）
     */
    int touchVersion(@Param("id") Long id,
                     @Param("expectedVersion") Integer expectedVersion,
                     @Param("updateBy") Long updateBy,
                     @Param("updateTime") LocalDateTime updateTime,
                     @Param("dataScope") ResolvedDataScope dataScope);

    /**
     * 带版本号与数据范围条件逻辑删除生产周期主档并递增版本。
     *
     * @param id              生产周期主键 ID
     * @param expectedVersion 期望旧版本号
     * @param updateBy        更新人用户主键
     * @param updateTime      更新时间
     * @param dataScope       当前用户写数据范围
     * @return 影响行数（1 表示成功）
     */
    int softDeleteByIdAndVersion(@Param("id") Long id,
                                 @Param("expectedVersion") Integer expectedVersion,
                                 @Param("updateBy") Long updateBy,
                                 @Param("updateTime") LocalDateTime updateTime,
                                 @Param("dataScope") ResolvedDataScope dataScope);

    /**
     * 批量查询指定生产周期集合的全部有效款号分类关联记录。
     *
     * @param periodIds 生产周期主键列表
     * @return 按主键升序排列的有效款号分类关联记录列表
     */
    List<CategoryRecord> queryCategories(@Param("periodIds") List<Long> periodIds);

    /**
     * 批量新增生产周期适用款号分类关联行。
     *
     * @param categories 待插入的分类关联记录列表
     * @param operatorId 操作人用户主键
     * @param now        操作时间
     * @return 插入行数
     */
    int insertCategories(@Param("categories") List<CategoryRecord> categories,
                         @Param("operatorId") Long operatorId,
                         @Param("now") LocalDateTime now);

    /**
     * 按周期与款号分类 ID 集合逻辑删除适用分类关联行。
     *
     * @param periodId    生产周期主键 ID
     * @param categoryIds 待移除款号分类主键列表
     * @param operatorId  操作人用户主键
     * @param now         操作时间
     * @return 影响行数
     */
    int softDeleteCategories(@Param("periodId") Long periodId,
                             @Param("categoryIds") List<Long> categoryIds,
                             @Param("operatorId") Long operatorId,
                             @Param("now") LocalDateTime now);

    /**
     * 批量逻辑删除待删周期集合下的全部款号分类关联行。
     *
     * @param periodIds  生产周期主键列表
     * @param operatorId 操作人用户主键
     * @param now        操作时间
     * @return 影响行数
     */
    int softDeleteCategoriesByPeriodIds(@Param("periodIds") List<Long> periodIds,
                                        @Param("operatorId") Long operatorId,
                                        @Param("now") LocalDateTime now);

    /**
     * 共享锁当前读检查指定款号分类是否被任意未删除生产周期引用（供款号分类删除保护调用，不受数据范围限制）。
     *
     * @param categoryId 款号分类主键 ID
     * @return 存在有效周期引用返回 {@code true}
     */
    boolean existsByCategoryId(@Param("categoryId") Long categoryId);

    /**
     * 查询指定生产周期下的全部有效周期节点参数行。
     *
     * @param periodId 生产周期主键 ID
     * @return 有效周期节点参数行列表
     */
    List<RowRecord> queryRows(@Param("periodId") Long periodId);

    /**
     * 检查指定生产周期是否已存在任意有效周期行或子节点参数配置（用于拦截更换流程破坏已有配置）。
     *
     * @param periodId 生产周期主键 ID
     * @return 存在有效配置返回 {@code true}
     */
    boolean existsAnyRowOrChild(@Param("periodId") Long periodId);

    /**
     * 批量新增周期节点参数行。
     *
     * @param rows       待插入周期参数行列表
     * @param operatorId 操作人用户主键
     * @param now        操作时间
     * @return 插入行数
     */
    int insertRows(@Param("rows") List<RowRecord> rows,
                   @Param("operatorId") Long operatorId,
                   @Param("now") LocalDateTime now);

    /**
     * 更新单条周期节点参数行（允许将可空列显式写为 SQL NULL 或 0）。
     *
     * @param row        更新后的周期参数行记录
     * @param operatorId 操作人用户主键
     * @param now        操作时间
     * @return 影响行数
     */
    int updateRow(@Param("row") RowRecord row,
                  @Param("operatorId") Long operatorId,
                  @Param("now") LocalDateTime now);

    /**
     * 批量逻辑删除待删周期集合下的全部周期节点参数行。
     *
     * @param periodIds  生产周期主键列表
     * @param operatorId 操作人用户主键
     * @param now        操作时间
     * @return 影响行数
     */
    int softDeleteRowsByPeriodIds(@Param("periodIds") List<Long> periodIds,
                                  @Param("operatorId") Long operatorId,
                                  @Param("now") LocalDateTime now);

    /**
     * 批量查询指定周期行集合下挂的全部有效周期子节点参数行。
     *
     * @param periodRowIds 周期参数行主键列表
     * @return 有效周期子节点参数行列表
     */
    List<ChildRecord> queryChildrenByPeriodRowIds(@Param("periodRowIds") List<Long> periodRowIds);

    /**
     * 批量新增周期子节点参数行。
     *
     * @param children   待插入子节点参数行列表
     * @param operatorId 操作人用户主键
     * @param now        操作时间
     * @return 插入行数
     */
    int insertChildren(@Param("children") List<ChildRecord> children,
                       @Param("operatorId") Long operatorId,
                       @Param("now") LocalDateTime now);

    /**
     * 更新单条周期子节点参数行（参与标志、准备/生产/预警天数）。
     *
     * @param child      更新后的周期子节点参数行记录
     * @param operatorId 操作人用户主键
     * @param now        操作时间
     * @return 影响行数
     */
    int updateChild(@Param("child") ChildRecord child,
                    @Param("operatorId") Long operatorId,
                    @Param("now") LocalDateTime now);

    /**
     * 批量逻辑删除待删周期集合下的全部周期子节点参数行。
     *
     * @param periodIds  生产周期主键列表
     * @param operatorId 操作人用户主键
     * @param now        操作时间
     * @return 影响行数
     */
    int softDeleteChildrenByPeriodIds(@Param("periodIds") List<Long> periodIds,
                                      @Param("operatorId") Long operatorId,
                                      @Param("now") LocalDateTime now);

    /**
     * {@code aps_period_category} 适用款号分类关联记录载体。
     *
     * @author lzl
     * @since 2026/12/28
     */
    @Data
    class CategoryRecord {
        /** 关联记录主键 ID。 */
        private Long id;
        /** 所属生产周期主键 ID。 */
        private Long periodId;
        /** 适用款号分类主键 ID。 */
        private Long categoryId;
    }

    /**
     * {@code aps_period_row} 周期节点参数持久化记录载体（不含提前期列）。
     *
     * @author lzl
     * @since 2026/12/28
     */
    @Data
    class RowRecord {
        /** 周期参数行主键 ID。 */
        private Long id;
        /** 所属生产周期主键 ID。 */
        private Long periodId;
        /** 对应生产流程行主键 ID。 */
        private Long workflowRowId;
        /** 准备期天数（类型 7 父行落 NULL）。 */
        private Integer readyDays;
        /** 生产期天数（类型 7 父行落 NULL）。 */
        private Integer productionDays;
        /** 预警期天数。 */
        private Integer warningDays;
        /** 目标产能（decimal(18,4)）。 */
        private BigDecimal targetCapacity;
        /** 子流程串并行标志（0 串行、1 并行）。 */
        private Integer parallelFlag;
    }

    /**
     * {@code aps_period_child} 周期子节点参数持久化记录载体。
     *
     * @author lzl
     * @since 2026/12/28
     */
    @Data
    class ChildRecord {
        /** 周期子节点参数主键 ID。 */
        private Long id;
        /** 所属周期参数行主键 ID。 */
        private Long periodRowId;
        /** 对应流程子节点行主键 ID。 */
        private Long workflowChildId;
        /** 参与汇总标志（0 不参与、1 参与）。 */
        private Integer selectedFlag;
        /** 子节点准备期天数。 */
        private Integer readyDays;
        /** 子节点生产期天数。 */
        private Integer productionDays;
        /** 子节点预警期天数。 */
        private Integer warningDays;
    }
}
