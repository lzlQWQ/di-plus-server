package com.diluxue.diplus.boot.module.business.project.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.*;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import lombok.Data;

/** 仅提交有权更改的列，按业务入口和原行合并，缺省与清空分离。 */
@Data
public class ProjectUpdateDTO {
    /** 编辑时必须指定原单。 */
    @Positive @SerializeAsString
    private Long id;
    /** 编辑时必须携带读取版本。 */
    @PositiveOrZero
    private Integer version;
    /** 明细全组提交，省略时原样保留。 */
    @Size(min=1,max=100)
    @AuditField(policy=AuditFieldPolicy.IGNORE)
    private List<@NotNull @Valid Line> lines;
    /** 企业设计主字段。 */
    @AuditField(policy=AuditFieldPolicy.IGNORE)
    private Map<String,List<String>> extensions;
    /** 不将用户输入、人员或费用送入审计内容。 */
    @JsonIgnore @AuditField(policy=AuditFieldPolicy.IGNORE)
    private final Map<String,String> values=new LinkedHashMap<>();
    /** 记录实际提交的属性，由业务白名单校验。 */
    @JsonAnySetter
    public void put(String key,String value) { values.put(key,value); }

    /** 主键只用于与原单行匹配。 */
    @Data
    public static class Line {
        /** 原行主键。 */
        @Positive @SerializeAsString
        private Long id;
        /** 企业设计行字段。 */
        @AuditField(policy=AuditFieldPolicy.IGNORE)
        private Map<String,List<String>> rowExtensions;
        /** 明细业务列逐列校验。 */
        @JsonIgnore @AuditField(policy=AuditFieldPolicy.IGNORE)
        private final Map<String,String> values=new LinkedHashMap<>();
        /** 保留空值作为清空请求。 */
        @JsonAnySetter
        public void put(String key,String value) { values.put(key,value); }
    }

    /** 状态变更不接受表单，专用意见只供指定动作填写。 */
    public record Action(@Positive @NotNull @SerializeAsString Long id,@NotNull @PositiveOrZero Integer version,
                         @AuditField(policy=AuditFieldPolicy.IGNORE) @Size(max=500) String opinion,Boolean passed) {}

    /** 企划分配按原单版本覆盖全部款式行，禁止提交其他业务列。 */
    public record Allocation(@Positive @NotNull @SerializeAsString Long id, @NotNull @PositiveOrZero Integer version,
                             @AuditField(policy=AuditFieldPolicy.IGNORE) @NotEmpty @Size(max=100) List<@Valid @NotNull Assignment> lines) {}

    /** 每个款式行的系列、设计师必须同时指定或同时清空。 */
    public record Assignment(@Positive @NotNull @SerializeAsString Long id, @Size(max=100) String series,
                             @Positive @SerializeAsString Long designerId) {}

    /** 登记结果独立于其他状态动作，整单结论与逐标段明细二选一。 */
    public record Award(@Positive @NotNull @SerializeAsString Long id, @NotNull @PositiveOrZero Integer version,
                        @AuditField(policy=AuditFieldPolicy.IGNORE) @NotBlank @Size(max=500) String opinion,
                        Boolean passed,
                        @AuditField(policy=AuditFieldPolicy.IGNORE) @Size(min=1,max=100) List<@NotNull @Valid AwardLine> awards) {}

    /** 以原行主键定位标段，不接收项目名称、报价或次序。 */
    public record AwardLine(@Positive @NotNull @SerializeAsString Long id, @NotNull Boolean passed,
                            @AuditField(policy=AuditFieldPolicy.IGNORE) @Size(max=500) String opinion) {}

    /** 中标后仅允许登记中标行的合同单价，不接受客户端合计。 */
    public record Contract(@Positive @NotNull @SerializeAsString Long id, @NotNull @PositiveOrZero Integer version,
                           @AuditField(policy=AuditFieldPolicy.IGNORE) @NotBlank @Size(max=100) String contractNo,
                           @NotNull LocalDate deliveryDate,
                           @AuditField(policy=AuditFieldPolicy.IGNORE) @NotEmpty @Size(max=100) List<@Valid @NotNull ContractLine> lines) {}

    /** 行主键和合同正单价。 */
    public record ContractLine(@Positive @NotNull @SerializeAsString Long id,
                               @NotNull @Positive @Digits(integer=9,fraction=6) BigDecimal orderPrice) {}

    /** 仅登记凭据，不发起付款。 */
    public record Deposit(@Positive @NotNull @SerializeAsString Long id, @NotNull @PositiveOrZero Integer version,
                          @AuditField(policy=AuditFieldPolicy.IGNORE) @NotNull @Positive @Digits(integer=16,fraction=2) BigDecimal amount,
                          @NotNull LocalDate returnDate, @NotNull @Positive @SerializeAsString Long fileId) {}

    /** 使用项目版本和追加时的固定序号核对需冲销的记录。 */
    public record Reversal(@Positive @NotNull @SerializeAsString Long id, @NotNull @PositiveOrZero Integer version,
                           @NotNull @Positive Integer position) {}
}
