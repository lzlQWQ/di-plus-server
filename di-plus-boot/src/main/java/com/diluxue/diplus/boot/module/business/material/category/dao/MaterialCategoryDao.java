package com.diluxue.diplus.boot.module.business.material.category.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.diluxue.diplus.boot.module.business.material.category.domain.entity.MaterialCategoryEntity;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 物料分类锁定与引用检查。
 * @author Codex
 * @since 2026/12/23
 */
@Mapper
public interface MaterialCategoryDao extends BaseMapper<MaterialCategoryEntity> {

    /** 锁定当前可访问行并读取其版本。
     * @param id 当前记录主键
     * @return 命中值，未命中时为空
     */
    Integer lockVersion(@Param("id") Long id);

    /** 判断下级分类及物料是否仍在使用分类。
     * @param id 当前记录主键
     * @return 是否命中
     */
    boolean referenced(@Param("id") Long id);

    /** 查询字典选项的当前引用，未被使用时返回 false。
     * @param id 原字典项主键
     * @return 是否被引用
     */
    boolean usesOption(@Param("id") Long id);
}
