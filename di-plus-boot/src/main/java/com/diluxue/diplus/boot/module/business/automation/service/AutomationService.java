package com.diluxue.diplus.boot.module.business.automation.service;

import com.diluxue.diplus.boot.module.business.automation.domain.dto.AutomationUpdateDTO;
import com.diluxue.diplus.boot.module.business.automation.domain.vo.AutomationVO;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import lombok.Getter;
import lombok.experimental.Accessors;

/**
 * 公司自动化策略。各业务只注册、读取自己声明的键，管理端使用同一个目录。
 * @author Codex
 * @since 2026/12/28
 */
public interface AutomationService {

    /** 执行路径：验证键身份 -> 读取事务内配置。来源、目标和仓库授权由触发单据复核。 */
    <T> T get(Key<T> key);

    /** 查看路径：检查权限 -> 裁剪字段与引用选项。 */
    AutomationVO queryDetail();

    /** 管理路径：锁定公司配置 -> 复核授权与版本 -> 整批校验依赖并保存。 */
    AutomationVO update(AutomationUpdateDTO input);

    /** 各业务模块独立声明策略，启动时统一收集。 */
    interface Policies {
        /** 返回实际消费的常量键，不从请求生成。 */
        List<Key<?>> keys();

        /** 逐项校验通过后，对本组变更执行额外跨字段校验。 */
        default void validate(Values values) {}
    }

    /** 管理端合并后的候选值，仅用于同组策略校验。 */
    interface Values {
        /** 按本组已注册的键读取候选值。 */
        <T> T get(Key<T> key);
    }

    /** 供前后端共用的受限控件类型。 */
    enum Type { BOOLEAN, CHOICE, DECIMAL, REFERENCE, PAY_TYPE }

    /** 枚举取值，或仓库与库位选项。 */
    record Option(String value, String label, String parentValue) {
        /** 普通枚举及仓库无上级。 */
        public Option(String value, String label) {
            this(value, label, null);
        }
    }

    /** 只有工厂可声明类型及解码规则，所有参数在注册时固定。 */
    @Getter
    @Accessors(fluent = true)
    final class Key<T> {
        /** 业务目录与显示信息。 */
        private record Labels(String code, String group, String title, String description) {}
        /** 不允许浮点数舍入，统一按十进制定点比较。 */
        private record Bounds(BigDecimal min, BigDecimal max, int scale) {}

        private final Labels labels;
        private final Type type;
        private final String defaultValue;
        private final Function<String, T> parser;
        private List<Option> options = List.of();
        private List<Key<?>> dependencies = List.of();
        private Key<Long> parent;
        private Bounds bounds;
        private boolean toggleParameter;

        /** 固定所属分组与可接受的解码类型。 */
        private Key(Labels labels, Type type, String defaultValue, Function<String, T> parser) {
            this.labels = labels;
            this.type = type;
            this.defaultValue = defaultValue;
            this.parser = parser;
        }

        /** 生成带约束的新键，原键不变。 */
        private Key(Key<T> source) {
            this(source.labels, source.type, source.defaultValue, source.parser);
            options = source.options;
            dependencies = source.dependencies;
            parent = source.parent;
            bounds = source.bounds;
            toggleParameter = source.toggleParameter;
        }

        /** 开关默认关闭，拒绝空串、数字和隐式布尔转换。 */
        public static Key<Boolean> flag(String code, String group, String title, String description) {
            return new Key<>(new Labels(code, group, title, description), Type.BOOLEAN, "false", raw -> switch (raw) {
                case "true" -> true;
                case "false" -> false;
                default -> throw new IllegalArgumentException("开关值无效");
            });
        }

        /** 枚举使用首项为默认值，选项必须唯一。 */
        public static Key<String> choice(String code, String group, String title, String description, List<Option> options) {
            var allowed = List.copyOf(options);
            if (allowed.isEmpty() || allowed.stream().map(Option::value).distinct().count() != allowed.size()) {
                throw new IllegalArgumentException("选项为空或重复");
            }
            var key = new Key<String>(new Labels(code, group, title, description), Type.CHOICE,
                    Objects.requireNonNull(allowed.get(0).value()), raw -> {
                if (allowed.stream().noneMatch(option -> raw.equals(option.value()))) {
                    throw new IllegalArgumentException("选项不在目录中");
                }
                return raw;
            });
            key.options = allowed;
            return key;
        }

