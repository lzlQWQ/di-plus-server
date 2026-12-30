package com.diluxue.diplus.boot.module.business.order.custom.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonValue;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** 单头、明细及关联文案均在授权后投影。 */
public record CustomOrderVO(@JsonValue Map<String,Object> fields) {
    /** 新增时可填或引入的字段。 */
    @FieldResource(value = "orderCustomCreate", name = "定制单与生产通知·新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class Create {
        /** 类型。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "类型", editable = true, order = 10)
        private Boolean kind;
        /** 客户。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "客户", editable = true, order = 20)
        private Boolean customerId;
        /** 来源销售订单。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源销售订单", editable = true, order = 30)
        private Boolean salesId;
        /** 交货日期。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "交货日期", editable = true, order = 40)
        private Boolean dueDate;
        /** 定制要求。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "定制要求", editable = true, order = 50)
        private Boolean remark;
        /** 明细。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细", editable = true, order = 60)
        private Boolean lines;
        /** 来源销售明细。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "来源销售明细", editable = true, order = 70)
        private Boolean salesLineId;
        /** 款色码规格。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款色码规格", editable = true, order = 80)
        private Boolean skuId;
        /** 件数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "件数", editable = true, order = 90)
        private Boolean quantity;
        /** 明细说明。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "明细说明", editable = true, order = 100)
        private Boolean lineRemark;
    }

    /** 原单字段及只读状态。 */
    @FieldResource(value = "orderCustom", name = "定制单与生产通知", purpose = FieldResource.Purpose.OUTPUT)
    public static class Edit extends Create {
        /** 单号。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "单号", editable = false, order = 110)
        private Boolean number;
        /** 状态。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "状态", editable = false, order = 120)
        private Boolean status;
        /** 生成生产单。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "生成生产单", editable = false, order = 130)
        private Boolean productionId;
        /** 创建时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 140)
        private Boolean createTime;
        /** 更新时间。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "更新时间", editable = false, order = 150)
        private Boolean updateTime;
        /** 原单只读技术资料，内容另按来源逐组裁剪。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "款号技术资料", editable = false, order = 160)
        private Boolean technicalData;
    }

    /** 单据分页结果。 */
    public record Listing(long total, List<CustomOrderVO> list) {}

    /** 仅原单返回摘要。 */
    public record History(LocalDateTime occurTime, String operation) {}

    /** 预览按原行键索引，不直接持久化上传内容。 */
    public record RowPreview(@JsonValue Map<String,Map<String,List<String>>> patches) {}

    /** 已授权销售子款及所属行。父子规格键仅供管理端按原档权限展示关联字段。 */
    public record Part(String id, String salesLineId, String parent, String child, String quantity,
            @Schema(hidden = true) @JsonProperty(access = JsonProperty.Access.READ_ONLY)
            @JsonInclude(JsonInclude.Include.NON_NULL) String parentSkuId,
            @Schema(hidden = true) @JsonProperty(access = JsonProperty.Access.READ_ONLY)
            @JsonInclude(JsonInclude.Include.NON_NULL) String childSkuId) {}
}
