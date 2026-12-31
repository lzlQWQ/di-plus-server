package com.diluxue.diplus.boot.config;

import com.diluxue.diplus.base.common.permission.FieldResource;
import com.diluxue.diplus.boot.module.business.dispatch.domain.vo.DispatchVO;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AnnotationTypeFilter;

import java.util.List;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.*;

/** 以实际启动配置核验权限目录。字段注解正确但类未注册时，授权页和接口都会漏掉该模型。 */
class FieldModelRegistrationTest {
    @Test
    void everyAnnotatedBusinessModelIsBoundToTheRuntimeCatalog() throws Exception {
        var access = MvcConfig.fieldAccess();
        var scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(FieldResource.class, false));
        var models = scanner.findCandidateComponents("com.diluxue.diplus.boot.module");
        assertFalse(models.isEmpty());
        var unregistered = new TreeSet<String>();
        var runtime = MvcConfig.class.getProtectionDomain().getCodeSource().getLocation();
        for (var bean : models) {
            var type = Class.forName(bean.getBeanClassName(), false, getClass().getClassLoader());
            // 业务模块的单元测试有刻意不合法的注解样例，只验证会随应用一起发布的模型。
            if (runtime.equals(type.getProtectionDomain().getCodeSource().getLocation()) && !access.isRegistered(type)) {
                unregistered.add(type.getName());
            }
        }
        assertEquals(new TreeSet<>(), unregistered);
        assertTrue(access.isRegistered(DispatchVO.TicketProcess.class));
    }

    @Test
    void imageAndAttachmentReviewAreTwoIndependentViewOnlyFields() {
        var access = MvcConfig.fieldAccess();
        for (var name : List.of("productItemImage", "productItemAttachment")) {
            var definition = access.definition(name, "approvedFlag");
            assertNotNull(definition, name);
            assertEquals("行审核状态", definition.fieldName());
            assertFalse(definition.editable());
            assertEquals(1L, access.catalog().stream().filter(definition::equals).count());
        }
    }
}
