package com.diluxue.diplus.boot.module.business.aps.workflow.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.dto.query.ApsWorkflowQueryDTO;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.entity.ApsWorkflowEntity;
import com.diluxue.diplus.boot.module.business.aps.workflow.domain.vo.ApsWorkflowVO;
import lombok.Data;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 排产档案生产流程主表及五张明细关联表数据访问接口。
 *
 * <p>统一承载主档分页与候选查询、排他锁行、版本推进、{@code aps_workflow_row} /
 * {@code aps_workflow_row_ref} / {@code aps_workflow_child} / {@code aps_workflow_calc} /
 * {@code aps_workflow_term} 批量读写，以及下游周期与上游工序组/部门双向引用核验。</p>
 *
 * @author lzl
 * @since 2026/12/28
 */
@Mapper
public interface ApsWorkflowDao extends BaseMapper<ApsWorkflowEntity> {

    /**
     * 按数据范围、动态字段、查询区与表头过滤排序分页查询未删除生产流程主档。
     *
     * @param page      MyBatis-Plus 分页对象
     * @param query     查询参数
     * @param dataScope 当前用户读数据范围
     * @return 当前页生产流程主档视图列表
     */
    List<ApsWorkflowVO> queryPage(Page<?> page,
                                  @Param("query") ApsWorkflowQueryDTO query,
                                  @Param("dataScope") ResolvedDataScope dataScope);

    /**
     * 按数据范围与可选条件（订单类型、仅含主排产节点）查询未删除生产流程下拉候选基础列表。
     *
     * @param query     候选筛选参数
     * @param dataScope 当前用户读数据范围
     * @return 符合条件的生产流程实体列表（仅投影 id、name、order_type）
     */
    List<ApsWorkflowEntity> queryOptions(@Param("query") ApsWorkflowQueryDTO query,
                                         @Param("dataScope") ResolvedDataScope dataScope);

    /**
     * 悲观锁定单条未删除生产流程主档（供编辑、明细保存、推算、调序与 T5 周期联动复用）。
     *
     * @param id 生产流程主键 ID
     * @return 已加排他锁的生产流程实体，不存在或已删除返回 {@code null}
     */
    ApsWorkflowEntity lockWorkflow(@Param("id") Long id);

    /**
     * 按主键升序悲观锁定多条未删除生产流程主档，避免批量删除并发死锁。
     *
     * @param ids 按主键升序排列的生产流程主键列表
     * @return 已加排他锁的有效生产流程实体列表
     */
    List<ApsWorkflowEntity> lockWorkflows(@Param("ids") List<Long> ids);

    /**
     * 带版本号与数据范围条件推进一次生产流程主档乐观锁版本（明细、推算、排序或扩展变化时调用）。
     *
     * @param id              生产流程主键 ID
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
     * 带版本号与数据范围条件逻辑删除生产流程主档并递增版本。
     *
     * @param id              生产流程主键 ID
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
     * 按默认展示全序（{@code sort_order ASC, create_time DESC, id DESC}）查询指定流程的全部未删除流程行。
     *
     * @param workflowId 生产流程主键 ID
     * @return 按全序排列的有效流程行记录列表
     */
    List<RowRecord> queryRows(@Param("workflowId") Long workflowId);

    /**
     * 批量查询指定流程行集合的全部有效多选关联行（工序组与指定部门）。
     *
     * @param rowIds 流程行主键列表
     * @return 按主键升序排列的有效多选关联记录列表
     */
    List<RowRefRecord> queryRowRefs(@Param("rowIds") List<Long> rowIds);

    /**
     * 按默认顺序批量查询指定流程行集合下挂的全部有效子流程节点行。
     *
     * @param rowIds 父流程行主键列表
     * @return 有效子流程节点行记录列表
     */
    List<ChildRecord> queryChildren(@Param("rowIds") List<Long> rowIds);

    /**
     * 查询指定流程当前有效流程行的最大排序号。
     *
     * @param workflowId 生产流程主键 ID
     * @return 最大排序号，空流程返回 {@code null}
     */
    Integer selectMaxRowSortOrder(@Param("workflowId") Long workflowId);

    /**
     * 查询指定父流程行当前有效子流程节点的最大排序号。
     *
     * @param workflowRowId 父流程行主键 ID
     * @return 最大排序号，无子节点返回 {@code null}
     */
    Integer selectMaxChildSortOrder(@Param("workflowRowId") Long workflowRowId);

