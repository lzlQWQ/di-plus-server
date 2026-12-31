package com.diluxue.diplus.boot.module.business.sample.service;

import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 样衣入口的白名单，同时限定字段注册、业务操作及可写字段。 */
public enum SampleKind {
    quote("报价单", "sampleQuote", "date styleId customerId color size laborCost otherCost profitRate remark",
            "materialId spec quantity lossRate price lineRemark", "date styleId materialId quantity price"),
    order("样品订单", "sampleOrder", "date styleId customerId dueDate sampleType factoryId remark",
            "color size quantity lineRemark", "date styleId customerId dueDate sampleType color size quantity"),
    schedule("样板排期", "sampleSchedule", "date sourceId repairReviewId remark",
            "employeeId nodeId orderLineId repairLineId teamName startDate endDate quantity lineRemark", "date sourceId employeeId nodeId startDate endDate quantity"),
    review("样衣评审", "sampleReview", "date sourceId employeeId result remark",
            "part issue suggestion pieceCode reviewImageId reviewImage2Id reviewImage3Id reviewImage4Id pointX pointY annotation lineRemark",
            "date sourceId employeeId result part issue"),
    loan("样衣借还", "sampleLoan", "date sourceId employeeId dueDate remark",
            "pieceCode color size quantity lineRemark", "date sourceId employeeId dueDate color size quantity"),
    progress("样板生产进度", "sampleProgress", "date sourceId remark",
            "nodeId employeeId orderLineId scheduleLineId quantity progress workCode lineRemark", "date sourceId nodeId employeeId quantity progress"),
    capacity("样衣产能登记", "sampleCapacity", "date sourceId remark",
            "employeeId orderLineId scheduleLineId hours quantity workCode lineRemark", "date sourceId employeeId hours quantity"),
    wage("样衣工工资", "sampleWage", "date employeeId remark",
            "sourceId workLineId workName quantity price workCode lineRemark", "date employeeId workName quantity price");

    /** 业务中文标题和权限资源。 */
    public final String title, resource, permission;
    /** 业务范围与自动单号独立登记。 */
    public final DataScopeTypeEnum scope;
    public final BizOrderTypeEnum number;
    /** 可编辑头、行和不可取消的必填字段。 */
    public final List<String> headers, columns, required;

    /** 每个入口按自身权限、范围及单号枚举隔离。 */
    SampleKind(String title, String resource, String headers, String columns, String required) {
        this.title = title;
        this.resource = resource;
        permission = "sample:" + name() + ":";
        String key = "SAMPLE_" + name().toUpperCase(Locale.ROOT);
        scope = DataScopeTypeEnum.valueOf(key);
        number = BizOrderTypeEnum.valueOf(key);
        this.headers = List.of(headers.split(" "));
        this.columns = List.of(columns.split(" "));
        this.required = List.of(required.split(" "));
    }

    /** 独立附属页签的行字段白名单，原款色件数仍仅存于 lines。 */
    public java.util.Map<String,List<String>> sections() {
        return switch(this) {
            case quote -> Map.of(
                    "schemes",List.of("schemeName currency exchangeRate projectQty lineRemark".split(" ")),
                    "crafts",List.of("operationName part hours quantity price lineRemark".split(" ")),
                    "pictures",List.of("photoId photoCaption lineRemark".split(" ")));
            case order -> Map.of(
                    "materials",List.of("materialId quantity spec usageName lossRate lineRemark".split(" ")),
                    "crafts",List.of("operationName part employeeId hours price lineRemark".split(" ")),
                    "measurements",List.of("measurePart measureSize standardValue actualValue tolerance lineRemark".split(" ")),
                    "packaging",List.of("packName packQuantity packUnit lineRemark".split(" ")),
                    "pictures",List.of("photoId photoCaption lineRemark".split(" ")));
            case review -> Map.of(
                    "experiments",List.of("testPart testColor experimentName verifyDuration verifyFrequency verifyResult handleScheme handleResult failureReason responsibilityOwner lineRemark".split(" ")));
            default -> Map.of();
        };
    }

    /** 有行才核对本组必填项。 */
    public List<String> requiredIn(String group) {
        return switch(group) {
            case "schemes" -> List.of("schemeName currency exchangeRate projectQty".split(" "));
            case "materials" -> List.of("materialId quantity".split(" "));
            case "crafts" -> List.of("operationName".split(" "));
            case "measurements" -> List.of("measurePart measureSize standardValue".split(" "));
            case "packaging" -> List.of("packName packQuantity".split(" "));
            case "pictures" -> List.of("photoId".split(" "));
            case "experiments" -> List.of("experimentName verifyResult".split(" "));
            default -> List.of();
        };
    }

    /** 给流程接口和开放平台提供同一动作目录。 */
    public List<String> transitions() {
        return switch(this) {
            case quote -> List.of("approve","revoke","void","finance","unfinance","sign","unsign");
            case loan -> List.of("approve","revoke","void","return");
            case order -> List.of("approve","revoke","void","finance","unfinance","sendFactory","cancelFactory");
            case review -> List.of("approve","revoke","void","reconsider");
            case progress -> List.of("approve","revoke","void","close","reopen");
            default -> List.of("approve","revoke","void");
        };
    }
}
