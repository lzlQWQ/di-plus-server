package com.diluxue.diplus.base.common.enumeration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectWriter;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.util.RawValue;
import com.fasterxml.jackson.core.util.DefaultIndenter;
import com.fasterxml.jackson.core.util.DefaultPrettyPrinter;
import com.fasterxml.jackson.core.util.Separators;
import com.google.common.base.CaseFormat;

import java.util.Objects;

/** 枚举文档文本格式化器。 */
public final class BaseEnumInfoFormatter {

    private BaseEnumInfoFormatter() {
    }

    public static String format(Class<? extends BaseEnum> clazz) {
        return format(clazz, JsonMapper.builder().build());
    }

    public static String format(Class<? extends BaseEnum> clazz, ObjectMapper mapper) {
        BaseEnum[] enums = Objects.requireNonNull(clazz.getEnumConstants(), "枚举类不能为空");
        ObjectNode root = mapper.createObjectNode();
        for (BaseEnum enumValue : enums) {
            ObjectNode item = mapper.createObjectNode();
            item.putRawValue("value", new RawValue(rawValue(enumValue.getValue())));
            item.putRawValue("desc", new RawValue(rawValue(enumValue.getDesc())));
            root.set(enumValue.toString(), item);
        }

        DefaultPrettyPrinter printer = new DefaultPrettyPrinter();
        printer = printer.withSeparators(Separators.createDefaultInstance()
                .withObjectFieldValueSpacing(Separators.Spacing.NONE));
        printer.indentObjectsWith(new DefaultIndenter("\t", "\n"));
        printer.indentArraysWith(new DefaultIndenter("\t", "\n"));
        ObjectWriter writer = mapper.writer(printer);
        try {
            String enumJson = writer.writeValueAsString(root)
                    .replace("\"", "")
                    .replace("\t", "&nbsp;&nbsp;")
                    .replace("\n", "<br>");
            String prefix = "  <br>  export const "
                    + CaseFormat.UPPER_CAMEL.to(CaseFormat.UPPER_UNDERSCORE,
                    clazz.getSimpleName() + " = <br> ");
            return prefix + enumJson + " <br>";
        } catch (Exception e) {
            throw new RuntimeException("枚举文档序列化失败", e);
        }
    }

    private static String rawValue(Object value) {
        if (value == null) {
            return "null";
        }
        if (value instanceof String) {
            return "'" + value + "'";
        }
        return String.valueOf(value);
    }
}
