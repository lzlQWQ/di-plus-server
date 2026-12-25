package com.diluxue.diplus.boot.module.business.product.sizepart.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.entity.ProductSizePartCategoryEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 尺寸部位分类数据访问接口。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Mapper
public interface ProductSizePartCategoryDao extends BaseMapper<ProductSizePartCategoryEntity> {

    /**
     * 悲观锁定单条未删除尺寸部位分类。
     *
     * @param id 分类主键 ID
     * @return 锁定的最新实体；不存在或已删除返回 {@code null}
     */
    ProductSizePartCategoryEntity selectForUpdate(@Param("id") Long id);

    /**
     * 按主键升序悲观锁定全部未删除尺寸部位分类。
     *
     * @return 锁定的全量有效分类列表
     */
    List<ProductSizePartCategoryEntity> selectAllForUpdate();

    /**
     * 按默认展示序悲观锁定同上级下的全部未删除分类。
     *
     * @param parentId 上级分类 ID
     * @return 同级锁定分类列表
     */
    List<ProductSizePartCategoryEntity> selectSiblingsForUpdate(@Param("parentId") Long parentId);

    /**
     * 查询指定上级下未删除分类的最大排序号。
     *
     * @param parentId 上级分类 ID
     * @return 最大排序号，无子项返回 {@code null}
     */
    Integer selectMaxSortOrder(@Param("parentId") Long parentId);

    /**
     * 统计指定分类下未删除子分类数量（加行锁，供删前拦截）。
     *
     * @param parentId 分类主键 ID
     * @return 未删除子分类数量
     */
    int countChildrenForUpdate(@Param("parentId") Long parentId);

    /**
     * 带行锁核验是否存在引用指定尺码组的未删除尺寸部位分类（供尺码组删除反向拦截）。
     *
     * @param sizeGroupId 尺码组 ID
     * @return 存在未删除引用返回 {@code true}
     */
    boolean existsBySizeGroupId(@Param("sizeGroupId") Long sizeGroupId);

    /**
     * 带行锁核验是否存在将指定尺码设为基准尺码的未删除尺寸部位分类（供尺码删除与移组反向拦截）。
     *
     * @param baseSizeId 尺码 ID
     * @return 存在未删除引用返回 {@code true}
     */
    boolean existsByBaseSizeId(@Param("baseSizeId") Long baseSizeId);

    /**
     * 判断受保护文件 ID 是否已被其他未删除尺寸部位分类的正背面示意图占用。
     *
     * @param fileId    受保护文件 ID
     * @param excludeId 排除的当前分类 ID（新建传 {@code null}）
     * @return 已被其他分类绑定返回 {@code true}
     */
    boolean existsOtherFileBinding(@Param("fileId") Long fileId, @Param("excludeId") Long excludeId);

    /**
     * 反查将指定文件绑定为正面或背面示意图的未删除尺寸部位分类列表。
     *
     * @param fileId 受保护文件 ID
     * @return 绑定该文件的分类实体列表
     */
    List<ProductSizePartCategoryEntity> selectByFileId(@Param("fileId") Long fileId);

    /**
     * 带版本更新分类排序号。
     *
     * @param id              分类主键 ID
     * @param sortOrder       新排序号
     * @param expectedVersion 期望版本号
     * @param operatorId      操作人 ID
     * @param updateTime      业务当前时间
     * @return 受影响行数
     */
    int updateSortOrder(@Param("id") Long id,
                        @Param("sortOrder") Integer sortOrder,
                        @Param("expectedVersion") Integer expectedVersion,
                        @Param("operatorId") Long operatorId,
                        @Param("updateTime") LocalDateTime updateTime);

    /**
     * 带版本更新分类上级与末尾排序号。
     *
     * @param id              分类主键 ID
     * @param parentId        目标上级分类 ID
     * @param sortOrder       目标上级末尾排序号
     * @param expectedVersion 期望版本号
     * @param operatorId      操作人 ID
     * @param updateTime      业务当前时间
     * @return 受影响行数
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
     * @return 受影响行数
     */
    int softDeleteByIdAndVersion(@Param("id") Long id,
                                 @Param("expectedVersion") Integer expectedVersion,
                                 @Param("operatorId") Long operatorId,
                                 @Param("updateTime") LocalDateTime updateTime);
}
