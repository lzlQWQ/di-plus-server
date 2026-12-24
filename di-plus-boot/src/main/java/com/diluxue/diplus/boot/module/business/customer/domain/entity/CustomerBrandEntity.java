package com.diluxue.diplus.boot.module.business.customer.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.enumeration.DeletedEnum;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 客户档案与品牌有序多选关联持久化实体，映射 {@code customer_brand} 表。
 *
 * <p>同一客户与同一品牌由唯一索引 {@code uk_customer_brand (customer_id, brand_id)} 唯一约束；
 * 按前端或导入选择顺序从 1 起写入 {@code sort_order}，重新勾选历史软删品牌时恢复原记录。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("customer_brand")
public class CustomerBrandEntity extends BaseEntity {

    /** 主键 ID，由全局雪花算法策略生成。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 客户档案主键 ID，逻辑关联 {@code customer_archive.id}。 */
    @SerializeAsString
    private Long customerId;

    /** 品牌档案主键 ID，逻辑关联 {@code product_brand.id}。 */
    @SerializeAsString
    private Long brandId;

    /** 品牌选择顺序号（从 1 起连续递增）。 */
    private Integer sortOrder;

    /** 乐观锁版本号。 */
    @Version
    private Integer version;

    /**
     * 逻辑删除状态（0 有效，1 已删除）。
     *
     * @see DeletedEnum
     */
    @TableLogic
    private Integer deleted;
}
