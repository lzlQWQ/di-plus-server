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
