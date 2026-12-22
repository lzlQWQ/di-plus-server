package com.diluxue.diplus.boot.module.business.product.item.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemQueryDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemBrandEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemColorEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemImageEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemSizeEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductSetPartEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductSetSkuEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductSkuEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemBrandVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemVO;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 款号与规格跨表查询，所有范围参数由服务端解析。
 *
 * @author Codex
 * @since 2026/12/22
 */
@Mapper
public interface ProductItemDao extends BaseMapper<ProductItemEntity> {

    /**
     * 仅公开独立款与套装，条码搜索同样限定归属。
     *
     * @param page 分页参数
     * @param q 款号筛选条件
     * @param scope 当前范围主体的记录权限
     * @return 命中记录，未命中时返回空结果
     */
    List<ProductItemVO> queryPage(@Param("page") Page<?> page,
            @Param("q") ProductItemQueryDTO q,
            @Param("scope") ResolvedDataScope scope);

    /**
     * 按主键升序锁定本次涉及的款号，部门或本人范围缺失时拒绝。
     *
     * @param ids 已确定的主键集合
     * @param scope 当前范围主体的记录权限
     * @return 命中记录，未命中时返回空结果
     */
    List<ProductItemEntity> lockItems(@Param("ids") Collection<Long> ids,
            @Param("scope") ResolvedDataScope scope);

    /**
     * 检查引用的分类归属和有效性并锁定。
     *
     * @param id 目标主键
     * @param scope 当前范围主体的记录权限
     * @return 命中记录，未命中时返回空结果
     */
    Long lockCategory(@Param("id") Long id,
            @Param("scope") ResolvedDataScope scope);

    /**
     * 检查引用的风格归属和有效性并锁定。
     *
     * @param id 目标主键
     * @param scope 当前范围主体的记录权限
     * @return 命中记录，未命中时返回空结果
     */
    Long lockStyle(@Param("id") Long id,
            @Param("scope") ResolvedDataScope scope);

    /**
     * 检查引用的尺码组归属和有效性并锁定。
     *
     * @param id 目标主键
     * @param scope 当前范围主体的记录权限
     * @return 命中记录，未命中时返回空结果
     */
    Long lockSizeGroup(@Param("id") Long id,
            @Param("scope") ResolvedDataScope scope);

    /**
     * 检查引用的品牌归属和有效性并锁定。
     *
     * @param id 目标主键
     * @param scope 当前范围主体的记录权限
     * @return 命中记录，未命中时返回空结果
     */
    Long lockBrand(@Param("id") Long id,
            @Param("scope") ResolvedDataScope scope);

    /**
     * 检查引用的来源尺码归属和有效性并锁定。
     *
     * @param id 目标主键
     * @param scope 当前范围主体的记录权限
     * @param groupId 来源尺码组
     * @return 命中记录，未命中时返回空结果
     */
    Long lockSize(@Param("id") Long id,
            @Param("scope") ResolvedDataScope scope,
            @Param("groupId") Long groupId);

    /**
     * 检查引用的标准色归属和有效性并锁定。
     *
     * @param id 目标主键
     * @param scope 当前范围主体的记录权限
     * @return 命中记录，未命中时返回空结果
     */
    Long lockColor(@Param("id") Long id,
            @Param("scope") ResolvedDataScope scope);

    /**
     * 按品牌自身范围查询授权回显。
     *
     * @param ids 已确定的主键集合
     * @param scope 当前范围主体的记录权限
     * @return 命中记录，未命中时返回空结果
     */
    List<ProductItemBrandVO> queryBrandNames(@Param("ids") Collection<Long> ids,
            @Param("scope") ResolvedDataScope scope);

    /**
     * 已锁定的范围内款号再按规格主键加锁，防止并发切换状态。
     *
     * @param ids 已确定的主键集合
     * @param scope 当前范围主体的记录权限
     * @return 命中记录，未命中时返回空结果
     */
    List<ProductSkuEntity> lockSkus(@Param("ids") Collection<Long> ids,
            @Param("scope") ResolvedDataScope scope);

