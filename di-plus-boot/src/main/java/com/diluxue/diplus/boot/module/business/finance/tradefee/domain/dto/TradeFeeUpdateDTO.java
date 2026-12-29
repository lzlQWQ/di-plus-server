package com.diluxue.diplus.boot.module.business.finance.tradefee.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 显式补丁区分未提交和清空，不允许客户端写审批、来源快照和计算结果。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@Setter
public class TradeFeeUpdateDTO {
    /** 更新定位。 */
    @Positive
    @SerializeAsString
    private Long id;
    /** 编辑并发版本。 */
    @PositiveOrZero
    private Integer version;
    /** 新增引用的来源版本。 */
    @PositiveOrZero
    private Integer sourceVersion;
    /** 已授权动态字段补丁。 */
    @AuditField(policy=AuditFieldPolicy.IGNORE)
    private Map<String,List<String>> extensions;
    /** 严格按业务白名单处理，禁止输出原始内容。 */
    @JsonIgnore
    @AuditField(policy=AuditFieldPolicy.IGNORE)
    private final Map<String,String> values = new LinkedHashMap<>();

    /** 记录实际提交键 -> 保存时逐一检查新增或修改权。 */
    @JsonAnySetter
    public void put(String key, String value) {
        // 保留空值以支持清空。
        values.put(key, value);
    }

    /** 状态动作与财务目标参数。退回和转费按动作独立校验。 */
    public record Review(@NotNull @Positive Long id, @NotNull @PositiveOrZero Integer version,
            @AuditField(policy=AuditFieldPolicy.IGNORE) @Size(max=300) String reason,
            @Positive Long partnerId, @Positive Long currencyId, @Positive Long subjectId,
            @AuditField(policy=AuditFieldPolicy.IGNORE) @Positive @Digits(integer=8,fraction=6) BigDecimal exchangeRate) {}
}
