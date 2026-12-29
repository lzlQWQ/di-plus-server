package com.diluxue.diplus.boot.module.business.aps.node.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.aps.node.domain.dto.query.ApsNodeQueryDTO;
import com.diluxue.diplus.boot.module.business.aps.node.domain.entity.ApsNodeEntity;
import com.diluxue.diplus.boot.module.business.aps.node.domain.vo.ApsNodeVO;
import lombok.Data;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 排产档案生产节点及多选取数条件关联表数据访问接口。
 *
 * <p>集中承载分页与导出同源查询、行锁读取、全序调序锁读、{@code aps_node_ref} 批量读写，
 * 以及节点自身删改与上游档案（外发工序、生产工序、物料分类、工序组）双向引用核验。</p>
 *
 * @author lzl
 * @since 2026/12/28
 */
@Mapper
public interface ApsNodeDao extends BaseMapper<ApsNodeEntity> {

    /**
     * 按筛选条件、动态字段、数据范围与表头过滤排序分页查询未删除生产节点。
     *
     * @param page      MyBatis-Plus 分页对象
     * @param query     生产节点查询参数
     * @param dataScope 当前用户不可变数据范围
     * @return 当前页生产节点基础视图列表
     */
    List<ApsNodeVO> queryPage(Page<?> page,
                              @Param("query") ApsNodeQueryDTO query,
                              @Param("dataScope") ResolvedDataScope dataScope);

    /**
     * 按完整筛选与排序条件查询全量导出列表（多查 1 条判界）。
     *
     * @param query     生产节点查询参数
     * @param dataScope 当前用户不可变数据范围
     * @param limit     最大返回条数上限
     * @return 生产节点基础视图列表
     */
    List<ApsNodeVO> queryExportList(@Param("query") ApsNodeQueryDTO query,
                                    @Param("dataScope") ResolvedDataScope dataScope,
                                    @Param("limit") int limit);

    /**
     * 按主键升序悲观锁定指定未删除生产节点，避免并发写死锁。
     *
     * @param ids 按主键升序排列的生产节点主键列表
     * @return 已加排他锁的有效生产节点列表
     */
    List<ApsNodeEntity> lockNodes(@Param("ids") List<Long> ids);

    /**
     * 按默认展示全序悲观锁定全公司未删除生产节点，用于上下移相邻性核验与最短连续撞号段重排。
     *
     * @return 按 {@code sort_order ASC, create_time DESC, id DESC} 排序的全量有效节点列表
     */
    List<ApsNodeEntity> selectAllForOrderMove();

    /**
     * 查询当前未删除生产节点的最大排序号。
     *
     * @return 最大排序号，空表返回 {@code null}
     */
    Integer selectMaxSortOrder();

    /**
     * 带版本号与数据范围条件更新单条生产节点的排序号并递增版本。
     *
     * @param id              生产节点主键 ID
     * @param sortOrder       新排序号
     * @param expectedVersion 期望旧乐观锁版本号
     * @param updateBy        更新人用户主键
     * @param updateTime      更新时间
     * @param dataScope       当前用户写操作数据范围
     * @return 受影响行数（1 表示成功）
     */
    int updateSortOrder(@Param("id") Long id,
                        @Param("sortOrder") Integer sortOrder,
                        @Param("expectedVersion") Integer expectedVersion,
                        @Param("updateBy") Long updateBy,
                        @Param("updateTime") LocalDateTime updateTime,
                        @Param("dataScope") ResolvedDataScope dataScope);

    /**
     * 带版本号与数据范围条件逻辑删除单条生产节点并递增版本。
     *
     * @param id              生产节点主键 ID
     * @param expectedVersion 期望旧乐观锁版本号
     * @param updateBy        更新人用户主键
     * @param updateTime      更新时间
     * @param dataScope       当前用户写操作数据范围
     * @return 受影响行数（1 表示成功）
     */
    int softDeleteByIdAndVersion(@Param("id") Long id,
                                 @Param("expectedVersion") Integer expectedVersion,
                                 @Param("updateBy") Long updateBy,
                                 @Param("updateTime") LocalDateTime updateTime,
                                 @Param("dataScope") ResolvedDataScope dataScope);

    /**
     * 批量查询指定节点集合在 {@code aps_node_ref} 中的全部有效多选关联行。
     *
     * @param ids 生产节点主键集合
     * @return 按主键升序排列的有效关联行列表
     */
    List<RefRow> queryRefs(@Param("ids") List<Long> ids);

    /**
     * 按节点与用途逻辑删除指定来源 ID 集合的关联行；{@code refIds} 为空集合或 {@code null} 时删除该用途全部有效行。
     *
     * @param nodeId     生产节点主键 ID
     * @param refType    条件用途编码（1～6）
     * @param refIds     待移除的来源档案主键列表，传 {@code null} 表示清除该用途全部关联
     * @param updateBy   操作人用户主键
     * @param updateTime 更新时间
     * @return 受影响行数
     */
    int softDeleteRefs(@Param("nodeId") Long nodeId,
                       @Param("refType") Integer refType,
                       @Param("refIds") List<Long> refIds,
                       @Param("updateBy") Long updateBy,
                       @Param("updateTime") LocalDateTime updateTime);

