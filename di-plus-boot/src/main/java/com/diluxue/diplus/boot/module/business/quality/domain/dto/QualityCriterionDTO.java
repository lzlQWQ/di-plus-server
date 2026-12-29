package com.diluxue.diplus.boot.module.business.quality.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.diluxue.diplus.boot.module.business.quality.constant.PhysicalType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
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
    /** 整树复制的来源版本，按预览快照核对。 */
    public record Source(@SerializeAsString @NotNull @Positive Long id, @NotNull @PositiveOrZero Integer version) {}

    /** 仅新增可用，首项为原分类或工艺节点，其余为全部下级，另传新根名称。 */
    @Getter @Setter @Size(min = 1, max = 200)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<@NotNull @Valid Source> copyTree;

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

    /** 其他上级按完整集合替换，省略保留，空数组清空。 */
    @Getter @Size(max = 50) @SerializeElementsAsString
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<@NotNull @Positive Long> extraParentIds;

    /** 标记显式提交 -> 保留客户端传入的顺序和重复项供服务核对。 */
    public void setExtraParentIds(List<Long> value) {
        // 标记清空和整组替换操作，逐字段检查写入权限。
        supplied.add("extraParentIds");
        extraParentIds = value;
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

    /** 默认物测类别，见 {@link PhysicalType}。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Getter
    private PhysicalType physicalType;

    /** 标记默认物测类别的提交或清空 -> 保留原始精度。 */
    public void setPhysicalType(PhysicalType value) {
        // 缺键沿用原值，与显式清空分开处理。
        supplied.add("physicalType");
        physicalType = value;
    }

    /** 物测下限，含端点。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Getter @Digits(integer = 12, fraction = 6) @SerializeAsString
    private BigDecimal physicalMin;

    /** 标记物测下限的提交或清空 -> 保留原始精度。 */
    public void setPhysicalMin(BigDecimal value) {
        // 缺键沿用原值，与显式清空分开处理。
        supplied.add("physicalMin");
        physicalMin = value;
    }

    /** 物测上限，含端点。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Getter @Digits(integer = 12, fraction = 6) @SerializeAsString
    private BigDecimal physicalMax;

    /** 标记物测上限的提交或清空 -> 保留原始精度。 */
    public void setPhysicalMax(BigDecimal value) {
        // 缺键沿用原值，与显式清空分开处理。
        supplied.add("physicalMax");
        physicalMax = value;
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
