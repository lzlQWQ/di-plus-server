package com.diluxue.diplus.boot;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 外部领域对象 ID JSON 注解覆盖测试。
 *
 * @author lzl
 * @since 2026/08/28
 */
class SerializeAsStringAnnotationCoverageTest {

    /**
     * 标量 Long 或 Integer ID 字段匹配规则。
     */
    private static final Pattern SCALAR_ID_FIELD = Pattern.compile(
            "(?m)^\\s*private (?:Long|Integer) (id|[A-Za-z0-9]*Id|createBy|updateBy);\\s*$");

    /**
     * Long 或 Integer ID 集合字段匹配规则。
     */
    private static final Pattern COLLECTION_ID_FIELD = Pattern.compile(
            "(?m)^\\s*private (?:List|Set)<(?:Long|Integer)> ([A-Za-z0-9]*(?:Id|Ids|IdList|IdSet));\\s*$");

    /**
     * 保持数字 JSON 契约的普通整数字段，不能按业务主键强制转字符串。
     * <p>包含固定表格编号 {@code tableId}，以及排产生产节点的普通整数外部ID {@code externalId}
     * （按排产档案技术方案，{@code externalId} 允许负值且不作主键、唯一键或关联键，前后端统一按整数契约收发）。</p>
     */
    private static final Set<String> SCALAR_NUMBER_FIELD_EXCEPTIONS = Set.of(
            "com/diluxue/diplus/base/module/support/table/domain/dto/TableColumnUpdateDTO.java#tableId",
            "com/diluxue/diplus/base/module/support/table/domain/TableColumnEntity.java#tableId",
            "com/diluxue/diplus/boot/module/business/aps/node/domain/dto/ApsNodeAddDTO.java#externalId",
            "com/diluxue/diplus/boot/module/business/aps/node/domain/dto/ApsNodeUpdateDTO.java#externalId",
            "com/diluxue/diplus/boot/module/business/aps/node/domain/vo/ApsNodeVO.java#externalId");

    /**
     * 验证所有对外领域对象的 ID 字段均具有强制字符串契约注解。
     *
     * <p>执行流程：遍历基础与管理端领域源码 -> 匹配标量和集合 ID 字段 ->
     * 检查字段前邻近区域是否存在对应注解 -> 缺失时使测试失败。</p>
     *
     * @throws IOException 读取领域源码失败时向上抛出
     */
    @Test
    void annotatesEveryExternalDomainIdField() throws IOException {
        // 定位 Maven 多模块根目录，便于在管理端测试中同时检查公共基础模块。
        Path serverRoot = Path.of("..").toAbsolutePath().normalize();
        // 列出需要检查的公共基础模块和管理端领域源码目录。
        List<Path> sourceRoots = List.of(
                serverRoot.resolve("di-plus-base/src/main/java"),
                serverRoot.resolve("di-plus-boot/src/main/java"));

        // 逐个扫描领域源码目录，防止新增 DTO 或 VO 时漏加 ID 契约注解。
        for (Path sourceRoot : sourceRoots) {
            // 递归读取领域源码文件，并跳过仅用于持久化的实体类。
            try (Stream<Path> paths = Files.walk(sourceRoot)) {
                paths.filter(path -> path.toString().contains("domain"))
                        .filter(path -> !path.toString().contains("entity"))
                        .filter(path -> path.toString().endsWith(".java"))
                        // 校验每个外部领域对象的标量和集合 ID 注解覆盖。
                        .forEach(this::assertIdAnnotationCoverage);
            }
        }
    }

    /**
     * 校验单个领域源码文件中的 ID 字段注解。
     *
     * <p>执行流程：读取源码内容 -> 查找标量 ID -> 校验 SerializeAsString；
     * 查找集合 ID -> 校验 SerializeElementsAsString。</p>
     *
     * @param sourceFile 待检查的领域源码文件
     */
    private void assertIdAnnotationCoverage(Path sourceFile) {
        try {
            // 读取当前领域对象源码，用于定位 ID 字段与其前置注解。
            String source = Files.readString(sourceFile);
            // 校验所有标量 ID 字段均使用强制字符串注解。
            assertAnnotationBeforeEveryField(sourceFile, source, SCALAR_ID_FIELD, "@SerializeAsString");
            // 校验所有 ID 集合字段均使用集合元素字符串注解。
            assertAnnotationBeforeEveryField(sourceFile, source, COLLECTION_ID_FIELD, "@SerializeElementsAsString");
        } catch (IOException exception) {
            throw new IllegalStateException("读取 ID 注解覆盖检查文件失败：" + sourceFile, exception);
        }
    }

