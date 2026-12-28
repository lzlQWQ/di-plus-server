package com.diluxue.diplus.base.module.support.operatelog;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.module.support.datachangelog.dao.DataChangeLogDao;
import com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query.DataChangeLogQueryDTO;
import com.diluxue.diplus.base.module.support.errorlog.ErrorLogDao;
import com.diluxue.diplus.base.module.support.errorlog.domain.dto.query.ErrorLogQueryDTO;
import com.diluxue.diplus.base.module.support.loginlog.LoginLogDao;
import com.diluxue.diplus.base.module.support.loginlog.domain.dto.query.LoginLogQueryDTO;
import com.diluxue.diplus.base.module.support.operatelog.domain.dto.query.OperateLogQueryDTO;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 四类审计日志 Mapper 动态 SQL 解析回归测试。
 *
 * @author lzl
 */
class OperateLogDaoDynamicSqlTest {

    @Test
    void auditMappersGenerateCleanSqlWithoutMerchantColumns() throws IOException {
        assertCleanAuditSql("mapper/support/LoginLogDao.xml", LoginLogDao.class, new LoginLogQueryDTO());
        assertCleanAuditSql("mapper/support/OperateLogDao.xml", OperateLogDao.class, new OperateLogQueryDTO());
        assertCleanAuditSql("mapper/support/ErrorLogDao.xml", ErrorLogDao.class, new ErrorLogQueryDTO());
        assertCleanAuditSql("mapper/support/DataChangeLogDao.xml", DataChangeLogDao.class, new DataChangeLogQueryDTO());
    }

    private void assertCleanAuditSql(String mapperResource, Class<?> mapperType, Object query) throws IOException {
        Configuration configuration = loadMapperConfiguration(mapperResource);
        for (String method : List.of("queryPage", "queryExport")) {
            MappedStatement statement = configuration.getMappedStatement(mapperType.getName() + "." + method);
            BoundSql boundSql = statement.getBoundSql(Map.of("query", query));
            String normalizedSql = boundSql.getSql().replaceAll("\\s+", " ").trim();
            assertTrue(normalizedSql.startsWith("SELECT"), mapperType.getSimpleName() + "." + method + ": " + normalizedSql);
            assertFalse(normalizedSql.contains("merchant_id"), mapperType.getSimpleName() + "." + method + ": " + normalizedSql);
            assertFalse(normalizedSql.contains("merchant_name"), mapperType.getSimpleName() + "." + method + ": " + normalizedSql);
        }
    }

    @Test
    void exportsUseTheSameColumnFiltersAndOrderAsPages() throws IOException {
        assertExportMatchesPage(LoginLogDao.class, new LoginLogQueryDTO(), "userName");
        assertExportMatchesPage(OperateLogDao.class, new OperateLogQueryDTO(), "content");
        assertExportMatchesPage(ErrorLogDao.class, new ErrorLogQueryDTO(), "module");
        assertExportMatchesPage(DataChangeLogDao.class, new DataChangeLogQueryDTO(), "businessType");
    }

    /**
     * 执行流程：绑定界面业务类型中文片段 -> 分别渲染分页和导出 -> 确认只绑定编码且保留筛选分组。
     * @throws IOException 无法读取映射时测试失败
     */
    @Test
    void businessTypeLabelsUseBoundCodesForPageAndExport() throws IOException {
        // 使用业务目录中已有的分组名称，避免把中文片段直接写入 SQL。
        PageParam.HeaderFilter filter = new PageParam.HeaderFilter();
        // 提交表头字段与页面中文名。
        filter.setField("businessType");
        filter.setValue("用户分组");
        // 用真实查询模型生成两条映射语句。
        DataChangeLogQueryDTO query = new DataChangeLogQueryDTO();
        // 模拟页面提交一个表头条件。
        query.setHeaderFilters(List.of(filter));
        // 加载生产映射，校验非空业务类型列表的参数绑定。
        Configuration config = loadMapperConfiguration("mapper/support/DataChangeLogDao.xml");
        // 分页和导出必须使用相同的业务类型翻译。
        for (String method : List.of("queryPage", "queryExport")) {
            // 只生成 SQL，不连接数据库。
            String sql = config.getMappedStatement(DataChangeLogDao.class.getName() + "." + method)
                    .getBoundSql(Map.of("query", query)).getSql().replaceAll("\\s+", " ");
            // 名称匹配的 OR 分支必须由表头条件括号包围。
            assertTrue(sql.contains("AND (INSTR(CAST(") && sql.contains("OR business_type IN ("));
            assertFalse(sql.contains("用户分组"));
        }
    }

    private void assertExportMatchesPage(Class<?> dao, PageParam query, String field) throws IOException {
        PageParam.HeaderFilter filter = new PageParam.HeaderFilter();
        filter.setField(field);
        filter.setValue("sample");
        query.setHeaderFilters(List.of(filter));
        PageParam.HeaderSort sort = new PageParam.HeaderSort();
        sort.setField(field);
        sort.setAsc(true);
        query.setHeaderSort(sort);
        Configuration config = loadMapperConfiguration("mapper/support/" + dao.getSimpleName() + ".xml");
        Map<String, PageParam> params = Map.of("query", query);
        String page = config.getMappedStatement(dao.getName() + ".queryPage")
                .getBoundSql(params).getSql().replaceAll("\\s+", " ").trim();
        String export = config.getMappedStatement(dao.getName() + ".queryExport")
                .getBoundSql(params).getSql().replaceAll("\\s+", " ").trim();
        assertTrue(page.contains("INSTR(CAST(") && page.contains(" ASC"));
        assertEquals(page + " LIMIT 10001", export);
    }

    private Configuration loadMapperConfiguration(String mapperResource) throws IOException {
        Configuration configuration = new Configuration();
        try (InputStream inputStream = Resources.getResourceAsStream(mapperResource)) {
            XMLMapperBuilder builder = new XMLMapperBuilder(
                    inputStream, configuration, mapperResource, configuration.getSqlFragments());
            builder.parse();
        }
        return configuration;
    }
}
