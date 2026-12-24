package com.diluxue.diplus.boot.module.business.basic.location.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 库位与辅料关系持久化记录。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("basic_location_accessory")
public class BasicLocationAccessoryEntity extends BaseEntity {

    /** 库位与辅料关系主键。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 库位。 */
    @DataChangeLogFieldLabel("库位")
    @SerializeAsString
    private Long locationId;

    /** 辅料。 */
    @DataChangeLogFieldLabel("辅料")
    @SerializeAsString
    private Long itemId;

    /** 并发修改校验版本。 */
    @Version
    private Integer version;

    /** 逻辑删除后不再参与唯一性校验。 */
    @TableLogic
    private Boolean deleted;
}
