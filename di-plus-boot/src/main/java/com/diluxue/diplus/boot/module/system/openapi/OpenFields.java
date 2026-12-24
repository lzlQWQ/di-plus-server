package com.diluxue.diplus.boot.module.system.openapi;

import com.diluxue.diplus.base.common.permission.FieldProperty;
import com.diluxue.diplus.base.common.permission.FieldResource;

/** 目录只承载授权定义，密钥与摘要均不登记为可回查字段。 */
public final class OpenFields {
    private OpenFields() {}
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
    @FieldResource(value = "openCall", name = "开放调用记录", purpose = FieldResource.Purpose.OUTPUT)
    public static class OpenCall {
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "应用 ID", editable = false, order = 1)
        private Boolean appId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "请求 ID", editable = false, order = 2)
        private Boolean requestId;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "接口", editable = false, order = 3)
        private Boolean route;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "执行人", editable = false, order = 4)
        private Boolean actor;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "代办标记", editable = false, order = 5)
        private Boolean delegated;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "结果代码", editable = false, order = 6)
        private Boolean code;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "HTTP 状态", editable = false, order = 7)
        private Boolean status;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "耗时", editable = false, order = 8)
        private Boolean duration;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "调用成功", editable = false, order = 9)
        private Boolean success;
        @FieldProperty(kind = FieldProperty.Kind.DEFINE, name = "调用时间", editable = false, order = 10)
        private Boolean created;
    }
}