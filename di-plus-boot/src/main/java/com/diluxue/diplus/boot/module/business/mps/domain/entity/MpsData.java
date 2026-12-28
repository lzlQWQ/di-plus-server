package com.diluxue.diplus.boot.module.business.mps.domain.entity;

import java.math.BigDecimal;
import java.util.List;

/** 下达时从来源复制的技术资料，不接受客户端回传，也不随来源档案改动。 */
public record MpsData(List<Material> materials, List<Measurement> measurements, List<Craft> crafts,
                      List<Route> routes, List<Pack> packs) {
    /** 单耗与损耗用于分单时重新计算该批需求。 */
    public record Material(Long bomId, Long materialId, Boolean accessoryFlag, String materialCode,
                           String materialName, String specName, String unitName, String usageName,
                           String colorNumber, String styleColor, String styleSize, String po,
                           BigDecimal singleQty, BigDecimal lossRate, List<Long> productionLines) {}
    /** 尺寸要求。 */
    public record Measurement(String position, String method, String sizeCode, BigDecimal value,
                              BigDecimal tolerance, List<Long> productionLines) {
        /** 旧单无生产行适用范围，继续按款码过滤。 */
        public Measurement(String position, String method, String sizeCode, BigDecimal value, BigDecimal tolerance) {
            this(position, method, sizeCode, value, tolerance, null);
        }
    }
    /** 工艺说明。 */
    public record Craft(String position, String instruction) {}
    /** 已审核工艺路线。 */
    public record Route(String patternCode, String patternName, String craftRemark, BigDecimal routePrice) {}
    /** 已审核包装要求。 */
    public record Pack(String packName, Integer pieces, BigDecimal boxLength, BigDecimal boxWidth,
                       BigDecimal boxHeight, BigDecimal boxWeight) {}
}
