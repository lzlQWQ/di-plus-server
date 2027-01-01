package com.diluxue.diplus.boot.module.support;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.module.support.feedback.dao.FeedbackDao;
import com.diluxue.diplus.base.module.support.feedback.domain.dto.query.FeedbackQueryDTO;
import com.diluxue.diplus.base.module.support.helpdoc.dao.HelpDocDao;
import com.diluxue.diplus.base.module.support.helpdoc.domain.dto.query.HelpDocViewRecordQueryDTO;
import com.diluxue.diplus.base.module.support.message.dao.BusinessMessageDao;
import com.diluxue.diplus.base.module.support.message.domain.dto.query.BusinessMessageQueryDTO;
import com.diluxue.diplus.boot.module.system.openapi.dao.OpenCallDao;
import com.diluxue.diplus.boot.module.system.openapi.domain.dto.query.OpenCallQueryDTO;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

/**
 * 用真实 Mapper 和分页插件检查按员工姓名过滤时的总数查询。
 *
 * @author Codex
 * @since 2027/01/01
 */
class EmployeeNamePaginationTest {

    /**
     * 执行流程：构造两种关键词查询 -> 分别添加独立的姓名表头及依赖姓名的代办标签场景。
     *
     * @return 各查询入口、请求对象及可选的表头字段
     */
    private static Stream<Arguments> nameFilters() {
        // 反馈关键词覆盖搜索框允许的 25 字符上限。
        FeedbackQueryDTO feedback = new FeedbackQueryDTO();
        // 关键词单独触发姓名匹配，不叠加表头条件。
        feedback.setSearchWord("查询反馈人".repeat(5));
        // 帮助文档的关键词与访问 IP 等字段组成联合筛选。
        HelpDocViewRecordQueryDTO views = new HelpDocViewRecordQueryDTO();
        // 构造与文档访问者姓名匹配的搜索词。
        views.setKeywords("李明");
        // 各入口独立生成总数 SQL，避免组合筛选掩盖漏掉的关联。
        return Stream.of(
                arguments(FeedbackDao.class, feedback, null),
                arguments(FeedbackDao.class, new FeedbackQueryDTO(), "userName"),
                arguments(HelpDocDao.class, views, null),
                arguments(HelpDocDao.class, new HelpDocViewRecordQueryDTO(), "userName"),
                arguments(BusinessMessageDao.class, new BusinessMessageQueryDTO(), "receiverUserName"),
                arguments(OpenCallDao.class, new OpenCallQueryDTO(), "actor"),
                arguments(OpenCallDao.class, new OpenCallQueryDTO(), "delegated"));
    }

    /**
     * 执行流程：加载共享片段和目标映射 -> 有表头时仅绑定该列，否则沿用关键词 ->
     * 分别在姓名无权、全量及本人兼部门范围下生成总数 SQL -> 比对关联、范围和参数绑定。
     *
     * @param dao 实际查询接口
     * @param query 独立的查询条件
     * @param field 仅表头场景提供的字段
     * @throws IOException 未能加载生产映射时测试失败
     */
    @ParameterizedTest
    @MethodSource("nameFilters")
    void countRetainsScopedEmployeeJoin(Class<?> dao, PageParam query, String field) throws IOException {
        // 开放平台映射在启动模块，另外三项属于公共支撑。
        String folder = dao == OpenCallDao.class ? "mapper/system/openapi/" : "mapper/support/";
        // 每个场景独立解析实际资源，避免同名片段互相干扰。
        Configuration config = new Configuration();
        // 先注册员工范围，再解析引用它的查询。
        for (String resource : List.of("mapper/support/EmployeeNameDao.xml", folder + dao.getSimpleName() + ".xml")) {
            // 直接读取类路径中的生产 XML，不连接数据库。
            try (var input = Resources.getResourceAsStream(resource)) {
                // 合并所有动态 SQL 分支与共享员工范围。
                new XMLMapperBuilder(input, config, resource, config.getSqlFragments()).parse();
            }
        }
        if (field != null) {
            // 按页面显示值绑定姓名或代办类型。
            PageParam.HeaderFilter filter = new PageParam.HeaderFilter();
            // 使用每个页面已登记的表头字段。
            filter.setField(field);
            // 代办类型的标签同样依赖姓名是否可见。
            filter.setValue("delegated".equals(field) ? "应用" : "李明");
            // 本次只测一个过滤分支。
            query.setHeaderFilters(List.of(filter));
        }
        // 对齐 DAO 的参数名和查询方法，查阅记录另需指定所属文档。
        var params = new HashMap<String, Object>();
        if (query instanceof HelpDocViewRecordQueryDTO views) {
            // 文档主键始终参与分页过滤。
            views.setHelpDocId(7L);
            // 记录查询使用独立参数名。
            params.put("queryDTO", views);
        } else {
            // 其他分页入口共用 query 参数。
            params.put("query", query);
        }
        // 只渲染当前页面的分页语句。
        var statement = config.getMappedStatement(dao.getName() + (dao == HelpDocDao.class ? ".queryViewRecordList" : ".queryPage"));
        // 采用项目相同的 MySQL 分页及默认关联优化。
        var interceptor = new PaginationInnerInterceptor(DbType.MYSQL);
        // 全量可见且无需绑定范围参数，验证插件仍能识别姓名条件依赖的左关联。
        ResolvedDataScope all = new ResolvedDataScope(ResolvedDataScope.Kind.ALL, 17L, List.of());
        // 非空范围还必须保持部门和本人占位符。
        ResolvedDataScope limited = new ResolvedDataScope(ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS, 17L, List.of(9L));
        // 覆盖无范围参数和有绑定参数两类派生表，避免仅靠占位符碰巧保留关联。
        for (ResolvedDataScope scope : new ResolvedDataScope[]{null, all, limited}) {
            // 与当前会话解析出的员工姓名范围保持一致。
            params.put("employeeScope", scope);
            // 从动态映射取实际明细 SQL 和参数表。
            var bound = statement.getBoundSql(params);
            // 分页插件先生成总数查询，丢失派生表将使姓名条件引用不存在的列。
            String count = interceptor.autoCountSql(new Page<>(), bound.getSql());
            // 总数仍须关联员工且按姓名过滤，排序不参与总数计算。
            assertThat(count).containsIgnoringCase("LEFT JOIN").contains("AS visible_employee_name", "visible_employee_id = ")
                    .contains("visible_employee.visible_employee_name").doesNotContainIgnoringCase("ORDER BY");
            // 总数查询复用原明细参数映射，不能删除任何已绑定的范围或过滤条件。
            assertThat(count.chars().filter(ch -> ch == '?').count()).isEqualTo(bound.getParameterMappings().size());
            // 员工范围仅作用于派生表，不能让主表的逻辑删除条件掩盖员工范围丢失。
            if (scope == null) {
                // 缺姓名权时拒绝关联任何员工。
                assertThat(count).contains("WHERE deleted = 0 AND 1 = 0) visible_employee");
            } else if (scope == limited) {
                // 本人与所在授权部门均可匹配，两个条件同时留在子查询内。
                assertThat(count).contains("WHERE deleted = 0 AND (department_id IN (?) OR id = ?)) visible_employee");
            } else {
                // 全量权限仍须排除已删除员工，不能错误套用拒绝条件。
                assertThat(count).contains("WHERE deleted = 0) visible_employee");
            }
        }
    }
}
