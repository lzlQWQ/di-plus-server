package com.diluxue.diplus.boot.module.business.product.item.domain.dto;

import lombok.Data;

/** 一行一款，所有单元格使用文本避免精度损失。 */
@Data
public class ProductItemImportDTO {
    private String code;
    private String name;
    private String nameEn;
    private String nameTw;
    private String nameVi;
    private String nameJa;
    private String setFlag;
    private String splitBrandFlag;
    private String categoryId;
    private String styleId;
    private String designNo;
    private String designer;
    private String designDescription;
    private String unitId;
    private String productYear;
    private String seasonId;
    private String seriesId;
    private String waveId;
    private String genderId;
    private String theme;
    private String sampleStageId;
    private String sizeGroupId;
    private String productionType;
    private String technologistId;
    private String markerMakerId;
    private String patternMakerId;
    private String draftsmanId;
    private String productionMinutes;
    private String fabricSeriesId;
    private String composition1;
    private String composition2;
    private String composition3;
    private String washing;
    private String executionStandard;
    private String safetyCategory;
    private String description;
    private String referenceUrl;
    private String remark;
    private String tagPrice;
    private String outPrice;
    private String costPrice;
    private String processingPrice;
    private String developmentPrice;
    private String bulkPrice;
    private String brands;
    private String colors;
    private String sizes;
    private String images;
    private String parts;
    private String materials;
    private String measurements;
    private String crafts;
    private String operations;
    private String attachments;
    /** 指定加工厂。 */
    private String factories;
    private String volume;
}
