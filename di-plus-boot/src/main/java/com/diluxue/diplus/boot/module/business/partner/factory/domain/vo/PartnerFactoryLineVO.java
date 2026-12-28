package com.diluxue.diplus.boot.module.business.partner.factory.domain.vo;

import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.partner.factory.constant.PartnerFactoryEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 加工厂生产线展示视图对象，统一定义 {@code partnerFactoryLine} 字段权限目录。
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
@FieldResource(value = PartnerFactoryEnum.RESOURCE_FACTORY_LINE, name = "加工厂生产线", purpose = FieldResource.Purpose.OUTPUT)
public class PartnerFactoryLineVO implements UserService.AuditRow, com.diluxue.diplus.boot.module.system.design.PartnerRows.Item {

    /** 已按所属档案和明细列权限裁剪。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private java.util.Map<String, java.util.List<String>> rowExtensions;

    /** 生产线主键 ID。 */
    @Schema(description = "主键 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;

    /** 所属加工厂档案 ID。 */
    @Schema(description = "所属加工厂 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long factoryId;

    /** 乐观锁版本号。 */
    @Schema(description = "乐观锁版本号")
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 生产线序号。 */
    @Schema(description = "序号")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "序号", editable = true, order = 1)
    private Integer sortOrder;

    /** 厂区名称。 */
    @Schema(description = "厂区")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "厂区", editable = true, order = 2)
    private String factoryPremises;

    /** 组别名称。 */
    @Schema(description = "组别")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "组别", editable = true, order = 3)
    private String groupName;

    /** 生产线人数。 */
    @Schema(description = "人数")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "人数", editable = true, order = 4)
    private Integer peopleQty;

    /** 默认工时（保留 2 位小数）。 */
    @Schema(description = "默认工时")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "默认工时", editable = true, order = 5)
    private BigDecimal defaultWorkingHours;

    /** 默认天数（保留 2 位小数）。 */
    @Schema(description = "默认天数")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "默认天数", editable = true, order = 6)
    private BigDecimal defaultDays;

    /** 默认出勤率（保留 2 位小数）。 */
    @Schema(description = "默认出勤率")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "默认出勤率", editable = true, order = 7)
    private BigDecimal defaultAttendanceRate;

    /** 平均效率（保留 2 位小数）。 */
    @Schema(description = "平均效率")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "平均效率", editable = true, order = 8)
    private BigDecimal averageEfficiency;

    /** 备注。 */
    @Schema(description = "备注")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 9)
    private String remark;

    /** 创建人用户 ID（系统只读）。 */
    @Schema(description = "创建人 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 10)
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private Long createBy;

    /** 创建人姓名（按所属业务审计字段授权）。 */
    @Schema(description = "创建人姓名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    /** 创建时间（系统只读）。 */
    @Schema(description = "创建时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 11)
    private LocalDateTime createTime;

    /** 更新人用户 ID（系统只读）。 */
    @Schema(description = "更新人 ID")
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 12)
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private Long updateBy;

    /** 更新人姓名（按所属业务审计字段授权）。 */
    @Schema(description = "更新人姓名")
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 更新时间（系统只读）。 */
    @Schema(description = "更新时间")
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 13)
    private LocalDateTime updateTime;
}