    /**
     * 校验匹配字段前是否存在指定 ID 注解。
     *
     * <p>执行流程：逐个匹配字段 -> 识别当前字段名称与例外清单 ->
     * 仅检查字段前连续的 Javadoc 和注解块 -> 缺失时输出文件与字段定位信息并失败。</p>
     *
     * @param sourceFile 当前检查的源码文件
     * @param source 当前检查的完整源码内容
     * @param fieldPattern 需要覆盖的字段匹配规则
     * @param expectedAnnotation 当前字段必须具备的注解
     */
    private void assertAnnotationBeforeEveryField(Path sourceFile, String source, Pattern fieldPattern,
                                                  String expectedAnnotation) {
        // 创建字段匹配器，按源码顺序检查每个业务 ID 字段。
        Matcher matcher = fieldPattern.matcher(source);
        while (matcher.find()) {
            // 提取当前字段名称，用于识别保持数字契约的显式例外。
            String fieldName = matcher.group(1);
            // 生成相对模块根目录的字段标识，保证例外范围精确到单一字段。
            String fieldKey = relativeFieldKey(sourceFile, fieldName);
            if (SCALAR_NUMBER_FIELD_EXCEPTIONS.contains(fieldKey)) {
                continue;
            }

            // 只读取当前字段前连续的注释和注解行，避免前一字段的注解造成假阳性。
            String annotationBlock = getCurrentFieldAnnotationBlock(source, matcher.start());
            assertTrue(annotationBlock.contains(expectedAnnotation),
                    () -> "缺少 " + expectedAnnotation + "：" + sourceFile + " -> " + matcher.group().trim());
        }
    }

    /**
     * 生成字段在服务端模块内的唯一标识。
     *
     * <p>执行流程：从源码路径定位 main/java 根目录 -> 截取 Java 相对路径 ->
     * 拼接字段名称，供例外清单精确匹配。</p>
     *
     * @param sourceFile 当前检查的源码文件
     * @param fieldName 当前字段名称
     * @return 模块内唯一字段标识
     */
    private String relativeFieldKey(Path sourceFile, String fieldName) {
        // 定位源码根目录后的相对路径，避免本机绝对路径影响测试结果。
        String sourcePath = sourceFile.toString().replace('\\', '/');
        // 截取 main/java 之后的稳定包路径，确保白名单仅匹配目标字段。
        String relativePath = sourcePath.substring(sourcePath.indexOf("main/java/") + "main/java/".length());
        return relativePath + "#" + fieldName;
    }

    /**
     * 获取仅属于当前字段的连续前置注释与注解块（支持跨行注解参数列表）。
     *
     * <p>执行流程：定位字段所在行 -> 自下而上按括号嵌套深度收集空行、Javadoc 与完整多行注解 ->
     * 遇到前一字段或代码边界（分号、非注解内花括号）立即停止 -> 返回当前字段可用的注解块。</p>
     *
     * @param source 当前检查的完整源码内容
     * @param fieldOffset 当前字段在源码中的起始位置
     * @return 当前字段前连续的注释与注解文本
     */
    private String getCurrentFieldAnnotationBlock(String source, int fieldOffset) {
        // 分割源码为行，便于以字段为边界精确检查相邻注解。
        String[] lines = source.substring(0, fieldOffset).split("\\R", -1);
        // 从字段前一行开始向上收集当前字段的前置块，跟踪跨行注解的圆括号深度。
        StringBuilder annotationBlock = new StringBuilder();
        int parenDepth = 0;
        for (int index = lines.length - 1; index >= 0; index--) {
            // 去除行首尾空白后判断该行是否仍属于当前字段的前置块。
            String line = lines[index].trim();
            if (line.isEmpty() || line.startsWith("/*")
                    || line.startsWith("*") || line.startsWith("*/") || line.startsWith("//")) {
                annotationBlock.insert(0, line + System.lineSeparator());
                continue;
            }
            if (parenDepth == 0 && (line.endsWith(";") || line.endsWith("{") || line.endsWith("}"))) {
                break;
            }
            int nextDepth = parenDepth + reverseParenDelta(line);
            if (parenDepth > 0 || line.startsWith("@") || nextDepth > 0) {
                annotationBlock.insert(0, line + System.lineSeparator());
                parenDepth = Math.max(0, nextDepth);
                continue;
            }
            break;
        }
        return annotationBlock.toString();
    }

    /** 自底向上扫描单行源码时的圆括号净变化（右括号加一、左括号减一，忽略字符串字面量）。 */
    private int reverseParenDelta(String line) {
        int delta = 0;
        boolean inString = false;
        boolean escaped = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (escaped) {
                escaped = false;
                continue;
            }
            if (ch == '\\' && inString) {
                escaped = true;
                continue;
            }
            if (ch == '"') {
                inString = !inString;
                continue;
            }
            if (!inString) {
                if (ch == ')') {
                    delta++;
                } else if (ch == '(') {
                    delta--;
                }
            }
        }
        return delta;
    }
}
