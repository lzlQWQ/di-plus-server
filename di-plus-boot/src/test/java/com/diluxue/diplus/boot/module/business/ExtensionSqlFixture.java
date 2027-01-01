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
        // 客户档案的引用保护按生产映射复用品质方案的判断条件。
        register(config, "mapper/business/quality/QualityPlanDao.xml");
        // 仓库删除保护依赖月结，月结取数又依赖成品批次来源。
        register(config, "mapper/business/stock/StockMonthDao.xml");
        // 仓库和仓位各自复用派工交接的锁定引用片段。
        register(config, "mapper/business/dispatch/DispatchHandoverDao.xml");
        // 业务筛选按正式映射加载。
        register(config, "mapper/system/design/PageRecordDao.xml");
    }

    /**
     * 执行流程：注册外协引用 -> 补齐员工和部门检查依赖的供货、财务引用，已加载的映射沿用。
     * @param config 当前用例的独立映射配置
     */
    public static void registerCooperation(Configuration config) {
        // 供货批次与库存台账都使用通知配库的状态片段。
        register(config, "mapper/business/notice/NoticeClaimDao.xml");
        // 加工用料和调拨批次共用真实库存追溯片段，单测独立装载外协映射时也需要。
        register(config, "mapper/business/stock/StockLotDao.xml");
        // 系统管理测试无需加载页面设计映射。
        register(config, "mapper/business/cooperation/CooperationDocumentDao.xml");
        register(config, "mapper/business/sales/SalesReferencesDao.xml");
        register(config, "mapper/business/supply/SupplyDao.xml");
        register(config, "mapper/business/finance/FinanceDocumentDao.xml");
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
