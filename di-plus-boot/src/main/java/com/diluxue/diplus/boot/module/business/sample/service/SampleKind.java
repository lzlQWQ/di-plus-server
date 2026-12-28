package com.diluxue.diplus.boot.module.business.sample.service;

import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import java.util.List;
import java.util.Locale;

/** 样衣入口的白名单，同时限定字段注册、业务操作及可写字段。 */
public enum SampleKind {
    quote("报价单", "sampleQuote", "date styleId customerId color size laborCost otherCost profitRate remark",
            "materialId spec quantity price lineRemark", "date styleId materialId quantity price"),
    order("样品订单", "sampleOrder", "date styleId customerId dueDate sampleType remark",
            "color size quantity lineRemark", "date styleId customerId dueDate sampleType color size quantity"),
    schedule("样板排期", "sampleSchedule", "date sourceId repairReviewId remark",
            "employeeId nodeId repairLineId startDate endDate quantity lineRemark", "date sourceId employeeId nodeId startDate endDate quantity"),
    review("样衣评审", "sampleReview", "date sourceId employeeId result remark",
            "part issue suggestion reviewImageId pointX pointY annotation lineRemark", "date sourceId employeeId result part issue"),
    loan("样衣借还", "sampleLoan", "date sourceId employeeId dueDate remark",
            "pieceCode color size quantity lineRemark", "date sourceId employeeId dueDate color size quantity"),
    progress("样板生产进度", "sampleProgress", "date sourceId remark",
            "nodeId employeeId quantity progress lineRemark", "date sourceId nodeId employeeId quantity progress"),
    capacity("样衣产能登记", "sampleCapacity", "date sourceId remark",
            "employeeId hours quantity lineRemark", "date sourceId employeeId hours quantity"),
    wage("样衣工工资", "sampleWage", "date employeeId remark",
            "sourceId workLineId workName quantity price lineRemark", "date employeeId workName quantity price");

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

    /** 给流程接口和开放平台提供同一动作目录。 */
    public List<String> transitions() {
        return this == loan ? List.of("approve", "void", "return") : List.of("approve", "void");
    }
}
