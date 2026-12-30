package com.diluxue.diplus.boot.module.business.material.item.dao;

import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.business.material.item.domain.vo.MaterialItemVO;
import com.diluxue.diplus.boot.module.business.material.item.domain.dto.query.MaterialItemQueryDTO;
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
     * 按原节点批量读取对应的规范路径及不合格原因，空集合不匹配。
     * @param ids 授权物料对应的原节点
     * @param accessory 当前是否辅料入口
     * @param lock 正式提交前锁定并重验映射
     * @return 每个原节点最多一条规范映射，原节点缺失时不返回
     */
    List<MaterialItemVO> directoryRows(@Param("ids") Collection<Long> ids,
            @Param("accessory") boolean accessory, @Param("lock") boolean lock);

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

    /**
     * 按来源物料授权范围核对可复用文件。
     * @param ids 文件管理主键，非空
     * @param image 图片或附件组
     * @param accessory 当前档案类别
     * @param scope 来源物料的可操作范围
     * @return 可复用的不同文件数量，无权时为零
     */
    int visibleFileCount(@Param("ids") List<Long> ids, @Param("image") boolean image,
                         @Param("accessory") boolean accessory, @Param("scope") ResolvedDataScope scope);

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
     * 只读开发单中已正式建档的面料标识。办理时在原档范围内按主键有序锁定。
     * @param ids 已授权开发单的非空来源集合
     * @param scope 面料档案范围
     * @param lock 办理时为真，详情只读为假
     * @return 可见面料的编码、名称及启停状态，未命中的来源由调用方拒绝
     */
    List<MaterialItemEntity> developmentSources(@Param("ids") Collection<Long> ids,
            @Param("scope") ResolvedDataScope scope, @Param("lock") boolean lock);
    /**
     * 按可见货位、当前或历史供方、规范分类和动态字段联查，保留主档范围。
     * @param query 已核对来源字段权限的业务筛选
     * @param resource 当前面辅料档案入口
     * @param customerId 适用客户
     * @param filters 已授权的动态筛选
     * @param page 分页参数，导出传空
     * @param wrapper 受控主档条件
     * @param locationName 库位名称片段
     * @param warehouseScope 仓库查询范围，未授权不返回记录
     * @return 满足条件的物料，每个主档一行
     */
    List<MaterialItemEntity> selectExtended(Page<?> page, @Param("ew") Wrapper<MaterialItemEntity> wrapper,
            @Param("locationName") String locationName, @Param("warehouseScope") ResolvedDataScope warehouseScope,
            @Param("resource") String resource, @Param("filters") List<PageDesignService.Filter> filters,
            @Param("customerId") Long customerId, @Param("query") MaterialItemQueryDTO query);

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

    /** 在档案行锁内核对未删除单据引用，含草稿和已结束单据。 */
    boolean usedByOrder(@Param("id") Long id);
}
