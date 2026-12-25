package com.diluxue.diplus.boot.module.business.product.craft.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.product.craft.domain.entity.ProductCraftCategoryEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 工艺说明分类数据访问接口。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Mapper
public interface ProductCraftCategoryDao extends BaseMapper<ProductCraftCategoryEntity> {

    /**
     * 悲观锁定单条未删除工艺说明分类。
     *
     * @param id 分类主键 ID
     * @return 锁定的最新实体；不存在或已删除返回 {@code null}
     */
    ProductCraftCategoryEntity selectForUpdate(@Param("id") Long id);

    /**
     * 按主键升序悲观锁定全部未删除工艺说明分类（用于跨级移动防并发成环）。
     *
     * @return 锁定的全量有效分类列表
     */
    List<ProductCraftCategoryEntity> selectAllForUpdate();

    /**
     * 按默认展示序悲观锁定同上级下的全部未删除分类节点。
     *
     * @param parentId 上级分类 ID
     * @return 按默认序排列的锁定同级节点列表
     */
    List<ProductCraftCategoryEntity> selectSiblingsForUpdate(@Param("parentId") Long parentId);

    /**
     * 查询指定上级下未删除分类的最大排序号。
     *
     * @param parentId 上级分类 ID
     * @return 最大排序号；无子项时返回 {@code null}
     */
    Integer selectMaxSortOrder(@Param("parentId") Long parentId);

    /**
     * 统计指定分类下未删除子分类数量（加行锁，供删前拦截提示）。
     *
     * @param parentId 分类主键 ID
     * @return 未删除子分类数量
     */
    int countChildrenForUpdate(@Param("parentId") Long parentId);

    /**
     * 带版本更新单条分类排序号。
     *
     * @param id              分类主键 ID
     * @param sortOrder       新排序号
     * @param expectedVersion 期望版本号
     * @param operatorId      操作人 ID
     * @param updateTime      业务当前时间
     * @return 受影响行数（1 表示成功）
     */
    int updateSortOrder(@Param("id") Long id,
                        @Param("sortOrder") Integer sortOrder,
                        @Param("expectedVersion") Integer expectedVersion,
                        @Param("operatorId") Long operatorId,
                        @Param("updateTime") LocalDateTime updateTime);

    /**
     * 带版本更新分类的上级与末尾排序号（跨级移动）。
     *
     * @param id              分类主键 ID
     * @param parentId        目标上级分类 ID
     * @param sortOrder       目标上级末尾排序号
     * @param expectedVersion 期望版本号
     * @param operatorId      操作人 ID
     * @param updateTime      业务当前时间
     * @return 受影响行数（1 表示成功）
     */
    int updateParentAndSortOrder(@Param("id") Long id,
                                 @Param("parentId") Long parentId,
                                 @Param("sortOrder") Integer sortOrder,
                                 @Param("expectedVersion") Integer expectedVersion,
                                 @Param("operatorId") Long operatorId,
                                 @Param("updateTime") LocalDateTime updateTime);

    /**
     * 按主键与期望版本号执行单条逻辑删除。
     *
     * @param id              分类主键 ID
     * @param expectedVersion 期望版本号
     * @param operatorId      操作人 ID
     * @param updateTime      业务当前时间
     * @return 受影响行数（1 表示成功）
     */
    int softDeleteByIdAndVersion(@Param("id") Long id,
                                 @Param("expectedVersion") Integer expectedVersion,
                                 @Param("operatorId") Long operatorId,
                                 @Param("updateTime") LocalDateTime updateTime);
}
