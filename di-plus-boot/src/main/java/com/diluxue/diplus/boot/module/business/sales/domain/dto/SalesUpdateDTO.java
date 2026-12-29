package com.diluxue.diplus.boot.module.business.sales.domain.dto;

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
public class SalesUpdateDTO {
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
    /** 缺省保留原成本。空集合代表移除全部原成本行。 */
    @Size(max = 500)
    private List<@NotNull @Valid Item> costs;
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
        /** 已有明细主键。 */
        @Positive
        @SerializeAsString
        private Long id;
        /** 授权后按行独立保存的动态列。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Map<String, List<String>> rowExtensions;
        /** 仅记录显式提交的行值，销售行独立维护数量与价格。 */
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

    /** 按款或按行的同单批量操作，禁止空选或隐式全选。 */
    public record Selection(@Positive @NotNull @SerializeAsString Long id,
                            @NotNull @PositiveOrZero Integer version,
                            @NotNull @Size(min = 1, max = 500) List<@NotNull @Positive Long> lineIds) {}
}
