package com.diluxue.diplus.boot.module.business.sales.domain.vo;

import java.util.List;

/**
 * 销售明细本次结案产生的调拨。只投影三张单据的标识和版本，保留同张配货的全部原销售行。
 * @param orderVersion 销售订单当前版本
 * @param lineIds 按销售明细次序排列的行主键
 * @param allocationId 原配货主键
 * @param allocationNumber 原配货单号
 * @param allocationVersion 原配货当前版本
 * @param transferId 结案调拨主键
 * @param transferNumber 结案调拨单号
 * @param transferStatus 调拨状态
 * @param transferVersion 调拨当前版本
 */
public record SalesClosingTransferVO(Integer orderVersion, List<String> lineIds,
                                     String allocationId, String allocationNumber, Integer allocationVersion,
                                     String transferId, String transferNumber, String transferStatus,
                                     Integer transferVersion) {}
