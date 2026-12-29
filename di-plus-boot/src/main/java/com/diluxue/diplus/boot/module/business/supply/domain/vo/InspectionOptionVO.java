package com.diluxue.diplus.boot.module.business.supply.domain.vo;

/**
 * 来源选项，仅按当前来源和目标字段权限提供批次信息。
 * @param value 来源记录键
 * @param label 已裁剪的单号和物料名称
 * @param remaining 收货可检余额，前置或复检为单次上限，独立物料为空
 * @param exempt 有免检权限且分类允许时为真，无权时省略
 * @param rollNumber 直接送检或转收货后有权查看的送货卷号，其余来源为空
 * @param materialId 可查看物料时用于试算分类抽检标准
 * @author Codex
 * @since 2026/12/28
 */
public record InspectionOptionVO(String value, String label, String remaining, Boolean exempt, String rollNumber, String materialId) {}
