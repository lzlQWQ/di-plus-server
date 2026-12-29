package com.diluxue.diplus.boot.module.business.product.imagesearch.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import lombok.Data;

/** 输入仅为图库和游标，不接收查询图片、用户指定路径或外部链接。 */
@Data
public class ImageSearchQueryDTO {
    /** 按业务归属选择图库。 */
    @NotBlank
    @Pattern(regexp = SOURCES)
    private String source;

    /** 上批扫描到的末尾档案主键，首批省略。 */
    @Positive
    @SerializeAsString
    private Long afterId;

    /** 候选和按图取件使用完全相同的来源白名单。 */
    public static final String SOURCES = "style|color|pattern|paper|fabric|accessory";
}
