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
                 "stockFactoryreject","stockAllocate","stockSalereturn",
                 "stockToolin","stockToolout","stockTooltransfer","stockToolcount",
                 "stockConsumein","stockConsumeout","stockConsumetransfer","stockConsumecount" -> Map.of("lines","单据明细");
            case "stockPacking" -> Map.of("boxes","箱贴明细");
            case "stockFrame" -> Map.of("lines","辅料唯一码明细");
            case "basicPallet" -> Map.of("lines","托盘明细");
            case "personnelEmployee" -> Map.of("operationSkills", "工序技能");
            case "annualPlan" -> Map.of("lines", "企划额度");
            case "annualAllocation" -> Map.of("lines", "设计师分配");
            case "productLabel" -> Map.of("lines","打印明细");
            case "salesPackaging" -> Map.of("lines","包装物");
            case "stockTransport" -> Map.of("lines","装运货品");
            case "financeVoucher" -> Map.of("lines","分录");
            case "financeReceivableexpense" -> Map.of("lines","单据明细");
            case "costShare" -> Map.of("projects","制造项目");
            case "orderCustom" -> Map.of("lines","定制与通知明细");
            case "workstationPlan" -> Map.of("lines", "工位分配");
            case "designTask" -> Map.of("lines","设计师任务明细");
            case "bidProject" -> Map.of("lines","招投标项目明细");
            case "srmBid" -> Map.of("lines", "询价需求明细", "quotes", "供应商报价明细");
            case "srmScore" -> Map.of("items", "分类评分明细");
            case "productPattern" -> Map.of("actions","工艺动作","sizes","部位尺码比例","sizeRatios","尺码比");
            case "productCraftBank" -> Map.of("actions","工艺动作");
            case "qualityPhysical" -> Map.of("tests","检测明细");
            case "workpaySheet" -> Map.of("items","工资工票");
            case "materialDevelopment" -> Map.of("lines","开发面料明细");
            case "materialProcess" -> Map.of("steps", "加工工序", "materials", "加工用料", "crafts", "工艺明细");
            case "materialPricing" -> Map.of("parts","报价分项");
            case "salesOrder" -> Map.of("lines","销售明细","costs","销售物料与费用");
            case "supplyFabricQuality" -> Map.of("rolls","逐卷检验","flaws","疵点明细","tests","理化明细");
            case "supplyAccessoryQuality" -> Map.of("flaws","疵点明细","tests","理化明细");
            case "finishedInspection" -> Map.of("lines","检验项目");
            case "mpsOrder" -> Map.of("lines","单据明细","steps","制单工序");
            case "noticeFabric","noticeAccessory","financePrepayment",
                 "financeReceivablestatement","financePayablestatement","financeReceipt","financePayout",
                 "financePayableopening","financePayableadjust","financePayableexpense",
                 "financeReceivableopening","financeAdvance","financeReceivableadjust" -> Map.of("lines","单据明细");
            case "cooperationProcess","cooperationMaterial" -> Map.of("lines","单据明细",
                    "adjustmentCrafts","工序计价","adjustmentTerms","付款分期","adjustmentFees","合同费用");
            case "cooperationBuy","cooperationBuyin","cooperationBuyreturn",
                 "cooperationFabricpick","cooperationAccessorypick",
                 "cooperationProcessin","cooperationProcessreturn","cooperationSettle",
                 "cooperationFabricissue","cooperationAccessoryissue",
                 "cooperationFabricin","cooperationAccessoryin","cooperationRefund","cooperationConsume" -> Map.of("lines","单据明细");
            case "sampleLoan" -> Map.of("lines","借用明细","returns","归还记录");
            case "sampleOrder" -> Map.of("lines","款色与尺码","materials","样单用料","crafts","工序",
                    "measurements","客户尺寸","packaging","包装","pictures","样衣图档");
            case "sampleReview" -> Map.of("lines","评审意见","experiments","样衣实验");
            case "sampleQuote" -> Map.of("lines","单据明细","schemes","币种方案","crafts","报价工序","pictures","特殊工艺图");
            case "sampleSchedule","sampleProgress","sampleCapacity","sampleWage" -> Map.of("lines","单据明细");
            case "productItemRoute" -> Map.of("routes","款工艺路线");
            case "partnerFactory" -> Map.of("lines","生产线");
            case "partnerSupplier" -> Map.of("payTypes","付款方式","attachments","附件列表");
            case "customer" -> Map.of("addresses","收货地址");
            case "productItem" -> Map.ofEntries(Map.entry("colors","款色"),Map.entry("sizes","款码"),
                    Map.entry("factories","指定加工厂"),Map.entry("materials","面辅料"),Map.entry("brands","品牌"),
                    Map.entry("parts","套装组成"),Map.entry("skus","货品规格"),Map.entry("mappings","套装规格对照"),
                    Map.entry("measurements","尺寸表"),Map.entry("crafts","工艺"),
                    Map.entry("operations","工序"),Map.entry("customers","客户"),Map.entry("techConsumption","配色分码"),
                    Map.entry("techPack","包装"),Map.entry("techWash","洗唛"),Map.entry("techFee","其他费用"),
                    Map.entry("techStandard","标准包装"),Map.entry("techCustoms","报关资料"),Map.entry("techPaper","纸样"),
                    Map.entry("techPattern","图样"),Map.entry("techCustomer","客户尺寸"),
                    Map.entry("techGrade","尺寸推码"),Map.entry("techFitting","定制量体"),Map.entry("techFill","充绒"),Map.entry("techBox","箱规"));
            case "materialItem","materialAccessory" -> Map.of("specs","规格","units","辅助单位","seasons","年份季节",
                    "elements","成分","attributes","扩展属性","risks","风险评估");
            case "apsWorkflow" -> Map.of("rows","流程节点","calculations","推算目标","terms","推算参与项","children","流程子节点");
            case "apsPeriod" -> Map.of("rows","周期明细","children","周期子节点");
            default -> Map.of();
        };
    }

    /** 款号技术子表拥有独立版本和读写入口，禁止将任意分组拼接成服务参数。 */
    static String technicalGroup(String resource, String section) {
        if (!"productItem".equals(resource) || section == null) return null;
        return switch (section) {
            case "techConsumption" -> "consumption";
            case "techPack" -> "pack";
            case "techStandard" -> "standard";
            case "techCustoms" -> "customs";
            case "techPaper" -> "paper";
            case "techPattern" -> "pattern";
            case "techCustomer" -> "customer";
            case "techWash" -> "wash";
            case "techFee" -> "fee";
            case "techGrade" -> "grade";
            case "techFitting" -> "fitting";
            case "techFill" -> "fill";
            case "techBox" -> "box";
            default -> null;
        };
    }

    /** 已审核原单的调整行由调整申请独立维护。 */
    static boolean adjustment(String section) {
        return "adjustmentCrafts".equals(section) || "adjustmentTerms".equals(section) || "adjustmentFees".equals(section);
    }

    /**
     * 将明细锚点分组名称映射到主档字段权限目录中的父组标识。
     *
     * 执行流程：步骤一 -> 将存在别名的面料明细分组映射到原父组标识 ->
     * 步骤二 -> 其余明细分组（含排产流程四组与周期两组）按物理分组名沿用自身标识。
     *
     * @param name 明细锚点分组名称
     * @return 主档字段权限父组编码
     */
    static String permission(String name) {
        return switch (name) {
            case "adjustmentCrafts" -> "craftName";
            case "returns" -> "returnQuantity";
            case "adjustmentTerms" -> "installmentDate";
            case "adjustmentFees" -> "feeName";
            case "specs" -> "specifications";
            case "elements" -> "composition";
            default -> group(name);
        };
    }

    static String group(String anchor) {
        return "poRows".equals(anchor) ? "lines" : anchor;
    }
}
