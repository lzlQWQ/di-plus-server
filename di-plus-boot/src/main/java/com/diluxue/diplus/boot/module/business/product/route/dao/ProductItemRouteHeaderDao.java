package com.diluxue.diplus.boot.module.business.product.route.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.product.route.domain.entity.ProductItemRouteHeaderEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

/**
 * 款工艺路线聚合审核头 DAO。
 *
 * <p>提供悲观锁读、带前置审核状态与版本号的条件状态流转更新以及聚合版本号递增能力。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Mapper
public interface ProductItemRouteHeaderDao extends BaseMapper<ProductItemRouteHeaderEntity> {

    /**
     * 悲观锁定指定款号的工艺路线审核头记录。
     *
     * @param itemId 款号主键 ID
     * @return 审核头实体，尚未建头时返回 {@code null}
     */
    ProductItemRouteHeaderEntity selectHeaderForUpdate(@Param("itemId") Long itemId);

    /**
     * 带前置审核状态与乐观锁版本号的条件更新审核状态（用于审核与撤消审核防重）。
     *
     * @param itemId             款号主键 ID
     * @param expectedCheckState 期望前置审核状态编码
     * @param targetCheckState   目标审核状态编码
     * @param checkBy            审核人用户 ID（撤审时传 {@code null} 清空）
     * @param checkTime          审核时间（撤审时传 {@code null} 清空）
     * @param expectedVersion    期望审核头版本号
     * @param operatorId         当前操作人用户 ID
     * @param updateTime         当前业务操作时间
     * @return 受影响行数，成功必须为 {@code 1}
     */
    int conditionalUpdateAudit(@Param("itemId") Long itemId,
                               @Param("expectedCheckState") Integer expectedCheckState,
                               @Param("targetCheckState") Integer targetCheckState,
                               @Param("checkBy") Long checkBy,
                               @Param("checkTime") LocalDateTime checkTime,
                               @Param("expectedVersion") Integer expectedVersion,
                               @Param("operatorId") Long operatorId,
                               @Param("updateTime") LocalDateTime updateTime);

    /**
     * 在未审核且版本匹配条件下递增审核头乐观锁版本号（用于整款保存与复制工艺）。
     *
     * @param itemId          款号主键 ID
     * @param expectedVersion 期望审核头版本号
     * @param operatorId      当前操作人用户 ID
     * @param updateTime      当前业务操作时间
     * @return 受影响行数，成功必须为 {@code 1}
     */
    int incrementVersionIfUnchecked(@Param("itemId") Long itemId,
                                    @Param("expectedVersion") Integer expectedVersion,
                                    @Param("operatorId") Long operatorId,
                                    @Param("updateTime") LocalDateTime updateTime);
}