    /**
     * 批量新增流程节点行（主键由服务层通过 {@code SnowflakeIdGenerator} 预分配）。
     *
     * @param rows       待插入的流程行记录列表
     * @param operatorId 操作人用户主键
     * @param now        操作时间
     * @return 插入行数
     */
    int insertRows(@Param("rows") List<RowRecord> rows,
                   @Param("operatorId") Long operatorId,
                   @Param("now") LocalDateTime now);

    /**
     * 更新单条流程节点行的可写业务列（不修改 {@code node_id}）。
     *
     * @param row        更新后的流程行记录
     * @param operatorId 操作人用户主键
     * @param now        操作时间
     * @return 影响行数
     */
    int updateRow(@Param("row") RowRecord row,
                  @Param("operatorId") Long operatorId,
                  @Param("now") LocalDateTime now);

    /**
     * 替换主排产行前先释放旧主行的 {@code uk_main} 唯一索引约束。
     *
     * @param id               旧主流程行主键 ID
     * @param nextScheduleType 临时或目标非主排产类型（2 或 3）
     * @param operatorId       操作人用户主键
     * @param now              操作时间
     * @return 影响行数
     */
    int releaseMainRow(@Param("id") Long id,
                       @Param("nextScheduleType") Integer nextScheduleType,
                       @Param("operatorId") Long operatorId,
                       @Param("now") LocalDateTime now);

    /**
     * 替换最末节点前先释放旧最末行的 {@code uk_end} 唯一索引约束。
     *
     * @param id         旧最末流程行主键 ID
     * @param operatorId 操作人用户主键
     * @param now        操作时间
     * @return 影响行数
     */
    int releaseEndRow(@Param("id") Long id,
                      @Param("operatorId") Long operatorId,
                      @Param("now") LocalDateTime now);

    /**
     * 仅更新单条流程行的排序号（供相邻调序撞号最小连续段更新）。
     *
     * @param id         流程行主键 ID
     * @param sortOrder  新排序号
     * @param operatorId 操作人用户主键
     * @param now        操作时间
     * @return 影响行数
     */
    int updateRowSortOrder(@Param("id") Long id,
                           @Param("sortOrder") Integer sortOrder,
                           @Param("operatorId") Long operatorId,
                           @Param("now") LocalDateTime now);

    /**
     * 批量逻辑删除指定流程行。
     *
     * @param rowIds     待删除流程行主键列表
     * @param operatorId 操作人用户主键
     * @param now        操作时间
     * @return 影响行数
     */
    int softDeleteRows(@Param("rowIds") List<Long> rowIds,
                       @Param("operatorId") Long operatorId,
                       @Param("now") LocalDateTime now);

    /**
     * 按流程行与用途逻辑删除指定来源 ID 的多选关联行；{@code refIds} 为 {@code null} 时清除该用途全部关联。
     *
     * @param workflowRowId 流程行主键 ID
     * @param refType       关联用途（1 工序组、2 指定部门）
     * @param refIds        待移除的来源主键列表，传 {@code null} 清除全部
     * @param operatorId    操作人用户主键
     * @param now           操作时间
     * @return 影响行数
     */
    int softDeleteRowRefs(@Param("workflowRowId") Long workflowRowId,
                          @Param("refType") Integer refType,
                          @Param("refIds") List<Long> refIds,
                          @Param("operatorId") Long operatorId,
                          @Param("now") LocalDateTime now);

    /**
     * 批量逻辑删除指定流程行集合下的全部有效多选关联行。
     *
     * @param rowIds     流程行主键列表
     * @param operatorId 操作人用户主键
     * @param now        操作时间
     * @return 影响行数
     */
    int softDeleteAllRowRefsByRowIds(@Param("rowIds") List<Long> rowIds,
                                     @Param("operatorId") Long operatorId,
                                     @Param("now") LocalDateTime now);

    /**
     * 批量新增流程行多选关联记录。
     *
     * @param refs       待插入的多选关联记录列表
     * @param operatorId 操作人用户主键
     * @param now        操作时间
     * @return 插入行数
     */
    int insertRowRefs(@Param("refs") List<RowRefRecord> refs,
                      @Param("operatorId") Long operatorId,
                      @Param("now") LocalDateTime now);

    /**
     * 批量新增子流程节点行。
     *
     * @param children   待插入的子节点行记录列表
     * @param operatorId 操作人用户主键
     * @param now        操作时间
     * @return 插入行数
     */
    int insertChildren(@Param("children") List<ChildRecord> children,
                       @Param("operatorId") Long operatorId,
                       @Param("now") LocalDateTime now);

