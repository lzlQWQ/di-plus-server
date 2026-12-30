package com.diluxue.diplus.boot.module.business.stock.transport.domain.dto;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.stock.transport.service.TransportService;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;

/**
 * 显式提交集。按授权和单据类型处理缺键及空值。
 * @author DiPlus
 * @since 2026/12/29
 */
@Getter
@Setter
public class TransportUpdateDTO {
    /** 修改必须提交单据定位主键。 */
    @Positive
    @SerializeAsString
    private Long id;
    /** 修改时用于并发校验。 */
    @PositiveOrZero
    private Integer version;
    /** 完整货品行，未提交则保持原记录。 */
    @Size(max = 50)
    private List<@Valid @NotNull Item> lines;
    /** 页面动态值，不写请求日志。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;
    /** 仅记录请求中出现的键，服务按可写清单复核。 */
    @JsonIgnore
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private final Map<String, String> values = new LinkedHashMap<>();

    /** 读取提交属性 -> 校验时区分主动清空与未修改。 */
    @JsonAnySetter
    public void put(String key, String value) {
        // 不在绑定阶段推断未提交字段。
        values.put(key, value);
    }

    /** 单行只允许声明来源以及本次业务值。 */
    @Getter
    @Setter
    public static class Item {
        /** 原行键，更新时校验归属。 */
        @Positive
        @SerializeAsString
        private Long id;
        /** 授权内动态列变更。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Map<String, List<String>> rowExtensions;
        /** 原始提交集，禁止写入请求日志。 */
        @JsonIgnore
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private final Map<String, String> values = new LinkedHashMap<>();

        /** 读取行属性 -> 保留未提交字段。 */
        @JsonAnySetter
        public void put(String key, String value) {
            // 不将缺省值作为覆盖。
            values.put(key, value);
        }
    }

    /** 仅允许版本和主键的独立动作。 */
    public record Action(@NotNull @Positive Long id, @NotNull @PositiveOrZero Integer version) {}

    /** 分页先检查条件字段授权，再拼接数据库查询。 */
    @Getter
    @Setter
    @PageParam.Headers(resource = "stockTransport", value = {"number", "kind", "status", "date", "destination",
            "reference", "crew", "remark", "createTime", "updateTime"})
    public static class Query extends ExtensionQuery {
        /** 授权单号按包含查询。 */
        @Size(max = 24)
        private String number;
        /** 查询区按 {@link TransportService.Kind} 代码精确匹配，表头按中文名称筛选。 */
        @Size(max = 24)
        private String kind;
        /** 查询区按 {@link TransportService.State} 代码精确匹配，表头按中文名称筛选。 */
        @Size(max = 24)
        private String status;
    }

    /** 来源候选查询。 */
    public record Lookup(@NotBlank @Size(max = 24) String sourceType, @Size(max = 120) String keyword,
                         @Positive Long warehouseId) {}
}
