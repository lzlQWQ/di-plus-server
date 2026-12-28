package com.diluxue.diplus.boot.module.business.sample.domain.entity;

import java.math.BigDecimal;

/** 不可变的归还行。单头、版本、登记人和登记时间均由服务端随整批写入。 */
public record SampleReturnEntry(long id, long lineId, BigDecimal quantity) {}
