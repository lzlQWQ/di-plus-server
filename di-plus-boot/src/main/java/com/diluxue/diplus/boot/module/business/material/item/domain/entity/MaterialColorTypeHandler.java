package com.diluxue.diplus.boot.module.business.material.item.domain.entity;

import com.diluxue.diplus.base.common.json.typehandler.AbstractJsonListTypeHandler;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;

import java.io.IOException;
import java.io.StringWriter;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/**
 * 只兼容物料颜色列的两种实际存储格式。业务、审计和对外接口始终只得到字典色号。
 * 旧行的来源主键和色名随行保留，禁止把名称或对象文本当成色号。
 *
 * @author Codex
 * @since 2026/12/30
 */
public final class MaterialColorTypeHandler extends AbstractJsonListTypeHandler<String> {

    /**
     * 实体映射和 XML 映射使用相同的色号类型。其他 JSON 字段仍沿用各自的转换器。
     * @param type MyBatis 传入的列表属性类型
     */
    public MaterialColorTypeHandler(Class<?> type) {
        super(new TypeReference<>() {});
    }

    /**
     * 数据库历史颜色行。顺序按旧格式从零开始，单纯浏览不调整原顺序。
     * @param id 来源记录键，不能用字典键代替
     * @param code 色号，关联货位、条码和款号用料
     * @param name 来源名称，业务显示仍使用授权字典
     * @param sortOrder 来源保存的次序
     */
    private record Entry(String id, String code, String name, Integer sortOrder) {
        /** 仅含色号的行沿用现有字符串协议。 */
        private boolean structured() {
            return id != null || name != null || sortOrder != null;
        }
    }

    /** 将保存所需的原行限定在数据库映射内，普通序列化和列表比较只能读取色号。 */
    private static final class ColorCodes extends AbstractList<String> {
        /** 与色号列表位置一一对应的只读原行。 */
        private final List<Entry> entries;

        /** 保留当前记录的来源，禁止复用其他档案的主键。 */
        private ColorCodes(List<Entry> entries) {
            this.entries = List.copyOf(entries);
        }

        /** 获取传给业务层的原色号。 */
        @Override
        public String get(int index) {
            return entries.get(index).code();
        }

        /** 原始顺序和行数直接用于条码与库存维度比对。 */
        @Override
        public int size() {
            return entries.size();
        }
    }

    /**
     * 逐项识别色号和历史明细。未知或无效内容拒绝读写，避免跳过异常行后覆盖原数据。
     * @param json material_item.colors 中的完整数组
     * @return 原顺序的色号列表，SQL 空值由 MyBatis 处理
     */
    @Override
    public List<String> parse(String json) {
        // 与通用转换器共用同一个 Jackson 配置，不改变别的业务字段。
        var mapper = getObjectMapper();
        try (var parser = mapper.createParser(json)) {
            if (parser.nextToken() != JsonToken.START_ARRAY) throw malformed();
            // 任何不认识的来源字段都不能在重新选择时被无声抹去。
            var entryReader = mapper.readerFor(Entry.class).with(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
            // 同一列可能同时保留原有行和本系统后来新增的字典色号。
            var entries = new ArrayList<Entry>();
            while (parser.nextToken() != JsonToken.END_ARRAY) {
                // 只按元素自身的格式取值，不用第一条推断其余内容。
                Entry entry;
                if (parser.currentToken() == JsonToken.VALUE_STRING) {
                    entry = new Entry(null, parser.getText(), null, null);
                } else if (parser.currentToken() == JsonToken.START_OBJECT) {
                    entry = entryReader.readValue(parser);
                    if (!entry.structured()) throw malformed();
                } else throw malformed();
                if (entry.code() == null || entry.code().isBlank()) throw malformed();
                entries.add(entry);
            }
            if (parser.nextToken() != null) throw malformed();
            return new ColorCodes(entries);
        } catch (IOException invalid) {
            throw malformed();
        }
    }

    /** 不把原始 JSON 或业务名称写进错误信息。 */
    private static IllegalArgumentException malformed() {
        return new IllegalArgumentException("物料颜色数据不完整，请核对来源色号及格式");
    }

    /**
     * 仅在用户明确修改颜色并已通过字典与关联校验后，按色号保留同一档案的旧行元数据。
     * @param original 已锁定档案中的原始色号
     * @param requested 用户核对后的完整选区
     * @return 既有行保留来源主键，新增项沿用本系统的字符串格式
     */
    public static List<String> retain(List<String> original, List<String> requested) {
        if (!(original instanceof ColorCodes codes) || requested == null || original.equals(requested)) {
            return original != null && original.equals(requested) ? original : requested;
        }
        // 色号必须唯一，存在歧义时不允许任选一个历史主键写回。
        var byCode = new HashMap<String, Entry>();
        for (var entry : codes.entries) {
            if (byCode.put(entry.code(), entry) != null) throw malformed();
        }
        // 重新选择后的行序仅作用于已授权提交的颜色列。
        var entries = new ArrayList<Entry>(requested.size());
        for (String code : requested) {
            // 新增色号没有外部来源键，禁止编造来源编号。
            var prior = byCode.get(code);
            entries.add(prior != null && prior.structured()
                    ? new Entry(prior.id(), prior.code(), prior.name(), entries.size())
                    : new Entry(null, code, null, null));
        }
        return new ColorCodes(entries);
    }

    /**
     * 按原来源格式写回保留行。新档案使用标准字符串列表。
     * @param value 已通过物料服务校验的颜色数组
     * @return 数据库颜色列的 JSON
     */
    @Override
    public String toJson(Object value) {
        if (!(value instanceof ColorCodes codes)) return super.toJson(value);
        // 只在数据库写入路径需要历史元数据，不能让通用接口返回历史对象。
        var buffer = new StringWriter();
        try (var output = getObjectMapper().createGenerator(buffer)) {
            output.writeStartArray();
            for (var entry : codes.entries) {
                if (entry.structured()) output.writeObject(entry);
                else output.writeString(entry.code());
            }
            output.writeEndArray();
        } catch (IOException invalid) {
            throw malformed();
        }
        return buffer.toString();
    }
}
