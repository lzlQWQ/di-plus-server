package com.diluxue.diplus.boot.module.business.product.sizetranslate.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeLogFieldLabel;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 码制翻译持久化记录。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("product_size_translate")
public class ProductSizeTranslateEntity extends BaseEntity {

    /** 参数主键。 */
    @TableId
    private Long id;

    /** 尺码编码。 */
    @DataChangeLogFieldLabel("尺码编码")
    private String sizeCode;

    /** 译文。 */
    @DataChangeLogFieldLabel("译文")
    private String translation;

    /** 保留数字。 */
    @DataChangeLogFieldLabel("保留数字")
    private Boolean addNumber;

    /** 加服饰备注。 */
    @DataChangeLogFieldLabel("加服饰备注")
    private Boolean addClothingNotes;

    /** 乐观锁版本号。 */
    @Version
    @DataChangeLogFieldLabel("版本号")
    private Integer version;

    /** 逻辑删除。 */
    @TableLogic
    private Boolean deleted;
}
