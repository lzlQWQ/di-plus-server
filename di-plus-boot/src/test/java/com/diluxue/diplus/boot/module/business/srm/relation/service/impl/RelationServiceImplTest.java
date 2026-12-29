package com.diluxue.diplus.boot.module.business.srm.relation.service.impl;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.srm.relation.constant.CooperationState;
import com.diluxue.diplus.boot.module.business.srm.relation.constant.RelationAction;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.dto.RelationChangeAddDTO;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.entity.RelationChangeEntity;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.entity.RelationEntity;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 脱离数据库核对申请边界、组合主次、状态和并发版本。
 * @author Codex
 * @since 2026/12/29
 */
class RelationServiceImplTest {

    /** 构造同一档案两条关联 -> 无主项和多主项必须在发布前拒绝。 */
    @Test
    void requiresExactlyOneActivePrimary() {
        // 解除记录不能充当替代项。
        var first = relation(11L);
        var second = relation(12L);
        var rows = List.of(first, second);
        assertThrows(BusinessException.class, () -> RelationServiceImpl.primary(rows));
        first.setPrimaryFlag(true);
        assertSame(first, RelationServiceImpl.primary(rows));
        second.setPrimaryFlag(true);
        assertThrows(BusinessException.class, () -> RelationServiceImpl.primary(rows));
        first.setEnabled(false);
        assertSame(second, RelationServiceImpl.primary(rows));
        second.setEnabled(false);
        assertThrows(BusinessException.class, () -> RelationServiceImpl.primary(rows));
    }

    /** 同档查找 -> 过期版本和跨档伪造主键必须同时拦截。 */
    @Test
    void checksRelationAndVersionAsOneKey() {
        var row = relation(11L);
        var rows = List.of(row);
        assertSame(row, RelationServiceImpl.member(rows, 11L, 4));
        assertThrows(BusinessException.class, () -> RelationServiceImpl.member(rows, 12L, 4));
        assertThrows(BusinessException.class, () -> RelationServiceImpl.member(rows, 11L, 3));
    }

    /** 遍历全部目标 -> 从三种受限状态恢复不得利用试单、打样绕审。 */
    @Test
    void restrictionsCannotBeBypassedBySampling() {
        for (var target : CooperationState.values()) {
            assertTrue(target.needsApproval(CooperationState.PAUSED));
            assertTrue(target.needsApproval(CooperationState.LIMITED));
            assertTrue(target.needsApproval(CooperationState.ELIMINATED));
            assertTrue(target.needsApproval(null));
        }
        assertFalse(CooperationState.TRIAL.needsApproval(CooperationState.SAMPLING));
        assertTrue(CooperationState.FORMAL.needsApproval(CooperationState.TRIAL));
        assertTrue(CooperationState.ELIMINATED.needsApproval(CooperationState.OBSERVING));
    }

    /** 单一组合淘汰后恢复 -> 新起次只生成一次，其他分类不变。 */
    @Test
    void reentryStartsOnlyOneNewRound() {
        var first = relation(11L);
        var other = relation(12L);
        RelationServiceImpl.transition(first, CooperationState.ELIMINATED);
        assertEquals(CooperationState.FORMAL, other.getCooperationState());
        assertEquals(1, first.getFormalRound());
        RelationServiceImpl.transition(first, CooperationState.FORMAL);
        assertEquals(2, first.getFormalRound());
        assertEquals(first.getStateTime(), first.getFormalTime());
        assertEquals(1, other.getFormalRound());
        assertThrows(BusinessException.class, () -> RelationServiceImpl.transition(first, CooperationState.FORMAL));
    }

    /** 正常动作带上交接字段 -> 拒绝多动作夹带。 */
    @Test
    void rejectsMixedActionsAndPendingReplacement() {
        var input = new RelationChangeAddDTO();
        input.setAction(RelationAction.STATE);
        input.setRelationId(18L);
        input.setVersion(4);
        input.setTargetState(CooperationState.LIMITED);
        RelationServiceImpl.validateShape(input);
        input.setTargetOwnerId(99L);
        assertThrows(BusinessException.class, () -> RelationServiceImpl.validateShape(input));
        input.setTargetOwnerId(null);
        var pending = new RelationChangeEntity();
        pending.setAction(RelationAction.REMOVE);
        pending.setRelationId(11L);
        pending.setReplacementId(18L);
        assertTrue(RelationServiceImpl.conflicts(pending, input));
        input.setRelationId(19L);
        assertFalse(RelationServiceImpl.conflicts(pending, input));
    }

    /** 分别核对供应商、加工厂准入范围 -> 全部类型仅指原料。 */
    @Test
    void scopesFactoryAndMaterialsSeparately() {
        assertTrue(RelationServiceImpl.matches("BOTH", "面料"));
        assertTrue(RelationServiceImpl.matches("BOTH", "辅料"));
        assertFalse(RelationServiceImpl.matches("BOTH", "加工厂"));
        assertFalse(RelationServiceImpl.matches("FABRIC", "辅料"));
        assertFalse(RelationServiceImpl.matches("FACTORY", "面料"));
        assertTrue(RelationServiceImpl.matches("FACTORY", "加工厂"));
    }

    /** 初始化有效组合 -> 统一使用已变更过的非零版本。 */
    private RelationEntity relation(Long id) {
        var row = new RelationEntity();
        row.setId(id);
        row.setEnabled(true);
        row.setPrimaryFlag(false);
        row.setVersion(4);
        row.setCooperationState(CooperationState.FORMAL);
        row.setFormalRound(1);
        return row;
    }
}
