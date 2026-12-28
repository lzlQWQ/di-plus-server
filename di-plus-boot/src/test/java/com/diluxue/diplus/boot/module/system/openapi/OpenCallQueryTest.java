package com.diluxue.diplus.boot.module.system.openapi;

import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.system.openapi.OpenFields.OpenCall;
import com.diluxue.diplus.boot.module.system.openapi.dao.OpenCallDao;
import com.diluxue.diplus.boot.module.system.openapi.domain.dto.query.OpenCallQueryDTO;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.io.Resources;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 验证后台调用日志的字段授权、条件绑定和员工范围，无需连接数据库。
 *
 * @author Codex
 * @since 2026/12/28
 */
class OpenCallQueryTest {

    /**
     * 执行流程：授予请求号只读权 -> 校验可用和越权列 -> 验证序列化裁剪 -> 清理线程权限。
     */
    @Test
    void onlyReadableColumnsCanFilterSortAndSerialize() {
        // 直接加载生产输出模型，确保已有字段目录与输出定义一致。
        FieldAccess access = new FieldAccess(OpenCall.class);
        // 普通用户不能查看结果码和员工姓名。
        UserPermission permissions = new UserPermission();
        // 仅允许按请求号排查调用。
        permissions.setFieldPermissions(List.of(new UserPermission.FieldGrant("openCall", "requestId", true, false)));
        // 使用线程级字段注册表，避免依赖启动顺序。
        try (FieldAccess.Scope ignored = access.activate()) {
            // 用本次测试的权限替代应用登录快照。
            RequestUtil.setPermissionSource(() -> permissions);
            // 从可读表头开始，逐步模拟修改请求中的字段名。
            OpenCallQueryDTO query = new OpenCallQueryDTO();
            // 部分请求号应通过字段及条件校验。
            query.setHeaderFilters(List.of(filter("requestId", "demo")));
            // 使用生产查询入口的相同校验器。
            PageUtil.validateHeaders(query);
            // 未授权列不能通过排序泄露相对顺序。
            PageParam.HeaderSort sort = new PageParam.HeaderSort();
            // 固定升序以排除方向校验对测试的影响。
            sort.setAsc(true);
            // 将执行人姓名作为未授权字段。
            sort.setField("actor");
            // 保留合法筛选，以便验证任一越权条件均被拒绝。
            query.setHeaderSort(sort);
            // 即使筛选合法也不能含有未授权排序。
            assertThatThrownBy(() -> PageUtil.validateHeaders(query)).isInstanceOf(BusinessException.class);
            // 清空排序后独立校验结果码筛选。
            query.setHeaderSort(null);
            // 结果码无权查看，尝试筛选待确认调用。
            query.setHeaderFilters(List.of(filter("code", "PENDING")));
            // 无权过滤在分页计数之前被拒绝。
            assertThatThrownBy(() -> PageUtil.validateHeaders(query)).isInstanceOf(BusinessException.class);
            // 构造带不可见字段的输出，检查主键和可见列保留。
            OpenCall row = new OpenCall();
            // 写入用于鉴别字段裁剪的测试值。
            row.setId("1");
            row.setRequestId("demo");
            row.setCode("PENDING");
            // 使用生产 Jackson 权限模块，检查响应只含授权属性。
            ObjectMapper mapper = new ObjectMapper().registerModule(access.jacksonModule());
            // 序列化一次，按实际响应检查输出键。
            var response = mapper.valueToTree(row);
            // 日志定位键和请求 ID 可见，其余键全部剔除。
            assertThat(response.size()).isEqualTo(2);
            assertThat(response.path("requestId").asText()).isEqualTo("demo");
            assertThat(response.path("id").asText()).isEqualTo("1");
        } finally {
            // 防止测试权限影响后续请求。
            RequestUtil.remove();
        }
    }

    /**
     * 执行流程：加载真实员工和日志映射 -> 渲染缺少姓名与结果码权限的查询 -> 校验绑定和排序 ->
     * 恢复结果码查看权后确认待确认标签出现。
     * @throws IOException 映射资源缺失时测试失败
     */
    @Test
    void filtersBeforePaginationAndKeepsStableOrder() throws IOException {
        // 只解析映射文件，不创建数据源。
        Configuration config = new Configuration();
        // 员工范围使用业务查询依赖的同一片段。
        for (String resource : List.of("mapper/support/EmployeeNameDao.xml", "mapper/system/openapi/OpenCallDao.xml")) {
            // 解析文件并将语句加入同一个配置。
            try (var stream = Resources.getResourceAsStream(resource)) {
                // 解析失败直接终止测试。
                new XMLMapperBuilder(stream, config, resource, config.getSqlFragments()).parse();
            }
        }
        // 使用包含特殊字符的字面量，不能被当成 SQL 或通配符。
        OpenCallQueryDTO query = new OpenCallQueryDTO();
        // 同时按请求 ID 与页面状态筛选。
        query.setHeaderFilters(List.of(filter("requestId", "demo_%"), filter("success", "失败")));
        // 耗时应按数值排序，默认次序用于处理同耗时记录。
        PageParam.HeaderSort sort = new PageParam.HeaderSort();
        // 指定耗时升序。
        sort.setField("duration");
        sort.setAsc(true);
        query.setHeaderSort(sort);
        // 与生产方法共用同名 SQL，缺少员工范围时拒绝关联。
        var statement = config.getMappedStatement(OpenCallDao.class.getName() + ".queryPage");
        // 无结果码权限时，待确认不能被单独筛出。
        var bound = statement.getBoundSql(Map.of("query", query, "seeCode", false));
        // 仅合并空白以比较实际 SQL。
        String sql = bound.getSql().replaceAll("\\s+", " ");
        // 所有过滤值都通过参数绑定，员工范围附在左连接上。
        assertThat(sql).contains("AND 1 = 0", "INSTR(CAST(", "c.request_id", "c.duration_ms ASC", "c.create_time DESC, c.id DESC")
                .doesNotContain("demo_%", "PENDING");
        // 两个筛选条件应各有一个占位符。
        assertThat(bound.getParameterMappings()).hasSize(2);
        // 结果码查看权允许页面区分失败和待确认。
        assertThat(statement.getBoundSql(Map.of("query", query, "seeCode", true)).getSql()).contains("PENDING");
    }

    /**
     * 执行流程：填入页面列名和文字 -> 返回生产分页校验器接收的条件。
     * @param field 页面列名
     * @param value 过滤文字
     * @return 单列表头筛选
     */
    private static PageParam.HeaderFilter filter(String field, String value) {
        // 每个条件独立构造，避免相邻表头覆盖。
        PageParam.HeaderFilter item = new PageParam.HeaderFilter();
        // 原样传入页面提交的列名及查询文本。
        item.setField(field);
        item.setValue(value);
        return item;
    }
}
