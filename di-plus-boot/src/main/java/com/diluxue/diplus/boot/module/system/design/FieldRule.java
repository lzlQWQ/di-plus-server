package com.diluxue.diplus.boot.module.system.design;

import com.google.re2j.Pattern;
import com.google.re2j.PatternSyntaxException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Set;
import static com.diluxue.diplus.boot.module.system.design.PageDesignService.Kind;
import static com.diluxue.diplus.boot.module.system.design.PageDesignService.check;

/** 公司附加值约束。配置保存在页面版本中，空值由原有必填规则独立处理。 */
public record FieldRule(Kind kind, String min, String max, Integer scale, String pattern,
                        String message, Boolean serverValidate) {
    public FieldRule {
        min=trim(min);
        max=trim(max);
        pattern=pattern==null || pattern.isBlank() ? null : pattern;
        message=trim(message);
        serverValidate=!Boolean.FALSE.equals(serverValidate);
    }

    private static String trim(String value) {
        return value==null || value.isBlank() ? null : value.strip();
    }

    /** 仅接收已登记可编辑主字段。关联主键、枚举开关与集合不解释成普通文本。 */
    static Kind mainKind(String key) {
        // 图片主键、枚举和关联对象按业务校验。允许配置必填，但不对上传结果或内部编码套用文本正则。
        if (key.endsWith("Id") || Set.of("productionType","imageIds","attachmentIds","colors",
                "imageFileId1","imageFileId2","defectImages","deliveryImages","inspectionStage","customerIds","sourceType").contains(key)) return null;
        return switch (key) {
            case "productYear","tagPrice","outPrice","costPrice","processingPrice","developmentPrice","bulkPrice",
                 "productionMinutes","gramWeight","fabricWidth","shrinkWarp","shrinkWeft","lossRate","purchasePrice",
                 "netPrice","minOrder","leadDays","safetyStock","exchangeRate","taxRate","actualTaxRate","cycleDays",
                 "laborCost","otherCost","profitRate","extraFee","grossWeight","netWeight","giftQuantity",
                 "minorQty","majorQty","markerLength","layers","ratio","bundleSize","actualQty" -> Kind.NUMBER;
            case "cutDate","exFactoryDate","plannedOfflineDate","shipDate","extendedDate","payDate","dueDate","validTo" -> Kind.DATE;
            default -> Kind.TEXT;
        };
    }

    /** 发布前验证类型、上下界、精度与正则语法，关闭服务端值校验仍须提交有效配置。 */
    void verify(Kind expected, String name) {
        verify(expected,name,10000);
    }

    void verify(Kind expected, String name, int textLimit) {
        String label="「"+name+"」";
        check(kind!=null && kind==expected && kind!=Kind.SINGLE && kind!=Kind.USER,label+"不支持此校验类型");
        check(message==null || message.length()<=100 && message.chars().noneMatch(Character::isISOControl),label+"提示最多 100 字且不能换行");
        check(min!=null || max!=null || scale!=null || pattern!=null,label+"请至少设置一项规则");
        check(scale==null || kind==Kind.NUMBER && scale>=0 && scale<=12,label+"小数位须为 0 至 12 的整数");
        if (pattern!=null) {
            check(kind==Kind.TEXT && pattern.length()<=200,label+"仅文本支持最长 200 字符的正则");
            try { Pattern.compile(pattern); }
            catch (PatternSyntaxException e) { check(false,label+"正则无效，请使用 RE2 语法"); }
        }
        for (String bound:new String[]{min,max}) {
            if (bound==null) continue;
            switch(kind) {
                case NUMBER -> check(bound.matches("-?[0-9]{1,20}(\\.[0-9]{1,12})?"),label+"上下限最多 20 位整数、12 位小数");
                case DATE -> PageDesignService.canonical(Kind.DATE,bound);
                default -> check(bound.matches("[0-9]{1,5}") && Integer.parseInt(bound)<=(kind==Kind.MULTI ? 100 : textLimit),
                        label+"长度或选项数超出范围");
            }
        }
        check(min==null || max==null || compare(min,max)<=0,label+"下限不能大于上限");
        if (max!=null && (kind==Kind.TEXT || kind==Kind.MULTI))
            check(Integer.parseInt(max)>0,label+"上限至少为 1");
        if (min!=null && max!=null && scale!=null)
            check(new BigDecimal(min).setScale(scale,RoundingMode.CEILING).compareTo(new BigDecimal(max))<=0,
                    label+"当前范围内没有符合小数位要求的数值");
    }

    private int compare(String left,String right) {
        return kind==Kind.DATE ? left.compareTo(right) : new BigDecimal(left).compareTo(new BigDecimal(right));
    }

    /** 不在错误或日志中回显原始输入。数值始终以十进制比较，不计无效尾零。 */
    void validate(List<String> values, String name) {
        if (!serverValidate || values.isEmpty()) return;
        String value=values.getFirst().strip();
        String quantity=switch(kind) {
            case TEXT -> Integer.toString(value.codePointCount(0,value.length()));
            case MULTI -> Integer.toString(values.size());
            default -> value;
        };
        String unit=switch(kind) {
            case TEXT -> "字符数";
            case MULTI -> "选项数";
            case DATE -> "日期";
            default -> "数值";
        };
        if(min!=null && compare(quantity,min)<0) reject(name,unit+"不能小于 "+min);
        if(max!=null && compare(quantity,max)>0) reject(name,unit+"不能大于 "+max);
        if(scale!=null && new BigDecimal(value).stripTrailingZeros().scale()>scale) reject(name,"最多保留 "+scale+" 位小数");
        if(pattern!=null && !Pattern.compile(pattern).matcher(value).matches()) reject(name,"格式不符合要求");
    }

    private void reject(String name,String reason) {
        check(false,name+"，"+(message==null ? reason : message));
    }
}
