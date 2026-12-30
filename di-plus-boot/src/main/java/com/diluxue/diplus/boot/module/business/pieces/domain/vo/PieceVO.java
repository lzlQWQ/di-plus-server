package com.diluxue.diplus.boot.module.business.pieces.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * 裁片与半成品专账，单张工票为收发与追溯的最小单位。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "pieceStock", name = "裁片与半成品专账", purpose = FieldResource.Purpose.OUTPUT)
public class PieceVO implements UserService.AuditRow, PageDesignService.Row {
    /** 内部主键。 */
    @SerializeAsString
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Long id;
    /** 乐观锁。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;
    /** 公司级自定义列。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String, List<String>> extensions;
    /** 专账单号。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "专账单号", editable = false, order = 1)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String number;
    /** 管理端流水对应的专账原单，汇总行没有原单，流水本身仍以事件主键定位。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "number")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @Schema(hidden = true)
    private Long documentId;
    /** 业务类型。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务类型", editable = false, order = 2)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String kind;
    /** 状态。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 3)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String status;
    /** 工票。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工票", editable = false, order = 4)
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long ticketId;
    /** 收货时绑定的箱码，保存后只读。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "收货箱码", editable = false, order = 25)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String boxCode;
    /** 工票显示名称。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "ticketId")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String ticketNo;
    /** 管理端专账列表和详情中工票所属的可见裁剪计划。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "ticketId")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @Schema(hidden = true)
    private Long planId;
    /** 管理端专账列表和详情中由入账时绑定的配码行追溯的可见制单。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "ticketId")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @Schema(hidden = true)
    private Long mpsId;
    /** 仓库。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "仓库", editable = false, order = 5)
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long warehouseId;
    /** 仓库显示名称。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "warehouseId")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String warehouseName;
    /** 调入仓。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "调入仓", editable = false, order = 6)
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long targetWarehouseId;
    /** 调入仓显示名称。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "targetWarehouseId")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String targetWarehouseName;
    /** 原入库单。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原入库单", editable = false, order = 7)
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long sourceId;
    /** 原入库单显示名称。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "sourceId")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String sourceNo;
    /** 委外加工厂。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "委外加工厂", editable = false, order = 8)
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long factoryId;
    /** 委外加工厂显示名称。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "factoryId")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String factoryName;
    /** 业务件数。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务件数", editable = true, order = 9)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer quantity;
    /** 账面件数。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "账面件数", editable = false, order = 10)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer bookQty;
    /** 收发变动。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "收发变动", editable = false, order = 11)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer deltaQty;
    /** 备注。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 12)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String remark;
    /** 实存。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实存", editable = false, order = 13)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer balance;
    /** 出库预占。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "出库预占", editable = false, order = 14)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer reserved;
    /** 可用。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "可用", editable = false, order = 15)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer available;
    /** 款号。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款号", editable = false, order = 16)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String itemCode;
    /** 管理端齐套明细中当前子件对应的款号档案。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "itemCode")
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @Schema(hidden = true)
    private Long itemId;
    /** 颜色。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色", editable = false, order = 17)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String color;
    /** 尺码。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺码", editable = false, order = 18)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String sizeName;
    /** 每套用量。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "每套用量", editable = false, order = 19)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer perSet;
    /** 可齐套数。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "可齐套数", editable = false, order = 20)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Integer kitQty;
    /** 创建人。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 21)
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long createBy;
    /** 创建人显示名称。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String createByName;
    /** 创建时间。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 22)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDateTime createTime;
    /** 更新人。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 23)
    @SerializeAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Long updateBy;
    /** 更新人显示名称。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String updateByName;
    /** 更新时间。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 24)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private LocalDateTime updateTime;

    /** 新增填写权与后续改量、备注分开。 */
    @FieldResource(value = "pieceStockCreate", name = "裁片与半成品专账·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Create {
        /** 工票。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工票", editable = true, order = 1)
        private Boolean ticketId;
        /** 仅收货时填写实箱标签。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "收货箱码", editable = true, order = 8)
        private Boolean boxCode;
        /** 仓库。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "仓库", editable = true, order = 2)
        private Boolean warehouseId;
        /** 调入仓。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "调入仓", editable = true, order = 3)
        private Boolean targetWarehouseId;
        /** 原入库单。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "原入库单", editable = true, order = 4)
        private Boolean sourceId;
        /** 委外加工厂。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "委外加工厂", editable = true, order = 5)
        private Boolean factoryId;
        /** 业务件数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务件数", editable = true, order = 6)
        private Boolean quantity;
        /** 备注。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 7)
        private Boolean remark;
    }
}
