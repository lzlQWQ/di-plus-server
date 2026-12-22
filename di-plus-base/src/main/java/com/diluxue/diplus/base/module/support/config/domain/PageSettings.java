package com.diluxue.diplus.base.module.support.config.domain;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.JsonUtil;

import java.util.List;
import java.util.Objects;

/**
 * 所有管理端分页接口使用同一组已校验的选项。没有配置记录时兼容原页面条数。
 *
 * @param defaultSize 首次加载的条数
 * @param options 可选条数
 */
public record PageSettings(int defaultSize, List<Integer> options) {
    public static final PageSettings DEFAULT = new PageSettings(10,
            List.of(5, 10, 15, 20, 30, 40, 50, 75, 100, 150, 200, 300, 500));

    public PageSettings {
        if (options == null || options.isEmpty() || options.size() > 500 || options.stream().anyMatch(
                size -> size == null || size < 1 || size > 500) || !options.contains(defaultSize)
                || options.stream().distinct().count() != options.size()) {
            throw new IllegalArgumentException("分页选项不合法");
        }
        options = options.stream().sorted().toList();
    }

    /** 使用统一 JSON 工具解析配置，拒绝小数被静默截断或数字字符串被隐式转换。 */
    public static PageSettings parse(String value, JsonUtil json) {
        try {
            var tree = json.fromJson(value, com.fasterxml.jackson.databind.JsonNode.class);
            if (tree == null || !tree.isObject() || tree.size() != 2 || !tree.path("defaultSize").isInt()
                    || !tree.path("options").isArray()) {
                throw new IllegalArgumentException();
            }
            for (var entry : tree.get("options")) {
                if (!entry.isInt()) {
                    throw new IllegalArgumentException();
                }
            }
            return Objects.requireNonNull(json.fromJson(value, PageSettings.class));
        } catch (RuntimeException invalid) {
            throw new BusinessException("分页选项须为不重复的 1 至 500 的整数，默认条数必须在选项内");
        }
    }
}
