package com.diluxue.diplus.boot.module.business.quality.workshop.domain.vo;

import com.diluxue.diplus.base.common.util.ExcelUtil.DynamicColumn;
import java.util.List;
import java.util.Map;

/**
 * Excel 投影仅含业务可见文本。
 * @author DiPlus
 * @since 2026/12/29
 */
public record WorkshopExcelVO(List<Map<String,String>> rows, List<DynamicColumn> columns) {}
