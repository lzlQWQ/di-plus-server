package com.diluxue.diplus.boot.module.business.sample.domain.vo;

import com.diluxue.diplus.boot.module.business.sample.service.SampleService.Option;
import com.diluxue.diplus.boot.module.business.sample.service.SampleStockActionEnum;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.LocalDateTime;
import java.util.List;
import lombok.Data;

/**
 * 已授权样衣仓明细，不回传借样人、借单标识或其他仓的信息。
 * @author DiPlus
 * @since 2026/12/29
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class SampleStockVO {
    /** 冲销定位的原流水主键。 */
    private String id;
    /** 样品订单对应实物码。 */
    private String pieceCode;
    /** 该件颜色。 */
    private String color;
    /** 该件尺码。 */
    private String size;
    /** 选中流水后用于核对仓库。 */
    private String warehouseId;
    /** 按本次仓库档案权限获得的编码和名称。 */
    private String warehouse;
    /** 业务动作中文名，见 {@link SampleStockActionEnum}。 */
    private String movement;
    /** 发生时增减件数。 */
    private Integer delta;
    /** 此次发生后的逐件实存。 */
    private Integer balance;
    /** 实际过账时间。 */
    private LocalDateTime createTime;

    /** 只附带有操作范围的专仓供入库选择。 */
    public record History(String number, Integer version, List<Option> warehouses, long total, List<SampleStockVO> list) {}
}
