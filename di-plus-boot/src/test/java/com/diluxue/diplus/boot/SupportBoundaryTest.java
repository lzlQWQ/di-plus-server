package com.diluxue.diplus.boot;

import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.domain.DataScopeViewTypeVO;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeService;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.stereotype.Controller;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.springframework.context.support.StaticApplicationContext;
import org.springframework.objenesis.SpringObjenesis;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.message.constant.BusinessMessageBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.message.dao.BusinessMessageDao;
import com.diluxue.diplus.base.module.support.message.domain.dto.query.BusinessMessageQueryDTO;
import com.diluxue.diplus.base.module.support.message.domain.dto.BusinessMessageSendDTO;
import com.diluxue.diplus.base.module.support.message.service.impl.BusinessMessageServiceImpl;
import org.springframework.test.util.ReflectionTestUtils;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

/** 分域支撑 HTTP 注册及通用领域边界，不创建外部连接。 @author Codex @since 2026/10/21 */
class SupportBoundaryTest {
    /** 扫描真实控制器并交给 Spring MVC 解析，逐端点核对管理域与权限。 */
    @Test
    void supportRoutesRequireExplicitAdminPermissions() throws Exception {
        var scanner = new ClassPathScanningCandidateComponentProvider(false);
        // 同时覆盖 @RestController 和以 @Controller + @ResponseBody 输出的代码生成器。
        scanner.addIncludeFilter(new AnnotationTypeFilter(Controller.class));
        // 管理支撑和用户支撑分别有自己的身份边界，本用例完整覆盖管理支撑控制器。
        var candidates = scanner.findCandidateComponents("com.diluxue.diplus.boot.module.support").stream()
                .filter(candidate -> candidate.getBeanClassName().contains(".controller.admin."))
                .collect(Collectors.toSet());
        assertEquals(25, candidates.size());
        try (var context = new StaticApplicationContext()) {
            var objenesis = new SpringObjenesis();
            for (var candidate : candidates) {
                Class<?> type = Class.forName(candidate.getBeanClassName());
                assertTrue(type.getPackageName().endsWith(".controller.admin"));
                context.getBeanFactory().registerSingleton(type.getName(), objenesis.newInstance(type));
            }
            context.refresh();
            var mapping = new RequestMappingHandlerMapping();
            mapping.setApplicationContext(context);
            mapping.afterPropertiesSet();
            Set<String> routes = new HashSet<>();
            for (var entry : mapping.getHandlerMethods().entrySet()) {
                HandlerMethod handler = entry.getValue();
                SaCheckPermission permission = handler.getMethodAnnotation(SaCheckPermission.class);
                assertNotNull(permission, handler.toString());
                assertEquals("admin", permission.type());
                assertTrue(permission.value().length > 0);
                for (String route : entry.getKey().getPatternValues()) {
                    assertTrue(route.startsWith("/admin/support/"), route);
                    routes.add(route);
                }
            }
            assertTrue(routes.contains("/admin/support/file/upload"));
            assertTrue(routes.contains("/admin/support/message/unread-count"));
            assertTrue(routes.contains("/admin/support/codeGenerator/table/page"));
        }
    }

