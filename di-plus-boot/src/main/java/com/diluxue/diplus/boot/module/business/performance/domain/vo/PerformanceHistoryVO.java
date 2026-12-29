package com.diluxue.diplus.boot.module.business.performance.domain.vo;

import java.time.LocalDateTime;

/** 最近操作。仅返回动作和发生时间。
 * @author DiPlus
 * @since 2026/12/29
 */
public record PerformanceHistoryVO(LocalDateTime occurTime, String operation) {
}
