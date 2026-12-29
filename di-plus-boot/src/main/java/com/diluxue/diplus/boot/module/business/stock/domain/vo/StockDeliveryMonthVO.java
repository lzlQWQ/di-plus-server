package com.diluxue.diplus.boot.module.business.stock.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;
import lombok.Getter;

/**
 * 公司送货关期和操作记录。送货数量不等于收货或实存数量。
 *
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@JsonInclude(JsonInclude.Include.NON_NULL)
@FieldResource(value = "stockDeliveryMonth", name = "送货月结", purpose = FieldResource.Purpose.OUTPUT, plain = {"version"})
public class StockDeliveryMonthVO {
    /** 公司关期版本，用于识别旧请求。 */
    public int version;
    /** 所查自然月。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "月份", editable = false, order = 1)
    public String month;
    /** 整体关期状态。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "月结状态", editable = false, order = 2)
    public Boolean closed;
    /** 只允许反结最后已结月份。 */
    @FieldProperty(kind = FieldProperty.Kind.MAP, value = "closed")
    public String latest;
    /** 当月有效送货单数，不含已作废和已冲销。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "有效送货单数", editable = false, order = 3)
    public Integer count;
    /** 仅有操作名称及操作时间。 */
    @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "月结记录", editable = false, order = 4)
    public List<StockMonthVO.History> history;
}
