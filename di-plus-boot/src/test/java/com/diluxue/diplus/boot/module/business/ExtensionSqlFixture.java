package com.diluxue.diplus.boot.module.business;

import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import java.io.IOException;
import java.io.UncheckedIOException;

/** 业务 mapper 独立测试也需加载生产环境共用的筛选片段。 */
public final class ExtensionSqlFixture {
    private ExtensionSqlFixture() {}

    /** 执行流程：注册引用锁片段 -> 注册动态字段片段，任一缺失即终止解析。 */
    public static void register(Configuration config) {
        // 同一测试配置可能先后解析多份档案映射。
        registerCooperation(config);
        // 业务筛选按正式映射加载。
        register(config, "mapper/system/design/PageRecordDao.xml");
    }

    /** 执行流程：定位正式外协单据映射 -> 首次注册引用片段，沿用已有映射。 */
    public static void registerCooperation(Configuration config) {
        // 员工、款号等映射只需要反向引用片段。
        register(config, "mapper/business/cooperation/CooperationDocumentDao.xml");
    }

    /** 执行流程：跳过已加载的资源 -> 读取真实映射 -> 解析失败时终止测试。 */
    private static void register(Configuration config, String xml) {
        if (config.isResourceLoaded(xml)) return;
        try (var source = Resources.getResourceAsStream(xml)) {
            new XMLMapperBuilder(source, config, xml, config.getSqlFragments()).parse();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
