package com.diluxue.diplus.boot.module.business.material.pricing.service;

import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService.Key;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import org.springframework.stereotype.Component;

/** 阶梯损耗口径仅影响试算与新增用料。 */
@Component
public final class PricingPolicies implements AutomationService.Policies {
    static final Key<Boolean> RANGE = Key.flag("mateLossRange", "阶梯损耗与采购价", "启用区间损耗",
            "生产损耗按件数大于起点且不超过终点匹配，支持固定量与分类继承。关闭时只用原有含下限的物料损耗率。");

    static final Key<Boolean> DEFAULT_PRICE = Key.flag("purchaseDefaultPrice", "阶梯损耗与采购价", "采购转入时使用默认单价",
            "申购或生产用料转入的空价采购行自动带入已审核的供应商阶梯价，已填单价及已保存行不回刷。");

    static final Key<Boolean> SUBMIT = Key.flag("wmsPriceSubmit", "阶梯损耗与采购价", "询报价审核前须提交",
            "采购价草稿须先提交才能审核。撤回后可继续修改，损耗规则不受影响。");
    static final Key<Boolean> FINANCE = Key.flag("matePriceCheckUseFinanceCheck", "阶梯损耗与采购价", "询报价须财审",
            "已行审采购价须完成财审后才能生效，已生效价格保持原状态。");
    static final Key<Boolean> MANUAL = Key.flag("wmsMatePriceCheckSync", "阶梯损耗与采购价", "采购价单独同步",
            "行审或财审后先保留待同步状态，手工同步后方可作为供应商阶梯价。");

    /** 以落库状态决定可逆路径。历史已审价不受后来开启财审影响。 */
    record Review(boolean submit, boolean finance, boolean manual) {
        Map<String, String> transitions(String status, boolean price) {
            var result = new LinkedHashMap<String, String>();
            if (!price) {
                if ("DRAFT".equals(status)) result.put("approve", "APPROVED");
                return result;
            }
            switch (status) {
                case "DRAFT", "SUBMITTED" -> {
                    boolean draft = status.equals("DRAFT");
                    if (draft && submit) result.put("submit", "SUBMITTED");
                    else result.put("approve", finance ? "REVIEWED" : manual ? "WAIT_SYNC" : "APPROVED");
                    if (!draft) result.put("withdraw", "DRAFT");
                }
                case "REVIEWED" -> {
                    result.put("finance", manual ? "FIN_WAIT" : "FINANCED");
                    result.put("unapprove", "DRAFT");
                }
                case "WAIT_SYNC" -> {
                    if (!finance) result.put("sync", "APPROVED");
                    result.put("unapprove", "DRAFT");
                }
                case "FIN_WAIT" -> {
                    result.put("sync", "FINANCED");
                    result.put("unfinance", "REVIEWED");
                }
                case "APPROVED" -> {
                    result.put("unapprove", "DRAFT");
                    if (manual) result.put("unsync", "WAIT_SYNC");
                }
                case "FINANCED" -> {
                    result.put("unfinance", "REVIEWED");
                    if (manual) result.put("unsync", "FIN_WAIT");
                }
                default -> { }
            }
            return result;
        }
    }

    @Override
    public List<Key<?>> keys() {
        return List.of(RANGE, DEFAULT_PRICE, SUBMIT, FINANCE, MANUAL);
    }
}
