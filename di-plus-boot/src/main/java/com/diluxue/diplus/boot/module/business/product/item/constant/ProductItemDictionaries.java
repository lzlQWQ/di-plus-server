package com.diluxue.diplus.boot.module.business.product.item.constant;

import java.util.Map;

/** 款号选项、保存校验及变更记录共用的分类映射。 */
public final class ProductItemDictionaries {
    private ProductItemDictionaries() {}

    /** 白名单决定选项可读范围、可维护分类及保存时的分类校验。 */
    public static final Map<String, String> DICTIONARIES = Map.of(
            "unitId", "product_unit", "seasonId", "product_season",
            "seriesId", "product_series", "waveId", "product_wave",
            "genderId", "product_gender", "theme", "product_theme",
            "sampleStageId", "product_sample_stage", "fabricSeriesId", "product_fabric_series");
}
