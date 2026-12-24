package com.diluxue.diplus.boot.module.business.basic.location.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Data;

/**
 * 库位可见信息与字段目录。
 * @author lzl
 */
@Data
@FieldResource(value = "basicLocation", purpose = FieldResource.Purpose.OUTPUT, name = "库位档案")
public class BasicLocationVO implements UserService.AuditRow {

    /** 主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long id;

    /** 并发校验版本。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Integer version;

    /** 所属仓库。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "所属仓库", editable = true, order = 1)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long warehouseId;

    /** 库位编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "库位编码", editable = true, order = 2)
    private String code;

    /** 库位名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "库位名称", editable = true, order = 3)
    private String name;

    /** 状态。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = true, order = 4)
    private Boolean enabled;

    /** 是否空箱。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "是否空箱", editable = true, order = 5)
    private Boolean isEmptyBox;

    /** 是否补空箱。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "是否补空箱", editable = true, order = 6)
    private Boolean replenishEmptyBox;

    /** 料箱回库。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "料箱回库", editable = true, order = 7)
    private Boolean boxBackToWarehouse;

    /** 容量。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "容量", editable = true, order = 8)
    private Integer capacityQty;

    /** 货架号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "货架号", editable = true, order = 9)
    private Integer shelfNo;

    /** 层号。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "层号", editable = true, order = 10)
    private Integer layerNo;

    /** 层高。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "层高", editable = true, order = 11)
    private Integer layerHeight;

    /** 客户。 */
    @SerializeElementsAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "客户", editable = true, order = 12)
    private List<Long> customerIds;

    /** 物料。 */
    @SerializeElementsAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "物料", editable = true, order = 13)
    private List<Long> accessoryIds;

    /** 创建人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 14)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long createBy;

    /** 创建时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 15)
    private LocalDateTime createTime;

    /** 修改人。 */
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "修改人", editable = false, order = 16)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long updateBy;

    /** 修改时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "修改时间", editable = false, order = 17)
    private LocalDateTime updateTime;

    /** 创建人姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "createBy")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String createByName;

    /** 修改人姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "updateBy")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String updateByName;

    /** 系统生成编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "code")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Boolean autoCode;

    /** 所属仓库名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "warehouseId")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String warehouseName;

    /** 所属仓库编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "warehouseId")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String warehouseCode;

    /** 客户标签。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "customerIds")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<Reference> customers;

    /** 辅料标签。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(value = "accessoryIds")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<Reference> accessories;

    /** 已按来源范围和字段权限裁剪的单个关联标签。 */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Reference(@SerializeAsString Long id, String code, String name) {
    }
}
