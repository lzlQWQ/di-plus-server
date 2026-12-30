package com.diluxue.diplus.boot.module.business.material.item.domain.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 面辅料按规格和色号指定的库位。仓库由库位实时确定。
 * @author lzl
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("material_item_location")
public class MaterialItemLocationEntity extends BaseEntity {
    /** 同一组合改选时保留行主键。 */
    @TableId
    @SerializeAsString
    private Long id;

    /** 所属面料或辅料。 */
    @SerializeAsString
    private Long itemId;

    /** 当前物料规格名称，无此维度时为空串。 */
    private String specName;

    /** 当前物料唯一对应的色号，无此维度时为空串。 */
    private String colorCode;

    /** 已指定的实际库位。 */
    @SerializeAsString
    private Long locationId;

    /** 查询时关联的库位名称。 */
    @TableField(exist = false)
    private String locationName;

    /** 查询时所属仓库。 */
    @TableField(exist = false)
    @SerializeAsString
    private Long warehouseId;

    /** 查询时关联的仓库名称。 */
    @TableField(exist = false)
    private String warehouseName;

    /** 仓库和库位同时启用才可新选。 */
    @TableField(exist = false)
    private Boolean enabled;

    /** 与主档版本一起防止覆盖并发改动。 */
    @Version
    private Integer version;

    /** 解除关联后保留审计来源。 */
    @TableLogic
    private Boolean deleted;
}