    /**
     * 更新单条子流程节点行的排产类型与排序号（不修改 {@code node_id}）。
     *
     * @param child      更新后的子节点行记录
     * @param operatorId 操作人用户主键
     * @param now        操作时间
     * @return 影响行数
     */
    int updateChild(@Param("child") ChildRecord child,
                    @Param("operatorId") Long operatorId,
                    @Param("now") LocalDateTime now);

    /**
     * 批量逻辑删除指定子流程节点行。
     *
     * @param childIds   待删除子流程节点主键列表
     * @param operatorId 操作人用户主键
     * @param now        操作时间
     * @return 影响行数
     */
    int softDeleteChildren(@Param("childIds") List<Long> childIds,
                           @Param("operatorId") Long operatorId,
                           @Param("now") LocalDateTime now);

    /**
     * 批量逻辑删除指定父流程行集合下的全部有效子流程节点行。
     *
     * @param rowIds     父流程行主键列表
     * @param operatorId 操作人用户主键
     * @param now        操作时间
     * @return 影响行数
     */
    int softDeleteChildrenByRowIds(@Param("rowIds") List<Long> rowIds,
                                   @Param("operatorId") Long operatorId,
                                   @Param("now") LocalDateTime now);

    /**
     * 按流程与可选起点条件查询全部有效推算目标行。
     *
     * @param workflowId 生产流程主键 ID
     * @param startType  可选起点类别过滤（1/2/3）
     * @param startRowId 可选起点流程行主键过滤（仅 {@code startType=1} 生效）
     * @return 有效推算目标记录列表
     */
    List<CalcRecord> queryCalculations(@Param("workflowId") Long workflowId,
                                       @Param("startType") Integer startType,
                                       @Param("startRowId") Long startRowId);

    /**
     * 批量查询指定推算目标集合下的全部有效参与周期节点行。
     *
     * @param calcIds 推算目标主键列表
     * @return 有效参与项记录列表
     */
    List<TermRecord> queryTermsByCalcIds(@Param("calcIds") List<Long> calcIds);

    /**
     * 批量新增推算目标行。
     *
     * @param calculations 待插入的推算目标记录列表
     * @param operatorId   操作人用户主键
     * @param now          操作时间
     * @return 插入行数
     */
    int insertCalculations(@Param("calculations") List<CalcRecord> calculations,
                           @Param("operatorId") Long operatorId,
                           @Param("now") LocalDateTime now);

    /**
     * 更新单条推算目标行（起点类别、起点行与目标行）。
     *
     * @param calc       更新后的推算目标记录
     * @param operatorId 操作人用户主键
     * @param now        操作时间
     * @return 影响行数
     */
    int updateCalculation(@Param("calc") CalcRecord calc,
                          @Param("operatorId") Long operatorId,
                          @Param("now") LocalDateTime now);

    /**
     * 批量逻辑删除指定推算目标行。
     *
     * @param calcIds    推算目标主键列表
     * @param operatorId 操作人用户主键
     * @param now        操作时间
     * @return 影响行数
     */
    int softDeleteCalculations(@Param("calcIds") List<Long> calcIds,
                               @Param("operatorId") Long operatorId,
                               @Param("now") LocalDateTime now);

    /**
     * 批量新增参与推算的周期节点行。
     *
     * @param terms      待插入的参与项记录列表
     * @param operatorId 操作人用户主键
     * @param now        操作时间
     * @return 插入行数
     */
    int insertTerms(@Param("terms") List<TermRecord> terms,
                    @Param("operatorId") Long operatorId,
                    @Param("now") LocalDateTime now);

    /**
     * 更新单条参与推算的周期节点行（周期行与加减方式）。
     *
     * @param term       更新后的参与项记录
     * @param operatorId 操作人用户主键
     * @param now        操作时间
     * @return 影响行数
     */
    int updateTerm(@Param("term") TermRecord term,
                   @Param("operatorId") Long operatorId,
                   @Param("now") LocalDateTime now);

    /**
     * 批量逻辑删除指定参与项行。
     *
     * @param termIds    参与项主键列表
     * @param operatorId 操作人用户主键
     * @param now        操作时间
     * @return 影响行数
     */
    int softDeleteTerms(@Param("termIds") List<Long> termIds,
                        @Param("operatorId") Long operatorId,
                        @Param("now") LocalDateTime now);

    /**
     * 批量逻辑删除指定推算目标集合下的全部有效参与项行。
     *
     * @param calcIds    推算目标主键列表
     * @param operatorId 操作人用户主键
     * @param now        操作时间
     * @return 影响行数
     */
    int softDeleteTermsByCalcIds(@Param("calcIds") List<Long> calcIds,
                                 @Param("operatorId") Long operatorId,
                                 @Param("now") LocalDateTime now);

