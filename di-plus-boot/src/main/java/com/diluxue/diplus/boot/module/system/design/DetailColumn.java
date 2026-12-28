package com.diluxue.diplus.boot.module.system.design;

import java.util.List;
import java.util.Map;

/** 明细值随原行提交，主键由业务服务校验并分配。 */
public interface DetailColumn {
    Map<String, List<String>> getRowExtensions();
    void setRowExtensions(Map<String, List<String>> values);

    static Map<String, String> sections(String resource) {
        return switch (resource) {
            case "productionOrder" -> Map.of("poRows","PO 配码","lines","分码明细","productionBom","订单 BOM",
                    "measurements","分码尺寸","ratioPlans","配比方案","milestones","周期节点");
            case "fabricPurchase","accessoryPurchase" -> Map.of("lines","采购明细","installments","分期付款","expenses","其他费用");
            case "fabricRequisition","accessoryRequisition" -> Map.of("lines","申购明细");
            case "stockTransfer","stockCount","stockAdjust","stockOtherin",
                 "stockOtherout","stockSale","stockRoll","stockSafety","stockSelfin",
                 "stockFactoryreject","stockAllocate","stockSalereturn" -> Map.of("lines","单据明细");
            case "financePayableopening","financePayableadjust","financePayableexpense",
                 "financeReceivableopening","financeAdvance","financeReceivableadjust" -> Map.of("lines","单据明细");
            case "cooperationBuy","cooperationBuyin","cooperationBuyreturn",
                 "cooperationProcess","cooperationFabricpick","cooperationAccessorypick",
                 "cooperationProcessin","cooperationProcessreturn","cooperationSettle",
                 "cooperationMaterial","cooperationFabricissue","cooperationAccessoryissue",
                 "cooperationFabricin","cooperationAccessoryin","cooperationRefund","cooperationConsume" -> Map.of("lines","单据明细");
            case "sampleQuote","sampleOrder","sampleSchedule","sampleReview","sampleLoan","sampleProgress","sampleCapacity","sampleWage" -> Map.of("lines","单据明细");
            case "productItemRoute" -> Map.of("routes","款工艺路线");
            case "productItem" -> Map.of("colors","款色","sizes","款码","factories","指定加工厂","materials","面辅料",
                    "brands","品牌","parts","套装组成","measurements","尺寸表","crafts","工艺","operations","工序","customers","客户");
            case "materialItem","materialAccessory" -> Map.of("specs","规格","units","辅助单位","seasons","年份季节",
                    "elements","成分","attributes","扩展属性","risks","风险评估");
            default -> Map.of();
        };
    }

    static String permission(String name) {
        return switch (name) {
            case "specs" -> "specifications";
            case "elements" -> "composition";
            default -> group(name);
        };
    }

    static String group(String anchor) {
        return "poRows".equals(anchor) ? "lines" : anchor;
    }
}
