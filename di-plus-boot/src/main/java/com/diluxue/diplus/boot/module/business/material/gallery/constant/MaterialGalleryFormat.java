package com.diluxue.diplus.boot.module.business.material.gallery.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;
import java.util.Arrays;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 材质与分类的单个私有原件格式，类型由文件表和业务用途共同核验。
 * @author Codex
 * @since 2026/12/31
 */
@Getter
@RequiredArgsConstructor
public enum MaterialGalleryFormat implements BaseEnum {
    /** PNG 图片。 */
    PNG("png", "PNG 图片", "image/png", false),
    /** JPG 图片。 */
    JPG("jpg", "JPG 图片", "image/jpeg", false),
    /** JPEG 图片。 */
    JPEG("jpeg", "JPEG 图片", "image/jpeg", false),
    /** Excel 二进制工作簿。 */
    XLS("xls", "Excel 工作簿", "application/vnd.ms-excel", true),
    /** Excel 开放 XML 工作簿。 */
    XLSX("xlsx", "Excel 工作簿", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", true);

    /** 已受控的标准小写扩展名。 */
    private final String value;
    /** 文件种类展示文字。 */
    private final String desc;
    /** 预览或下载的真实响应类型。 */
    private final String mime;
    /** 是否采用独立的工作簿结构及预览校验。 */
    private final boolean workbook;

    /** 按已取得的末级扩展名匹配，未知值不回退为图片。 */
    public static MaterialGalleryFormat find(String extension) {
        return Arrays.stream(values()).filter(item -> item.value.equalsIgnoreCase(extension)).findFirst().orElse(null);
    }
}