    /**
     * 全局依赖检查，只返回是否被已启用套装使用，不暴露他人档案。
     *
     * @param id 目标主键
     * @return 命中记录，未命中时返回空结果
     */
    boolean inEnabledSet(@Param("id") Long id);

    /**
     * 版本化删除无下游使用的款号。
     *
     * @param id 目标主键
     * @param version 预期版本
     * @param actor 当前员工
     * @param now 业务操作时间
     * @param scope 当前范围主体的记录权限
     * @return 实际影响行数，不等于一时回滚
     */
    int retireItem(@Param("id") Long id,
            @Param("version") Integer version,
            @Param("actor") Long actor,
            @Param("now") LocalDateTime now,
            @Param("scope") ResolvedDataScope scope);

    /**
     * 按状态读取款号品牌明细，恢复时显式查找历史唯一键。
     *
     * @param owner 款号或规格归属
     * @param deleted 要求的逻辑删除状态
     * @param scope 当前范围主体的记录权限
     * @return 命中记录，未命中时返回空结果
     */
    List<ProductItemBrandEntity> readBrands(@Param("owner") Long owner,
            @Param("deleted") boolean deleted,
            @Param("scope") ResolvedDataScope scope);

    /**
     * 仅允许在原归属内撤销或恢复款号品牌。
     *
     * @param id 目标主键
     * @param owner 款号或规格归属
     * @param deleted 要求的逻辑删除状态
     * @param version 预期版本
     * @param scope 当前范围主体的记录权限
     * @param actor 当前员工
     * @param now 业务操作时间
     * @return 实际影响行数，不等于一时回滚
     */
    int changeBrandsDeleted(@Param("id") Long id,
            @Param("owner") Long owner,
            @Param("deleted") boolean deleted,
            @Param("version") Integer version,
            @Param("scope") ResolvedDataScope scope,
            @Param("actor") Long actor,
            @Param("now") LocalDateTime now);

    /**
     * 按状态读取款色明细，恢复时显式查找历史唯一键。
     *
     * @param owner 款号或规格归属
     * @param deleted 要求的逻辑删除状态
     * @param scope 当前范围主体的记录权限
     * @return 命中记录，未命中时返回空结果
     */
    List<ProductItemColorEntity> readColors(@Param("owner") Long owner,
            @Param("deleted") boolean deleted,
            @Param("scope") ResolvedDataScope scope);

    /**
     * 仅允许在原归属内撤销或恢复款色。
     *
     * @param id 目标主键
     * @param owner 款号或规格归属
     * @param deleted 要求的逻辑删除状态
     * @param version 预期版本
     * @param scope 当前范围主体的记录权限
     * @param actor 当前员工
     * @param now 业务操作时间
     * @return 实际影响行数，不等于一时回滚
     */
    int changeColorsDeleted(@Param("id") Long id,
            @Param("owner") Long owner,
            @Param("deleted") boolean deleted,
            @Param("version") Integer version,
            @Param("scope") ResolvedDataScope scope,
            @Param("actor") Long actor,
            @Param("now") LocalDateTime now);

    /**
     * 按状态读取款码明细，恢复时显式查找历史唯一键。
     *
     * @param owner 款号或规格归属
     * @param deleted 要求的逻辑删除状态
     * @param scope 当前范围主体的记录权限
     * @return 命中记录，未命中时返回空结果
     */
    List<ProductItemSizeEntity> readSizes(@Param("owner") Long owner,
            @Param("deleted") boolean deleted,
            @Param("scope") ResolvedDataScope scope);

    /**
     * 仅允许在原归属内撤销或恢复款码。
     *
     * @param id 目标主键
     * @param owner 款号或规格归属
     * @param deleted 要求的逻辑删除状态
     * @param version 预期版本
     * @param scope 当前范围主体的记录权限
     * @param actor 当前员工
     * @param now 业务操作时间
     * @return 实际影响行数，不等于一时回滚
     */
    int changeSizesDeleted(@Param("id") Long id,
            @Param("owner") Long owner,
            @Param("deleted") boolean deleted,
            @Param("version") Integer version,
            @Param("scope") ResolvedDataScope scope,
            @Param("actor") Long actor,
            @Param("now") LocalDateTime now);