    /**
     * 批量逻辑删除待删节点集合下的全部有效 {@code aps_node_ref} 关联行。
     *
     * @param nodeIds    生产节点主键列表
     * @param updateBy   操作人用户主键
     * @param updateTime 更新时间
     * @return 受影响行数
     */
    int softDeleteAllRefsByNodeIds(@Param("nodeIds") List<Long> nodeIds,
                                   @Param("updateBy") Long updateBy,
                                   @Param("updateTime") LocalDateTime updateTime);

    /**
     * 批量新增 {@code aps_node_ref} 关联行（主键由服务层通过 {@code SnowflakeIdGenerator} 预生成）。
     *
     * @param rows       待插入的关联行列表
     * @param operatorId 操作人用户主键
     * @param now        操作时间
     * @return 插入行数
     */
    int insertRefs(@Param("rows") List<RefRow> rows,
                   @Param("operatorId") Long operatorId,
                   @Param("now") LocalDateTime now);

    /**
     * 检查目标生产节点是否被有效加工厂关联（{@code partner_factory_node}）、流程行（{@code aps_workflow_row}）
     * 或流程子节点（{@code aps_workflow_child}）引用（不受数据范围限制，共享锁当前读）。
     *
     * @param id 生产节点主键 ID
     * @return 存在有效引用返回 {@code true}
     */
    boolean referenced(@Param("id") Long id);

    /**
     * 检查目标生产节点作为流程行时是否仍下挂有效子流程节点，用于拦截节点类型从 7 改为非 7。
     *
     * @param id 生产节点主键 ID
     * @return 存在有效子项返回 {@code true}
     */
    boolean existsWorkflowChildrenUnderNode(@Param("id") Long id);

    /**
     * 检查目标生产节点是否已作为有效子节点挂在某个子流程行下，用于拦截节点类型改为 7（防止子流程嵌套）。
     *
     * @param id 生产节点主键 ID
     * @return 已作为子节点存在返回 {@code true}
     */
    boolean existsAsWorkflowChild(@Param("id") Long id);

    /**
     * 检查目标生产节点是否已被任意有效生产周期行配置，用于拦截节点类型在 7 与非 7 之间互切破坏周期参数。
     *
     * @param id 生产节点主键 ID
     * @return 存在有效周期行配置返回 {@code true}
     */
    boolean existsPeriodRowUsingNode(@Param("id") Long id);

    /**
     * 检查是否存在适用订单类型与目标 {@code orderType} 不兼容的有效生产流程引用了该节点（含主行与子行）。
     *
     * @param id        生产节点主键 ID
     * @param orderType 拟变更的目标适用订单类型（0 订单、1 板单）
     * @return 存在不兼容流程引用返回 {@code true}
     */
    boolean existsIncompatibleWorkflowOrderType(@Param("id") Long id, @Param("orderType") Integer orderType);

    /**
     * 检查是否存在未删除生产节点引用指定生产工序（供 {@code ProcessOperationServiceImpl.delete} 锁内反查）。
     *
     * @param processId 生产工序主键 ID
     * @return 存在引用返回 {@code true}
     */
    boolean existsByProcessId(@Param("processId") Long processId);

    /**
     * 检查是否存在未删除生产节点引用指定外发工序集合（覆盖主表单选与 {@code aps_node_ref} 用途 6 多选）。
     *
     * @param ids 外发工序主键列表
     * @return 存在引用返回 {@code true}
     */
    boolean existsByExternalProcessIds(@Param("ids") List<Long> ids);

    /**
     * 检查是否存在指定数据来源集合内的未删除生产节点单选引用了目标外发工序（用于拦截外发工序交接点改出 2/4）。
     *
     * @param externalProcessId 外发工序主键 ID
     * @param sourceTypes       受限数据来源编码列表（如 3、4）
     * @return 存在引用返回 {@code true}
     */
    boolean existsByExternalProcessInSources(@Param("externalProcessId") Long externalProcessId,
                                             @Param("sourceTypes") List<Integer> sourceTypes);

    /**
     * 检查是否存在未删除生产节点引用指定物料分类（覆盖 {@code aps_node_ref} 用途 4 面料与用途 5 辅料）。
     *
     * @param categoryId 物料分类主键 ID
     * @return 存在引用返回 {@code true}
     */
    boolean existsByMaterialCategoryId(@Param("categoryId") Long categoryId);

    /**
     * 检查是否存在未删除生产节点引用指定工序组（预留给工序组统一引用检查调用）。
     *
     * @param groupId 工序组主键 ID
     * @return 存在引用返回 {@code true}
     */
    boolean existsByProcessGroupId(@Param("groupId") Long groupId);

    /**
     * {@code aps_node_ref} 多选关联行传输载体。
     *
     * @author lzl
     * @since 2026/12/28
     */
    @Data
    class RefRow {

        /** 关联行雪花主键 ID。 */
        private Long id;

        /** 所属生产节点主键 ID。 */
        private Long nodeId;

        /** 条件用途编码（1～6）。 */
        private Integer refType;

        /** 来源档案主键 ID。 */
        private Long refId;
    }
}