    /**
     * 检查目标流程是否包含有效主排产节点（供生产周期选流程与校验复用）。
     *
     * @param workflowId 生产流程主键 ID
     * @return 存在有效主排产行返回 {@code true}
     */
    boolean hasMainRow(@Param("workflowId") Long workflowId);

    /**
     * 当前读查询所有引用目标生产流程的有效生产周期主键列表（不受数据范围限制，用于大货改非大货时查订单引用）。
     *
     * @param workflowId 生产流程主键 ID
     * @return 关联的有效生产周期主键列表
     */
    List<Long> queryActivePeriodIdsByWorkflowId(@Param("workflowId") Long workflowId);

    /**
     * 检查目标生产流程是否被有效生产周期引用（共享锁当前读，不受数据范围限制）。
     *
     * @param workflowId 生产流程主键 ID
     * @return 存在引用返回 {@code true}
     */
    boolean existsPeriodByWorkflowId(@Param("workflowId") Long workflowId);

    /**
     * 检查目标流程行是否被有效生产周期节点参数（{@code aps_period_row}）引用（不受数据范围限制）。
     *
     * @param workflowRowId 流程行主键 ID
     * @return 存在引用返回 {@code true}
     */
    boolean existsPeriodRowByWorkflowRowId(@Param("workflowRowId") Long workflowRowId);

    /**
     * 检查目标流程子节点是否被有效生产周期子项（{@code aps_period_child}）引用（不受数据范围限制）。
     *
     * @param workflowChildId 流程子节点主键 ID
     * @return 存在引用返回 {@code true}
     */
    boolean existsPeriodChildByWorkflowChildId(@Param("workflowChildId") Long workflowChildId);

    /**
     * 检查目标流程行下挂的子流程节点是否被有效生产周期子项引用（不受数据范围限制）。
     *
     * @param workflowRowId 流程行主键 ID
     * @return 存在引用返回 {@code true}
     */
    boolean existsPeriodChildByWorkflowRowId(@Param("workflowRowId") Long workflowRowId);

    /**
     * 检查指定工序组是否被任意未删除生产流程节点引用（供 {@code ProcessGroupServiceImpl.delete} 锁内反查）。
     *
     * @param groupId 工序组主键 ID
     * @return 存在有效流程引用返回 {@code true}
     */
    boolean existsByProcessGroupId(@Param("groupId") Long groupId);

    /**
     * 检查指定部门是否作为生产单位被任意未删除生产流程节点引用（供 {@code DepartmentServiceImpl.delete} 锁内反查）。
     *
     * @param departmentId 部门主键 ID
     * @return 存在有效流程引用返回 {@code true}
     */
    boolean existsByDepartmentId(@Param("departmentId") Long departmentId);

    /**
     * {@code aps_workflow_row} 持久化行数据载体。
     *
     * @author lzl
     * @since 2026/12/28
     */
    @Data
    class RowRecord {
        private Long id;
        private Long workflowId;
        private Long nodeId;
        private Integer scheduleType;
        private Integer sortOrder;
        private Long previousRowId;
        private Long nextRowId;
        private Long controlRowId;
        private Integer endFlag;
        private LocalDateTime createTime;
    }

    /**
     * {@code aps_workflow_row_ref} 多选关联行数据载体。
     *
     * @author lzl
     * @since 2026/12/28
     */
    @Data
    class RowRefRecord {
        private Long id;
        private Long workflowRowId;
        private Integer refType;
        private Long refId;
    }

    /**
     * {@code aps_workflow_child} 子流程节点行数据载体。
     *
     * @author lzl
     * @since 2026/12/28
     */
    @Data
    class ChildRecord {
        private Long id;
        private Long workflowRowId;
        private Long nodeId;
        private Integer scheduleType;
        private Integer sortOrder;
        private LocalDateTime createTime;
    }

    /**
     * {@code aps_workflow_calc} 推算目标行数据载体。
     *
     * @author lzl
     * @since 2026/12/28
     */
    @Data
    class CalcRecord {
        private Long id;
        private Long workflowId;
        private Integer startType;
        private Long startRowId;
        private Long targetRowId;
        private LocalDateTime createTime;
    }

    /**
     * {@code aps_workflow_term} 推算参与项行数据载体。
     *
     * @author lzl
     * @since 2026/12/28
     */
    @Data
    class TermRecord {
        private Long id;
        private Long calcId;
        private Long workflowRowId;
        private Integer mode;
        private LocalDateTime createTime;
    }
}
