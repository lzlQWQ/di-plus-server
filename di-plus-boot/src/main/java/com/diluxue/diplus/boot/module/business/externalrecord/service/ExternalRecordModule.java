package com.diluxue.diplus.boot.module.business.externalrecord.service;

import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import java.util.ArrayList;
import java.util.List;

/**
 * 外部已办共用模块白名单，供授权目录和业务服务同时使用。
 *
 * @author lzl
 * @since 2026/12/30
 */
public record ExternalRecordModule(String name, String title, String group, List<String> queryPermissions,
                                   DataScopeTypeEnum scope) {

    /** 启动时一次生成，外部已办登记不改变原生页面可编辑性或其他应用授权。 */
    private static final List<ExternalRecordModule> MODULES = build();

    /** @return 不可修改的模块目录，查询权限按全部满足处理 */
    public static List<ExternalRecordModule> values() {
        return MODULES;
    }

    /**
     * 步骤一 -> 复用原生页面声明 -> 步骤二 -> 补齐未接入页面设计的业务模块。
     * @return 唯一、只读的授权目录
     */
    private static List<ExternalRecordModule> build() {
        var modules = new ArrayList<ExternalRecordModule>();
        for (PageModule page : PageModule.values()) {
            modules.add(new ExternalRecordModule(page.name(), page.title, page.group(),
                    permissions(page), page.scope()));
        }
        // 独立档案按原查询入口声明，客户定价还需款号、价格及客户的查询权限。
        modules.add(new ExternalRecordModule("partnerBank", "银行目录", "往来单位·银行目录",
                List.of("partner:bank:query"), null));
        modules.add(new ExternalRecordModule("partnerFactoryType", "加工类型", "往来单位·加工类型",
                List.of("partner:factoryType:query"), null));
        // 两类收款账户只能登记办结回执。既要有归属档案查询权，也要有对应的账户查询权。
        modules.add(new ExternalRecordModule("partnerFactoryAccount", "加工厂收款账户回执", "往来单位·收款账户",
                List.of("partner:factory:query", "partner:factory:accountQuery"), DataScopeTypeEnum.PARTNER_ACCOUNT_CHANGE));
        modules.add(new ExternalRecordModule("partnerSupplierAccount", "供应商收款账户回执", "往来单位·收款账户",
                List.of("partner:supplier:query", "partner:supplier:accountQuery"), DataScopeTypeEnum.PARTNER_ACCOUNT_CHANGE));
        modules.add(new ExternalRecordModule("productCustomerPrice", "客户及等级价", "客户及等级价",
                List.of("product:item:query", "product:price:query", "customer:archive:query",
                        "product:customerPrice:query"), DataScopeTypeEnum.PRODUCT_ITEM));
        modules.add(new ExternalRecordModule("attendanceSummary", "日月考勤", "日月考勤",
                List.of("attendance:summary:query", "attendance:record:query", "attendance:rule:query"),
                DataScopeTypeEnum.ATTENDANCE_RECORD));
        // 原生选商页面部分报表可单独授权，外部已办只认明确的查询权，不凭任意统计权放行。
        modules.add(new ExternalRecordModule("srmEvidence", "评分证据", "评分证据",
                List.of("srm:evidence:query"), DataScopeTypeEnum.SRM_SCORE));
        modules.add(new ExternalRecordModule("srmIncident", "评估补扫失败组合", "供应商评估待办",
                List.of("srm:incident:query", "srm:review:query", "srm:review:exceptions", "srm:relation:query"),
                DataScopeTypeEnum.SRM_RELATION_CHANGE));
        modules.add(new ExternalRecordModule("srmSelection", "选商监控与等级分布", "选商监控与等级分布",
                List.of("srm:selection:query"), DataScopeTypeEnum.SRM_RELATION_CHANGE));
        // 只登记外部结果，不查询本地仓库、收发流水或月结明细。
        modules.add(new ExternalRecordModule("stockConsume", "易耗品库存台账", "易耗品库存台账",
                List.of("stock:consume:query", "basic:warehouse:query"), null));
        modules.add(new ExternalRecordModule("stockTool", "工具库存台账", "工具库存台账",
                List.of("stock:tool:query", "basic:warehouse:query"), null));
        modules.add(new ExternalRecordModule("stockDeliveryMonth", "送货月结", "送货月结",
                List.of("stock:deliveryMonth:query", "supply:fabricdelivery:query", "supply:accessorydelivery:query"), null));
        modules.add(new ExternalRecordModule("stockMovement", "收发单据分析", "收发单据分析",
                List.of("stock:movement:query"), null));
        return List.copyOf(modules);
    }

    /** @return 是否仅允许收款账户办结回执 */
    public boolean accountReceipt() {
        return name.equals("partnerFactoryAccount") || name.equals("partnerSupplierAccount");
    }

    /**
     * 步骤一 -> 取原模块查询权 -> 步骤二 -> 叠加对应业务列表共同要求的关联查询权限。
     * @param page 已登记的业务页面
     * @return 服务和应用接口目录共用的必需权限
     */
    private static List<String> permissions(PageModule page) {
        String query = page.queryPermission();
        String warehouse = "basic:warehouse:query";
        return switch (page) {
            case productBarcode, productPrice -> List.of(query, "product:item:query");
            case productLabel -> List.of(query, "product:item:query", "product:barcode:query");
            case productPriceRatio -> List.of(query, warehouse, "product:category:query");
            case mpsOrder -> List.of(query, "order:productionorder:query", "product:item:query");
            case orderTrackNote -> List.of(query, "order:productionorder:query");
            case stockMaterialMonthNote -> List.of(query, warehouse, "supply:inbound:inventory");
            case stockMonthNote -> List.of(query, warehouse, "product:item:query", "stock:finished:query");
            case stockWarningNote -> List.of(query, warehouse, "stock:safety:query");
            case supplyInventory, cooperationOutsideNote, financeMonthCost, stockReportNote, stockSummaryNote ->
                    List.of(query, warehouse);
            default -> page.stock() != null ? List.of(query, warehouse) : List.of(query);
        };
    }
}
