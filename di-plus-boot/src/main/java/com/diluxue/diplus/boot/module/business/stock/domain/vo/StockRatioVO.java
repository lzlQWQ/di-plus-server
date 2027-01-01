package com.diluxue.diplus.boot.module.business.stock.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockRatioDTO;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

/**
 * 配货配比专用预览。原行完整核权后才允许读取，不返回库存余额、价格、备注或其他单据的版本。
 *
 * @author DiPlus
 * @since 2027/01/01
 */
public record StockRatioVO(@SerializeAsString Long id, Integer version, String number, String status,
                           @SerializeAsString Long warehouseId, String warehouseName,
                           @SerializeAsString Long customerId, String customerName,
                           @AuditField(policy=AuditFieldPolicy.IGNORE) List<Source> lines,
                           @AuditField(policy=AuditFieldPolicy.IGNORE) List<StockRatioDTO.Group> groups) {
    /** 真实配货行和来源标签。按款主键而非名称分组，具体配比始终使用配货行主键。 */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Source(@SerializeAsString Long id, Integer version, @SerializeAsString Long styleId,
                         String styleName, String skuName, String lotName, String salesLineName, String salesOrderId,
                         String po, String color, String size, String unit, String quantity) {}
}
