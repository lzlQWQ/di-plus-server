package com.diluxue.diplus.base.common.json.deserializer;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.ObjectCodec;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import java.io.IOException;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;

/**
 * 文件主键反序列化器，用于将前端上传组件传入的文件列表、文件对象或主键标量转换为单文件主键。
 *
 * @author lzl
 * @date 2026-11-10
 */
@Slf4j
public class FileIdVoDeserializer extends JsonDeserializer<Long> {

    /**
     * 将 JSON 节点反序列化为文件主键。
     *
     * 执行流程：步骤一 -> 读取当前字段的 JSON 语法树节点，若为空节点则返回 null ->
     * 步骤二 -> 若为数组节点则依次提取首个有效文件主键并返回，若为非数组节点则直接提取单节点的文件主键。
     *
     * @param jsonParser JSON 解析器
     * @param deserializationContext 反序列化上下文
     * @return 解析得到的文件主键，为空时返回 null
     * @throws IOException JSON 读取或格式非法时抛出异常
     */
    @Override
    public Long deserialize(JsonParser jsonParser, DeserializationContext deserializationContext) throws IOException {
        // 获取当前 JSON 解析器的编解码器，用于读取完整语法树节点
        ObjectCodec objectCodec = jsonParser.getCodec();
        // 读取当前属性对应的 JSON 节点，兼容数组、对象与标量三种入参形态
        JsonNode listOrObjectNode = objectCodec.readTree(jsonParser);
        // 判断节点是否为空或 JSON null，为空时直接返回空引用
        if (listOrObjectNode == null || listOrObjectNode.isNull()) {
            return null;
        }
        // 判断当前节点是否为前端上传组件提交的文件对象数组
        if (listOrObjectNode.isArray()) {
            for (JsonNode itemNode : listOrObjectNode) {
                // 从数组元素节点中解析单文件主键
                Long fileId = parseFileId(jsonParser, itemNode);
                if (fileId != null) {
                    return fileId;
                }
            }
            return null;
        }
        // 非数组节点直接按单个文件对象或标量解析文件主键
        return parseFileId(jsonParser, listOrObjectNode);
    }

    /**
     * 从单个 JSON 节点（文件对象或标量节点）中提取长整型文件主键。
     *
     * 执行流程：步骤一 -> 判断节点是否为空，若为对象节点则提取其 id 子节点 ->
     * 步骤二 -> 若目标节点为整数则直接转为长整型返回 ->
     * 步骤三 -> 若目标节点为文本则去除首尾空白并解析为长整型，格式非法时记录错误日志并抛出反序列化异常。
     *
     * @param jsonParser JSON 解析器
     * @param node 单个文件节点或标量节点
     * @return 解析出的文件主键，无有效值时返回 null
     * @throws InvalidFormatException 文件主键文本无法解析为 Long 时抛出异常
     */
    private Long parseFileId(JsonParser jsonParser, JsonNode node) throws InvalidFormatException {
        // 判断入参节点是否为空或 JSON null
        if (node == null || node.isNull()) {
            return null;
        }
        // 定位承载文件主键的目标节点，对象节点取 id 属性，标量节点取自身
        JsonNode targetNode = node.isObject() ? node.get("id") : node;
        // 判断目标主键节点是否缺失或为 JSON null
        if (targetNode == null || targetNode.isNull()) {
            return null;
        }
        // 判断目标节点是否为整型数字，若是则直接读取长整型值
        if (targetNode.isIntegralNumber()) {
            // 直接提取整型节点的长整型数值并返回
            return targetNode.longValue();
        }
        // 将目标节点转换为字符串形式以支持大整数字符串传输契约
        String rawText = targetNode.asText();
        // 判断主键文本是否为空白字符串
        if (StringUtils.isBlank(rawText)) {
            return null;
        }
        // 去除主键文本首尾空白字符，准备做长整型转换
        String trimmedText = rawText.trim();
        try {
            // 将去除空白后的数字文本解析为长整型文件主键
            return Long.valueOf(trimmedText);
        } catch (NumberFormatException exception) {
            // 记录文件主键反序列化格式错误日志，便于排查非法请求参数
            log.error("文件主键反序列化 - 解析文件ID失败, rawId: {}", trimmedText, exception);
            // 构造并抛出标准 Jackson 格式异常，交由全局异常处理器返回参数格式错误
            throw InvalidFormatException.from(jsonParser, "文件ID格式错误", trimmedText, Long.class);
        }
    }
}
