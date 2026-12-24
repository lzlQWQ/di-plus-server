package com.diluxue.diplus.boot.module.business.material.item.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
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

    /** 锁定当前可访问行并读取其版本。
     * @param id 当前记录主键
     * @param scope 授权范围
     * @return 命中值，未命中时为空
     */
    /** 只供内部授权分流与分类校验使用。 */
    Boolean accessory(@Param("id") Long id);
    Boolean categoryAccessory(@Param("id") Long id);

    Integer lockVersion(@Param("id") Long id, @Param("scope") ResolvedDataScope scope);
    /** 同一事务内锁定启用的字典色号。 */
    java.util.List<String> lockColors(@Param("codes") java.util.List<String> codes);

    /** 在档案行锁内核对未删除单据引用，含草稿和已结束单据。 */
    boolean usedByOrder(@Param("id") Long id);
}
