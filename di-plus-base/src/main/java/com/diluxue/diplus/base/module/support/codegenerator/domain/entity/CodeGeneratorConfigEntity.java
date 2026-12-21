package com.diluxue.diplus.base.module.support.codegenerator.domain.entity;

import lombok.experimental.Accessors;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 代码生成-配置
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
@NoArgsConstructor
@SuperBuilder
@TableName("code_generator_config")
public class CodeGeneratorConfigEntity extends BaseEntity {

    /**
     * 表名
     */
    @TableId(type = IdType.INPUT)
    private String tableName;

    /**
     * 基础命名信息
     */
    private String basic;

    /**
     * 字段列表
     */
    private String fields;

    /**
     * 增加、修改 信息
     */
    private String insertAndUpdate;

    /**
     * 删除 信息
     */
    private String deleteInfo;

    /**
     * 查询字段
     */
    private String queryFields;

    /**
     * 列表字段
     */
    private String tableFields;

    /**
     * 详情
     */
    private String detail;

    /**
     * 逻辑删除标记，0 表示有效，1 表示已删除。
     */
    private Integer deleted;

}
