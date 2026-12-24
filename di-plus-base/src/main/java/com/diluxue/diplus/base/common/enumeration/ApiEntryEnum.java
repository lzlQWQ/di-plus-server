package com.diluxue.diplus.base.common.enumeration;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 服务端接口入口枚举。
 *
 * @author lzl
 * @since 2026/12/03
 */
@Getter
@AllArgsConstructor
public enum ApiEntryEnum implements BaseEnum {

    /**
     * 管理后台接口入口。
     */
    ADMIN("ADMIN", "管理端入口", "/admin/"),

    /** 仅允许独立应用身份调用的业务接口。 */
    OPEN_API("OPEN_API", "开放平台入口", "/openapi/");

    private final String value;

    private final String desc;

    private final String pathPrefix;

    public static ApiEntryEnum resolveByPath(String path) {
        if (path == null) {
            return null;
        }
        for (ApiEntryEnum entry : values()) {
            if (path.startsWith(entry.pathPrefix)) {
                return entry;
            }
        }
        return null;
    }
}
