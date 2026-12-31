package com.diluxue.diplus.boot.module.business.archivesync.domain.dto;

import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.databind.JsonNode;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 一笔已提交的来源事务，企业配对由服务端确定。
 * @author lzl
 */
@Data
@Schema(description = "档案同步请求")
public class ArchiveSyncAddDTO {
    @NotBlank
    @Size(max = 255)
    @Schema(description = "事件键，重送沿用原值")
    private String eventKey;

    @NotNull
    @Pattern(regexp = "SNAPSHOT|INCREMENTAL")
    @Schema(description = "SNAPSHOT 存量，INCREMENTAL 增量")
    private String mode;

    @Valid
    @NotEmpty
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Schema(description = "事务内的有序变更")
    private List<@NotNull Change> changes;

    @NotNull
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Schema(description = "关联操作，当前传空数组")
    private List<JsonNode> actions;

    /** 请求只认已发布的字段，不能接受外部指定的企业。 */
    @JsonAnySetter
    public void unknown(String name, JsonNode value) {
        throw new IllegalArgumentException("档案同步请求含未支持的参数");
    }

    /**
     * 单条档案变更；保留 JSON 原始类型，防止数字被隐式转成失去精度的字符串。
     * @author lzl
     */
    @Data
    @Schema(description = "档案变更")
    public static class Change {
        @NotBlank
        @Size(max = 64)
        @Schema(description = "档案种类，客户、收货地址、款号与产品档案、规格价格、面辅料或物料规格")
        private String kind;

        @NotBlank
        @Size(max = 255)
        @Schema(description = "来源主键数字串")
        private String sourceKey;

        @NotBlank
        @Schema(description = "INSERT 新增、UPDATE 修改、DELETE 删除")
        private String operation;

        @Schema(description = "变更前的列值；新增时为空")
        private Map<String, JsonNode> before;

        @Schema(description = "变更后的列值，使用下划线列名，值为字符串或 null")
        private Map<String, JsonNode> after;

        /** 不能忽略尚未接入的关联或文件引用。 */
        @JsonAnySetter
        public void unknown(String name, JsonNode value) {
            throw new IllegalArgumentException("档案变更含未支持的参数");
        }
    }
}
