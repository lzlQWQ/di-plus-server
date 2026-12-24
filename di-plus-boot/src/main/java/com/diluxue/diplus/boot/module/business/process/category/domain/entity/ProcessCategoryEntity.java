package com.diluxue.diplus.boot.module.business.process.category.domain.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.typehandler.LongJsonListTypeHandler;
import com.diluxue.diplus.boot.module.business.process.constant.ProcessEnums;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * 工序分类持久化实体，映射表 {@code process_category}。
 *
 * <p>无虚拟根多级树（{@code parentId = 0} 为顶级），通过 JSON 数组列关联部门、款号（全局独占）与款号分类，
 * 并通过 {@link LongJsonListTypeHandler} 承接有序长整型集合持久化。</p>
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName(value = "process_category", autoResultMap = true)
public class ProcessCategoryEntity extends BaseEntity {

    /** 工序分类主键 ID（雪花算法生成）。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 上级分类主键 ID（0 表示顶级分类）。 */
    @SerializeAsString
    private Long parentId;

    /** 分类编码（留空自动生成 PC 编号，未删除记录全局唯一）。 */
    private String code;

    /**
     * 是否系统自动编号（0 手工或导入填写，1 系统自动生成）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    private Integer autoCode;

    /** 分类名称（同上级未删除记录唯一）。 */
    private String name;

    /** 同级排序号（升序排列，非负整数）。 */
    private Integer sortOrder;

    /**
     * 是否样衣工序（0 否、1 是）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    private Integer isSampleIe;

    /**
     * 是否样衣额外工序（0 否、1 是）。
     *
     * @see ProcessEnums#FLAG_NO
     * @see ProcessEnums#FLAG_YES
     */
    private Integer isSampleAddIe;

    /** 关联部门 ID 有序数组。 */
    @TableField(value = "department_ids", typeHandler = LongJsonListTypeHandler.class)
    private List<Long> departmentIds;

    /** 关联款号 ID 有序数组（同一有效款号全局独占归属至多一个未删除工序分类）。 */
    @TableField(value = "item_ids", typeHandler = LongJsonListTypeHandler.class)
    private List<Long> itemIds;

    /** 关联款号分类 ID 有序数组。 */
    @TableField(value = "item_category_ids", typeHandler = LongJsonListTypeHandler.class)
    private List<Long> itemCategoryIds;

    /** 备注。 */
    private String remark;

    /** 乐观锁版本号。 */
    @Version
    private Integer version;

    /** 逻辑删除标志（0 有效、1 已删除）。 */
    @TableLogic
    private Integer deleted;
}
