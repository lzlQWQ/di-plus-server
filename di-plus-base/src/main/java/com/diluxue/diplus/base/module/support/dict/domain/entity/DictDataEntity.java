package com.diluxue.diplus.base.module.support.dict.domain.entity;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;

import com.diluxue.diplus.base.common.domain.BaseEntity;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 字典数据表 实体类
 *
 * @author lzl
 * @date 2026-08-19
 */

@Data
@NoArgsConstructor
@SuperBuilder
@TableName("dict_data")
public class DictDataEntity extends BaseEntity {

    /**
     * 字典数据id
     */
    @TableId
    @SerializeAsString
    private Long id;

    /**
     * 字典id
     */
    @SerializeAsString
    private Long dictId;

    /**
     * 字典项值
     */
    private String dataValue;

    /**
     * 字典项显示名称
     */
    private String dataLabel;

    /**
     * 字典项样式
     */
    private String dataStyle;

    /**
     * 备注
     */
    private String remark;

    /**
     * 排序（越大越靠前）
     */
    private Integer sortOrder;

    /**
     * 禁用状态
     */
    private Boolean disabledFlag;

    /**
     * 逻辑删除标记，0 表示有效，1 表示已删除。
     */
    private Integer deleted;

    /**
     * 创建时间
     */

    /**
     * 更新时间
     */

}
