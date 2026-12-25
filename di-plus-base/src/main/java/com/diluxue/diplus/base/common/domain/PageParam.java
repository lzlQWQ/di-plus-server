package com.diluxue.diplus.base.common.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.groups.Default;
import lombok.Data;
import org.hibernate.validator.constraints.Length;

import java.util.List;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;

/**
 * 分页基础参数
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
public class PageParam {

    /**
     * 非分页筛选校验分组（适用于导出、矩阵、列表等复用分页查询 DTO 但无需分页参数的端点）。
     *
     * <p>启用该分组时跳过 {@code pageNum} / {@code pageSize} 的默认非空约束，
     * 仍保留表头筛选、排序与业务过滤字段校验。</p>
     */
    public interface Filter {
    }

    @Schema(description = "页码(不能为空)", example = "1")
    @NotNull(message = "分页参数不能为空")
    private Long pageNum;

    @Schema(description = "每页数量(不能为空)", example = "10")
    @NotNull(message = "每页数量不能为空")
    @Max(value = 500, message = "每页最大为500")
    private Long pageSize;

    @Schema(description = "是否查询总条数")
    protected Boolean searchCount;

    @Schema(description = "排序字段集合")
    @Size(max = 10, groups = {Default.class, Filter.class}, message = "排序字段最多10")
    @Valid
    private List<SortItem> sortItemList;

    /** 每个表头至多一个条件，筛选文本可能包含个人信息，禁止写入审计日志。 */
    @Size(max = 64, groups = {Default.class, Filter.class})
    @Valid
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<@NotNull(groups = {Default.class, Filter.class}) HeaderFilter> headerFilters;

    /** 采用页面字段名，不接收数据库列名或 SQL 片段。 */
    @Valid
    private HeaderSort headerSort;

    /** 查询白名单。资源字段别名用“页面属性:权限属性”映射，普通属性后缀为空。 */
    @Retention(RetentionPolicy.RUNTIME)
    public @interface Headers {
        String[] value();
        String resource() default "";
    }

    /** 文字为包含匹配，布尔值支持页面展示名称。 */
    @Data
    public static class HeaderFilter {
        @NotBlank(groups = {Default.class, Filter.class})
        @Size(max = 64, groups = {Default.class, Filter.class})
        private String field;

        @NotBlank(groups = {Default.class, Filter.class})
        @Size(max = 120, groups = {Default.class, Filter.class})
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private String value;

        /** 将常见布尔列显示值换算成数据库值，普通文本保持原样。 */
        @com.fasterxml.jackson.annotation.JsonIgnore
        public String getTerm() {
            if (!field.endsWith("Flag")) {
                return value;
            }
            return switch (value) {
                case "是", "true", "停用", "已读", "已审核", "锁定", "已锁定", "成功", "套装", "分品牌" -> "1";
                case "否", "false", "启用", "未读", "未审核", "未锁定", "失败", "普通款", "不分品牌" -> "0";
                default -> value;
            };
        }
    }

    /** 单列排序。业务默认顺序保留为次排序。 */
    @Data
    public static class HeaderSort {
        @NotBlank(groups = {Default.class, Filter.class})
        @Size(max = 64, groups = {Default.class, Filter.class})
        private String field;
        @NotNull(groups = {Default.class, Filter.class})
        private Boolean asc;
    }

    /**
     * 排序DTO类
     */
    @Data
    public static class SortItem {

        @Schema(description = "true正序|false倒序")
        @NotNull(groups = {Default.class, Filter.class}, message = "排序规则不能为空")
        private Boolean isAsc;

        @Schema(description = "排序字段")
        @NotBlank(groups = {Default.class, Filter.class}, message = "排序字段不能为空")
        @Length(max = 30, groups = {Default.class, Filter.class}, message = "排序字段最多30")
        private String column;
    }
}
