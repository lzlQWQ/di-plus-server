package com.diluxue.diplus.boot.module.business.partner.archive.domain.entity;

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
 * 往来单位档案与分类多选关系持久化实体，映射 {@code partner_archive_category} 表。
 *
 * <p>同一档案与同一分类通过唯一键 {@code uk_archive_category (archive_id, category_id)} 唯一约束；
 * 选中项按首次选择顺序从 1 连续写入 {@code sort_order}，重新关联已逻辑删除分类时恢复原行。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("partner_archive_category")
public class PartnerArchiveCategoryEntity extends BaseEntity {

    /** 主键 ID，由全局雪花算法策略生成。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 所属档案 ID，逻辑关联 {@code partner_archive.id}。 */
    @SerializeAsString
    private Long archiveId;

    /** 关联分类 ID，逻辑关联同身份的 {@code partner_category.id}。 */
    @SerializeAsString
    private Long categoryId;

    /** 档案选择分类的顺序号，从 1 起连续递增。 */
    private Integer sortOrder;

    /** 乐观锁版本号。 */
    @Version
    private Integer version;

    /**
     * 逻辑删除状态，0 表示有效，1 表示已删除。
     *
     * @see DeletedEnum
     */
    @TableLogic
    private Integer deleted;
}
