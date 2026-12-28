package com.diluxue.diplus.boot.module.business.cost.domain.bo;

import java.util.List;

/**
 * 记录确认时的制单信息和全部计算依据。金额使用十进制文本保留有效位，来源行由服务逐笔重验。
 * @author DiPlus
 * @since 2026/12/29
 */
public record CostResultBO(String quantity, String laborPrice, List<CostSourceBO> sources) {
}
