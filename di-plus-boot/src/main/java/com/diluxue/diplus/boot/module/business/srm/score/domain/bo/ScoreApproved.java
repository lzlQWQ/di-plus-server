package com.diluxue.diplus.boot.module.business.srm.score.domain.bo;



/**
 * 中心获批事务事件，供同一组合评估结案。
 * @author Codex
 * @since 2026/12/29
 */
public record ScoreApproved(Long relationId, String center, Long applicationId, Integer centerVersion) {}
