package com.diluxue.diplus.boot.module.system.usergroup.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.enumeration.EnableStatusEnum;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

/**
 * 系统管理用户分组持久化实体。
 *
 * <p>对应数据库表 {@code user_group}，用于平台运营对 {@code USER} 域顾客账号维护静态分组，
 * 支撑卡券按分组批量发放；组内存在成员时禁止物理删除。</p>
 *
 * @author lzl
 * @since 2026/12/09
 */
@Data
@NoArgsConstructor
@SuperBuilder
@EqualsAndHashCode(callSuper = true)
@TableName("user_group")
public class UserGroupEntity extends BaseEntity {

    /**
     * 用户分组主键，由框架雪花算法生成。
     */
    @TableId
    @SerializeAsString
    @DataChangeLogFieldLabel("分组主键")
    private Long id;

    /**
     * 分组名称，去除首尾空白后必填且全局唯一，最大长度 50 字符。
     */
    @DataChangeLogFieldLabel("分组名称")
    private String groupName;

    /**
     * 分组备注说明，空值落库为默认空字符串，最大长度 200 字符。
     */
    @DataChangeLogFieldLabel("备注说明")
    private String remark;

    /**
     * 展示顺序，非负整数，数值越小排序越靠前。
     */
    @DataChangeLogFieldLabel("展示顺序")
    private Integer sortOrder;

    /**
     * 分组启用状态：0 停用，1 启用。
     *
     * @see EnableStatusEnum
     */
    @DataChangeLogFieldLabel("启用状态")
    private Integer status;
}
