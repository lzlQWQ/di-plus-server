package com.diluxue.diplus.boot.module.business.process.operation.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.boot.module.business.process.operation.domain.dto.query.ProcessOperationQueryDTO;
import com.diluxue.diplus.boot.module.business.process.operation.domain.entity.ProcessOperationEntity;
import com.diluxue.diplus.boot.module.business.process.operation.domain.entity.ProcessOperationPartEntity;
import com.diluxue.diplus.boot.module.business.process.operation.domain.vo.ProcessOperationVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 工序档案数据访问接口。
 *
 * <p>提供分页与导出同源查询（支持分类含子孙、工序组集合与部位反查）、悲观锁行读取、
 * 条件状态流转（启停/审核/调序/移类/前置生成/软删）、删前跨表引用校验以及工序-部位关系恢复与批量软删。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Mapper
public interface ProcessOperationDao extends BaseMapper<ProcessOperationEntity> {

    /**
     * 同源分页查询未删除工序列表（支持分类/含子孙分类、工序组、部位反查与表头过滤排序）。
     *
     * @param page        MyBatis-Plus 分页对象
     * @param query       工序筛选与排序参数
     * @param categoryIds 展开后的分类 ID 集合（不按分类过滤时传 {@code null}）
     * @return 当前页工序视图列表
     */
    List<ProcessOperationVO> queryPage(Page<?> page,
                                       @Param("query") ProcessOperationQueryDTO query,
                                       @Param("categoryIds") List<Long> categoryIds);

    /**
     * 跨页全量查询导出列表（由调用方传入 limit = MAX_EXPORT_ROWS + 1 判界）。
     *
     * @param query       工序筛选与排序参数
     * @param categoryIds 展开后的分类 ID 集合（ALL 范围或未选分类时传 {@code null}）
     * @param limit       最大返回条数上限
     * @return 工序视图列表
     */
    List<ProcessOperationVO> queryExportList(@Param("query") ProcessOperationQueryDTO query,
                                             @Param("categoryIds") List<Long> categoryIds,
                                             @Param("limit") int limit);

    /**
     * 悲观锁定单条未删除工序记录。
     *
     * @param id 工序主键 ID
     * @return 锁定的工序实体，不存在返回 {@code null}
     */
    ProcessOperationEntity selectForUpdate(@Param("id") Long id);

    /**
     * 按主键升序悲观锁定多条未删除工序记录。
     *
     * @param ids 待锁定工序主键列表
     * @return 按主键升序返回的锁定实体列表
     */
    List<ProcessOperationEntity> selectByIdsForUpdate(@Param("ids") List<Long> ids);

    /**
     * 按编码集合悲观锁定未删除工序记录（供导入更新串行化核验）。
     *
     * @param codes 待锁定工序编码列表
     * @return 按主键升序返回的锁定实体列表
     */
    List<ProcessOperationEntity> selectByCodesForUpdate(@Param("codes") List<String> codes);

    /**
     * 按默认展示序悲观锁定指定分类下的全部未删除工序（用于同分类上下移与前置工序生成）。
     *
     * @param categoryId 所属工序分类 ID
     * @return 按 {@code sort_order ASC, create_time DESC, id DESC} 排序的锁定列表
     */
    List<ProcessOperationEntity> selectByCategoryForOrderMove(@Param("categoryId") Long categoryId);

    /**
     * 查询指定分类下未删除工序的最大排序号。
     *
     * @param categoryId 所属工序分类 ID
     * @return 最大排序号，空分类返回 {@code null}
     */
    Integer selectMaxSortOrder(@Param("categoryId") Long categoryId);

    /**
     * 校验是否存在批外未删除工序将目标工序设为前置工序。
     *
     * @param operationId 待删工序 ID
     * @param excludeIds  本次同批删除的工序 ID 集合
     * @return 存在批外引用返回 {@code true}
     */
    boolean existsPreOperationRef(@Param("operationId") Long operationId,
                                  @Param("excludeIds") List<Long> excludeIds);

    /**
     * 校验是否存在未删除部位档案将目标工序设为默认工序。
     *
     * @param operationId 待删工序 ID
     * @return 存在部位引用返回 {@code true}
     */
    boolean existsPartDefaultRef(@Param("operationId") Long operationId);

    /**
     * 校验是否存在未删除外发工序关联了目标工序（基于 {@code process_outsource.operation_ids} JSON 数组）。
     *
     * @param operationId 待删工序 ID
     * @return 存在外发工序引用返回 {@code true}
     */
    boolean existsOutsourceRef(@Param("operationId") Long operationId);

    /**
     * 锁定指定工序的全部部位关联行（含已逻辑删除记录，供按需恢复复用）。
     *
     * @param operationId 工序主键 ID
     * @return 该工序的全部关联行
     */
    List<ProcessOperationPartEntity> selectAllPartsForUpdate(@Param("operationId") Long operationId);

