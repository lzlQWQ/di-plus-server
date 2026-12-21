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
 * 数据字典 实体类
 *
 * @author lzl
 * @date 2026-08-19
 */

@Data
@NoArgsConstructor
@SuperBuilder
@TableName("dict")
public class DictEntity extends BaseEntity {

    /**
     * 字典id
     */
    @TableId
    @SerializeAsString
    private Long id;

    /**
     * 字典名字
     */
    private String dictName;

    /**
     * 字典编码
     */
    private String dictCode;

    /**
     * 字典备注
     */
    private String remark;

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
