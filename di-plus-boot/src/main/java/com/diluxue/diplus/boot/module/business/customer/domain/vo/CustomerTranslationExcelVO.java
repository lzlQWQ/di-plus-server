package com.diluxue.diplus.boot.module.business.customer.domain.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.customer.constant.CustomerStatusEnum;
import lombok.Data;

/**
 * 客户档案多语言跨页导出固定 6 列受控模型。
 *
 * <p>严格对齐固定列序（编码、名称、繁体中文、英语、越南语、日语）并复用 {@code customer}
 * 字段查看权限裁剪，仅在企业启用多语言（{@code partner.use_intl}）时开放导出。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
@ExcelIgnoreUnannotated
@FieldResource(value = CustomerStatusEnum.RESOURCE_CUSTOMER, purpose = FieldResource.Purpose.EXPORT)
public class CustomerTranslationExcelVO {

    /** 客户编码。 */
    @ExcelProperty(value = "编码", index = 0)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String code;

    /** 客户名称。 */
    @ExcelProperty(value = "名称", index = 1)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String name;

    /** 繁体中文译名。 */
    @ExcelProperty(value = "繁体中文", index = 2)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String nameTw;

    /** 英语译名。 */
    @ExcelProperty(value = "英语", index = 3)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String nameEn;

    /** 越南语译名。 */
    @ExcelProperty(value = "越南语", index = 4)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String nameVi;

    /** 日语译名。 */
    @ExcelProperty(value = "日语", index = 5)
    @FieldProperty(kind = FieldProperty.Kind.MAP)
    private String nameJa;
}