    /**
     * 用户、档案、仓库、单据等业务入口须独立授权。
     * 执行流程：读取角色数据范围元数据 -> 校验编码全集与唯一性 -> 核对新增单据名称、排序和可见范围。
     */
    @Test
    void dataScopeRegistryContainsUserProductMaterialAndWarehouseScopes() {
        // 通过授权页面实际使用的服务读取注册项
        var scopes = new DataScopeService().dataScopeList();
        // 验证每项均有独立标识，并且员工管理沿用原值
        var original = Set.of(1, 101, 102, 103, 104, 105, 106, 107, 108, 201, 202, 301, 302, 401, 402, 403, 404, 405,
                505, 506, 507, 508, 509, 510, 511, 512, 513, 514, 517, 518, 519, 520, 521, 522, 523,
                601, 602, 603, 604, 605, 606, 607, 608,
                701, 702, 703, 704, 705, 706, 707, 708, 709, 710, 711, 712, 713, 714, 715, 716,
                721, 722, 723, 724, 725, 726, 727, 728, 729, 730, 731, 732,
                741, 742, 743, 744, 745, 746, 751, 752, 760, 761, 762, 764, 765, 766, 767,
                768, 769, 770, 771, 772, 773);
        // 新业务按枚举逐一锁定持久化编码，防止编号对调后沿用其他菜单的历史授权。
        var additions = Map.ofEntries(
                Map.entry(DataScopeTypeEnum.MPS_SAMPLE, 774),
                Map.entry(DataScopeTypeEnum.APS_NODE, 801),
                Map.entry(DataScopeTypeEnum.APS_WORKFLOW, 802),
                Map.entry(DataScopeTypeEnum.APS_PERIOD, 803),
                Map.entry(DataScopeTypeEnum.PRODUCT_PATTERN, 1037),
                Map.entry(DataScopeTypeEnum.ANNUAL_PLAN, 1098),
                Map.entry(DataScopeTypeEnum.ANNUAL_ALLOCATION, 1099),
                Map.entry(DataScopeTypeEnum.PERSONNEL_EMPLOYEE, 1042),
                Map.entry(DataScopeTypeEnum.ATTENDANCE_RECORD, 1043),
                Map.entry(DataScopeTypeEnum.PERFORMANCE_ACCOUNT, 1044),
                Map.entry(DataScopeTypeEnum.WORKPAY_SHEET, 1045),
                Map.entry(DataScopeTypeEnum.QUALITY_PHYSICAL, 1046),
                Map.entry(DataScopeTypeEnum.QUALITY_WORKSHOP, 1047),
                Map.entry(DataScopeTypeEnum.CUTTING_PLAN, 1054),
                Map.entry(DataScopeTypeEnum.WORKSTATION_PLAN, 1093),
                Map.entry(DataScopeTypeEnum.WORKSTATION_EQUIPMENT, 1096),
                Map.entry(DataScopeTypeEnum.DISPATCH_JOB, 1055),
                Map.entry(DataScopeTypeEnum.STOCK_FRAME, 1056),
                Map.entry(DataScopeTypeEnum.STOCK_TOOLIN, 1059),
                Map.entry(DataScopeTypeEnum.PIECE_STOCK, 1063),
                Map.entry(DataScopeTypeEnum.STOCK_PACKING, 1064),
                Map.entry(DataScopeTypeEnum.STOCK_TRANSPORT, 1065),
                Map.entry(DataScopeTypeEnum.PROCESS_INCOMING, 1100),
                Map.entry(DataScopeTypeEnum.WORK_HOURS, 1102),
                Map.entry(DataScopeTypeEnum.PERSONNEL_GRADE, 1104),
                Map.entry(DataScopeTypeEnum.STOCK_INCOMING, 1066),
                Map.entry(DataScopeTypeEnum.FINANCE_VOUCHER, 1069),
                Map.entry(DataScopeTypeEnum.FINANCE_RECEIVABLEEXPENSE, 1071),
                Map.entry(DataScopeTypeEnum.FINANCE_TRADE_FEE, 1073),
                Map.entry(DataScopeTypeEnum.FINANCE_IMPORT_BILL, 1092),
                Map.entry(DataScopeTypeEnum.COST_SHARE, 1074),
                Map.entry(DataScopeTypeEnum.FINANCE_MONTH_COST, 1075),
                Map.entry(DataScopeTypeEnum.ORDER_CUSTOM, 1078),
                Map.entry(DataScopeTypeEnum.PRODUCT_APPLICATION, 1079),
                Map.entry(DataScopeTypeEnum.MATERIAL_DEVELOPMENT, 1086),
                Map.entry(DataScopeTypeEnum.DESIGN_TASK, 1087),
                Map.entry(DataScopeTypeEnum.MATERIAL_TECHNIQUE, 1089),
                Map.entry(DataScopeTypeEnum.MATERIAL_GALLERY, 1090),
                Map.entry(DataScopeTypeEnum.MATERIAL_GALLERY_CATEGORY, 1091),
                Map.entry(DataScopeTypeEnum.MATERIAL_PROCESS, 1094),
                Map.entry(DataScopeTypeEnum.BASIC_PALLET, 1097),
                Map.entry(DataScopeTypeEnum.PRODUCT_LABEL, 1101),
                Map.entry(DataScopeTypeEnum.PRODUCT_CRAFT_BANK, 1137),
                Map.entry(DataScopeTypeEnum.PERSONNEL_TEAM, 1142),
                Map.entry(DataScopeTypeEnum.STOCK_TOOLOUT, 1159),
                Map.entry(DataScopeTypeEnum.BID_PROJECT, 1187),
                Map.entry(DataScopeTypeEnum.BASIC_AGREEMENT, 1239),
                Map.entry(DataScopeTypeEnum.PARTNER_ACCOUNT_CHANGE, 1240),
                Map.entry(DataScopeTypeEnum.PERSONNEL_CAPACITY, 1242),
                Map.entry(DataScopeTypeEnum.STOCK_TOOLTRANSFER, 1259),
                Map.entry(DataScopeTypeEnum.BASIC_CAPACITY, 1339),
                Map.entry(DataScopeTypeEnum.STOCK_TOOLCOUNT, 1359),
                Map.entry(DataScopeTypeEnum.STOCK_CONSUMEIN, 1459),
                Map.entry(DataScopeTypeEnum.STOCK_CONSUMEOUT, 1559),
                Map.entry(DataScopeTypeEnum.STOCK_CONSUMETRANSFER, 1659),
                // 供方单据各自授权，不能沿用共享档案或同一往来单位的范围。
                Map.entry(DataScopeTypeEnum.SRM_PROFILE, 1902),
                Map.entry(DataScopeTypeEnum.SRM_RELATION_CHANGE, 1905),
                Map.entry(DataScopeTypeEnum.SRM_SCORE, 1906),
                Map.entry(DataScopeTypeEnum.SRM_BID, 1908),
                Map.entry(DataScopeTypeEnum.SRM_MIGRATION, 1909),
                Map.entry(DataScopeTypeEnum.STOCK_CONSUMECOUNT, 1759));
        var expected = new HashSet<>(original);
        additions.forEach((type, id) -> {
            assertEquals(id, type.getValue(), type.name());
            assertTrue(expected.add(id), type.name());
            assertFalse(DataScopeTypeEnum.isWarehouse(id), type.name());
        });
        // 枚举数量和实际返回条数均与允许的持久化编码集合一一对应。
        assertEquals(expected.size(), DataScopeTypeEnum.values().length);
        assertEquals(expected.size(), scopes.size());
        assertEquals(expected,
                scopes.stream().map(scope -> scope.getDataScopeType()).collect(Collectors.toSet()));
        // 明确绑定枚举与展示名称，防止面辅料或预收、预付款权限错位。
        var documents = new java.util.EnumMap<>(Map.of(DataScopeTypeEnum.FINANCE_PREPAYMENT, "预付款单",
                DataScopeTypeEnum.MPS_ORDER, "生产制单", DataScopeTypeEnum.NOTICE_FABRIC, "面料领料通知单",
                DataScopeTypeEnum.NOTICE_ACCESSORY, "辅料领料通知单", DataScopeTypeEnum.ORDER_TASK, "订单任务",
                DataScopeTypeEnum.FINISHED_INSPECTION, "成品检验单"));
        additions.keySet().forEach(type -> documents.put(type, type.getName()));
        documents.put(DataScopeTypeEnum.MPS_SAMPLE, "制单样衣账");
        // 检查实际角色配置使用的元数据，不允许把部门选项替换为指定仓库。
        documents.forEach((type, name) -> {
            // 逐项匹配稳定类型，缺少任一入口即中止。
            var scope = scopes.stream().filter(row -> type.equalsValue(row.getDataScopeType())).findFirst().orElseThrow();
            // 名称、独立排序及建档归属须与产品约定一致。
            assertEquals(name, scope.getDataScopeTypeName());
            assertEquals(type.getValue(), scope.getDataScopeTypeSort());
            String expectedDesc = switch (type) {
                case WORKSTATION_PLAN -> "按建档部门和创建人控制，另校验制单、班组与人员或设备组范围";
                case WORKSTATION_EQUIPMENT -> "按建档部门和创建人控制，机台同时核验设备组范围";
                case ANNUAL_ALLOCATION -> "按建档部门和创建人控制，交集限定可用企划";
                case PERSONNEL_GRADE -> "按建档部门和创建人控制，关联历史同时核验员工范围";
                case WORK_HOURS -> "按建档部门和创建人控制，同时核验业务员工和生产来源";
                default -> "按建档部门和创建人控制";
            };
            assertEquals(expectedDesc, scope.getDataScopeTypeDesc());
            // 按界面展示顺序核对本人、本部门、下级、指定部门和全部五种范围。
            assertEquals(List.of(0, 1, 2, 3, 10),
                    scope.getViewTypeList().stream().map(DataScopeViewTypeVO::getViewType).toList(), name);
        });
    }

