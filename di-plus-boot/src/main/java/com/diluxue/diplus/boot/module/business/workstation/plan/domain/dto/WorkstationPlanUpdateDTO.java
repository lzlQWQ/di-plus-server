package com.diluxue.diplus.boot.module.business.workstation.plan.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.dispatch.domain.dto.DispatchAddDTO;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import java.util.Map;
import lombok.Data;

/**
 * 工位方案写入。单据归属只在创建时提交，保存明细须携带全组原行及显式移除的行。
 * @author DiPlus
 * @since 2026/12/31
 */
@Data
public class WorkstationPlanUpdateDTO {
    /** 编辑时的单据主键。 */
    @Positive @SerializeAsString
    private Long id;
    /** 编辑时的单据版本。 */
    @PositiveOrZero
    private Integer version;
    /** 新建时选取实际生产制单。 */
    @Positive @SerializeAsString
    private Long mpsId;
    /** 选择制单及工序时的版本。 */
    @PositiveOrZero
    private Integer mpsVersion;
    /** PERSON 人员，MACHINE 机台。 */
    @Pattern(regexp = "PERSON|MACHINE")
    private String mode;
    /** 人员方案绑定班组。 */
    @Positive @SerializeAsString
    private Long teamId;
    /** 机台方案绑定设备组。 */
    @Positive @SerializeAsString
    private Long groupId;
    /** 缺省保留，空文本清除。 */
    @Size(max = 500) @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String remark;
    /** 明细组省略时保留所有原行。 */
    @Size(min = 1, max = 500) @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<@NotNull @Valid Line> lines;
    /** 显式移除已核对的草稿行，不能用少交行隐式删除。 */
    @Size(max = 500) @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<@NotNull @Positive Long> removedIds;
    /** 仅提交本次有权编辑的公司扩展。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private Map<String, List<String>> extensions;

    /** 拒绝额外来源文字、状态、审计账号和主键替换。 */
    @JsonAnySetter
    public void unknown(String key, Object value) {
        throw new IllegalArgumentException("工位方案存在未定义字段");
    }

    /** 工序及来源在行创建后固定，更换时需显式移除旧行并新建。 */
    @Data
    public static class Line {
        /** 原行主键。 */
        @Positive @SerializeAsString
        private Long id;
        /** 新行提交制单工序的行主键。 */
        @Positive @SerializeAsString
        private Long stepId;
        /** 业务员工主键。 */
        @Positive @SerializeAsString
        private Long employeeId;
        /** 机台主键。 */
        @Positive @SerializeAsString
        private Long equipmentId;
        /** 外班组员工须显式申请本制单借调。 */
        private Boolean borrowed;
        /** 工位编号由当前计划管理，空文本清除。 */
        @Size(max = 160) @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String stationNo;
        /** 仅在有权时可编辑。 */
        @Size(max = 255) @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String lineRemark;
        /** 扩展列按稳定行键保存。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private Map<String, List<String>> rowExtensions;

        /** 禁止把只读的来源标签或引用扩展写回。 */
        @JsonAnySetter
        public void unknown(String key, Object value) {
            throw new IllegalArgumentException("工位分配行存在未定义字段");
        }
    }

    /** 仅针对一个已读取的版本执行状态动作。 */
    public record Action(@NotNull @Positive @SerializeAsString Long id, @NotNull @PositiveOrZero Integer version) {}

    /** 复制由服务端重新映射实际工序，目标主档与每行扩展必须独立填写。 */
    public record Copy(@NotNull @Positive @SerializeAsString Long sourceId, @NotNull @PositiveOrZero Integer sourceVersion, Boolean skipBorrowed,
                       @NotNull @Valid @AuditField(policy = AuditFieldPolicy.IGNORE) WorkstationPlanUpdateDTO target) {}

    /** 在常规派工入口选择一个真实人员分配行，可选同制单同工序的机台行。 */
    public record Dispatch(@NotNull @Valid Action plan, @NotNull @Positive @SerializeAsString Long lineId,
                           @Valid Action machinePlan, @Positive @SerializeAsString Long machineLineId,
                           @NotNull @Valid @AuditField(policy = AuditFieldPolicy.IGNORE) DispatchAddDTO job) {}
}
