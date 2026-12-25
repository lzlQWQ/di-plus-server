package com.diluxue.diplus.boot.module.business;

import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import java.io.IOException;
import java.io.UncheckedIOException;

/** 业务 mapper 独立测试也需加载生产环境共用的筛选片段。 */
public final class ExtensionSqlFixture {
    private ExtensionSqlFixture() {}

    public static void register(Configuration config) {
        String xml = "mapper/system/design/PageRecordDao.xml";
        if (config.isResourceLoaded(xml)) return;
        try (var source = Resources.getResourceAsStream(xml)) {
            new XMLMapperBuilder(source, config, xml, config.getSqlFragments()).parse();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