    /**
     * 恢复已逻辑删除的工序-部位关联行并刷新顺序。
     *
     * @param id         关联表主键 ID
     * @param sortOrder  最新选择顺序
     * @param updateBy   更新人用户 ID
     * @param updateTime 更新时间
     * @return 影响行数
     */
    int restorePartRel(@Param("id") Long id,
                       @Param("sortOrder") Integer sortOrder,
                       @Param("updateBy") Long updateBy,
                       @Param("updateTime") LocalDateTime updateTime);

    /**
     * 批量逻辑删除指定工序集合下的全部有效部位关联行。
     *
     * @param operationIds 工序主键集合
     * @param updateBy     更新人用户 ID
     * @param updateTime   更新时间
     * @return 影响行数
     */
    int softDeletePartsByOperationIds(@Param("operationIds") List<Long> operationIds,
                                      @Param("updateBy") Long updateBy,
                                      @Param("updateTime") LocalDateTime updateTime);

    /**
     * 带前置状态与乐观锁版本号条件更新工序启停状态（不改变审核状态）。
     *
     * @param id              工序主键 ID
     * @param expectedStatus  期望旧启停状态
     * @param targetStatus    目标启停状态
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
     * 带前置审核状态与乐观锁版本号条件执行审核或撤销审核。
     *
     * @param id                 工序主键 ID
     * @param expectedCheckState 期望旧审核状态
     * @param targetCheckState   目标审核状态
     * @param checkBy            审核人用户 ID（撤审时为 {@code null}）
     * @param checkTime          审核时间（撤审时为 {@code null}）
     * @param expectedVersion    期望旧版本号
     * @param updateBy           更新人用户 ID
     * @param updateTime         更新时间
     * @return 影响行数
     */
    int updateCheckStateByIdAndVersion(@Param("id") Long id,
                                       @Param("expectedCheckState") Integer expectedCheckState,
                                       @Param("targetCheckState") Integer targetCheckState,
                                       @Param("checkBy") Long checkBy,
                                       @Param("checkTime") LocalDateTime checkTime,
                                       @Param("expectedVersion") Integer expectedVersion,
                                       @Param("updateBy") Long updateBy,
                                       @Param("updateTime") LocalDateTime updateTime);

    /**
     * 带未审核前提与乐观锁版本号条件更新工序排序号。
     *
     * @param id              工序主键 ID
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
     * 带未审核前提与乐观锁版本号条件移动工序所属分类。
     *
     * @param id               工序主键 ID
     * @param targetCategoryId 目标工序分类 ID
     * @param sortOrder        目标分类下新排序号
     * @param expectedVersion  期望旧版本号
     * @param updateBy         更新人用户 ID
     * @param updateTime       更新时间
     * @return 影响行数
     */
    int updateCategoryByIdAndVersion(@Param("id") Long id,
                                     @Param("targetCategoryId") Long targetCategoryId,
                                     @Param("sortOrder") Integer sortOrder,
                                     @Param("expectedVersion") Integer expectedVersion,
                                     @Param("updateBy") Long updateBy,
                                     @Param("updateTime") LocalDateTime updateTime);

    /**
     * 带未审核前提与乐观锁版本号条件更新前置工序 ID。
     *
     * @param id              工序主键 ID
     * @param preOperationId  新前置工序 ID（首条为 {@code null}）
     * @param expectedVersion 期望旧版本号
     * @param updateBy        更新人用户 ID
     * @param updateTime      更新时间
     * @return 影响行数
     */
    int updatePreOperationByIdAndVersion(@Param("id") Long id,
                                         @Param("preOperationId") Long preOperationId,
                                         @Param("expectedVersion") Integer expectedVersion,
                                         @Param("updateBy") Long updateBy,
                                         @Param("updateTime") LocalDateTime updateTime);

    /**
     * 带未审核前提与乐观锁版本号条件逻辑删除工序。
     *
     * @param id              工序主键 ID
     * @param expectedVersion 期望旧版本号
     * @param updateBy        更新人用户 ID
     * @param updateTime      更新时间
     * @return 影响行数
     */
    int softDeleteByIdAndVersion(@Param("id") Long id,
                                 @Param("expectedVersion") Integer expectedVersion,
                                 @Param("updateBy") Long updateBy,
                                 @Param("updateTime") LocalDateTime updateTime);

    /**
     * 工序已加排他锁后读取最新的未移除员工技能关系。
     * @param operationIds 已核准、排序且非空的工序主键
     * @return 是否存在有效关联，不暴露员工身份、数量或等级
     */
    Boolean hasEmployeeSkills(@Param("operationIds") List<Long> operationIds);
}
