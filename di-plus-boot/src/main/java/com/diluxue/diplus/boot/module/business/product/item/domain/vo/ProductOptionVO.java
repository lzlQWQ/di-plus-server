package com.diluxue.diplus.boot.module.business.product.item.domain.vo;

/**
 * 已按款号字段查看权筛选的字典项，不包含字典管理资料。
 * @param field 所属业务字段
 * @param id 字典项主键
 * @param dataValue 分类内唯一键，主题按该键保存
 * @param dataLabel 显示名
 * @param disabledFlag 停用项仅供历史值回显
 */
public record ProductOptionVO(String field, String id, String dataValue, String dataLabel, boolean disabledFlag) {}
