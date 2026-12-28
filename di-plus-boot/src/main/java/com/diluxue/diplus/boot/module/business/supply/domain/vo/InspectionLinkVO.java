package com.diluxue.diplus.boot.module.business.supply.domain.vo;

/**
 * 检验链的单据摘要，不返回无权来源单号或由隐藏字段推算的额度。
 * @param kind 关联单据类型
 * @param id 关联单据主键
 * @param number 单据编号
 * @param status 业务状态
 * @param quantity 本次数量
 * @param rejected 不合格数量
 * @param available 审核收货剩余可检数或审核质检剩余可入库数
 * @param returnable 审核质检剩余不良可退数量
 * @param inspectionKind 当前来源可发起的检验入口
 * @author Codex
 * @since 2026/12/28
 */
public record InspectionLinkVO(String kind, String id, String number, String status, String quantity,
                               String rejected, String available, String returnable, String inspectionKind) {}
