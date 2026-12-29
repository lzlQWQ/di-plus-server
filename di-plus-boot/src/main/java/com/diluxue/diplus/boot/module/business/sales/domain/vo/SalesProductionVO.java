package com.diluxue.diplus.boot.module.business.sales.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import java.util.List;

/** 审核转产追溯，仅展示双方可见的生产单号、状态及当前销售明细行键。 */
public record SalesProductionVO(@SerializeAsString Long id, String orderNo, String status, List<String> lineIds) {}