    /**
     * 按状态读取款号图片明细，恢复时显式查找历史唯一键。
     *
     * @param owner 款号或规格归属
     * @param deleted 要求的逻辑删除状态
     * @param scope 当前范围主体的记录权限
     * @return 命中记录，未命中时返回空结果
     */
    List<ProductItemImageEntity> readImages(@Param("owner") Long owner,
            @Param("deleted") boolean deleted,
            @Param("scope") ResolvedDataScope scope);

    /**
     * 仅允许在原归属内撤销或恢复款号图片。
     *
     * @param id 目标主键
     * @param owner 款号或规格归属
     * @param deleted 要求的逻辑删除状态
     * @param version 预期版本
     * @param scope 当前范围主体的记录权限
     * @param actor 当前员工
     * @param now 业务操作时间
     * @return 实际影响行数，不等于一时回滚
     */
    int changeImagesDeleted(@Param("id") Long id,
            @Param("owner") Long owner,
            @Param("deleted") boolean deleted,
            @Param("version") Integer version,
            @Param("scope") ResolvedDataScope scope,
            @Param("actor") Long actor,
            @Param("now") LocalDateTime now);

    /**
     * 按状态读取套装组成明细，恢复时显式查找历史唯一键。
     *
     * @param owner 款号或规格归属
     * @param deleted 要求的逻辑删除状态
     * @param scope 当前范围主体的记录权限
     * @return 命中记录，未命中时返回空结果
     */
    List<ProductSetPartEntity> readParts(@Param("owner") Long owner,
            @Param("deleted") boolean deleted,
            @Param("scope") ResolvedDataScope scope);

    /**
     * 仅允许在原归属内撤销或恢复套装组成。
     *
     * @param id 目标主键
     * @param owner 款号或规格归属
     * @param deleted 要求的逻辑删除状态
     * @param version 预期版本
     * @param scope 当前范围主体的记录权限
     * @param actor 当前员工
     * @param now 业务操作时间
     * @return 实际影响行数，不等于一时回滚
     */
    int changePartsDeleted(@Param("id") Long id,
            @Param("owner") Long owner,
            @Param("deleted") boolean deleted,
            @Param("version") Integer version,
            @Param("scope") ResolvedDataScope scope,
            @Param("actor") Long actor,
            @Param("now") LocalDateTime now);

    /**
     * 按状态读取套装规格对照明细，恢复时显式查找历史唯一键。
     *
     * @param owner 款号或规格归属
     * @param deleted 要求的逻辑删除状态
     * @param scope 当前范围主体的记录权限
     * @return 命中记录，未命中时返回空结果
     */
    List<ProductSetSkuEntity> readMappings(@Param("owner") Long owner,
            @Param("deleted") boolean deleted,
            @Param("scope") ResolvedDataScope scope);

    /**
     * 仅允许在原归属内撤销或恢复套装规格对照。
     *
     * @param id 目标主键
     * @param owner 款号或规格归属
     * @param deleted 要求的逻辑删除状态
     * @param version 预期版本
     * @param scope 当前范围主体的记录权限
     * @param actor 当前员工
     * @param now 业务操作时间
     * @return 实际影响行数，不等于一时回滚
     */
    int changeMappingsDeleted(@Param("id") Long id,
            @Param("owner") Long owner,
            @Param("deleted") boolean deleted,
            @Param("version") Integer version,
            @Param("scope") ResolvedDataScope scope,
            @Param("actor") Long actor,
            @Param("now") LocalDateTime now);

    /**
     * 批量读取同款全部规格对照。
     *
     * @param id 目标主键
     * @param scope 当前范围主体的记录权限
     * @return 命中记录，未命中时返回空结果
     */
    List<ProductSetSkuEntity> listMappings(@Param("id") Long id,
            @Param("scope") ResolvedDataScope scope);
}
