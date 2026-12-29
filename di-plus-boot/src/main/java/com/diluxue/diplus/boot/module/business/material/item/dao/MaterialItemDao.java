package com.diluxue.diplus.boot.module.business.material.item.dao;

import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemLocationEntity;
import java.util.List;
import java.util.Collection;
import com.diluxue.diplus.boot.module.business.material.item.domain.bo.MaterialLinkSource;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 面辅料档案锁定与引用检查。
 * @author Codex
 * @since 2026/12/23
 */
@Mapper
public interface MaterialItemDao extends BaseMapper<MaterialItemEntity> {

    /**
     * 仅按服务端登记的四个字段批量取数，写入时同时锁定来源。
     * @param field 固定字段键
     * @param ids 显式选择、回显或反查的来源主键
     * @param codes Excel 业务编码，与主键条件二选一
     * @param scope 款号及分类的独立范围
     * @param lock 是否在保存事务内复核并锁定
     * @return 来源最小投影
     */
    List<MaterialLinkSource> linkSources(@Param("field") String field, @Param("ids") Collection<Long> ids,
            @Param("codes") Collection<String> codes, @Param("scope") ResolvedDataScope scope, @Param("lock") boolean lock);

    /** 锁定当前可访问行并读取其版本。
     * @param id 当前记录主键
     * @param scope 授权范围
     * @return 命中值，未命中时为空
     */
    /** 只供内部授权分流与分类校验使用。 */
    Boolean accessory(@Param("id") Long id);
    Boolean categoryAccessory(@Param("id") Long id);

    Integer lockVersion(@Param("id") Long id, @Param("scope") ResolvedDataScope scope);
    /**
     * 按可见货位名称筛选。主档条件含当前档案类别、数据权限和固定排序。
     * @param page 分页参数，导出传空
     * @param wrapper 受控主档条件
     * @param locationName 库位名称片段
     * @param warehouseScope 仓库查询范围，未授权不返回记录
     * @return 满足条件的物料，每个主档一行
     */
    List<MaterialItemEntity> selectExtended(Page<?> page, @Param("ew") Wrapper<MaterialItemEntity> wrapper,
            @Param("locationName") String locationName, @Param("warehouseScope") ResolvedDataScope warehouseScope,
            @Param("resource") String resource, @Param("filters") List<PageDesignService.Filter> filters,
            @Param("customerId") Long customerId);

    List<MaterialItemEntity> selectWithLocation(Page<?> page, @Param("ew") Wrapper<MaterialItemEntity> wrapper,
            @Param("locationName") String locationName, @Param("warehouseScope") ResolvedDataScope warehouseScope);

    /**
     * 按已授权的物料批量读取当前仓库、库位及组合。
     * @param ids 物料主键
     * @param warehouseScope 仓库查询范围，无权时没有可见行
     * @return 按关联主键稳定排列的可见货位
     */
    List<MaterialItemLocationEntity> selectLocations(@Param("ids") List<Long> ids,
            @Param("warehouseScope") ResolvedDataScope warehouseScope);

    /**
     * 先锁定货位涉及的仓库，再由业务层重读相应库位。仅供持有根锁的物料写事务调用。
     * @param ids 新旧库位主键
     * @return 按主键升序锁定的启用仓库
     */
    List<Long> lockEnabledWarehouses(@Param("ids") List<Long> ids);

    /**
     * 物料删除前检查所有库位，不按当前登录人可见范围裁剪。
     * @param itemId 待删除的物料
     * @return 是否仍被库位指定为辅料
     */
    boolean referencedByLocation(@Param("itemId") Long itemId);

    /** 仅用于物料合并反查，不披露其他仓库的库位信息。 */
    boolean hasLocationBinding(@Param("itemId") Long itemId);

    /** 仅用于恢复本次事务已按版本释放的组合，保留原行主键。 */
    int restoreCombination(@Param("row") MaterialItemLocationEntity row);

    /** 同一事务内锁定启用的字典色号。 */
    java.util.List<String> lockColors(@Param("codes") java.util.List<String> codes);

    /** 在档案行锁内核对未删除单据引用，含草稿和已结束单据。 */
    boolean usedByOrder(@Param("id") Long id);
}
