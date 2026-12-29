package com.diluxue.diplus.boot.module.business.srm.directory.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 一行只维护物料节点、工艺或别名之一，随规范分类聚合保存。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("partner_srm_category_node")
public class SrmDirectoryNodeEntity extends BaseEntity {
    /** 独立映射键。 */
    @TableId
    private Long id;
    /** 规范分类键。 */
    private Long categoryId;
    /** 现有多层树中的物料分类键。 */
    private Long materialCategoryId;
    /** 加工工艺说明键。 */
    private Long craftId;
    /** 人工核实过的旧分类别名。 */
    private String aliasName;
}