    /** 本人查询覆盖伪造接收者；未登录、非法渠道与未知类型在持久化前拒绝。 */
    @Test
    void genericMessagesKeepTrustedRecipientAndValidationBoundaries() {
        // 任务提醒使用独立的持久化编码，通用消息编码保持不变。
        assertEquals(BusinessMessageBusinessTypeEnum.GENERAL, BusinessMessageBusinessTypeEnum.fromValue(0));
        assertEquals(BusinessMessageBusinessTypeEnum.ORDER_TASK, BusinessMessageBusinessTypeEnum.fromValue(1));
        var dao = mock(BusinessMessageDao.class);
        var service = new BusinessMessageServiceImpl();
        ReflectionTestUtils.setField(service, "baseMapper", dao);
        ReflectionTestUtils.setField(service, "employeeNames", (ResolvedDataScope.EmployeeNames) () -> null);
        when(dao.queryPage(any(), any(), isNull())).thenReturn(List.of());
        var query = new BusinessMessageQueryDTO();
        query.setPageNum(1L);
        query.setPageSize(10L);
        query.setReceiverUserId(99L);
        query.setReceiverUserType(2);
        RequestUser user = mock(RequestUser.class);
        when(user.getUserId()).thenReturn(7L);
        when(user.getUserType()).thenReturn(UserTypeEnum.ADMIN_USER);
        try {
            RequestUtil.setRequestUser(user);
            service.queryMyPage(query);
            assertEquals(7L, query.getReceiverUserId());
            assertEquals(1, query.getReceiverUserType());
            verify(dao).queryPage(any(), same(query), isNull());
        } finally {
            RequestUtil.remove();
        }
        clearInvocations(dao);
        assertThrows(BusinessException.class, () -> service.queryMyPage(new BusinessMessageQueryDTO()));
        var message = new BusinessMessageSendDTO();
        message.setMessageChannel(99);
        message.setBusinessType(0);
        message.setReceiverUserType(1);
        message.setReceiverUserId(7L);
        message.setTitle("合成通知");
        message.setContent("合成正文");
        assertThrows(BusinessException.class, () -> service.sendMessage(List.of(message)));
        message.setMessageChannel(1);
        message.setBusinessType(999);
        assertThrows(BusinessException.class, () -> service.sendMessage(List.of(message)));
        verifyNoInteractions(dao);
    }
}
