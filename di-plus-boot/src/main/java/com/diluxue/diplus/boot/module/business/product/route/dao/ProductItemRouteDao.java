package com.diluxue.diplus.boot.module.business.product.route.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.product.route.domain.dto.query.ProductItemRouteItemQueryDTO;
import com.diluxue.diplus.boot.module.business.product.route.domain.entity.ProductItemRouteEntity;
import com.diluxue.diplus.boot.module.business.product.route.domain.vo.ProductItemRouteItemSummaryVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * 款工艺路线明细行 DAO。
 *
 * <p>承载继承 {@code PRODUCT_ITEM} 数据范围的左侧款号摘要分页、款内路线行加锁查询、
 * 受保护文件归属反查及全部 6 处上游档案反向引用锁检 SQL。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Mapper
public interface ProductItemRouteDao extends BaseMapper<ProductItemRouteEntity> {

    /**
     * 分页查询左侧款号摘要列表（按 {@code PRODUCT_ITEM} 数据范围过滤并附带路线数与审核状态）。
     *
     * @param page  分页参数
     * @param query 款号筛选与表头筛选排序条件
     * @param scope 当前用户的 {@code PRODUCT_ITEM} 数据范围
     * @return 款号摘要分页列表
     */
    List<ProductItemRouteItemSummaryVO> queryItemSummaryPage(@Param("page") Page<?> page,
                                                             @Param("query") ProductItemRouteItemQueryDTO query,
                                                             @Param("scope") ResolvedDataScope scope);

    /**
     * 按款号顺序查询全部未删除工艺路线明细行（供详情展示与快照读取）。
     *
     * @param itemId 款号主键 ID
     * @return 按 {@code sort_order ASC, create_time DESC, id DESC} 排序的未删除路线列表
     */
    List<ProductItemRouteEntity> selectByItemId(@Param("itemId") Long itemId);

    /**
     * 按款号悲观锁定全部未删除工艺路线明细行（供整款保存、复制与审核校验）。
     *
     * @param itemId 款号主键 ID
     * @return 已加排他锁的未删除路线列表
     */
    List<ProductItemRouteEntity> selectByItemIdForUpdate(@Param("itemId") Long itemId);

    /**
     * 按主键、所属款号与期望版本号执行单行条件逻辑删除。
     *
     * @param id              路线主键 ID
     * @param itemId          所属款号 ID
     * @param expectedVersion 期望行版本号
     * @param operatorId      当前操作人用户 ID
     * @param updateTime      当前业务操作时间
     * @return 受影响行数，成功必须为 {@code 1}
     */
    int softDeleteByIdAndVersion(@Param("id") Long id,
                                 @Param("itemId") Long itemId,
                                 @Param("expectedVersion") Integer expectedVersion,
                                 @Param("operatorId") Long operatorId,
                                 @Param("updateTime") LocalDateTime updateTime);

    /**
     * 批量逻辑删除目标款号下全部未删除工艺路线（用于覆盖复制模式）。
     *
     * @param itemId     目标款号主键 ID
     * @param operatorId 当前操作人用户 ID
     * @param updateTime 当前业务操作时间
     * @return 逻辑删除的路线行数
     */
    int softDeleteByItemId(@Param("itemId") Long itemId,
                           @Param("operatorId") Long operatorId,
                           @Param("updateTime") LocalDateTime updateTime);

    /**
     * 检查指定文件 ID 是否已被其他未删除工艺路线行绑定（兼容 JSON 数字与字符串形态）。
     *
     * @param fileId         文件主键 ID
     * @param excludeRouteId 当前正在编辑的路线主键 ID（新增时传 {@code null}）
     * @return 存在其他路线绑定返回 {@code true}
     */
    boolean existsOtherFileBinding(@Param("fileId") Long fileId,
                                   @Param("excludeRouteId") Long excludeRouteId);

    /**
     * 按受保护文件 ID 反查全部绑定了该文件的未删除工艺路线行（覆盖 4 类文件字段）。
     *
     * @param fileId 文件主键 ID
     * @return 绑定该文件的未删除路线列表
     */
    List<ProductItemRouteEntity> selectByFileId(@Param("fileId") Long fileId);

