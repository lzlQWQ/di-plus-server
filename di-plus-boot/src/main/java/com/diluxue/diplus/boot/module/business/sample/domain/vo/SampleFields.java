package com.diluxue.diplus.boot.module.business.sample.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;

/** 各入口独立区分查阅、修改和新增填写；行内属性与单头共用所属单据字段目录。 */
public final class SampleFields {
    private SampleFields() {}

    /** 报价单可授权列。 */
    @FieldResource(value = "sampleQuote", name = "报价单", purpose = FieldResource.Purpose.OUTPUT)
    public static class Quote {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "追加损耗率（%）", editable = true, order = 22)
        private Boolean lossRate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "币种方案", editable = true, order = 23)
        private Boolean schemes;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "方案名称", editable = true, order = 24)
        private Boolean schemeName;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "币种", editable = true, order = 25)
        private Boolean currency;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "人民币汇率", editable = true, order = 26)
        private Boolean exchangeRate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "报价件数", editable = true, order = 27)
        private Boolean projectQty;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "报价工序", editable = true, order = 28)
        private Boolean crafts;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工序名称", editable = true, order = 29)
        private Boolean operationName;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "部位", editable = true, order = 30)
        private Boolean part;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工时", editable = true, order = 31)
        private Boolean hours;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "特殊工艺图", editable = true, order = 32)
        private Boolean pictures;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工艺图片", editable = true, order = 33)
        private Boolean photoId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "图片说明", editable = true, order = 34)
        private Boolean photoCaption;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "财审时间", editable = false, order = 35)
        private Boolean financeTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "签名时间", editable = false, order = 36)
        private Boolean signedAt;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "签名人", editable = false, order = 37)
        private Boolean signedName;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "利润额（元）", editable = false, order = 38)
        private Boolean profitAmount;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "外币单价", editable = false, order = 39)
        private Boolean schemePrice;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "外币总额", editable = false, order = 40)
        private Boolean schemeTotal;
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
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "追加损耗率（%）", editable = true, order = 22)
        private Boolean lossRate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "币种方案", editable = true, order = 23)
        private Boolean schemes;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "方案名称", editable = true, order = 24)
        private Boolean schemeName;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "币种", editable = true, order = 25)
        private Boolean currency;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "人民币汇率", editable = true, order = 26)
        private Boolean exchangeRate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "报价件数", editable = true, order = 27)
        private Boolean projectQty;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "报价工序", editable = true, order = 28)
        private Boolean crafts;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工序名称", editable = true, order = 29)
        private Boolean operationName;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "部位", editable = true, order = 30)
        private Boolean part;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工时", editable = true, order = 31)
        private Boolean hours;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "特殊工艺图", editable = true, order = 32)
        private Boolean pictures;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工艺图片", editable = true, order = 33)
        private Boolean photoId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "图片说明", editable = true, order = 34)
        private Boolean photoCaption;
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
        /** 样衣仓由实际过账产生，不可事后修改。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "样衣仓", editable = false, order = 81)
        private Boolean stockWarehouseId;
        /** 样衣收发动作由实际过账产生，不可事后修改。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "样衣收发动作", editable = false, order = 82)
        private Boolean stockAction;
        /** 样衣增减件数由实际过账产生，不可事后修改。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "样衣增减件数", editable = false, order = 83)
        private Boolean stockDelta;
        /** 样衣结存由实际过账产生，不可事后修改。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "样衣结存", editable = false, order = 84)
        private Boolean stockBalance;
        /** 样衣过账时间由实际过账产生，不可事后修改。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "样衣过账时间", editable = false, order = 85)
        private Boolean stockTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "样品加工厂", editable = true, order = 80)
        private Boolean factoryId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "模拟送厂时间", editable = false, order = 81)
        private Boolean sentTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "财审时间", editable = false, order = 30)
        private Boolean financeTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "样单用料", editable = true, order = 31)
        private Boolean materials;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "面辅料", editable = true, order = 32)
        private Boolean materialId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格", editable = true, order = 33)
        private Boolean spec;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "用途", editable = true, order = 34)
        private Boolean usageName;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "损耗率（%）", editable = true, order = 35)
        private Boolean lossRate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工序", editable = true, order = 36)
        private Boolean crafts;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工序名称", editable = true, order = 37)
        private Boolean operationName;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "部位", editable = true, order = 38)
        private Boolean part;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "员工", editable = true, order = 39)
        private Boolean employeeId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工时", editable = true, order = 40)
        private Boolean hours;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工价（元）", editable = true, order = 41)
        private Boolean price;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "客户尺寸", editable = true, order = 42)
        private Boolean measurements;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺寸部位", editable = true, order = 43)
        private Boolean measurePart;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺码", editable = true, order = 44)
        private Boolean measureSize;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "标准尺寸", editable = true, order = 45)
        private Boolean standardValue;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实测尺寸", editable = true, order = 46)
        private Boolean actualValue;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "允许偏差", editable = true, order = 47)
        private Boolean tolerance;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "包装", editable = true, order = 48)
        private Boolean packaging;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "包装名称", editable = true, order = 49)
        private Boolean packName;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "包装数量", editable = true, order = 50)
        private Boolean packQuantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "包装单位", editable = true, order = 51)
        private Boolean packUnit;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "样衣图档", editable = true, order = 52)
        private Boolean pictures;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "样衣图片", editable = true, order = 53)
        private Boolean photoId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "图片说明", editable = true, order = 54)
        private Boolean photoCaption;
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
        /** 人工扫码收发、冲销时选择的专仓。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "样衣仓", editable = true, order = 81)
        private Boolean stockWarehouseId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "样品加工厂", editable = true, order = 80)
        private Boolean factoryId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "样单用料", editable = true, order = 30)
        private Boolean materials;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "面辅料", editable = true, order = 31)
        private Boolean materialId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "规格", editable = true, order = 32)
        private Boolean spec;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "用途", editable = true, order = 33)
        private Boolean usageName;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "损耗率（%）", editable = true, order = 34)
        private Boolean lossRate;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工序", editable = true, order = 35)
        private Boolean crafts;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工序名称", editable = true, order = 36)
        private Boolean operationName;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "部位", editable = true, order = 37)
        private Boolean part;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "员工", editable = true, order = 38)
        private Boolean employeeId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工时", editable = true, order = 39)
        private Boolean hours;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "工价（元）", editable = true, order = 40)
        private Boolean price;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "客户尺寸", editable = true, order = 41)
        private Boolean measurements;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺寸部位", editable = true, order = 42)
        private Boolean measurePart;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "尺码", editable = true, order = 43)
        private Boolean measureSize;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "标准尺寸", editable = true, order = 44)
        private Boolean standardValue;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实测尺寸", editable = true, order = 45)
        private Boolean actualValue;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "允许偏差", editable = true, order = 46)
        private Boolean tolerance;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "包装", editable = true, order = 47)
        private Boolean packaging;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "包装名称", editable = true, order = 48)
        private Boolean packName;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "包装数量", editable = true, order = 49)
        private Boolean packQuantity;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "包装单位", editable = true, order = 50)
        private Boolean packUnit;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "样衣图档", editable = true, order = 51)
        private Boolean pictures;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "样衣图片", editable = true, order = 52)
        private Boolean photoId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "图片说明", editable = true, order = 53)
        private Boolean photoCaption;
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
        /** 配码行以样单原行主键为准，名称、颜色和尺码只展示。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "样单配码", editable = true, order = 32)
        private Boolean orderLineId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "派工组", editable = true, order = 30)
        private Boolean teamName;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "任务条码", editable = false, order = 31)
        private Boolean taskCode;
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
        /** 配码行以样单原行主键为准，名称、颜色和尺码只展示。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "样单配码", editable = true, order = 32)
        private Boolean orderLineId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "派工组", editable = true, order = 30)
        private Boolean teamName;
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
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "样衣逐件码", editable = true, order = 30)
        private Boolean pieceCode;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "复议次数", editable = false, order = 31)
        private Boolean revisionCount;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "样衣实验", editable = true, order = 32)
        private Boolean experiments;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实验部位", editable = true, order = 33)
        private Boolean testPart;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实验颜色", editable = true, order = 34)
        private Boolean testColor;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实验项目", editable = true, order = 35)
        private Boolean experimentName;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "验证时长", editable = true, order = 36)
        private Boolean verifyDuration;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "验证次数", editable = true, order = 37)
        private Boolean verifyFrequency;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "验证结果", editable = true, order = 38)
        private Boolean verifyResult;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "处理方案", editable = true, order = 39)
        private Boolean handleScheme;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "处理结果", editable = true, order = 40)
        private Boolean handleResult;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "不合格原因", editable = true, order = 41)
        private Boolean failureReason;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "责任归属", editable = true, order = 42)
        private Boolean responsibilityOwner;
        /** 评审图片的查看及修改授权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "评审图片", editable = true, order = 15)
        private Boolean reviewImageId;
        /** 评审图片 2 的查看及修改授权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "评审图片2", editable = true, order = 43)
        private Boolean reviewImage2Id;
        /** 评审图片 3 的查看及修改授权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "评审图片3", editable = true, order = 44)
        private Boolean reviewImage3Id;
        /** 评审图片 4 的查看及修改授权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "评审图片4", editable = true, order = 45)
        private Boolean reviewImage4Id;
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
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "样衣逐件码", editable = true, order = 30)
        private Boolean pieceCode;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "样衣实验", editable = true, order = 31)
        private Boolean experiments;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实验部位", editable = true, order = 32)
        private Boolean testPart;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实验颜色", editable = true, order = 33)
        private Boolean testColor;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "实验项目", editable = true, order = 34)
        private Boolean experimentName;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "验证时长", editable = true, order = 35)
        private Boolean verifyDuration;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "验证次数", editable = true, order = 36)
        private Boolean verifyFrequency;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "验证结果", editable = true, order = 37)
        private Boolean verifyResult;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "处理方案", editable = true, order = 38)
        private Boolean handleScheme;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "处理结果", editable = true, order = 39)
        private Boolean handleResult;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "不合格原因", editable = true, order = 40)
        private Boolean failureReason;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "责任归属", editable = true, order = 41)
        private Boolean responsibilityOwner;
        /** 评审图片的新增填写授权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "评审图片", editable = true, order = 11)
        private Boolean reviewImageId;
        /** 评审图片 2 的新增填写授权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "评审图片2", editable = true, order = 43)
        private Boolean reviewImage2Id;
        /** 评审图片 3 的新增填写授权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "评审图片3", editable = true, order = 44)
        private Boolean reviewImage3Id;
        /** 评审图片 4 的新增填写授权。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "评审图片4", editable = true, order = 45)
        private Boolean reviewImage4Id;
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
        /** 配码行以样单原行主键为准，名称、颜色和尺码只展示。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "样单配码", editable = true, order = 32)
        private Boolean orderLineId;
        /** 只有从排期任务带入的报工行才有此项。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "排期任务", editable = true, order = 33)
        private Boolean scheduleLineId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计件工作号", editable = true, order = 15)
        private Boolean workCode;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "关闭时间", editable = false, order = 30)
        private Boolean closedTime;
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
        /** 配码行以样单原行主键为准，名称、颜色和尺码只展示。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "样单配码", editable = true, order = 32)
        private Boolean orderLineId;
        /** 只有从排期任务带入的报工行才有此项。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "排期任务", editable = true, order = 33)
        private Boolean scheduleLineId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计件工作号", editable = true, order = 10)
        private Boolean workCode;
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
        /** 配码行以样单原行主键为准，名称、颜色和尺码只展示。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "样单配码", editable = true, order = 32)
        private Boolean orderLineId;
        /** 只有从排期任务带入的报工行才有此项。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "排期任务", editable = true, order = 33)
        private Boolean scheduleLineId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计件工作号", editable = true, order = 13)
        private Boolean workCode;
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
        /** 配码行以样单原行主键为准，名称、颜色和尺码只展示。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "样单配码", editable = true, order = 32)
        private Boolean orderLineId;
        /** 只有从排期任务带入的报工行才有此项。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "排期任务", editable = true, order = 33)
        private Boolean scheduleLineId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "计件工作号", editable = true, order = 9)
        private Boolean workCode;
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
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "手工工作号", editable = true, order = 18)
        private Boolean workCode;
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
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "手工工作号", editable = true, order = 11)
        private Boolean workCode;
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
