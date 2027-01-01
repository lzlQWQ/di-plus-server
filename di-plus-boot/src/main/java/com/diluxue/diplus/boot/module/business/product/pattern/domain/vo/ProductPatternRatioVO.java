package com.diluxue.diplus.boot.module.business.product.pattern.domain.vo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.system.design.DetailColumn;
import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * 本款可用尺码与已保存独立系数的对照。已停用但有系数的款码仍按原记录展示。
 * @author Codex
 * @since 2027/01/01
 */
public record ProductPatternRatioVO(@SerializeAsString Long id, Integer version,
                                    @SerializeAsString Long itemId, Integer itemVersion, String itemCode,
                                    String patternCode, String revision, Boolean approved, Boolean ieApproved,
                                    String total, @AuditField(policy = AuditFieldPolicy.IGNORE) List<Row> rows) {
    /** 已保存行才有系数主键，候选款码不伪造原行。 */
    @Data
    public static class Row implements DetailColumn {
        /** 系数行主键，仅供动态工作簿复核。 */
        @SerializeAsString
        private Long id;
        /** 真实本款尺码行键。 */
        @SerializeAsString
        private Long itemSizeId;
        /** 当前本款尺码行版本。 */
        private Integer itemSizeVersion;
        /** 已登记时展示存档编码。 */
        private String sizeCode;
        /** 已登记时展示存档名称。 */
        private String sizeName;
        /** 停用款码已登记的值可显式清除，不得新增或改值。 */
        private Boolean disabled;
        /** 未录入保持空值，零按四位小数显示。 */
        private String coefficient;
        /** 行扩展输入和输出都经过版单分组权限。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Map<String, List<String>> rowExtensions;
    }
}
