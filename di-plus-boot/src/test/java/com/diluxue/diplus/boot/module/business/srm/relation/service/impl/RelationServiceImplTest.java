package com.diluxue.diplus.boot.module.business.srm.relation.service.impl;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.srm.relation.constant.CooperationState;
import com.diluxue.diplus.boot.module.business.srm.relation.constant.RelationAction;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.dto.RelationChangeAddDTO;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.entity.RelationChangeEntity;
import com.diluxue.diplus.boot.module.business.srm.relation.domain.entity.RelationEntity;
import com.diluxue.diplus.boot.module.business.srm.rules.service.SrmRuleService;
import com.diluxue.diplus.boot.module.system.user.domain.entity.UserEntity;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Map;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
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

    /** 05 资料归档 -> 分类调整无额外审批，原在途申请仍按已固化的负责人办理。 */
    @Test
    void categoryChangesArchiveDirectlyButPreservePending() {
        var rules = mock(SrmRuleService.class);
        var service = service(rules, null);
        when(rules.manager(1L)).thenReturn(2L);
        var change = new RelationChangeEntity();
        change.setCreateBy(1L);
        for (var action : List.of(RelationAction.ADD, RelationAction.PRIMARY, RelationAction.REMOVE, RelationAction.RESTORE)) {
            change.setAction(action);
            assertTrue(service.route(change).isEmpty());
        }
        change.setRoute(List.of(2L));
        assertEquals(List.of(2L), service.route(change));
    }

    /** 05 归档核对全量快照 -> 零版本允许，已解除行缺失、版本冲突或组合主键冒充分类主键均拒绝。 */
    @Test
    void validatesAllCategoryVersionsIncludingRemoved() {
        var first = relation(11L);
        first.setCategoryId(1L);
        first.setVersion(0);
        var removed = relation(12L);
        removed.setCategoryId(2L);
        removed.setEnabled(false);
        var rows = List.of(first, removed);
        RelationServiceImpl.checkVersions(rows, Map.of(1L, 0, 2L, 4));
        assertThrows(BusinessException.class, () -> RelationServiceImpl.checkVersions(rows, Map.of(1L, 0)));
        assertThrows(BusinessException.class, () -> RelationServiceImpl.checkVersions(rows, Map.of(1L, 0, 2L, 3)));
        assertThrows(BusinessException.class, () -> RelationServiceImpl.checkVersions(rows, Map.of(11L, 0, 12L, 4)));
    }

    /** 10 所有状态走人员矩阵 -> 两名指定人走本人，历史双总监设置不再追加节点，在途三节点不能跳过。 */
    @Test
    void allStatesRequireMatrixAndPreserveHistoricalChain() {
        var rules = mock(SrmRuleService.class);
        var service = service(rules, null);
        when(rules.manager(1L)).thenReturn(2L);
        when(rules.directors(1L)).thenReturn(List.of(3L, 4L));
        when(rules.relationApprover(1L)).thenReturn(2L);
        when(rules.enabled("RELATION_DUAL")).thenReturn(true);
        var change = new RelationChangeEntity();
        change.setCreateBy(1L);
        change.setAction(RelationAction.STATE);
        change.setPreviousOwnerId(8L);
        assertThrows(BusinessException.class, () -> service.route(change));
        change.setPreviousOwnerId(1L);
        for (var target : CooperationState.values()) {
            change.setTargetState(target);
            assertEquals(List.of(2L), service.route(change));
        }
        when(rules.relationApprover(1L)).thenReturn(1L);
        assertEquals(List.of(1L), service.route(change));
        change.setRoute(List.of(2L, 3L, 4L));
        assertEquals(change.getRoute(), service.route(change));
    }

    /** 12 新任本人确认 -> 开发演练只改本人新单的处理人，普通旧单和他人申请不受影响。 */
    @Test
    void trialKeepsRealTransferTargetWithoutTakingOthersApplications() {
        var rules = mock(SrmRuleService.class);
        var users = mock(UserService.class);
        var service = service(rules, users);
        var target = new UserEntity();
        target.setDisabledFlag(false);
        when(users.getById(9L)).thenReturn(target);
        var actor = mock(RequestUser.class);
        when(actor.getUserId()).thenReturn(1L);
        RequestUtil.setRequestUser(actor);
        try {
            var change = new RelationChangeEntity();
            change.setCreateBy(1L);
            change.setAction(RelationAction.TRANSFER);
            change.setTargetOwnerId(9L);
            assertEquals(List.of(9L), service.route(change));
            when(rules.adminTrial()).thenReturn(true);
            assertEquals(List.of(1L), service.route(change));
            assertEquals(9L, change.getTargetOwnerId());
            change.setRoute(List.of(9L));
            assertEquals(List.of(9L), service.route(change));
            change.setCreateBy(3L);
            change.setRoute(null);
            assertEquals(List.of(9L), service.route(change));
            change.setAction(RelationAction.STATE);
            change.setPreviousOwnerId(3L);
            when(rules.relationApprover(3L)).thenReturn(2L);
            assertEquals(List.of(2L), service.route(change));
            change.setCreateBy(1L);
            assertEquals(List.of(1L), service.route(change));
            change.setRoute(List.of(1L));
            when(rules.adminTrial()).thenReturn(false);
            when(rules.relationApprover(1L)).thenReturn(2L);
            assertEquals(List.of(2L), service.route(change));
        } finally {
            RequestUtil.remove();
        }
    }

    /** 注入路由所需的组织和用户查询 -> 不接触数据库或外部通知。 */
    private RelationServiceImpl service(SrmRuleService rules, UserService users) {
        return new RelationServiceImpl(null, null, null, null, rules, users, null, null, null, null, null, null, null);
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

    /** 状态变更申请切主 -> 只能指向本组合，与其他切主申请互斥，不影响独立状态变更。 */
    @Test
    void promotionMustNameCurrentRelationAndCannotRaceAnotherPrimaryChange() {
        var input = new RelationChangeAddDTO();
        input.setAction(RelationAction.STATE);
        input.setRelationId(18L);
        input.setVersion(0);
        input.setTargetState(CooperationState.FORMAL);
        input.setReplacementId(19L);
        assertThrows(BusinessException.class, () -> RelationServiceImpl.validateShape(input));
        input.setReplacementId(18L);
        RelationServiceImpl.validateShape(input);
        var pending = new RelationChangeEntity();
        pending.setRelationId(19L);
        pending.setAction(RelationAction.PRIMARY);
        assertTrue(RelationServiceImpl.conflicts(pending, input));
        pending.setAction(RelationAction.STATE);
        assertFalse(RelationServiceImpl.conflicts(pending, input));
        pending.setReplacementId(19L);
        assertTrue(RelationServiceImpl.conflicts(pending, input));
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
