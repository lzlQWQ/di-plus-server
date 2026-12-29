package com.diluxue.diplus.boot.module.business.srm.rules.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.module.support.datachangelog.aop.DataChangeLogSnapshotProvider;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.srm.rules.dao.SrmRuleDao;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.entity.SrmRuleEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 通用审计接入。只比较规则版本及状态，项目与人员敏感信息留在专属历史表。
 * @author Codex
 * @since 2026/12/29
 */
@Component
@RequiredArgsConstructor
public class SrmRuleSnapshotProvider implements DataChangeLogSnapshotProvider {
    private final SrmRuleDao rules;

    /** 核对领域 -> 只处理供应商评价规则。 */
    @Override
    public boolean supports(int businessType) {
        return businessType == DataChangeLogBusinessTypeEnum.SRM_RULES_VALUE;
    }

    /** 取目标版本 -> 仅投影审计需要的状态与版本号。 */
    @Override
    public Object snapshot(Long targetDataId) {
        // 禁止查询完整项分值、人员或原因。
        return rules.selectOne(Wrappers.lambdaQuery(SrmRuleEntity.class)
                .select(SrmRuleEntity::getVersionNo, SrmRuleEntity::getStatus, SrmRuleEntity::getPublishedTime,
                        SrmRuleEntity::getVersion).eq(SrmRuleEntity::getId, targetDataId));
    }
}
