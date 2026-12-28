package com.diluxue.diplus.boot.module.business.customer.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import io.swagger.v3.oas.annotations.media.Schema;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import lombok.Data;

import java.util.List;
import java.util.Map;

/** 由客户主档按新增或修改分别校验地址与默认标志。未传的列保留原值。 */
@Data
public class CustomerAddressUpdateDTO implements DetailColumn {
    @SerializeAsString
    @Schema(description = "收货地址行主键，新行留空")
    private Long id;
    @Schema(description = "收货地址文字，最多500字符")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String shippingAddress;
    @Schema(description = "默认收货地址，每个客户至多一个")
    private Boolean preferred;
    @Schema(description = "地址行动态列")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> rowExtensions;
}