        /** 十进制数只接受非负普通记法，量纲与精度由业务提供。 */
        public static Key<BigDecimal> decimal(String code, String group, String title, String description, BigDecimal value) {
            return new Key<>(new Labels(code, group, title, description), Type.DECIMAL, value.toPlainString(), raw -> {
                if (!raw.matches("(?:0|[1-9][0-9]{0,17})(?:\\.[0-9]{1,12})?")) {
                    throw new IllegalArgumentException("请输入非负十进制数");
                }
                return new BigDecimal(raw);
            });
        }

        /** 可空仓库引用，仅保存授权范围内的有效主键。 */
        public static Key<Long> reference(String code, String group, String title, String description) {
            return new Key<>(new Labels(code, group, title, description), Type.REFERENCE, "", raw -> {
                if (raw.isEmpty()) return null;
                if (!raw.matches("[1-9][0-9]{0,18}")) throw new IllegalArgumentException("引用标识无效");
                return Long.valueOf(raw);
            });
        }

        /** 库位声明上级仓库键，保存时复核归属。 */
        public static Key<Long> location(String code, String group, String title, String description, Key<Long> warehouse) {
            var key = reference(code, group, title, description);
            key.parent = Objects.requireNonNull(warehouse);
            return key;
        }

        /** 仅用来精确匹配单据付款方式，禁止执行表达式。 */
        public static Key<String> payType(String code, String group, String title, String description) {
            return new Key<>(new Labels(code, group, title, description), Type.PAY_TYPE, "", raw -> {
                if (!raw.equals(raw.strip()) || !raw.matches("[\\p{IsHan}A-Za-z0-9 ()（）%％+_./-]{0,32}")) {
                    throw new IllegalArgumentException("付款方式不符合规范");
                }
                return raw;
            });
        }

        /** 声明开关依赖，任一被依赖开关关闭都不能开启本项。 */
        public Key<T> requires(Key<Boolean> dependency) {
            return requiredValue(dependency);
        }

        /** 启用时引用与匹配参数不得为空。 */
        public Key<T> requiredValue(Key<?> dependency) {
            if (type != Type.BOOLEAN) throw new IllegalArgumentException("仅开关可声明启用依赖");
            var key = new Key<>(this);
            var linked = new ArrayList<>(dependencies);
            linked.add(Objects.requireNonNull(dependency));
            key.dependencies = List.copyOf(linked);
            return key;
        }

        /** 限定非负闭区间和最大小数位数。 */
        public Key<T> range(String min, String max, String scale) {
            if (type != Type.DECIMAL) throw new IllegalArgumentException("仅数值可设置范围");
            var key = new Key<>(this);
            key.bounds = new Bounds(new BigDecimal(min), new BigDecimal(max), Integer.parseInt(scale));
            key.parse(defaultValue);
            return key;
        }

        /** 默认零值兼作关闭动作的参数，同时受修改和启停权限控制。 */
        public Key<T> zeroDisables() {
            if ((type != Type.DECIMAL && type != Type.CHOICE) || !"0".equals(defaultValue)) {
                throw new IllegalArgumentException("零值停用仅适用于默认值为 0 的枚举和数值");
            }
            var key = new Key<>(this);
            key.toggleParameter = true;
            return key;
        }

        /** 保存与执行统一校验，禁止遇到错误回退到默认值。 */
        public T parse(String raw) {
            T value = parser.apply(Objects.requireNonNull(raw));
            if (bounds != null && value instanceof BigDecimal number && (number.compareTo(bounds.min) < 0
                    || number.compareTo(bounds.max) > 0 || number.scale() > bounds.scale)) {
                throw new IllegalArgumentException("数值超出范围或精度");
            }
            return value;
        }

        /** 注册编码。 */
        public String code() { return labels.code; }
        /** 业务分组。 */
        public String group() { return labels.group; }
        /** 展示名称。 */
        public String title() { return labels.title; }
        /** 业务影响说明。 */
        public String description() { return labels.description; }
        /** 权限目录的规范编码。 */
        public String field() { return "ext_" + code(); }
        /** 可空下界。 */
        public String min() { return bounds == null ? null : bounds.min.toPlainString(); }
        /** 可空上界。 */
        public String max() { return bounds == null ? null : bounds.max.toPlainString(); }
        /** 可空小数位数。 */
        public Integer scale() { return bounds == null ? null : bounds.scale; }
    }
}
