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
            case "mpsOrder","noticeFabric","noticeAccessory","financePrepayment",
                 "salesOrder","financeReceivablestatement","financePayablestatement","financeReceipt","financePayout",
                 "financePayableopening","financePayableadjust","financePayableexpense",
                 "financeReceivableopening","financeAdvance","financeReceivableadjust" -> Map.of("lines","单据明细");
            case "cooperationBuy","cooperationBuyin","cooperationBuyreturn",
                 "cooperationProcess","cooperationFabricpick","cooperationAccessorypick",
                 "cooperationProcessin","cooperationProcessreturn","cooperationSettle",
                 "cooperationMaterial","cooperationFabricissue","cooperationAccessoryissue",
                 "cooperationFabricin","cooperationAccessoryin","cooperationRefund","cooperationConsume" -> Map.of("lines","单据明细");
            case "sampleQuote","sampleOrder","sampleSchedule","sampleReview","sampleLoan","sampleProgress","sampleCapacity","sampleWage" -> Map.of("lines","单据明细");
            case "productItemRoute" -> Map.of("routes","款工艺路线");
            case "customer" -> Map.of("addresses","收货地址");
            case "productItem" -> Map.ofEntries(Map.entry("colors","款色"),Map.entry("sizes","款码"),
                    Map.entry("factories","指定加工厂"),Map.entry("materials","面辅料"),Map.entry("brands","品牌"),
                    Map.entry("parts","套装组成"),Map.entry("measurements","尺寸表"),Map.entry("crafts","工艺"),
                    Map.entry("operations","工序"),Map.entry("customers","客户"),Map.entry("techConsumption","配色分码"),
                    Map.entry("techPack","包装"),Map.entry("techWash","洗唛"),Map.entry("techFee","其他费用"),
                    Map.entry("techGrade","尺寸推码"),Map.entry("techFitting","定制量体"),Map.entry("techFill","充绒"),Map.entry("techBox","箱规"));
            case "materialItem","materialAccessory" -> Map.of("specs","规格","units","辅助单位","seasons","年份季节",
                    "elements","成分","attributes","扩展属性","risks","风险评估");
            default -> Map.of();
        };
    }

    /** 款号技术子表拥有独立版本和读写入口，禁止将任意分组拼接成服务参数。 */
    static String technicalGroup(String resource, String section) {
        if (!"productItem".equals(resource) || section == null) return null;
        return switch (section) {
            case "techConsumption" -> "consumption";
            case "techPack" -> "pack";
            case "techWash" -> "wash";
            case "techFee" -> "fee";
            case "techGrade" -> "grade";
            case "techFitting" -> "fitting";
            case "techFill" -> "fill";
            case "techBox" -> "box";
            default -> null;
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
