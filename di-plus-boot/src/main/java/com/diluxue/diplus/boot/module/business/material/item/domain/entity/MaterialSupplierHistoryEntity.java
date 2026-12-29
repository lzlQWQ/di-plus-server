package com.diluxue.diplus.boot.module.business.material.item.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 仅保存已落档的供应商切换或解除事实，供原供应商反查。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("material_item_supplier_history")
public class MaterialSupplierHistoryEntity extends BaseEntity {
    /** 全局流水主键。 */
    @TableId
    private Long id;
    /** 继承该物料所属入口及记录范围。 */
    private Long materialId;
    /** 实际转出方。 */
    private Long previousSupplierId;
    /** 新主供方，解除时为空。 */
    private Long nextSupplierId;
    /** 转供落档后的物料版本，防止同一变更重复计入历史。 */
    private Integer materialVersion;
}
