package com.diluxue.diplus.boot.module.support.bizno.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import lombok.Data;

/**
 * 通用单号登记信息，示例与前缀使用相同查看权限。
 * @author Codex
 * @since 2026/12/23
 */
@Data
@FieldResource(value = "bizNo", purpose = FieldResource.Purpose.OUTPUT, name = "通用单号")
public class BizNoVO {
    /** 枚举键即本行标识。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    private String id;

    /** 用途。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务名称", editable = false, order = 1)
    private String name;

    /** 唯一前缀。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务前缀", editable = false, order = 2)
    private String prefix;

    /** 仅展示格式，不占号。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "prefix")
    private String example;
}
