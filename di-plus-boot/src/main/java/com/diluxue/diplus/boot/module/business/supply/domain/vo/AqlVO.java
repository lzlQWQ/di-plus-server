package com.diluxue.diplus.boot.module.business.supply.domain.vo;

/**
 * 抽样量与判定阈值，三项均需授权才能预览。
 * @param aqlSample 应抽样本量
 * @param aqlAc 接收数量上限
 * @param aqlRe 拒收数量下限
 */
public record AqlVO(Integer aqlSample, Integer aqlAc, Integer aqlRe) {
}
