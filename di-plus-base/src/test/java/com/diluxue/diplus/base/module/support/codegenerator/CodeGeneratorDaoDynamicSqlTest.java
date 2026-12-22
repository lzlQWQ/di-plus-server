package com.diluxue.diplus.base.module.support.codegenerator;

import com.diluxue.diplus.base.module.support.codegenerator.dao.CodeGeneratorDao;
import com.diluxue.diplus.base.module.support.codegenerator.domain.dto.query.TableQueryDTO;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 验证代码生成器分页查询的配置时间排序与表名筛选。
 *
 * @author Codex
 * @since 2026/11/02
 */
class CodeGeneratorDaoDynamicSqlTest {

    /**
     * 验证全部表和按表名筛选时均在数据库中按代码配置时间倒序排列。
     *
     * 执行流程：加载生产 Mapper -> 构造表名查询条件 -> 生成实际 SQL ->
     * 空关键字时确认不加筛选；非空关键字时确认参数绑定 -> 核对配置时间倒序和有效配置关联条件。
     *
     * @param keywords 表名关键字，包含未填写、空字符串和正常筛选值
     * @throws IOException Mapper 文件读取失败时抛出
     */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "product_")
    void ordersTablesByConfigTimeDescending(String keywords) throws IOException {
        // 独立加载生产 Mapper，只验证 SQL 生成，无需连接数据库。
        Configuration configuration = new Configuration();
        // 代码生成器实际使用的 Mapper 资源路径。
        String mapperResource = "mapper/support/CodeGeneratorDao.xml";
        // 读取并解析 Mapper，在解析完成后关闭输入流。
        try (InputStream inputStream = Resources.getResourceAsStream(mapperResource)) {
            // 保留生产动态 SQL 和参数映射，避免测试自行拼装查询。
            XMLMapperBuilder mapperBuilder = new XMLMapperBuilder(
                    inputStream, configuration, mapperResource, configuration.getSqlFragments());
            // 注册生产分页查询语句，供后续按不同关键字生成 SQL。
            mapperBuilder.parse();
        }

        // 使用与管理端页面一致的查询对象承载表名筛选条件。
        TableQueryDTO query = new TableQueryDTO();
        // 分别覆盖未填写、空字符串和按表名筛选的查询路径。
        query.setTableNameKeywords(keywords);
        // 定位分页接口实际调用的数据库查询。
        MappedStatement statement = configuration.getMappedStatement(CodeGeneratorDao.class.getName() + ".queryTableList");
        // 按 DAO 的 queryDTO 参数名生成包含参数映射的 SQL。
        BoundSql boundSql = statement.getBoundSql(Map.of("queryDTO", query));
        // 统一 XML 排版产生的空白，便于核对查询语义。
        String sql = boundSql.getSql().replaceAll("\\s+", " ").trim();

        // 排序必须使用页面配置时间对应的字段，并在分页前由数据库完成。
        assertTrue(sql.endsWith("ORDER BY code_generator_config.update_time desc, `tables`.table_name ASC"), sql);
        // 保留未配置表的左关联查询，仅关联有效配置记录。
        assertTrue(sql.contains("left join code_generator_config"), sql);
        // 已删除配置不参与配置时间展示及排序。
        assertTrue(sql.contains("code_generator_config.deleted = 0"), sql);
        // 非空关键字仍通过绑定参数筛选，空关键字不增加筛选条件。
        assertEquals(keywords != null && !keywords.isEmpty(), sql.contains("INSTR(`tables`.table_name,?)"), sql);
    }
}
