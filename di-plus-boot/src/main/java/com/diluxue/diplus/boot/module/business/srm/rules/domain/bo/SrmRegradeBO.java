package com.diluxue.diplus.boot.module.business.srm.rules.domain.bo;

import com.diluxue.diplus.boot.module.business.srm.rules.constant.SrmGradeEnum;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.vo.SrmGradeVO;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.vo.SrmRuleSampleVO;
import com.diluxue.diplus.boot.module.business.srm.rules.domain.vo.SrmRuleVO;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 发布事务内的同步重算事件，评分域逐行回报可见结果。未订阅、监听失败均不能切换版本。
 * @author Codex
 * @since 2026/12/29
 */
@Getter
@RequiredArgsConstructor
public class SrmRegradeBO {
    /** 展示前二十个差异，不汇集全公司的明细。 */
    private static final int LIMIT = 20;
    /** 试算或待发布规则，按当前全部规则重跑时为空。 */
    private final SrmRuleVO rule;
    /** 为真时监听器写入当前结果及历史。 */
    private final boolean persist;
    /** 只保留评分域已复核授权的样本。 */
    private final List<SrmRuleSampleVO> samples = new ArrayList<>();
    /** 已完成检查的可见组合数。 */
    private int affected;
    /** 原等级提升的可见组合数。 */
    private int upgraded;
    /** 原等级降低的可见组合数。 */
    private int downgraded;
    /** 当前暂停定级的可见组合数。 */
    private int suspended;
    /** 仅在监听器全量检查结束后置位。 */
    private boolean completed;

    /** 接受评分域的可见性判断 -> 分别计算升降级与暂停 -> 抽样保留差异。 */
    public void accept(Long relationId, String oldGrade, SrmGradeVO result, boolean visible) {
        if (!visible) {
            return;
        }
        affected++;
        // 没有等级的组合单列，不把从未评估到首次定级计为升级。
        String next = result.getEffectiveGrade();
        if (next == null) {
            suspended++;
        } else if (oldGrade != null) {
            // S 最优，枚举位置越小越好。
            int direction = SrmGradeEnum.valueOf(next).compareTo(SrmGradeEnum.valueOf(oldGrade));
            if (direction < 0) {
                upgraded++;
            } else if (direction > 0) {
                downgraded++;
            }
        }
        // 相同的正常等级不占差异样本，暂停需带原因。
        if (samples.size() < LIMIT && (next == null || !Objects.equals(oldGrade, next))) {
            // 样本仅附组合定位键、原新等级与本次依据。
            SrmRuleSampleVO sample = new SrmRuleSampleVO();
            sample.setRelationId(relationId);
            sample.setOldGrade(oldGrade);
            sample.setNewGrade(next);
            sample.setReason(result.getReason());
            samples.add(sample);
        }
    }

    /** 全部组合完成 -> 允许发起方继续当前事务。 */
    public void complete() {
        completed = true;
    }
}
