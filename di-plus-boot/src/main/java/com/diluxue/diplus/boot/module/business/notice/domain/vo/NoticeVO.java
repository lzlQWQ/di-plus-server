package com.diluxue.diplus.boot.module.business.notice.domain.vo;

import com.fasterxml.jackson.annotation.JsonValue;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 按入口、字段和来源逐项裁剪后的通知投影，未授权项不生成键。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
public record NoticeVO(@JsonValue Map<String, Object> fields) {
    /**
     * 当前授权范围、筛选条件下的总数与本页通知。
     *
     * @author DiPlus
     * @since 2026/12/28
     */
    public record Listing(long total, List<NoticeVO> list) {}

    /**
     * 只回显操作时间和摘要，不泄露敏感备注、历史原文或人员主键。
     *
     * @author DiPlus
     * @since 2026/12/28
     */
    public record History(LocalDateTime occurTime, String operation) {}
}
