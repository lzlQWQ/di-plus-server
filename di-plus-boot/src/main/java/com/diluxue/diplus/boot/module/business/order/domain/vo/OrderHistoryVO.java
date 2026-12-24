package com.diluxue.diplus.boot.module.business.order.domain.vo;

import java.time.LocalDateTime;

/** 仅返回业务事件和发生时间，不暴露其他人员或原始字段。 */
public record OrderHistoryVO(LocalDateTime time, String operation) {}
