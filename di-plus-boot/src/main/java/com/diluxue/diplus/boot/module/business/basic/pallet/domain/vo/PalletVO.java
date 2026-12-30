package com.diluxue.diplus.boot.module.business.basic.pallet.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.Map;
import lombok.Data;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import java.time.LocalDateTime;

/**
 * 托盘档案及授权明细。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "basicPallet", name = "托盘档案", purpose = FieldResource.Purpose.OUTPUT)
public class PalletVO implements UserService.AuditRow, com.diluxue.diplus.boot.module.system.design.PageDesignService.Row {

    /** 仅含当前用户可见的动态字段。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String, List<String>> extensions;

    /** 托盘主键。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    private Long id;

    /** 锁定版本。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Integer version;

    /** 托盘编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "托盘编码", editable = true, order = 1)
    private String code;

    /** 托盘名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "托盘名称", editable = true, order = 2)
    private String name;

    /** 仓库。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "仓库", editable = true, order = 3)
    @SerializeAsString
    private Long warehouseId;

    /** 库位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "库位", editable = true, order = 4)
    @SerializeAsString
    private Long locationId;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 5)
    private String remark;

    /** 在盘箱数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "在盘箱数", editable = false, order = 10)
    private Integer boxCount;

    /** 在盘件数。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "在盘件数", editable = false, order = 11)
    private Integer quantity;

    /** 装载状态。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "装载状态", editable = false, order = 12)
    private Boolean loaded;

    /** 创建人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建人", editable = false, order = 13)
    @SerializeAsString
    private Long createBy;

    /** 更新人。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新人", editable = false, order = 14)
    @SerializeAsString
    private Long updateBy;

    /** 创建时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 15)
    private LocalDateTime createTime;

    /** 更新时间。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 16)
    private LocalDateTime updateTime;

    /** 托盘明细。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "托盘明细", editable = true, order = 20)
    private List<Line> lines;

    /** 自动编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "code")
    private Boolean autoCode;

    /** 仓库名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "warehouseId")
    private String warehouseName;

    /** 库位名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "locationId")
    private String locationName;

    /** 创建人姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "createBy")
    private String createByName;

    /** 更新人姓名。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "updateBy")
    private String updateByName;

    /** 新增权与修改权分别登记。 */
    @Data
    @FieldResource(value = "basicPalletCreate", name = "托盘档案·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Create {

        /** 托盘编码。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "托盘编码", editable = true, order = 101)
        private Boolean code;

        /** 托盘名称。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "托盘名称", editable = true, order = 102)
        private Boolean name;

        /** 仓库。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "仓库", editable = true, order = 103)
        private Boolean warehouseId;

        /** 库位。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "库位", editable = true, order = 104)
        private Boolean locationId;

        /** 备注。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 105)
        private Boolean remark;
    }

    /** 当前在盘箱，件数取自封箱记录。 */
    @Data
    @FieldResource(value = "basicPalletLine", name = "托盘明细", purpose = FieldResource.Purpose.OUTPUT)
    public static class Line implements DetailColumn {

        /** 明细主键。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        @SerializeAsString
        private Long id;

        /** 仅在箱码和装箱单号均可见且原装箱单已复核时提供，不能用箱号或箱贴主键代替。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "boxCode")
        @SerializeAsString
        @JsonInclude(JsonInclude.Include.NON_NULL)
        @Schema(hidden = true)
        private Long packingId;

        /** 箱码。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "箱码", editable = false, order = 1)
        private String boxCode;

        /** 在箱件数。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "在箱件数", editable = false, order = 2)
        private Integer quantity;

        /** 本箱动态值。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        private Map<String, List<String>> rowExtensions;
    }

    /** 扫码新增行，已有关系不能直接更换箱码。 */
    @Data
    @FieldResource(value = "basicPalletLineCreate", name = "托盘明细·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class LineCreate {

        /** 箱码。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "箱码", editable = true, order = 1)
        private Boolean boxCode;
    }

    /** 按真实仓位汇总的只读报表。 */
    @Data
    @FieldResource(value = "basicPallet", name = "托盘档案", purpose = FieldResource.Purpose.OUTPUT)
    public static class Report {

        /** 仅保留所属汇总组已授权的仓库主键，未绑定及不可见时均不输出。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "warehouseId")
        @SerializeAsString
        @JsonInclude(JsonInclude.Include.NON_NULL)
        @Schema(hidden = true)
        private Long warehouseId;

        /** 仅保留所属汇总组同时可见且属于该仓库的库位主键。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "locationId")
        @SerializeAsString
        @JsonInclude(JsonInclude.Include.NON_NULL)
        @Schema(hidden = true)
        private Long locationId;

        /** 仓库名称。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "warehouseId")
        private String warehouseName;

        /** 库位名称。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "locationId")
        private String locationName;

        /** 托盘数。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "托盘数", editable = false, order = 21)
        private Long palletCount;

        /** 非空盘数。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "loaded")
        private Long loadedCount;

        /** 合计箱数。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "boxCount")
        private Long boxCount;

        /** 合计件数。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.MAP, value = "quantity")
        private Long quantity;
    }

    /** 单据历史仅公开时间与动作。 */
    public record History(LocalDateTime occurTime, String operation) {}
}
