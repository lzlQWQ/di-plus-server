package com.diluxue.diplus.boot;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.module.support.helpdoc.domain.vo.HelpDocDetailVO;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 详情对象名称字段的映射与 JSON 契约测试。
 *
 * @author lzl
 * @since 2026/08/28
 */
class DetailNameContractTest {

    

    /**
     * 验证帮助文档详情分类名称保持普通 JSON 字符串。
     *
     * <p>执行流程：构造帮助文档详情对象 -> 设置目录名称 ->
     * 序列化为 JSON -> 断言名称字段为原始文本字符串。</p>
     *
     * @throws Exception JSON 序列化失败时向上抛出
     */
    @Test
    void serializesHelpDocCatalogNameAsString() throws Exception {
        // 构造帮助文档详情对象，模拟详情服务补充目录名称后的返回数据。
        HelpDocDetailVO detailVO = new HelpDocDetailVO();
        // 设置帮助文档目录文本名称，验证不再使用 Long 业务标识类型。
        detailVO.setHelpDocCatalogName("使用指南");
        // 序列化详情对象，验证目录名称维持普通字符串 JSON 语义。
        String json = new ObjectMapper().writeValueAsString(detailVO);

        assertEquals("使用指南", detailVO.getHelpDocCatalogName());
        assertTrue(json.contains("\"helpDocCatalogName\":\"使用指南\""));
    }
}
