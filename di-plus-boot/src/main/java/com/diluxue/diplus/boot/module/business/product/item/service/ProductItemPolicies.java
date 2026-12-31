package com.diluxue.diplus.boot.module.business.product.item.service;

import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService.Key;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService.Option;
import com.diluxue.diplus.boot.module.business.order.service.impl.OrderBomPolicies;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * 款号和用料公司级策略。未开启时保留已有录入和编码规则。
 *
 * @author lhm
 * @since 2026/12/28
 */
@Component
public final class ProductItemPolicies implements AutomationService.Policies {
    private static final String STYLE = "款号档案";
    private static final String BOM = "款号用料";
    /** 下单许可独立于启停、报价审核和下单后的用料锁定。 */
    public static final Key<Boolean> ITEM_ORDERS = Key.flag("itemOrders", STYLE, "下单前检查款号许可",
            "新建生产、样品或销售订单，以及增行或换款时，款号须已允许下单。样品订单按单头款号检查");
    /** 只豁免样品订单本身，样品转生产仍须满足生产订单规则。 */
    static final Key<Boolean> APS_ORDERS = Key.flag("apsOrders", STYLE, "样品订单免查款号许可",
            "未允许下单的款号也可下样品订单，转生产时仍检查许可").requires(ITEM_ORDERS);
    /** 不放宽销售转产、生产通知转产和审核自动转产。 */
    static final Key<Boolean> IMS_ORDERS = Key.flag("imsOrders", STYLE, "销售订单免查款号许可",
            "未允许下单的款号也可下销售订单，手动或自动转生产时仍检查许可").requires(ITEM_ORDERS);
    /** 仅对独立款号申请生成的款号生效，历史送审不补单。 */
    public static final Key<Boolean> QUOTATION = Key.flag("applicationQuoteOnSubmit", STYLE, "申请款送审自动生成报价草稿",
            "按送审客户、款号单耗和采购价快照生成草稿。多组款色尺码、单位不一致或缺价时整批退回。撤回送审前须先作废关联报价");
    static final Key<Boolean> LEAF = Key.flag("baItemCategoryControl", STYLE, "限选末级分类", "新建、恢复或变更分类时须选择无下级的分类");
    static final Key<Boolean> CUSTOMER = Key.flag("customerItemRepetition", STYLE, "客户款号不可重复", "同一公司内所有在用客户关系的非空客户款号不得重复");
    static final Key<Boolean> DESIGN = Key.flag("designNoNotRepetition", STYLE, "设计款号不可重复", "同一公司内去除空白后校验非空设计款号");
    static final Key<Boolean> NAME = Key.flag("autoGenItemName", STYLE, "自动生成款名", "新增未填写款名时按下列三段及流水位数组合，手填优先");
    static final List<Key<String>> PARTS = List.of(part(1), part(2), part(3));
    static final List<Key<BigDecimal>> WIDTHS = List.of(width(1), width(2), width(3));
    static final Key<BigDecimal> SERIAL = Key.decimal("itemNameGenDigit4", STYLE, "款名流水位数",
            "按前缀连续编号，位数不足左补零，填 0 只拼接前三段", BigDecimal.valueOf(4)).range("0", "18", "0");
    static final Key<Boolean> FROZEN = Key.flag("itemBomModifyAfterQuote", BOM, "下单后锁定用料", "生产订单或制单已引用时禁止更改款号用料、同步快照和修改配色分码");
    static final Key<BigDecimal> FABRIC = Key.decimal("fabricMaxWasteRate", BOM, "面料损耗率上限（%）",
            "款号用料及配色分码适用，填 0 不限制", BigDecimal.ZERO).range("0", "100", "8").zeroDisables();
    static final Key<BigDecimal> ACCESSORY = Key.decimal("accessMaxWasteRate", BOM, "辅料损耗率上限（%）",
            "款号用料及配色分码适用，填 0 不限制", BigDecimal.ZERO).range("0", "100", "8").zeroDisables();
    static final Key<Boolean> SIZES = Key.flag("mateBomSaveDefaultSizeQty", BOM, "新增用料默认分码",
            "空白单耗取本款最近已审核报价的同物料合计，按启用款码写入配色分码，已填单耗优先");
    public static final Key<Boolean> CONFIRM = Key.flag("orderBomConfirmState", BOM, "新增用料自动确认",
            "仅确认款号和生产单本次新增的用料，须同时启用备料确认并具备对应确认权限").requires(OrderBomPolicies.CONFIRM);

    /** 沿用原系统拼接枚举，未选择的段不参与补位。 */
    private static Key<String> part(int index) {
        return Key.choice("itemNameGenType" + index, STYLE, "款名第" + index + "段", "按顺序拼接，未选段略过",
                List.of(new Option("0", "不使用"), new Option("1", "分类名称"),
                        new Option("2", "性别"), new Option("3", "上级分类名称")));
    }

    /** 各段按字符数截取右侧，0 表示保留全长。 */
    private static Key<BigDecimal> width(int index) {
        return Key.decimal("itemNameGenDigit" + index, STYLE, "款名第" + index + "段位数",
                "超出取右侧，不足左补零，填 0 保留原值", BigDecimal.ZERO).range("0", "160", "0");
    }

    @Override
    public List<Key<?>> keys() {
        return List.of(LEAF, CUSTOMER, DESIGN, NAME, PARTS.get(0), WIDTHS.get(0), PARTS.get(1), WIDTHS.get(1),
                PARTS.get(2), WIDTHS.get(2), SERIAL, ITEM_ORDERS, APS_ORDERS, IMS_ORDERS,
                FROZEN, FABRIC, ACCESSORY, SIZES, CONFIRM, QUOTATION);
    }
}
