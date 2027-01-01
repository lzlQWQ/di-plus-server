package com.diluxue.diplus.boot.module.business.workstation.equipment.domain.dto.query;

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
import com.diluxue.diplus.boot.module.business.workstation.equipment.constant.WorkstationEquipmentStatus;
import com.diluxue.diplus.boot.module.business.workstation.equipment.domain.entity.WorkstationEquipmentEntity;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import jakarta.validation.constraints.*;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.apache.commons.lang3.StringUtils;

/**
 * 设备组与机台按类型、上级、关键词和授权表头筛选。
 * @author Codex
 * @since 2026/12/31
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "workstationEquipment", value = {
        "status", "code", "name", "specification", "stationNo", "remark", "createTime", "updateTime"})
public class WorkstationEquipmentQueryDTO extends ExtensionQuery {

    /** 授权文本列关键词。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 100)
    private String keyword;

    /** 按 {@link WorkstationEquipmentStatus} 的常量名精确匹配。 */
    @Size(max = 16)
    private String status;

    /** 传入可见设备组的真实主键仅返回其直接子级，缺省只返回设备组。 */
    @Positive
    @SerializeAsString
    private Long parentId;

    /**
     * 建立固定列映射 -> 复核条件授权 -> 仅在可见文本中搜索 -> 追加授权表头和稳定顺序。
     * @return 分页和导出共同使用的单表条件
     */
    public LambdaQueryWrapper<WorkstationEquipmentEntity> toWrapper() {
        // 页面传入的排序项不得覆盖表头白名单和次排序。
        setSortItemList(null);
        // 获取当前真实账号或受限应用的字段权限。
        var fields = FieldAccess.current();
        // 设备组与子级按明确的父键分离，不依赖文本。
        var q = Wrappers.lambdaQuery(WorkstationEquipmentEntity.class);
        if (status != null) {
            // 无权按业务类型搜索时不允许通过数量变化探测状态。
            if (!fields.canView("workstationEquipment", "status")) throw new BusinessException(UserErrorCode.NO_PERMISSION);
            // 非目录状态不能用来过滤。
            if (Arrays.stream(WorkstationEquipmentStatus.values()).noneMatch(k -> k.equalsValue(status))) {
                throw new BusinessException(UserErrorCode.PARAM_ERROR, "请选择有效的启用状态");
            }
            // 仅登记的两种精确值可进入条件。
            q.eq(WorkstationEquipmentEntity::getStatus, status);
        }
        // 父级是否可读由服务先按相同范围核验。
        q.isNull(parentId == null, WorkstationEquipmentEntity::getParentId)
                .eq(parentId != null, WorkstationEquipmentEntity::getParentId, parentId);
        // 页面的表头值仅可映射以下已登记的列。
        var columns = Map.<String, SFunction<WorkstationEquipmentEntity, ?>>of(
                "status", WorkstationEquipmentEntity::getStatus, "code", WorkstationEquipmentEntity::getCode,
                "name", WorkstationEquipmentEntity::getName, "specification", WorkstationEquipmentEntity::getSpecification,
                "stationNo", WorkstationEquipmentEntity::getStationNo, "remark", WorkstationEquipmentEntity::getRemark,
                "createTime", WorkstationEquipmentEntity::getCreateTime, "updateTime", WorkstationEquipmentEntity::getUpdateTime);
        // 空白关键词不参与搜索，零可作为真实的文本条件。
        String term = StringUtils.stripToNull(keyword);
        if (term != null) {
            // 按权限取交集，禁止用规格型号或工位编号探测隐藏文本。
            var visible = List.of("code", "name", "specification", "stationNo", "remark").stream()
                    .filter(key -> fields.canView("workstationEquipment", key)).map(columns::get).toList();
            if (visible.isEmpty()) throw new BusinessException(UserErrorCode.NO_PERMISSION, "没有可搜索的字段");
            // 所有关键词条件收拢在同一 AND 括号内。
            q.and(group -> visible.forEach(column -> group.or().like(column, term)));
        }
        // 表头排序和默认排序均用主键作为稳定的最终排序键。
        return PageUtil.applyHeaders(this, q, columns)
                .orderByDesc(WorkstationEquipmentEntity::getCreateTime, WorkstationEquipmentEntity::getId);
    }
}
