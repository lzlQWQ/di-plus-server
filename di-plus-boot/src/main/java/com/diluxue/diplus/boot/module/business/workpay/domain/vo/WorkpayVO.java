package com.diluxue.diplus.boot.module.business.workpay.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** 工资单及逐字段目录。工票原值仅在核准来源和组授权后填充。 */
@FieldResource(value="workpaySheet",name="工票计件与工资月结",purpose=FieldResource.Purpose.OUTPUT)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class WorkpayVO {
    /** 查询定位键。 */
    @FieldProperty(kind=FieldProperty.Kind.PLAIN)
    @SerializeAsString public Long id;
    /** 条件更新版本。 */
    @FieldProperty(kind=FieldProperty.Kind.PLAIN)
    public Integer version;
    /** 按来源人员档案另验可读姓名。 */
    @FieldProperty(kind=FieldProperty.Kind.MAP,value="employeeId")
    public String employeeName;
    /** 通用设计服务已按当前角色过滤。 */
    @FieldProperty(kind=FieldProperty.Kind.PLAIN)
    public Map<String,List<String>> extensions;
    /** 工资单号。 */
    @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="工资单号",editable=false,order=1)
    public String number;
    /** 工资月份。 */
    @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="工资月份",editable=true,order=2)
    public String month;
    /** 工资归属。 */
    @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="工资归属",editable=true,order=3)
    @SerializeAsString public Long employeeId;
    /** 单据状态。 */
    @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="单据状态",editable=false,order=4)
    public String status;
    /** 计入绩效。 */
    @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="计入绩效",editable=true,order=5)
    public Boolean includeReward;
    /** 备注。 */
    @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="备注",editable=true,order=6)
    public String remark;
    /** 工资工票。 */
    @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="工资工票",editable=true,order=7)
    public List<Item> items;
    /** 工资来源，由受控明细或历史投影填充。 */
    @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="工资来源",editable=true,order=8)
    private Boolean kind;
    /** 来源工票，由受控明细或历史投影填充。 */
    @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="来源工票",editable=true,order=9)
    private Boolean sourceId;
    /** 工序名称，由受控明细或历史投影填充。 */
    @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="工序名称",editable=true,order=10)
    private Boolean processName;
    /** 件数或工时，由受控明细或历史投影填充。 */
    @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="件数或工时",editable=true,order=11)
    private Boolean quantity;
    /** 核准单价，由受控明细或历史投影填充。 */
    @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="核准单价",editable=true,order=12)
    private Boolean price;
    /** 计件金额，由受控明细或历史投影填充。 */
    @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="计件金额",editable=false,order=13)
    private Boolean itemAmount;
    /** 工票小计。 */
    @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="工票小计",editable=false,order=14)
    @SerializeAsString public BigDecimal baseAmount;
    /** 绩效金额。 */
    @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="绩效金额",editable=false,order=15)
    @SerializeAsString public BigDecimal reward;
    /** 应结金额。 */
    @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="应结金额",editable=false,order=16)
    @SerializeAsString public BigDecimal amount;
    /** 调价说明，由受控明细或历史投影填充。 */
    @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="调价说明",editable=true,order=17)
    private Boolean reason;
    /** 创建时间。 */
    @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="创建时间",editable=false,order=18)
    public LocalDateTime createTime;
    /** 修改时间。 */
    @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="修改时间",editable=false,order=19)
    public LocalDateTime updateTime;

    /** 工票投影按父级 items 和每列权限分别填充。 */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Item(@SerializeAsString Long id,String kind,@SerializeAsString Long sourceId,String sourceNumber,String processName,@SerializeAsString BigDecimal quantity,
                       @SerializeAsString BigDecimal price,@SerializeAsString BigDecimal itemAmount,Map<String,List<String>> rowExtensions,
                       /** 管理端裁床计件的只读父计划键，由来源类型、工票列和裁剪计划编号权限共同控制。 */
                       @Schema(hidden = true) @SerializeAsString Long cuttingPlanId) {}

    /** 变更前后工价和过账金额仅在金额及对应列可见时返回。 */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record History(LocalDateTime occurTime,String operation,@SerializeAsString Long itemId,@SerializeAsString BigDecimal previousPrice,@SerializeAsString BigDecimal price,
                          String reason,@SerializeAsString BigDecimal amount) {}

    /** 新增填写权限单独登记。 */
    @FieldResource(value="workpaySheetCreate",name="工票计件与工资月结·新增",purpose=FieldResource.Purpose.OUTPUT)
    public static class Create {
        /** 工资月份。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="工资月份",editable=true,order=1)
        private Boolean month;
        /** 工资归属。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="工资归属",editable=true,order=2)
        private Boolean employeeId;
        /** 计入绩效。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="计入绩效",editable=true,order=3)
        private Boolean includeReward;
        /** 备注。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="备注",editable=true,order=4)
        private Boolean remark;
        /** 工资工票。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="工资工票",editable=true,order=5)
        private Boolean items;
        /** 工资来源，由受控明细或历史投影填充。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="工资来源",editable=true,order=6)
        private Boolean kind;
        /** 来源工票，由受控明细或历史投影填充。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="来源工票",editable=true,order=7)
        private Boolean sourceId;
        /** 工序名称，由受控明细或历史投影填充。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="工序名称",editable=true,order=8)
        private Boolean processName;
        /** 件数或工时，由受控明细或历史投影填充。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="件数或工时",editable=true,order=9)
        private Boolean quantity;
        /** 核准单价，由受控明细或历史投影填充。 */
        @FieldProperty(kind=FieldProperty.Kind.DEFINE,name="核准单价",editable=true,order=10)
        private Boolean price;
    }
}
