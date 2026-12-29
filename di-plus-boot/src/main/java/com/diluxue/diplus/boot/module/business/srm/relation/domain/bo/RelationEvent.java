package com.diluxue.diplus.boot.module.business.srm.relation.domain.bo;

/**
 * 已落库的组合变动，评分先处理，评估再按新分数安排待办。任一监听失败都会回滚。
 * @param relationId 组合主键
 * @param archiveId 档案主键
 * @param action 追加、恢复、解除、状态或交接的业务动作
 * @param previousState 原状态，新增时为空
 * @param currentState 当前状态
 * @param ownerId 生效后的维护人
 * @param formalRound 进入正式合作的起次
 * @author Codex
 * @since 2026/12/29
 */
public record RelationEvent(Long relationId, Long archiveId, String action, String previousState,
                            String currentState, Long ownerId, Integer formalRound) {
}
