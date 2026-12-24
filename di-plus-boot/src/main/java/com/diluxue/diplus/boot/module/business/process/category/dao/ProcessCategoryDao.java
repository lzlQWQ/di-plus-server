package com.diluxue.diplus.boot.module.business.process.category.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.process.category.domain.entity.ProcessCategoryEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 工序分类数据访问接口。
 *
 * <p>提供节点悲观锁、同级排序锁、款号全局独占占用检查、删前子分类/工序引用检查，
 * 以及部门/款号/款号分类删除前的反向引用核验。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Mapper
public interface ProcessCategoryDao extends BaseMapper<ProcessCategoryEntity> {

    /**
     * 悲观锁定单条未删除工序分类。
     *
     * @param id 工序分类主键 ID
     * @return 锁定的工序分类实体，不存在返回 {@code null}
     */
    ProcessCategoryEntity selectForUpdate(@Param("id") Long id);

    /**
     * 按主键升序悲观锁定全部未删除工序分类（用于防环移动或独占款号串行化校验）。
     *
     * @return 全部未删除工序分类列表
     */
    List<ProcessCategoryEntity> selectAllForUpdate();

    /**
     * 按默认展示序悲观锁定同一上级下的全部未删除同级分类。
     *
     * @param parentId 上级分类 ID（0 表示顶级）
     * @return 按 {@code sort_order ASC, create_time DESC, id DESC} 排序的同级分类列表
     */
    List<ProcessCategoryEntity> selectSiblingsForUpdate(@Param("parentId") Long parentId);

    /**
     * 查询指定上级下未删除分类的最大排序号。
     *
     * @param parentId 上级分类 ID（0 表示顶级）
     * @return 最大排序号，无同级记录返回 {@code null}
     */
    Integer selectMaxSortOrder(@Param("parentId") Long parentId);

    /**
     * 判断指定分类下是否存在未删除子分类。
     *
     * @param parentId 上级分类 ID
     * @return 存在子分类返回 {@code true}
     */
    boolean existsChild(@Param("parentId") Long parentId);

    /**
     * 判断指定分类下是否存在归属的未删除工序档案。
     *
     * @param categoryId 工序分类主键 ID
     * @return 存在归属工序返回 {@code true}
     */
    boolean existsOperationByCategoryId(@Param("categoryId") Long categoryId);

    /**
     * 查询已占用给定款号集合中任意款号的未删除其他工序分类列表（用于款号全局独占核验）。
     *
     * @param itemIds           待核验款号 ID 集合
     * @param excludeCategoryId 需排除的当前分类 ID（新增传 {@code null}）
     * @return 与目标款号存在交集的未删除工序分类列表（含 {@code itemIds}）
     */
    List<ProcessCategoryEntity> selectCategoriesOccupyingItems(@Param("itemIds") List<Long> itemIds,
                                                               @Param("excludeCategoryId") Long excludeCategoryId);

    /**
     * 反向删除保护：判断是否存在未删除工序分类引用了目标部门。
     *
     * @param departmentId 部门主键 ID
     * @return 存在引用返回 {@code true}
     */
    boolean existsByDepartmentId(@Param("departmentId") Long departmentId);

    /**
     * 反向删除保护：判断是否存在未删除工序分类引用了目标款号。
     *
     * @param itemId 款号主键 ID
     * @return 存在引用返回 {@code true}
     */
    boolean existsByItemId(@Param("itemId") Long itemId);

    /**
     * 反向删除保护：判断是否存在未删除工序分类引用了目标款号分类。
     *
     * @param itemCategoryId 款号分类主键 ID
     * @return 存在引用返回 {@code true}
     */
    boolean existsByItemCategoryId(@Param("itemCategoryId") Long itemCategoryId);

    /**
     * 带乐观锁版本号条件更新工序分类同级排序号。
     *
     * @param id              分类主键 ID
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
     * 带乐观锁版本号条件移动分类至新上级并置于目标上级末尾。
     *
     * @param id              分类主键 ID
     * @param parentId        新上级分类 ID（0 表示顶级）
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
     * 带乐观锁版本号条件逻辑删除工序分类。
     *
     * @param id              分类主键 ID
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
