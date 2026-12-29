package com.diluxue.diplus.boot.module.business.order.custom.domain.vo;

import com.diluxue.diplus.base.common.util.ExcelUtil.DynamicColumn;
import java.util.List;
import java.util.Map;

/** 先按授权投影单头，再生成服务端工作表，禁止主键、未授权来源泄漏。 */
public record CustomOrderExcelVO(List<Map<String,String>> rows, List<DynamicColumn> columns) {}
