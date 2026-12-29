package com.diluxue.diplus.boot.module.business.workpay.domain.vo;

import com.diluxue.diplus.base.common.util.ExcelUtil.DynamicColumn;
import java.util.List;

/** 导出只携带裁剪后的单头与中文列，禁止导出员工 ID。 */
public record WorkpayExcelVO(List<WorkpayVO> rows,List<DynamicColumn> columns) {}