    /**
     * 过滤出当前用户 {@code PRODUCT_ITEM} 数据范围内可见的款号 ID 集合（含其归属内建子款校验）。
     *
     * @param itemIds 待校验的款号 ID 集合
     * @param scope   当前用户的 {@code PRODUCT_ITEM} 数据范围
     * @return 范围内可见款号 ID 列表
     */
    List<Long> selectVisibleItemIds(@Param("itemIds") Collection<Long> itemIds,
                                    @Param("scope") ResolvedDataScope scope);

    /**
     * 在同一次范围查询内取得当前款号或已核验套装的可见子款，写入前按主键顺序取锁。
     * @param itemIds 款号主键集合
     * @param scope 当前执行人的款号范围
     * @param parentId 已授权且已查明组成的父款主键，读取主款时为空
     * @param lock 是否对本次读到的真实来源加共享锁
     * @return 当前授权集合，单条缺失时由操作入口拒绝；展示子项时仅保留可见项
     */
    List<ProductItemEntity> selectVisibleItems(@Param("itemIds") Collection<Long> itemIds,
                                               @Param("scope") ResolvedDataScope scope,
                                               @Param("parentId") Long parentId,
                                               @Param("lock") boolean lock);

    /**
     * 反向引用锁检：查询引用了指定外发工序集合的未删除工艺路线所属款号编码（供外发工序删除拦截）。
     *
     * @param outsourceIds 待删除外发工序 ID 集合
     * @param limit        最多返回的款号编码数量上限
     * @param scope 有款号查询和编码查看权时传入的原始范围，缺权时为空
     * @return 关联款号编码列表，不可见时返回空串供上游统一拦截
     */
    List<String> selectReferencingItemCodesByOutsourceIds(@Param("outsourceIds") Collection<Long> outsourceIds,
                                                         @Param("limit") int limit,
                                                         @Param("scope") ResolvedDataScope scope);

    /**
     * 反向引用锁检：查询引用了指定工序部位集合的未删除工艺路线所属款号编码（供工序部位删除拦截）。
     *
     * @param partIds 待删除工序部位 ID 集合
     * @param limit   最多返回的款号编码数量上限
     * @param scope 有款号查询和编码查看权时传入的原始范围，缺权时为空
     * @return 关联款号编码列表，不可见时返回空串供上游统一拦截
     */
    List<String> selectReferencingItemCodesByPartIds(@Param("partIds") Collection<Long> partIds,
                                                    @Param("limit") int limit,
                                                    @Param("scope") ResolvedDataScope scope);

    /**
     * 反向引用锁检：判断指定币种是否被未删除款工艺路线引用（供币种删除与改码拦截）。
     *
     * @param currencyId 币种主键 ID
     * @return 存在未删除引用返回 {@code true}
     */
    boolean existsByCurrencyId(@Param("currencyId") Long currencyId);

    /**
     * 反向引用锁检：判断指定款号是否作为主款或子款被未删除款工艺路线引用（供款号删除与内建子款退出拦截）。
     *
     * @param itemId 款号主键 ID
     * @return 存在未删除引用返回 {@code true}
     */
    boolean existsByItemIdOrSubItemId(@Param("itemId") Long itemId);

    /**
     * 反向引用锁检：判断指定套装下的子款是否被该套装的未删除款工艺路线引用（供移除套装组成拦截）。
     *
     * @param setItemId 套装父款 ID（传 {@code null} 时不限定父款）
     * @param subItemId 待移除子款 ID
     * @return 存在未删除引用返回 {@code true}
     */
    boolean existsBySubItemId(@Param("setItemId") Long setItemId,
                              @Param("subItemId") Long subItemId);

    /**
     * 反向引用锁检：判断指定款色 ID 是否被未删除款工艺路线 {@code color_ids} 引用（兼容数字与字符串 JSON 形态）。
     *
     * @param itemColorId 款色主键 ID（{@code product_item_color.id}）
     * @return 存在未删除引用返回 {@code true}
     */
    boolean existsByItemColorId(@Param("itemColorId") Long itemColorId);
}
