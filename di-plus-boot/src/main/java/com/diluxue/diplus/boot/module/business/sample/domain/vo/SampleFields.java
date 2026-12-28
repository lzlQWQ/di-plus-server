package com.diluxue.diplus.boot.module.business.sample.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;

/** 各入口独立区分查阅、修改和新增填写；行内属性与单头共用所属单据字段目录。 */
public final class SampleFields {
    private SampleFields() {}

    /** 报价单可授权列。 */
    @FieldResource(value = "sampleQuote", name = "报价单", purpose = FieldResource.Purpose.OUTPUT)
    public static class Quote {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单号", editable = false, order = 1)
        private Boolean number;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
        private Boolean status;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 3)
        private Boolean createTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 4)
        private Boolean updateTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "金额", editable = false, order = 5)
        private Boolean amount;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "行金额", editable = false, order = 6)
        private Boolean lineAmount;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 7)
        private Boolean date;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款号", editable = true, order = 8)
        private Boolean styleId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "客户", editable = true, order = 9)
        private Boolean customerId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "加工费", editable = true, order = 10)
        private Boolean laborCost;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "其他费用", editable = true, order = 11)
        private Boolean otherCost;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "利润率（%）", editable = true, order = 12)
        private Boolean profitRate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 13)
        private Boolean remark;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细", editable = true, order = 14)
        private Boolean lines;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "面辅料", editable = true, order = 15)
        private Boolean materialId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格", editable = true, order = 16)
        private Boolean spec;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 17)
        private Boolean quantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单价", editable = true, order = 18)
        private Boolean price;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细备注", editable = true, order = 19)
        private Boolean lineRemark;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "报价款色", editable = true, order = 20)
        private Boolean color;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "报价款码", editable = true, order = 21)
        private Boolean size;
    }

    /** 报价单·新增可授权列。 */
    @FieldResource(value = "sampleQuoteCreate", name = "报价单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class QuoteCreate {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 1)
        private Boolean date;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款号", editable = true, order = 2)
        private Boolean styleId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "客户", editable = true, order = 3)
        private Boolean customerId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "加工费", editable = true, order = 4)
        private Boolean laborCost;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "其他费用", editable = true, order = 5)
        private Boolean otherCost;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "利润率（%）", editable = true, order = 6)
        private Boolean profitRate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 7)
        private Boolean remark;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细", editable = true, order = 8)
        private Boolean lines;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "面辅料", editable = true, order = 9)
        private Boolean materialId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格", editable = true, order = 10)
        private Boolean spec;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 11)
        private Boolean quantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单价", editable = true, order = 12)
        private Boolean price;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细备注", editable = true, order = 13)
        private Boolean lineRemark;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "报价款色", editable = true, order = 14)
        private Boolean color;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "报价款码", editable = true, order = 15)
        private Boolean size;
    }

    /** 样品订单可授权列。 */
    @FieldResource(value = "sampleOrder", name = "样品订单", purpose = FieldResource.Purpose.OUTPUT)
    public static class Order {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "样衣逐件码", editable = false, order = 16)
        private Boolean pieceCode;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单号", editable = false, order = 1)
        private Boolean number;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
        private Boolean status;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 3)
        private Boolean createTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 4)
        private Boolean updateTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 5)
        private Boolean date;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款号", editable = true, order = 6)
        private Boolean styleId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "客户", editable = true, order = 7)
        private Boolean customerId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "到期日", editable = true, order = 8)
        private Boolean dueDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "样品类型", editable = true, order = 9)
        private Boolean sampleType;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 10)
        private Boolean remark;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细", editable = true, order = 11)
        private Boolean lines;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色", editable = true, order = 12)
        private Boolean color;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺码", editable = true, order = 13)
        private Boolean size;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 14)
        private Boolean quantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细备注", editable = true, order = 15)
        private Boolean lineRemark;
    }

    /** 样品订单·新增可授权列。 */
    @FieldResource(value = "sampleOrderCreate", name = "样品订单·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class OrderCreate {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 1)
        private Boolean date;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款号", editable = true, order = 2)
        private Boolean styleId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "客户", editable = true, order = 3)
        private Boolean customerId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "到期日", editable = true, order = 4)
        private Boolean dueDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "样品类型", editable = true, order = 5)
        private Boolean sampleType;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 6)
        private Boolean remark;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细", editable = true, order = 7)
        private Boolean lines;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色", editable = true, order = 8)
        private Boolean color;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺码", editable = true, order = 9)
        private Boolean size;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 10)
        private Boolean quantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细备注", editable = true, order = 11)
        private Boolean lineRemark;
    }

    /** 样板排期可授权列。 */
    @FieldResource(value = "sampleSchedule", name = "样板排期", purpose = FieldResource.Purpose.OUTPUT)
    public static class Schedule {
        /** 返修来源评审的查看及修改授权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "返修来源评审", editable = true, order = 15)
        private Boolean repairReviewId;
        /** 返修问题的查看及修改授权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "返修问题", editable = true, order = 16)
        private Boolean repairLineId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单号", editable = false, order = 1)
        private Boolean number;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
        private Boolean status;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 3)
        private Boolean createTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 4)
        private Boolean updateTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 5)
        private Boolean date;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "样品订单", editable = true, order = 6)
        private Boolean sourceId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 7)
        private Boolean remark;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细", editable = true, order = 8)
        private Boolean lines;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "员工", editable = true, order = 9)
        private Boolean employeeId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "样板节点", editable = true, order = 10)
        private Boolean nodeId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开始日期", editable = true, order = 11)
        private Boolean startDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "结束日期", editable = true, order = 12)
        private Boolean endDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 13)
        private Boolean quantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细备注", editable = true, order = 14)
        private Boolean lineRemark;
    }

    /** 样板排期·新增可授权列。 */
    @FieldResource(value = "sampleScheduleCreate", name = "样板排期·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class ScheduleCreate {
        /** 返修来源评审的新增填写授权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "返修来源评审", editable = true, order = 11)
        private Boolean repairReviewId;
        /** 返修问题的新增填写授权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "返修问题", editable = true, order = 12)
        private Boolean repairLineId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 1)
        private Boolean date;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "样品订单", editable = true, order = 2)
        private Boolean sourceId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 3)
        private Boolean remark;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细", editable = true, order = 4)
        private Boolean lines;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "员工", editable = true, order = 5)
        private Boolean employeeId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "样板节点", editable = true, order = 6)
        private Boolean nodeId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "开始日期", editable = true, order = 7)
        private Boolean startDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "结束日期", editable = true, order = 8)
        private Boolean endDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 9)
        private Boolean quantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细备注", editable = true, order = 10)
        private Boolean lineRemark;
    }

    /** 样衣评审可授权列。 */
    @FieldResource(value = "sampleReview", name = "样衣评审", purpose = FieldResource.Purpose.OUTPUT)
    public static class Review {
        /** 评审图片的查看及修改授权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "评审图片", editable = true, order = 15)
        private Boolean reviewImageId;
        /** 图片横坐标（%）的查看及修改授权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "图片横坐标（%）", editable = true, order = 16)
        private Boolean pointX;
        /** 图片纵坐标（%）的查看及修改授权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "图片纵坐标（%）", editable = true, order = 17)
        private Boolean pointY;
        /** 图片批注的查看及修改授权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "图片批注", editable = true, order = 18)
        private Boolean annotation;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单号", editable = false, order = 1)
        private Boolean number;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
        private Boolean status;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 3)
        private Boolean createTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 4)
        private Boolean updateTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 5)
        private Boolean date;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "样品订单", editable = true, order = 6)
        private Boolean sourceId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "员工", editable = true, order = 7)
        private Boolean employeeId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "评审结论", editable = true, order = 8)
        private Boolean result;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 9)
        private Boolean remark;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细", editable = true, order = 10)
        private Boolean lines;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "部位", editable = true, order = 11)
        private Boolean part;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "问题", editable = true, order = 12)
        private Boolean issue;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "建议", editable = true, order = 13)
        private Boolean suggestion;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细备注", editable = true, order = 14)
        private Boolean lineRemark;
    }

    /** 样衣评审·新增可授权列。 */
    @FieldResource(value = "sampleReviewCreate", name = "样衣评审·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class ReviewCreate {
        /** 评审图片的新增填写授权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "评审图片", editable = true, order = 11)
        private Boolean reviewImageId;
        /** 图片横坐标（%）的新增填写授权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "图片横坐标（%）", editable = true, order = 12)
        private Boolean pointX;
        /** 图片纵坐标（%）的新增填写授权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "图片纵坐标（%）", editable = true, order = 13)
        private Boolean pointY;
        /** 图片批注的新增填写授权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "图片批注", editable = true, order = 14)
        private Boolean annotation;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 1)
        private Boolean date;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "样品订单", editable = true, order = 2)
        private Boolean sourceId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "员工", editable = true, order = 3)
        private Boolean employeeId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "评审结论", editable = true, order = 4)
        private Boolean result;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 5)
        private Boolean remark;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细", editable = true, order = 6)
        private Boolean lines;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "部位", editable = true, order = 7)
        private Boolean part;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "问题", editable = true, order = 8)
        private Boolean issue;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "建议", editable = true, order = 9)
        private Boolean suggestion;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细备注", editable = true, order = 10)
        private Boolean lineRemark;
    }

    /** 样衣借还可授权列。 */
    @FieldResource(value = "sampleLoan", name = "样衣借还", purpose = FieldResource.Purpose.OUTPUT)
    public static class Loan {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "样衣逐件码", editable = true, order = 19)
        private Boolean pieceCode;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单号", editable = false, order = 1)
        private Boolean number;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
        private Boolean status;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 3)
        private Boolean createTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 4)
        private Boolean updateTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "归还日期", editable = false, order = 5)
        private Boolean returnDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 6)
        private Boolean date;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "样品订单", editable = true, order = 7)
        private Boolean sourceId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "员工", editable = true, order = 8)
        private Boolean employeeId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "到期日", editable = true, order = 9)
        private Boolean dueDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 10)
        private Boolean remark;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细", editable = true, order = 11)
        private Boolean lines;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色", editable = true, order = 12)
        private Boolean color;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺码", editable = true, order = 13)
        private Boolean size;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 14)
        private Boolean quantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细备注", editable = true, order = 15)
        private Boolean lineRemark;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "累计归还", editable = false, order = 16)
        private Boolean returnedQuantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尚未归还", editable = false, order = 17)
        private Boolean remainingQuantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "本次归还", editable = false, order = 18)
        private Boolean returnQuantity;
    }

    /** 样衣借还·新增可授权列。 */
    @FieldResource(value = "sampleLoanCreate", name = "样衣借还·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class LoanCreate {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "样衣逐件码", editable = true, order = 12)
        private Boolean pieceCode;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 1)
        private Boolean date;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "样品订单", editable = true, order = 2)
        private Boolean sourceId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "员工", editable = true, order = 3)
        private Boolean employeeId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "到期日", editable = true, order = 4)
        private Boolean dueDate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 5)
        private Boolean remark;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细", editable = true, order = 6)
        private Boolean lines;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "颜色", editable = true, order = 7)
        private Boolean color;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺码", editable = true, order = 8)
        private Boolean size;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 9)
        private Boolean quantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细备注", editable = true, order = 10)
        private Boolean lineRemark;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "本次归还", editable = true, order = 11)
        private Boolean returnQuantity;
    }

    /** 样板生产进度可授权列。 */
    @FieldResource(value = "sampleProgress", name = "样板生产进度", purpose = FieldResource.Purpose.OUTPUT)
    public static class Progress {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单号", editable = false, order = 1)
        private Boolean number;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
        private Boolean status;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 3)
        private Boolean createTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 4)
        private Boolean updateTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 5)
        private Boolean date;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "样品订单", editable = true, order = 6)
        private Boolean sourceId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 7)
        private Boolean remark;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细", editable = true, order = 8)
        private Boolean lines;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "样板节点", editable = true, order = 9)
        private Boolean nodeId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "员工", editable = true, order = 10)
        private Boolean employeeId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 11)
        private Boolean quantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "进度（%）", editable = true, order = 12)
        private Boolean progress;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细备注", editable = true, order = 13)
        private Boolean lineRemark;
    }

    /** 样板生产进度·新增可授权列。 */
    @FieldResource(value = "sampleProgressCreate", name = "样板生产进度·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class ProgressCreate {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 1)
        private Boolean date;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "样品订单", editable = true, order = 2)
        private Boolean sourceId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 3)
        private Boolean remark;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细", editable = true, order = 4)
        private Boolean lines;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "样板节点", editable = true, order = 5)
        private Boolean nodeId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "员工", editable = true, order = 6)
        private Boolean employeeId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 7)
        private Boolean quantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "进度（%）", editable = true, order = 8)
        private Boolean progress;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细备注", editable = true, order = 9)
        private Boolean lineRemark;
    }

    /** 样衣产能登记可授权列。 */
    @FieldResource(value = "sampleCapacity", name = "样衣产能登记", purpose = FieldResource.Purpose.OUTPUT)
    public static class Capacity {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单号", editable = false, order = 1)
        private Boolean number;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
        private Boolean status;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 3)
        private Boolean createTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 4)
        private Boolean updateTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 5)
        private Boolean date;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "样品订单", editable = true, order = 6)
        private Boolean sourceId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 7)
        private Boolean remark;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细", editable = true, order = 8)
        private Boolean lines;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "员工", editable = true, order = 9)
        private Boolean employeeId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工时", editable = true, order = 10)
        private Boolean hours;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 11)
        private Boolean quantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细备注", editable = true, order = 12)
        private Boolean lineRemark;
    }

    /** 样衣产能登记·新增可授权列。 */
    @FieldResource(value = "sampleCapacityCreate", name = "样衣产能登记·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class CapacityCreate {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 1)
        private Boolean date;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "样品订单", editable = true, order = 2)
        private Boolean sourceId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 3)
        private Boolean remark;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细", editable = true, order = 4)
        private Boolean lines;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "员工", editable = true, order = 5)
        private Boolean employeeId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工时", editable = true, order = 6)
        private Boolean hours;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 7)
        private Boolean quantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细备注", editable = true, order = 8)
        private Boolean lineRemark;
    }

    /** 样衣工工资可授权列。 */
    @FieldResource(value = "sampleWage", name = "样衣工工资", purpose = FieldResource.Purpose.OUTPUT)
    public static class Wage {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单号", editable = false, order = 1)
        private Boolean number;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 2)
        private Boolean status;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 3)
        private Boolean createTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 4)
        private Boolean updateTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "金额", editable = false, order = 5)
        private Boolean amount;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "行金额", editable = false, order = 6)
        private Boolean lineAmount;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 7)
        private Boolean date;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "员工", editable = true, order = 8)
        private Boolean employeeId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 9)
        private Boolean remark;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细", editable = true, order = 10)
        private Boolean lines;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "样品订单", editable = true, order = 11)
        private Boolean sourceId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工作内容", editable = true, order = 12)
        private Boolean workName;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计件来源行", editable = true, order = 17)
        private Boolean workLineId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 13)
        private Boolean quantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单价", editable = true, order = 14)
        private Boolean price;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细备注", editable = true, order = 15)
        private Boolean lineRemark;
    }

    /** 样衣工工资·新增可授权列。 */
    @FieldResource(value = "sampleWageCreate", name = "样衣工工资·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class WageCreate {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "业务日期", editable = true, order = 1)
        private Boolean date;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "员工", editable = true, order = 2)
        private Boolean employeeId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "备注", editable = true, order = 3)
        private Boolean remark;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细", editable = true, order = 4)
        private Boolean lines;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "样品订单", editable = true, order = 5)
        private Boolean sourceId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工作内容", editable = true, order = 6)
        private Boolean workName;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计件来源行", editable = true, order = 10)
        private Boolean workLineId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "数量", editable = true, order = 7)
        private Boolean quantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单价", editable = true, order = 8)
        private Boolean price;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细备注", editable = true, order = 9)
        private Boolean lineRemark;
    }
}
