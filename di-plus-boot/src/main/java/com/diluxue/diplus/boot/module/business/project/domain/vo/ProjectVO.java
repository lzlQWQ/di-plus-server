package com.diluxue.diplus.boot.module.business.project.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.fasterxml.jackson.annotation.JsonValue;
import java.time.LocalDateTime;
import java.util.Map;

/** 仅由服务层逐字段投影的只读视图，两个入口分别登记查看、编辑和新增填写。 */
public record ProjectVO(@JsonValue Map<String,Object> fields) {
    /** 变更记录禁止泄露历史资料和单据名称。 */
    public record History(LocalDateTime occurTime,String operation) {}

    /** 设计师任务查看和修改字段。 */
    @FieldResource(value="designTask",name="设计师任务",purpose=FieldResource.Purpose.OUTPUT)
    public static class Design {
        /** 单号。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="单号",editable=false,order=1)
        private Boolean number;
        /** 状态。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="状态",editable=false,order=2)
        private Boolean status;
        /** 名称。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="名称",editable=true,order=3)
        private Boolean name;
        /** 截止日期。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="截止日期",editable=true,order=4)
        private Boolean dueDate;
        /** 负责人。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="负责人",editable=true,order=5)
        private Boolean employeeId;
        /** 客户。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="客户",editable=true,order=6)
        private Boolean customerId;
        /** 项目附件。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="项目附件",editable=true,order=7)
        private Boolean fileId;
        /** 备注。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="备注",editable=true,order=8)
        private Boolean remark;
        /** 最近意见。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="最近意见",editable=false,order=9)
        private Boolean opinion;
        /** 结果。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="结果",editable=false,order=10)
        private Boolean passed;
        /** 创建时间。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="创建时间",editable=false,order=11)
        private Boolean createTime;
        /** 更新时间。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="更新时间",editable=false,order=12)
        private Boolean updateTime;
        /** 明细。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="明细",editable=true,order=13)
        private Boolean lines;
        /** 款名。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="款名",editable=true,order=14)
        private Boolean itemName;
        /** 款号。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="款号",editable=true,order=15)
        private Boolean styleId;
        /** 颜色。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="颜色",editable=true,order=16)
        private Boolean color;
        /** 尺码。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="尺码",editable=true,order=17)
        private Boolean size;
        /** 件数。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="件数",editable=true,order=18)
        private Boolean quantity;
        /** 要求。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="要求",editable=true,order=24)
        private Boolean lineRemark;
        /** 关联单据。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="关联单据",editable=false,order=25)
        private Boolean targetId;
    }

    /** 设计师任务新增填写字段。 */
    @FieldResource(value="designTaskCreate",name="设计师任务·新增",purpose=FieldResource.Purpose.OUTPUT)
    public static class DesignCreate {
        /** 名称。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="名称",editable=true,order=3)
        private Boolean name;
        /** 截止日期。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="截止日期",editable=true,order=4)
        private Boolean dueDate;
        /** 负责人。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="负责人",editable=true,order=5)
        private Boolean employeeId;
        /** 客户。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="客户",editable=true,order=6)
        private Boolean customerId;
        /** 项目附件。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="项目附件",editable=true,order=7)
        private Boolean fileId;
        /** 备注。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="备注",editable=true,order=8)
        private Boolean remark;
        /** 明细。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="明细",editable=true,order=13)
        private Boolean lines;
        /** 款名。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="款名",editable=true,order=14)
        private Boolean itemName;
        /** 款号。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="款号",editable=true,order=15)
        private Boolean styleId;
        /** 颜色。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="颜色",editable=true,order=16)
        private Boolean color;
        /** 尺码。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="尺码",editable=true,order=17)
        private Boolean size;
        /** 件数。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="件数",editable=true,order=18)
        private Boolean quantity;
        /** 要求。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="要求",editable=true,order=24)
        private Boolean lineRemark;
    }

    /** 招投标项目查看和修改字段。 */
    @FieldResource(value="bidProject",name="招投标项目",purpose=FieldResource.Purpose.OUTPUT)
    public static class Bid {
        /** 单号。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="单号",editable=false,order=1)
        private Boolean number;
        /** 状态。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="状态",editable=false,order=2)
        private Boolean status;
        /** 名称。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="名称",editable=true,order=3)
        private Boolean name;
        /** 截止日期。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="截止日期",editable=true,order=4)
        private Boolean dueDate;
        /** 负责人。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="负责人",editable=true,order=5)
        private Boolean employeeId;
        /** 客户。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="客户",editable=true,order=6)
        private Boolean customerId;
        /** 项目附件。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="项目附件",editable=true,order=7)
        private Boolean fileId;
        /** 备注。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="备注",editable=true,order=8)
        private Boolean remark;
        /** 最近意见。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="最近意见",editable=false,order=9)
        private Boolean opinion;
        /** 结果。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="结果",editable=false,order=10)
        private Boolean passed;
        /** 创建时间。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="创建时间",editable=false,order=11)
        private Boolean createTime;
        /** 更新时间。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="更新时间",editable=false,order=12)
        private Boolean updateTime;
        /** 明细。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="明细",editable=true,order=13)
        private Boolean lines;
        /** 款名。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="款名",editable=true,order=14)
        private Boolean itemName;
        /** 款号。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="款号",editable=true,order=15)
        private Boolean styleId;
        /** 颜色。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="颜色",editable=true,order=16)
        private Boolean color;
        /** 尺码。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="尺码",editable=true,order=17)
        private Boolean size;
        /** 件数。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="件数",editable=true,order=18)
        private Boolean quantity;
        /** 报价用料。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="报价用料",editable=true,order=19)
        private Boolean materialId;
        /** 单件用量。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="单件用量",editable=true,order=20)
        private Boolean consumption;
        /** 材料单价。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="材料单价",editable=true,order=21)
        private Boolean price;
        /** 投标单价。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="投标单价",editable=true,order=22)
        private Boolean bidPrice;
        /** 投标金额。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="投标金额",editable=false,order=23)
        private Boolean amount;
        /** 要求。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="要求",editable=true,order=24)
        private Boolean lineRemark;
        /** 关联单据。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="关联单据",editable=false,order=25)
        private Boolean targetId;
    }

    /** 招投标项目新增填写字段。 */
    @FieldResource(value="bidProjectCreate",name="招投标项目·新增",purpose=FieldResource.Purpose.OUTPUT)
    public static class BidCreate {
        /** 名称。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="名称",editable=true,order=3)
        private Boolean name;
        /** 截止日期。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="截止日期",editable=true,order=4)
        private Boolean dueDate;
        /** 负责人。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="负责人",editable=true,order=5)
        private Boolean employeeId;
        /** 客户。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="客户",editable=true,order=6)
        private Boolean customerId;
        /** 项目附件。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="项目附件",editable=true,order=7)
        private Boolean fileId;
        /** 备注。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="备注",editable=true,order=8)
        private Boolean remark;
        /** 明细。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="明细",editable=true,order=13)
        private Boolean lines;
        /** 款名。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="款名",editable=true,order=14)
        private Boolean itemName;
        /** 款号。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="款号",editable=true,order=15)
        private Boolean styleId;
        /** 颜色。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="颜色",editable=true,order=16)
        private Boolean color;
        /** 尺码。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="尺码",editable=true,order=17)
        private Boolean size;
        /** 件数。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="件数",editable=true,order=18)
        private Boolean quantity;
        /** 报价用料。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="报价用料",editable=true,order=19)
        private Boolean materialId;
        /** 单件用量。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="单件用量",editable=true,order=20)
        private Boolean consumption;
        /** 材料单价。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="材料单价",editable=true,order=21)
        private Boolean price;
        /** 投标单价。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="投标单价",editable=true,order=22)
        private Boolean bidPrice;
        /** 要求。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="要求",editable=true,order=24)
        private Boolean lineRemark;
    }
}
