package com.diluxue.diplus.boot.module.system.datascope;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import com.diluxue.diplus.base.common.domain.BaseEntity;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

/**
 * Wrapper 与静态 XML 共享的商户数据权限隔离测试模型，不注册到生产应用。
 *
 * @author Codex
 * @since 2026/09/08
 */
public final class DataScopeSqlFixture {

    /**
     * 测试逻辑表名，仅用于离线 SQL 片段与参数绑定验证。
     */
    public static final String TABLE = "ncr_scope_fixture";

    /**
     * 测试动态 XML 的固定类路径资源定位。
     */
    public static final String XML = "mapper/datascope/DataScopeFixtureMapper.xml";

    /**
     * 私有构造器，禁止外部实例化工具夹具类。
     *
     * 执行流程：步骤一 -> 阻止外部创建实例。
     */
    private DataScopeSqlFixture() {
    }

    /**
     * 在给定 MyBatis 配置中注册测试实体元数据与动态 XML 语句。
     *
     * 执行流程：步骤一 -> 初始化全局逻辑删除配置 -> 步骤二 -> 开启下划线转驼峰并注册 Mapper 接口 ->
     * 步骤三 -> 解析并加载测试专用动态 XML。
     *
     * @param configuration 当前测试用例独占的 MyBatis 配置实例
     * @throws IOException 测试 XML 资源读取失败时抛出
     */
    public static void register(MybatisConfiguration configuration) throws IOException {
        // 创建全局配置容器以确保逻辑删除元数据正确生效
        GlobalConfig global = new GlobalConfig();
        // 创建数据库默认逻辑删除约定配置（0 未删除、1 已删除）
        GlobalConfig.DbConfig db = new GlobalConfig.DbConfig();
        // 将数据库配置绑定到全局配置对象
        global.setDbConfig(db);
        // 将全局配置挂载到当前测试独占的 MyBatisConfiguration
        GlobalConfigUtils.setGlobalConfig(configuration, global);
        // 开启标准驼峰自动映射
        configuration.setMapUnderscoreToCamelCase(true);
        // 注册测试 Mapper 接口以初始化实体表结构信息
        configuration.addMapper(Mapper.class);
        // 读取类路径下的测试动态 XML 并解析至同一配置
        try (InputStream input = Resources.getResourceAsStream(XML)) {
            // 解析 XML 映射语句与公共 SQL 片段
            new XMLMapperBuilder(input, configuration, XML, configuration.getSqlFragments()).parse();
        }
    }

    /**
     * 测试专用业务实体，公共创建人字段继承自 {@link BaseEntity}。
     *
     * @author Codex
     * @since 2026/09/08
     */
    @Data
    @EqualsAndHashCode(callSuper = true)
    @TableName(TABLE)
    public static class Row extends BaseEntity {

        /**
         * 固定测试记录主键。
         */
        @TableId(type = IdType.INPUT)
        private Long id;

        /**
         * 当前记录的来源商户主键标识。
         */
        private Long sourceMerchantId;

        /**
         * 当前记录的接收商户主键标识。
         */
        private Long receiveMerchantId;

        /**
         * 用于验证业务筛选条件分组与更新写入结果的标记字段。
         */
        private Integer marker;

        /**
         * 逻辑删除标记字段。
         */
        @TableLogic
        private Integer deleted;
    }

    /**
     * 测试领域的 SQL 映射接口，不承载任何生产业务表。
     *
     * @author Codex
     * @since 2026/09/08
     */
    public interface Mapper extends BaseMapper<Row> {

        /**
         * 按来源商户维度查询可见记录；缺少有效权限对象时失败关闭返回零行。
         *
         * @param dataScope 服务端已解析的不可变数据权限对象
         * @return 可见记录列表
         */
        List<Row> selectSource(@Param("dataScope") ResolvedDataScope dataScope);

        /**
         * 按接收商户维度联查可见记录；权限固定施加在主表别名上。
         *
         * @param dataScope 服务端已解析的不可变数据权限对象
         * @return 可见记录列表
         */
        List<Row> selectReceive(@Param("dataScope") ResolvedDataScope dataScope);

        /**
         * 按接收商户维度分页查询可见记录。
         *
         * @param page 分页参数对象
         * @param dataScope 服务端已解析的不可变数据权限对象
         * @return 可见分页结果
         */
        IPage<Row> selectReceivePage(IPage<Row> page, @Param("dataScope") ResolvedDataScope dataScope);

        /**
         * 统计接收商户维度下的可见记录总数。
         *
         * @param dataScope 服务端已解析的不可变数据权限对象
         * @return 可见记录总数
         */
        long countReceive(@Param("dataScope") ResolvedDataScope dataScope);

        /**
         * 执行包含业务 OR 分组的受控更新；越权记录返回零更新行数。
         *
         * @param dataScope 服务端已解析的不可变数据权限对象
         * @param marker 目标更新标记值
         * @return 实际影响行数
         */
        int updateReceive(@Param("dataScope") ResolvedDataScope dataScope, @Param("marker") int marker);

        /**
         * 按接收商户维度执行受控逻辑删除。
         *
         * @param dataScope 服务端已解析的不可变数据权限对象
         * @return 实际逻辑删除行数
         */
        int deleteReceive(@Param("dataScope") ResolvedDataScope dataScope);
    }
}
