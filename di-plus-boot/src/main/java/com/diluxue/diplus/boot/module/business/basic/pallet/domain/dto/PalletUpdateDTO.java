package com.diluxue.diplus.boot.module.business.basic.pallet.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import java.util.List;
import java.util.Map;
import lombok.Data;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotNull;
import com.diluxue.diplus.base.common.permission.FieldAccess;
/**
 * 托盘差异更新与独立装卸命令。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@FieldResource(value = "basicPallet", purpose = FieldResource.Purpose.UPDATE)
public class PalletUpdateDTO {

    /** 托盘主键。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @SerializeAsString
    @NotNull @Positive
    private Long id;

    /** 锁定版本。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @NotNull @Positive
    private Integer version;

    /** 托盘编码。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 50, groups = FieldAccess.Update.class)
    private String code;

    /** 托盘名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @NotBlank(groups = FieldAccess.Update.class)
    @Size(max = 100, groups = FieldAccess.Update.class)
    private String name;

    /** 仓库。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @SerializeAsString
    @Positive(groups = FieldAccess.Update.class)
    private Long warehouseId;

    /** 库位。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @SerializeAsString
    @Positive(groups = FieldAccess.Update.class)
    private Long locationId;

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    @Size(max = 500, groups = FieldAccess.Update.class)
    private String remark;

    /** 主档动态值。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private Map<String, List<String>> extensions;

    /** 已装箱行的动态列差异，键为原行主键，服务逐行验证托盘归属。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @Size(max = 1000)
    private Map<Long, Map<String, List<String>>> lineChanges;

    /** 删除与装卸复用身份及版本，动作逐项验证输入白名单。 */
    @Data
    @FieldResource(value = "basicPallet", purpose = FieldResource.Purpose.UPDATE)
    public static class Key implements DetailColumn {

        /** 托盘主键。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        @SerializeAsString
        @NotNull @Positive
        private Long id;

        /** 锁定版本。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        @NotNull @Positive
        private Integer version;

        /** 卸盘明细主键。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        @SerializeAsString
        @Positive
        private Long lineId;

        /** 扫描箱码。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        @Size(max = 100)
        private String boxCode;

        /** 本箱动态值。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @FieldProperty(kind = FieldProperty.Kind.PLAIN)
        private Map<String, List<String>> rowExtensions;
    }
}
