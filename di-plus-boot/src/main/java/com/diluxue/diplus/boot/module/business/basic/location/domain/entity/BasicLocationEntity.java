package com.diluxue.diplus.boot.module.business.basic.location.domain.entity;

import com.baomidou.mybatisplus.annotation.TableField;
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
 * 库位持久化记录。
 *
 * @author lzl
 * @since 2026/12/24
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("basic_location")
public class BasicLocationEntity extends BaseEntity {

    /** 导入预检时的仓库版本，锁后防止将已更名或改码的仓库当作原目标。 */
    @TableField(exist = false)
    private Integer expectedWarehouseVersion;

    /** 库位主键。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 所属仓库。 */
    @DataChangeLogFieldLabel("所属仓库")
    @SerializeAsString
    private Long warehouseId;

    /** 库位编码。 */
    @DataChangeLogFieldLabel("库位编码")
    private String code;

    /** 系统生成编码。 */
    private Boolean autoCode;

    /** 库位名称。 */
    @DataChangeLogFieldLabel("库位名称")
    private String name;

    /** 内部自然排序键。 */
    private String naturalCodeKey;

    /** 状态。 */
    @DataChangeLogFieldLabel("状态")
    private Boolean enabled;

    /** 是否空箱。 */
    @DataChangeLogFieldLabel("是否空箱")
    private Boolean isEmptyBox;

    /** 是否补空箱。 */
    @DataChangeLogFieldLabel("是否补空箱")
    private Boolean replenishEmptyBox;

    /** 料箱回库。 */
    @DataChangeLogFieldLabel("料箱回库")
    private Boolean boxBackToWarehouse;

    /** 容量。 */
    @DataChangeLogFieldLabel("容量")
    private Integer capacityQty;

    /** 货架号。 */
    @DataChangeLogFieldLabel("货架号")
    private Integer shelfNo;

    /** 层号。 */
    @DataChangeLogFieldLabel("层号")
    private Integer layerNo;

    /** 层高。 */
    @DataChangeLogFieldLabel("层高")
    private Integer layerHeight;

    /** 并发修改校验版本。 */
    @Version
    private Integer version;

    /** 逻辑删除后不再参与唯一性校验。 */
    @TableLogic
    private Boolean deleted;
}
