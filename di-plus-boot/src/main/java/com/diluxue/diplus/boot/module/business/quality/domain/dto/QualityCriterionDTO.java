package com.diluxue.diplus.boot.module.business.quality.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.*;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.Getter;
import lombok.Setter;

/**
 * 名称与上级等属性按显式提交合并，启停独立授权。
 * @author Codex
 * @since 2026/12/29
 */
public class QualityCriterionDTO {
    /** 单独启停仅接收定位、版本和目标状态。 */
    public record Status(@SerializeAsString @NotNull @Positive Long id, @NotNull @PositiveOrZero Integer version,
                         @AuditField(policy = AuditFieldPolicy.IGNORE) @NotNull Boolean disabledFlag) {}

    /** 修改目标。 */
    @Getter @Setter @Positive @SerializeAsString
    private Long id;
    /** 修改前版本。 */
    @Getter @Setter @PositiveOrZero
    private Integer version;
    /** 公司动态列。 */
    @Getter @Setter
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;
    /** 显式提交的字段名。 */
    @JsonIgnore
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private final Set<String> supplied = new HashSet<>();

    /** 供写服务核对显式提交和清空。 */
    public Set<String> supplied() {
        return Set.copyOf(supplied);
    }

    /** 类型。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Getter @Size(max = 12)
    private String kind;

    /** 标记已提交的类型。 */
    public void setKind(String value) {
        supplied.add("kind");
        kind = value;
    }

    /** 所属上级。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Getter @Positive @SerializeAsString
    private Long parentId;

    /** 标记已提交的所属上级。 */
    public void setParentId(Long value) {
        supplied.add("parentId");
        parentId = value;
    }

    /** 名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Getter @Size(max = 64)
    private String name;

    /** 标记已提交的名称。 */
    public void setName(String value) {
        supplied.add("name");
        name = value;
    }

    /** 英文名称。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Getter @Size(max = 100)
    private String nameEn;

    /** 标记已提交的英文名称。 */
    public void setNameEn(String value) {
        supplied.add("nameEn");
        nameEn = value;
    }

    /** 顺序。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Getter @Min(0) @Max(999999)
    private Integer sortOrder;

    /** 标记已提交的顺序。 */
    public void setSortOrder(Integer value) {
        supplied.add("sortOrder");
        sortOrder = value;
    }

    /** 合格级别。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Getter
    private Boolean accepted;

    /** 标记已提交的合格级别。 */
    public void setAccepted(Boolean value) {
        supplied.add("accepted");
        accepted = value;
    }

    /** 备注。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Getter @Size(max = 500)
    private String remark;

    /** 标记已提交的备注。 */
    public void setRemark(String value) {
        supplied.add("remark");
        remark = value;
    }
}
