package com.diluxue.diplus.boot.module.business.order.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.util.RequestUtil;
import jakarta.validation.constraints.Positive;
import java.util.LinkedHashSet;
import lombok.Data;

/** 子表的局部编辑只处理明确提交的字段，不能把省略字段当作清空。 */
@Data
public abstract class ProductionSnapshotPatch {
    /** 本单原有的行主键，留空表示追加。 */
    @FieldProperty(kind = FieldProperty.Kind.PLAIN)
    @Positive
    @SerializeAsString
    private Long id;

    /** JSON 反序列化时逐行记录实际出现的属性。 */
    protected void record(String key) {
        var previous = RequestUtil.getSubmittedProperties(this);
        var keys = previous == null ? new LinkedHashSet<String>() : new LinkedHashSet<>(previous);
        keys.add(key);
        RequestUtil.recordSubmittedProperties(this, keys);
    }
}
