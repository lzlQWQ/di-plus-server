package com.diluxue.diplus.boot.module.business.stock.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;

/**
 * 只有明确提交的键进入变更集，字段类型与授权按入口独立校验。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Getter
@Setter
public class StockUpdateDTO {
    /** 仅本地联动可指定本次入库已分配的销售单主键。 */
    @JsonIgnore
    @SerializeAsString
    private Long receiptSaleId;
    /** 仅本地联动可指定原入库单，前端不可传入。 */
    @JsonIgnore
    @SerializeAsString
    private Long receiptOriginId;

    /** 成品入库批量财审共用显式主键和期望版本，禁止夹带业务字段。 */
    public record ReceiptBatch(@NotNull @Size(min = 1, max = 100) List<@Valid @NotNull Transition> records) {}
    /** 仅辅料单据显式要求时，为新增行的空白唯一码发号。 */
    private Boolean generateCodes;

    /** 更新时的单据主键。 */
    @Positive
    @SerializeAsString
    private Long id;
    /** 更新时比对乐观锁版本。 */
    @PositiveOrZero
    private Integer version;
    /** 缺省保留原明细，提交时要求完整的可见行键。 */
    @Size(min = 1, max = 500)
    private List<@NotNull @Valid Item> lines;
    /** 单头动态值走设计模块存储。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;
    /** 价格、备注等受控值永不作为原始请求记入日志。 */
    @JsonIgnore
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private final Map<String, String> values = new LinkedHashMap<>();

    /**
     * 保留空字符串与缺键的区别，业务入口决定可修改字段集合。
     * 执行流程：接收非结构属性 -> 保留原始字符串，授权和业务类型校验在服务内执行。
     *
     * @param key 单头提交的属性名
     * @param value 填写值，允许显式清空
     */
    @JsonAnySetter
    public void put(String key, String value) {
        // 缺省属性不进入变更集，避免误覆盖无权修改的原值。
        values.put(key, value);
    }

    /** 独立行键，避免按显示顺序回写无权字段。 */
    @Getter
    @Setter
    public static class Item {
        /** 内部转调拨使用，客户端不能自行挂接配货行。 */
        @JsonIgnore
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @SerializeAsString
        private Long allocationLineId;
        /** 已有明细主键。 */
        @Positive
        @SerializeAsString
        private Long id;
        /** 授权后按行独立保存的动态列。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Map<String, List<String>> rowExtensions;
        /** 仅记录显式提交的行值，盘点时包含用于并发核对的流水版本。 */
        @JsonIgnore
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private final Map<String, String> values = new LinkedHashMap<>();

        /**
         * 行权限在合并到原行前校验。
         * 执行流程：接收非结构属性 -> 保留原始字符串，授权和业务类型校验在服务内执行。
         *
         * @param key 明细提交的属性名
         * @param value 填写值，允许显式清空
         */
        @JsonAnySetter
        public void put(String key, String value) {
            // 缺省属性不进入变更集，避免误覆盖无权修改的原值。
            values.put(key, value);
        }
    }

    /** 专用操作仅接收标识和版本。 */
    public record Transition(@Positive @NotNull Long id, @NotNull @PositiveOrZero Integer version) {}

    /** 仅为本地事务发起的配货调拨提供来源，外部请求不能绑定。 */
    @JsonIgnore
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long allocationOriginId;

    /** 多单同一事务，箱容仅按箱动作使用，调入仓库和库位仅调拨使用。 */
    public record Dispatch(@NotNull @Size(min = 1, max = 50) List<@NotNull @Valid Transition> documents,
                           @Positive Integer capacity, @Positive Long targetWarehouseId, @Positive Long targetBinId) {}
}
