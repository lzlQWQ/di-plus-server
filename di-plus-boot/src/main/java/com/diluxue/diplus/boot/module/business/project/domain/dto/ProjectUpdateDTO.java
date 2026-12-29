package com.diluxue.diplus.boot.module.business.project.domain.dto;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.module.support.audit.security.*;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.*;
import lombok.Data;

/** 仅提交有权更改的列，按业务入口和原行合并，缺省与清空分离。 */
@Data
public class ProjectUpdateDTO {
    /** 编辑时必须指定原单。 */
    @Positive @SerializeAsString
    private Long id;
    /** 编辑时必须携带读取版本。 */
    @PositiveOrZero
    private Integer version;
    /** 明细全组提交，省略时原样保留。 */
    @Size(min=1,max=100)
    @AuditField(policy=AuditFieldPolicy.IGNORE)
    private List<@NotNull @Valid Line> lines;
    /** 企业设计主字段。 */
    @AuditField(policy=AuditFieldPolicy.IGNORE)
    private Map<String,List<String>> extensions;
    /** 不将用户输入、人员或费用送入审计内容。 */
    @JsonIgnore @AuditField(policy=AuditFieldPolicy.IGNORE)
    private final Map<String,String> values=new LinkedHashMap<>();
    /** 记录实际提交的属性，由业务白名单校验。 */
    @JsonAnySetter
    public void put(String key,String value) { values.put(key,value); }

    /** 主键只用于与原单行匹配。 */
    @Data
    public static class Line {
        /** 原行主键。 */
        @Positive @SerializeAsString
        private Long id;
        /** 企业设计行字段。 */
        @AuditField(policy=AuditFieldPolicy.IGNORE)
        private Map<String,List<String>> rowExtensions;
        /** 明细业务列逐列校验。 */
        @JsonIgnore @AuditField(policy=AuditFieldPolicy.IGNORE)
        private final Map<String,String> values=new LinkedHashMap<>();
        /** 保留空值作为清空请求。 */
        @JsonAnySetter
        public void put(String key,String value) { values.put(key,value); }
    }

    /** 状态变更不接受表单，专用意见只供指定动作填写。 */
    public record Action(@Positive @NotNull @SerializeAsString Long id,@NotNull @PositiveOrZero Integer version,
                         @AuditField(policy=AuditFieldPolicy.IGNORE) @Size(max=500) String opinion,Boolean passed) {}
}
