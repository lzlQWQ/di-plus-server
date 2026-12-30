package com.diluxue.diplus.boot.module.business.mps.domain.vo;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonValue;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 对外使用经权限裁剪的入口专属投影，未授权的属性不生成键。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
public record MpsVO(@JsonValue Map<String, Object> fields) {
    /** 仅对有独立制单业务权限的调用方提示公司开关，不能作为写入凭证。 */
    public record Listing(long total, List<MpsVO> list,
                          @JsonInclude(JsonInclude.Include.NON_NULL) Boolean reverseOrderEnabled) {}

    /** 受控操作摘要，禁止附带操作者主键、价格、备注及变更前后原文。 */
    public record History(LocalDateTime occurTime, String operation) {}

    /** 供勾选的子款总量。占用只反映该组成能否下达，不披露其他部门的单据信息。 */
    @FieldResource(value = "mpsOrder", purpose = FieldResource.Purpose.OUTPUT, plain = {"partId", "occupied"})
    public record SuitOption(String partId, @FieldProperty("itemCode") String setItemCode,
                             @FieldProperty String itemCode, @FieldProperty String itemName,
                             @FieldProperty String quantity, boolean occupied,
                             @Schema(hidden = true)
                             @JsonInclude(JsonInclude.Include.NON_NULL) @FieldProperty String itemId) {
        /** 兼容原有的无引用选项 -> 没有授权子款时只保留原始业务行。 */
        public SuitOption(String partId, String setItemCode, String itemCode, String itemName,
                          String quantity, boolean occupied) {
            // 组成关系主键不能替代子款档案的主键。
            this(partId, setItemCode, itemCode, itemName, quantity, occupied, null);
        }
    }

    /** 供下游选单使用的最小投影，不向选择器提供工价、技术资料和动态字段。 */
    @FieldResource(value = "mpsOrder", purpose = FieldResource.Purpose.OUTPUT, plain = "id")
    public record Execution(String id, @FieldProperty String number,
                            @FieldProperty String productionId, @FieldProperty("productionId") String productionNo,
                            @FieldProperty List<ExecutionLine> lines) {}

    /** 制单配码行。数量为下达件数，每个下游单独核算可用量。 */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @FieldResource(value = "mpsOrder", purpose = FieldResource.Purpose.OUTPUT, plain = "id")
    public record ExecutionLine(String id, @FieldProperty String productionLineId, @FieldProperty String itemId,
                                @FieldProperty String itemCode, @FieldProperty String itemName, @FieldProperty String po,
                                @FieldProperty String color, @FieldProperty String sizeName, @FieldProperty String quantity) {}
}
