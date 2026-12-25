package com.diluxue.diplus.boot.module.business.product.sizepart.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.product.sizepart.domain.entity.ProductSizePartValueEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 尺寸部位尺码与跳码明细数据访问接口。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Mapper
public interface ProductSizePartValueDao extends BaseMapper<ProductSizePartValueEntity> {

    /**
     * 带行锁核验是否存在引用指定尺码的未删除尺寸明细（供尺码删除与移组反向拦截）。
     *
     * @param sizeId 尺码 ID
     * @return 存在未删除明细返回 {@code true}
     */
    boolean existsBySizeId(@Param("sizeId") Long sizeId);

    /**
     * 带行锁核验指定分类下是否存在非空未删除尺寸或跳码明细（供更换尺码组 D01 权限判定）。
     *
     * @param categoryId 尺寸部位分类 ID
     * @return 存在未删除且尺寸值或跳码值非空的明细返回 {@code true}
     */
    boolean existsNonEmptyByCategoryIdForUpdate(@Param("categoryId") Long categoryId);

    /**
     * 带行锁核验指定尺寸部位集合下是否存在非空未删除尺寸或跳码明细（供跨异组移动 D01 权限判定）。
     *
     * @param sizePartIds 尺寸部位 ID 集合
     * @return 存在未删除且尺寸值或跳码值非空的明细返回 {@code true}
     */
    boolean existsNonEmptyBySizePartIdsForUpdate(@Param("sizePartIds") List<Long> sizePartIds);

    /**
     * 批量查询指定尺寸部位集合下的全部未删除尺码与跳码明细。
     *
     * @param sizePartIds 尺寸部位 ID 集合
     * @return 尺码明细列表
     */
    List<ProductSizePartValueEntity> selectBySizePartIds(@Param("sizePartIds") List<Long> sizePartIds);

    /**
     * 按分类级联逻辑删除该分类下全部未删除部位的尺码与跳码明细（更换或清空尺码组事务内调用）。
     *
     * @param categoryId 尺寸部位分类 ID
     * @param operatorId 操作人 ID
     * @param updateTime 业务当前时间
     * @return 受影响行数
     */
    int softDeleteByCategoryId(@Param("categoryId") Long categoryId,
                               @Param("operatorId") Long operatorId,
                               @Param("updateTime") LocalDateTime updateTime);

    /**
     * 按尺寸部位主键集合级联逻辑删除对应全部未删除尺码与跳码明细。
     *
     * @param sizePartIds 尺寸部位 ID 集合
     * @param operatorId  操作人 ID
     * @param updateTime  业务当前时间
     * @return 受影响行数
     */
    int softDeleteBySizePartIds(@Param("sizePartIds") List<Long> sizePartIds,
                                @Param("operatorId") Long operatorId,
                                @Param("updateTime") LocalDateTime updateTime);
}
