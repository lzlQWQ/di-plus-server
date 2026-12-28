package com.diluxue.diplus.boot.module.business.product.item.service;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService.Key;
import com.diluxue.diplus.boot.module.business.automation.service.AutomationService.Option;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemColorEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemSizeEntity;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * 批量补发规格的条码规则。参数只允许从公司目录选择，不接受可执行表达式。
 * @author Codex
 * @since 2026/12/28
 */
@Component
public final class ProductBarcodePolicies implements AutomationService.Policies {
    private static final String GROUP = "货品规格条码";
    public static final Key<Boolean> ENABLED = Key.flag("skuBarcodeEnabled",GROUP,"按组合生成条码",
            "关闭时按统一编号发号。开启后仅处理新生成且未手填条码的规格，保留原条码、子款号与已审核资料");
    public static final Key<String> RULE = Key.choice("skuBarcodeRule",GROUP,"组合规则",
            "客户款号取启用主客户关联。品牌规则要求分品牌。色序取款色排序号。缺项、重码或超过 64 字符时整批取消",
            List.of(new Option("1","款号 + 色号 + 码号"),
                    new Option("2","款号 + 色名 + 码号"),
                    new Option("3","款号 + 色号 + 码号 + 品牌编码"),
                    new Option("4","客户款号 + 色号 + 码号"),
                    new Option("5","款号 + 色号 + 码名"),
                    new Option("6","款号 + 色号 + 码名（可分隔）"),
                    new Option("7","款号 + 色号 + 码号（可分隔）"),
                    new Option("8","款号 + 色序 + 码号（可分隔）"),
                    new Option("9","款号 + 色序 + 码名（可分隔）"),
                    new Option("10","款号 + 色名 + 码名（可分隔）"),
                    new Option("11","客户款号 + 码号（仅单色款）")));
    public static final Key<String> SEPARATOR = Key.choice("skuSeparator",GROUP,"组合分隔符",
            "仅可分隔的五种组合使用，其他组合直接拼接",
            List.of(new Option("none","不分隔"),new Option("-","短横线 -"),new Option("_","下划线 _"),
                    new Option(".","点号 ."),new Option("/","斜杠 /"),new Option("+","加号 +"),
                    new Option("#","井号 #"),new Option("*","星号 *")));

    @Override
    public List<Key<?>> keys() {
        return List.of(ENABLED,RULE,SEPARATOR);
    }

    /** 执行流程：按白名单选择已授权来源 -> 拼接有效分段 -> 按规格条码容量限制校验。 */
    public static String compose(String rule, String separator, String code, String customerCode,
                                 ProductItemColorEntity color, ProductItemSizeEntity size, String brandCode) {
        String value = switch (rule) {
            case "1" -> token(code) + token(color.getCode()) + token(size.getCode());
            case "2" -> token(code) + token(color.getName()) + token(size.getCode());
            case "3" -> token(code) + token(color.getCode()) + token(size.getCode()) + token(brandCode);
            case "4" -> token(customerCode) + token(color.getCode()) + token(size.getCode());
            case "5" -> token(code) + token(color.getCode()) + token(size.getName());
            case "6", "7", "8", "9", "10" -> {
                String colorValue = switch (rule) {
                    case "8", "9" -> color.getSortOrder() == null ? null : color.getSortOrder().toString();
                    case "10" -> color.getName();
                    default -> color.getCode();
                };
                String sizeValue = "7".equals(rule) || "8".equals(rule) ? size.getCode() : size.getName();
                yield String.join("none".equals(separator) ? "" : separator,token(code),token(colorValue),token(sizeValue));
            }
            case "11" -> token(customerCode) + token(size.getCode());
            default -> throw new BusinessException(UserErrorCode.PARAM_ERROR,"条码生成规则未登记");
        };
        if (value.length() > 64) throw new BusinessException(UserErrorCode.PARAM_ERROR,"组合条码超过 64 字符，请调整规则或手填条码");
        return value;
    }

    /** 缺少来源时整批拒绝，避免生成缺段或带有 null 字样的条码。 */
    private static String token(String value) {
        if (value == null || value.isBlank()) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR,"条码所需的款号、颜色、尺码、品牌或客户款号未填写");
        }
        return value.strip();
    }
}
