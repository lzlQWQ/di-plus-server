package com.diluxue.diplus.boot.module.business.sample.domain.dto;

import com.diluxue.diplus.base.module.support.audit.security.*;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;
import java.util.*;

/** 只有明确提交的键进入变更集，字段类型与授权按入口独立校验。 */
@Getter
@Setter
public class SampleUpdateDTO {
    /** 仅用于生产订单转报价或样品订单的来源身份复核。 */
    @Positive
    @SerializeAsString
    @AuditField(policy=AuditFieldPolicy.IGNORE)
    private Long productionOrderId;
    /** 与来源主键一并传递，由服务端锁定原单并核实。 */
    @PositiveOrZero
    private Integer productionOrderVersion;

    /** 更新时的单据与读取版本。 */
    @Positive
    @SerializeAsString
    private Long id;
    @PositiveOrZero
    private Integer version;
    /** 缺省保留原明细，提交时要求完整的可见行键。 */
    @Size(min=1,max=500)
    private List<@NotNull @Valid Item> lines;
    /** 样单用料。缺省保持不变，空数组表示移除。 */
    @Size(max=500)
    private List<@NotNull @Valid Item> materials;
    /** 工序。缺省保持不变，空数组表示移除。 */
    @Size(max=500)
    private List<@NotNull @Valid Item> crafts;
    /** 客户尺寸。缺省保持不变，空数组表示移除。 */
    @Size(max=500)
    private List<@NotNull @Valid Item> measurements;
    /** 包装。缺省保持不变，空数组表示移除。 */
    @Size(max=500)
    private List<@NotNull @Valid Item> packaging;
    /** 样衣图档。缺省保持不变，空数组表示移除。 */
    @Size(max=500)
    private List<@NotNull @Valid Item> pictures;
    /** 样衣实验。缺省保持不变，空数组表示移除。 */
    @Size(max=500)
    private List<@NotNull @Valid Item> experiments;
    /** 报价方案。缺省保持不变，空数组表示移除。 */
    @Size(max=500)
    private List<@NotNull @Valid Item> schemes;
    /** 单头动态值走设计模块存储。 */
    @AuditField(policy=AuditFieldPolicy.IGNORE)
    private Map<String,List<String>> extensions;
    /** 工作内容、工资等受控值永不作为原始请求记入日志。 */
    @JsonIgnore
    @AuditField(policy=AuditFieldPolicy.IGNORE)
    private final Map<String,String> values = new LinkedHashMap<>();

    /** 保留空字符串与缺键的区别，业务入口决定可修改字段集合。 */
    @JsonAnySetter
    public void put(String key, String value) {
        values.put(key, value);
    }

    /** 独立行键，避免按显示顺序回写无权字段。 */
    @Getter
    @Setter
    public static class Item {
        @Positive
        @SerializeAsString
        private Long id;
        @AuditField(policy=AuditFieldPolicy.IGNORE)
        private Map<String,List<String>> rowExtensions;
        @JsonIgnore
        @AuditField(policy=AuditFieldPolicy.IGNORE)
        private final Map<String,String> values = new LinkedHashMap<>();

        /** 行权限在合并到原行前校验。 */
        @JsonAnySetter
        public void put(String key, String value) {
            values.put(key, value);
        }
    }

    /** 专用操作仅接收标识和版本。 */
    public record Transition(@Positive @NotNull Long id, @NotNull @PositiveOrZero Integer version) {}
}
