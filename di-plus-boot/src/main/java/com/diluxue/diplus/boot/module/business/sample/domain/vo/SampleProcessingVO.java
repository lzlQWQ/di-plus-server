package com.diluxue.diplus.boot.module.business.sample.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

/**
 * 已审批样品订单转外协的最小预览。保留每条原配码的稳定主键和版本，不包括客户、逐件码及扩展字段。
 *
 * @author DiPlus
 * @since 2027/01/01
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record SampleProcessingVO(
        @SerializeAsString Long id, Integer version, String number, String dueDate,
        @SerializeAsString Long styleId, String styleName,
        @SerializeAsString Long factoryId, String factoryName,
        @AuditField(policy = AuditFieldPolicy.IGNORE) List<Line> lines) {
    /** 同色同码可有多行，仅凭来源主键识别。数量按原单精度传输。 */
    public record Line(@SerializeAsString Long id, Integer version, String color, String size, String quantity) {}
}
