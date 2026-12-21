package com.diluxue.diplus.boot.module.system.usergroup.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

/**
 * 系统管理用户分组成员关系持久化实体。
 *
 * <p>对应数据库表 {@code user_group_member}，保存用户分组与 {@code USER} 域顾客账号的多对多归属关系，
 * 由联合唯一索引保证同一用户在同一分组内不重复，移出成员时采用物理删除。</p>
 *
 * @author lzl
 * @since 2026/12/09
 */
@Data
@NoArgsConstructor
@SuperBuilder
@EqualsAndHashCode(callSuper = true)
@TableName("user_group_member")
public class UserGroupMemberEntity extends BaseEntity {

    /**
     * 分组成员关系主键，由框架雪花算法生成。
     */
    @TableId
    @SerializeAsString
    private Long id;

    /**
     * 所属用户分组主键，引用 {@code user_group.id}。
     */
    @SerializeAsString
    private Long userGroupId;

    /**
     * 顾客账号主键，引用 {@code USER} 域 {@code user.id}。
     */
    @SerializeAsString
    private Long userId;
}
