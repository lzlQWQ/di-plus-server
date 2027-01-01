package com.diluxue.diplus.boot.module.business.material.process.domain.dto.query;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.material.process.constant.MaterialProcessOwner;
import com.diluxue.diplus.boot.module.business.material.process.constant.MaterialProcessStatus;
import com.diluxue.diplus.boot.module.business.material.process.domain.entity.MaterialProcessEntity;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import jakarta.validation.constraints.*;
import java.util.List;
import java.util.Map;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.apache.commons.lang3.StringUtils;

/**
 * 按原档类型分开查询工序，表头和动态条件与导出共享。
 * @author Codex
 * @since 2026/12/31
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "materialProcess", value = {"number", "remark", "createTime", "updateTime", "approvedTime"})
public class MaterialProcessQueryDTO extends ExtensionQuery {
    /** DEVELOPMENT 开发单，FABRIC 正式面料，取值见 {@link MaterialProcessOwner}。 */
    @NotBlank
    @Pattern(regexp = "DEVELOPMENT|FABRIC")
    private String ownerKind;
    /** 已授权的原档，省略按当前范围查询。 */
    @Positive
    @SerializeAsString
    private Long ownerId;
    /** 可见档案号或备注。 */
    @Size(max = 100)
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String keyword;
    /** 独立工序状态，取值见 {@link MaterialProcessStatus}。 */
    @Pattern(regexp = "DRAFT|APPROVED")
    private String status;

    /** 限定所有者 -> 复核筛选字段授权 -> 追加经过白名单验证的表头条件。 */
    public LambdaQueryWrapper<MaterialProcessEntity> toWrapper() {
        setSortItemList(null);
        var access = FieldAccess.current();
        var query = Wrappers.lambdaQuery(MaterialProcessEntity.class)
                .eq(MaterialProcessEntity::getOwnerKind, ownerKind).eq(ownerId != null, MaterialProcessEntity::getOwnerId, ownerId);
        if (status != null) {
            if (!access.canView("materialProcess", "status")) throw new BusinessException(UserErrorCode.NO_PERMISSION);
            query.eq(MaterialProcessEntity::getStatus, status);
        }
        var columns = Map.<String, SFunction<MaterialProcessEntity, ?>>of(
                "number", MaterialProcessEntity::getNumber, "remark", MaterialProcessEntity::getRemark,
                "createTime", MaterialProcessEntity::getCreateTime, "updateTime", MaterialProcessEntity::getUpdateTime,
                "approvedTime", MaterialProcessEntity::getApprovedTime);
        String term = StringUtils.stripToNull(keyword);
        if (term != null) {
            var keys = List.of("number", "remark").stream().filter(key -> access.canView("materialProcess", key)).toList();
            if (keys.isEmpty()) throw new BusinessException(UserErrorCode.NO_PERMISSION);
            query.and(w -> keys.forEach(key -> w.or().like(columns.get(key), term)));
        }
        return PageUtil.applyHeaders(this, query, columns).orderByDesc(MaterialProcessEntity::getCreateTime, MaterialProcessEntity::getId);
    }
}
