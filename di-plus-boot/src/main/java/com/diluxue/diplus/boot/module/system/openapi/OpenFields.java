package com.diluxue.diplus.boot.module.system.openapi;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** 目录只承载授权定义，密钥与摘要均不登记为可回查字段。 */
public final class OpenFields {
    private OpenFields() {}

    /** 单一接口内某资源的字段上限。两份空清单表示屏蔽整个资源。 */
    public record Scope(String resourceCode, List<String> view, List<String> edit) {}

    /** 对应 field_rules JSON 的完整对象，保留成员类型供 Jackson 反序列化。 */
    public record FieldRules(List<Scope> resources) {}

    /** 接口授权查询结果，区分 SQL 空值和不能解析为有效规则的 JSON。 */
    @Getter
    @Setter
    public static class Endpoint {
        /** 当前或历史授权键。 */
        private String route;
        /** 数据库中是否存在显式规则。 */
        private boolean configured;
        /** 仅配置了字段限制的接口返回此对象。 */
        private FieldRules fieldRules;
    }

    /**
     * 合并历史与当前接口键。先归一到外部路径，逐资源取字段交集，空清单不会退回继承。
     * @param rows 同一应用的授权记录
     * @return 按外部接口键、资源编码索引的白名单
     * @throws BusinessException 已配置但规则缺失或不完整时拒绝执行
     */
    static Map<String, Map<String, Scope>> restrictions(List<Endpoint> rows) {
        // 原接口键和兼容键并存时，任一键上的限制都应生效。
        Map<String, Map<String, Scope>> result = new LinkedHashMap<>();
        for (Endpoint row : rows) {
            String route = row.getRoute().replace(" /admin/", " /openapi/");
            Map<String, Scope> resources = result.computeIfAbsent(route, key -> new LinkedHashMap<>());
            FieldRules rules = row.getFieldRules();
            if (rules == null && !row.isConfigured()) continue;
            if (rules == null || rules.resources() == null || rules.resources().isEmpty()) {
                throw new BusinessException(UserErrorCode.NO_PERMISSION);
            }
            // 非法存量规则必须中止，不可按未配置处理。
            for (Scope scope : rules.resources()) {
                if (scope == null || scope.resourceCode() == null || scope.resourceCode().isBlank()
                        || scope.view() == null || scope.edit() == null
                        || scope.view().stream().anyMatch(Objects::isNull)
                        || scope.edit().stream().anyMatch(Objects::isNull)
                        || !scope.view().containsAll(scope.edit())) {
                    throw new BusinessException(UserErrorCode.NO_PERMISSION);
                }
                resources.merge(scope.resourceCode(), scope, (a, b) -> new Scope(a.resourceCode(),
                        a.view().stream().filter(b.view()::contains).toList(),
                        a.edit().stream().filter(b.edit()::contains).toList()));
            }
        }
        return result;
    }

    @FieldResource(value = "openApp", name = "开放应用", purpose = FieldResource.Purpose.OUTPUT)
    public static class OpenApp {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "应用 ID", editable = false, order = 1)
        private Boolean appId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "应用名称", editable = false, order = 2)
        private Boolean name;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "专用账号", editable = false, order = 3)
        private Boolean account;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "启用状态", editable = false, order = 4)
        private Boolean enabled;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "每分钟限额", editable = true, order = 5)
        private Boolean rpm;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成功保留天数", editable = true, order = 6)
        private Boolean successDays;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "失败保留天数", editable = true, order = 7)
        private Boolean failureDays;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "授权级别", editable = true, order = 8)
        private Boolean level;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "接口清单", editable = true, order = 9)
        private Boolean routes;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "可代办人员", editable = true, order = 10)
        private Boolean delegates;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "密钥签发时间", editable = false, order = 11)
        private Boolean keyTime;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "创建时间", editable = false, order = 12)
        private Boolean created;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "修改时间", editable = false, order = 13)
        private Boolean updated;
    }
    @FieldResource(value = "openAppCreate", name = "开放应用新增", purpose = FieldResource.Purpose.OUTPUT)
    public static class OpenAppCreate {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "应用名称", editable = true, order = 1)
        private Boolean name;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "每分钟限额", editable = true, order = 2)
        private Boolean rpm;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "成功保留天数", editable = true, order = 3)
        private Boolean successDays;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "失败保留天数", editable = true, order = 4)
        private Boolean failureDays;
    }
    /** 日志只读输出与既有字段目录共用同一声明，序列化时按当前用户逐列裁剪。 */
    @Getter
    @Setter
    @FieldResource(value = "openCall", name = "开放调用记录", purpose = FieldResource.Purpose.OUTPUT, plain = {"id"})
    public static class OpenCall {
        /** 仅作页面行键，按字符串返回以保留主键精度。 */
        private String id;
        /** 公开的应用 ID，不返回应用的内部主键。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "应用 ID", editable = false, order = 1)
        private String appId;
        /** 网关收到的业务请求标识。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "请求 ID", editable = false, order = 2)
        private String requestId;
        /** 接口路由模板，不包含实际请求参数。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "接口", editable = false, order = 3)
        private String route;
        /** 员工范围内的执行人姓名，无法读取时为空。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "执行人", editable = false, order = 4)
        private String actor;
        /** 是否以代办人员身份执行。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "代办标记", editable = false, order = 5)
        private Boolean delegated;
        /** 网关汇总的业务结果码。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "结果代码", editable = false, order = 6)
        private String code;
        /** 请求结束后记录的 HTTP 状态。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "HTTP 状态", editable = false, order = 7)
        private Integer status;
        /** 网关耗时，单位为毫秒。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "耗时", editable = false, order = 8)
        private Long duration;
        /** 已确认成功的请求为真。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "调用成功", editable = false, order = 9)
        private Boolean success;
        /** 调用开始时间，按业务时区展示。 */
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "调用时间", editable = false, order = 10)
        private LocalDateTime created;
    }
}
