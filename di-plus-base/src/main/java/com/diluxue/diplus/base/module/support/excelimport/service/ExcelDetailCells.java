package com.diluxue.diplus.base.module.support.excelimport.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import org.apache.commons.lang3.StringUtils;

/** 整档工作表的多行明细单元格。 */
public final class ExcelDetailCells {
    private ExcelDetailCells() {}
    /** 一格多行，反斜杠转义分隔符。末尾空列允许省略。 */
    public static List<List<String>> parse(String text, int width) {
        List<List<String>> result = new ArrayList<>();
        if (StringUtils.isBlank(text)) return result;
        for (String line : text.split("\\R")) {
            if (line.isBlank()) continue;
            var row = new ArrayList<String>();
            var cell = new StringBuilder();
            for (int pos = 0; pos < line.length(); pos++) {
                char ch = line.charAt(pos);
                if (ch == '\\' && pos + 1 < line.length()) {
                    char next = line.charAt(++pos);
                    if (next == 'n') cell.append('\n');
                    else if (next == '\\' || next == '|') cell.append(next);
                    else cell.append('\\').append(next);
                } else if (ch == '|') {
                    row.add(StringUtils.stripToNull(cell.toString()));
                    cell.setLength(0);
                } else cell.append(ch);
            }
            row.add(StringUtils.stripToNull(cell.toString()));
            if (row.size() > width) throw new IllegalArgumentException("明细列过多，请检查竖线分隔符");
            while (row.size() < width) row.add(null);
            result.add(row);
        }
        return result;
    }

    public static String line(Object... values) {
        return java.util.Arrays.stream(values).map(v -> v instanceof BigDecimal number ? number.toPlainString()
                : v == null ? "" : v.toString().replace("\\", "\\\\").replace("|", "\\|")
                        .replace("\r\n", "\n").replace("\n", "\\n")).collect(Collectors.joining("|"));
    }

}
