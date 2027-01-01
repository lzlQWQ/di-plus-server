package com.diluxue.diplus.boot.module.business.material.process.service;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.material.process.constant.MaterialProcessInput;
import com.diluxue.diplus.boot.module.business.material.process.constant.MaterialProcessSource;
import com.diluxue.diplus.boot.module.business.material.process.domain.entity.MaterialProcessCraftEntity;
import com.diluxue.diplus.boot.module.business.material.process.domain.entity.MaterialProcessLineEntity;
import com.diluxue.diplus.boot.module.business.material.process.domain.entity.MaterialProcessStepEntity;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import org.apache.commons.lang3.StringUtils;

import static com.diluxue.diplus.boot.module.business.material.process.service.MaterialProcessSources.check;
import static com.diluxue.diplus.boot.module.business.material.process.service.MaterialProcessSources.accepts;

/**
 * 按工序收集用料和工艺并核对比例、主从归属与真实来源类型。无数据库依赖。
 * @author Codex
 * @since 2026/12/31
 */
final class MaterialProcessValidation {

    /** 只包含无状态校验。 */
    private MaterialProcessValidation() {
    }

    /** 允许的来源由服务端按业务列限定，不接收客户端权限码或路由。 */
    static MaterialProcessSource source(String field, String value) {
        // 相同编号落在不同业务表时，必须逐项判定其所属类型。
        for (var candidate : MaterialProcessSource.values()) {
            if (candidate.equalsValue(value) && accepts(field, candidate)) return candidate;
        }
        throw new BusinessException(UserErrorCode.PARAM_ERROR, "请选择正确的加工方或原料类型");
    }

    /** 录入方式有两种，同一工序的原料不能在校验中互相抵消。 */
    static void validate(List<MaterialProcessStepEntity> steps, List<MaterialProcessLineEntity> materials,
                         List<MaterialProcessCraftEntity> crafts) {
        check(steps.size() <= 1000 && materials.size() <= 1000 && crafts.size() <= 1000, "每组最多保留一千行");
        // 只接受当前工序档案内仍然有效的工序行。
        var byId = new LinkedHashMap<Long, MaterialProcessStepEntity>();
        for (var step : steps) {
            check(step.getId() != null && byId.putIfAbsent(step.getId(), step) == null && step.getOperationId() != null,
                    "工序行缺少实际外发工序或重复");
            check(MaterialProcessInput.RATIO.equalsValue(step.getInputType())
                    || MaterialProcessInput.QUANTITY.equalsValue(step.getInputType()), "请指定原料录入方式");
            check((step.getRecipientId() == null) == (step.getRecipientKind() == null), "加工方类型与档案须同时选择或清空");
            if (step.getRecipientId() != null) source("recipientId", step.getRecipientKind());
        }
        // 每一行保留原始定点精度，不先四舍五入再判断合计。
        var ratios = new HashMap<Long, BigDecimal>();
        for (var row : materials) {
            var step = byId.get(row.getStepId());
            check(step != null, "请先移除工序下的加工用料");
            check(row.getMaterialId() != null, "请选择实际原料");
            source("materialId", row.getMaterialKind());
            if (MaterialProcessInput.RATIO.equalsValue(step.getInputType())) {
                check(row.getRatio() != null && row.getRatio().signum() >= 0
                        && row.getRatio().compareTo(BigDecimal.valueOf(100)) <= 0, "每行原料比例须在 0 至 100 之间");
                ratios.merge(row.getStepId(), row.getRatio(), BigDecimal::add);
            } else {
                check(row.getQuantity() != null && row.getQuantity().signum() >= 0, "请填写非负的原料用量");
            }
        }
        check(ratios.values().stream().allMatch(sum -> sum.compareTo(BigDecimal.valueOf(100)) == 0),
                "按比例录入时每道工序原料的比例合计须为 100%");
        // 同一工序内不允许手填和字典中的同名工艺重复出现。
        var contents = new HashMap<Long, Set<String>>();
        for (var row : crafts) {
            check(byId.containsKey(row.getStepId()), "请先移除工序下的工艺明细");
            check(StringUtils.isNotBlank(row.getCraft()) && contents.computeIfAbsent(row.getStepId(), key -> new HashSet<>())
                    .add(row.getCraft().strip()), "同一工序的工艺内容不能为空或重复");
        }
    }
}
