package com.diluxue.diplus.boot.module.business.cooperation.domain.dto;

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
public class CooperationUpdateDTO {
    /** 更新时的单据与读取版本。 */
    @Positive
    @SerializeAsString
    private Long id;
    @PositiveOrZero
    private Integer version;
    /** 缺省保留原明细，提交时要求完整的可见行键。 */
    @Size(min=1,max=500)
    private List<@NotNull @Valid Item> lines;
    /** 单头动态值走设计模块存储。 */
    @AuditField(policy=AuditFieldPolicy.IGNORE)
    private Map<String,List<String>> extensions;
    /** 价格、费用等受控值永不作为原始请求记入日志。 */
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

    /** 单张生产单在通知打开时读到的版本。 */
    public record NoticeProduction(@NotNull @Positive @SerializeAsString Long id,
                                   @NotNull @PositiveOrZero Integer version) {}

    /** 同厂批量办理的来源通知及实际选择的生产单。 */
    public record NoticeBatch(@NotNull @Positive @SerializeAsString Long id,
                              @NotNull @PositiveOrZero Integer version,
                              @NotNull @Positive @SerializeAsString Long factoryId,
                              @NotNull @Size(min = 2, max = 30) List<@NotNull @Valid NoticeProduction> productions) {}

    /** 每张草稿保留独立的主从扩展值，批量分配整笔校验和提交。仅管理端通知转单时提供通知上下文。 */
    public record Allocations(@NotNull @Size(min = 1, max = 30)
                              @AuditField(policy = AuditFieldPolicy.IGNORE)
                              List<@NotNull @Valid CooperationUpdateDTO> drafts,
                              @Valid @io.swagger.v3.oas.annotations.media.Schema(hidden = true)
                              @AuditField(policy = AuditFieldPolicy.IGNORE) NoticeBatch notice) {
        /** 其他批量分配入口仍沿用独立草稿。 */
        public Allocations(List<CooperationUpdateDTO> drafts) {
            this(drafts, null);
        }
    }

    /** 加工审核时选择的实际用料，仅传加工原料行、批次、仓库和数量。 */
    public record RawPick(@Positive @NotNull Long sourceLineId, @Positive @NotNull Long warehouseId,
                          @Positive @NotNull Long stockId,
                          @NotBlank @Pattern(regexp = "[0-9]{1,18}(\\.[0-9]{1,8})?") String quantity) {}

    /** 仅加工和加工入库审核可带配库，其余动作严格限定标识与版本。 */
    public record Transition(@Positive @NotNull Long id, @NotNull @PositiveOrZero Integer version,
                             @Positive Long inWarehouseId,
                             @AuditField(policy = AuditFieldPolicy.IGNORE)
                             @Size(min = 1, max = 500) List<@Valid @NotNull RawPick> rawPicks,
                             @AuditField(policy = AuditFieldPolicy.IGNORE) Boolean noNeedIn,
                             @AuditField(policy = AuditFieldPolicy.IGNORE)
                             @Pattern(regexp = "[0-9a-f]{64}") String planFingerprint) {
        /** 保留普通流转的调用约定 -> 有自动动作时仍由服务校验计划指纹。 */
        public Transition(Long id, Integer version, Long warehouse, List<RawPick> picks, Boolean noNeedIn) {
            this(id, version, warehouse, picks, noNeedIn, null);
        }
        /** 下游自动流转 -> 不继承上级单据的免入库选择。 */
        public Transition(Long id, Integer version, Long warehouse, List<RawPick> picks) {
            this(id, version, warehouse, picks, null);
        }

        /** 普通操作 -> 不提交任何自动化字段。 */
        public Transition(Long id, Integer version) {
            this(id, version, null, null);
        }
    }
}
