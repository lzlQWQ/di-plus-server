package com.diluxue.diplus.base.module.support.datachangelog.aop;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.module.support.audit.async.AuditEventPublisher;
import com.diluxue.diplus.base.module.support.audit.context.AuditContext;
import com.diluxue.diplus.base.module.support.audit.context.AuditContextHolder;
import com.diluxue.diplus.base.module.support.audit.event.DataChangeAuditEventCommand;
import com.diluxue.diplus.base.module.support.audit.security.AuditContentSanitizer;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DataChangeAuditAspectTest {

    @AfterEach
    void clearContext() {
        AuditContextHolder.clear();
    }

    @Test
    void createsSanitizedFieldDiffFromSnapshots() throws Throwable {
        AtomicReference<Map<String, Object>> state = new AtomicReference<>(snapshot("旧名称", "secret-old"));
        DataChangeLogSnapshotProvider provider = new DataChangeLogSnapshotProvider() {
            @Override
            public boolean supports(int businessType) {
                return businessType == 1;
            }

            @Override
            public Object snapshot(Long targetDataId) {
                return state.get();
            }
        };
        AtomicReference<DataChangeAuditEventCommand> published = new AtomicReference<>();
        AuditEventPublisher publisher = event -> published.set((DataChangeAuditEventCommand) event);
        ObjectMapper objectMapper = new ObjectMapper();
        DataChangeAuditAspect aspect = new DataChangeAuditAspect(publisher,
                new AuditContentSanitizer(objectMapper), objectMapper, java.util.List.of(provider));

        Method method = Fixture.class.getDeclaredMethod("update", Long.class);
        MethodSignature signature = mock(MethodSignature.class);
        when(signature.getMethod()).thenReturn(method);
        ProceedingJoinPoint joinPoint = mock(ProceedingJoinPoint.class);
        when(joinPoint.getSignature()).thenReturn(signature);
        when(joinPoint.getArgs()).thenReturn(new Object[]{9L});
        when(joinPoint.proceed()).thenAnswer(invocation -> {
            state.set(snapshot("新名称", "secret-new"));
            return ResponseDTO.ok();
        });
        AuditContextHolder.set(AuditContext.builder().requestId("request-1").build());

        aspect.audit(joinPoint, method.getAnnotation(DataChangeAudit.class));

        DataChangeAuditEventCommand event = published.get();
        assertThat(event).isNotNull();
        assertThat(event.fields()).anySatisfy(field -> {
            assertThat(field.getField()).isEqualTo("name");
            assertThat(field.getBefore()).isEqualTo("旧名称");
            assertThat(field.getAfter()).isEqualTo("新名称");
        });
        assertThat(event.beforeData()).doesNotContain("password", "secret-old");
        assertThat(event.afterData()).doesNotContain("password", "secret-new");

        // 大档案跨越原始快照长度上限，前后均超限，也只应记录实际发生变化的末行。
        published.set(null);
        String unchanged = "长文本".repeat(10_100);
        when(joinPoint.proceed()).thenAnswer(invocation -> {
            state.set(Map.of("unchanged", unchanged, "risks_99", "复检", "password", "secret-new"));
            return ResponseDTO.ok();
        });
        state.set(Map.of("unchanged", unchanged, "risks_99", "初检", "password", "secret-old"));
        aspect.audit(joinPoint, method.getAnnotation(DataChangeAudit.class));
        assertThat(published.get().fields()).singleElement().satisfies(field -> {
            assertThat(field.getField()).isEqualTo("risks_99");
            assertThat(field.getBefore()).isEqualTo("初检");
            assertThat(field.getAfter()).isEqualTo("复检");
        });
        assertThat(published.get().beforeData()).isNull();
        assertThat(published.get().afterData()).isNull();
    }

    @Test
    void separatesAuditTargetFromSnapshotTarget() throws Throwable {
        DataChangeLogSnapshotProvider provider = new DataChangeLogSnapshotProvider() {
            @Override
            public boolean supports(int businessType) {
                return businessType == 5;
            }

            @Override
            public Object snapshot(Long targetDataId) {
                return Map.of("id", targetDataId, "accountName", "审计账户");
            }
        };
        AtomicReference<DataChangeAuditEventCommand> published = new AtomicReference<>();
        ObjectMapper objectMapper = new ObjectMapper();
        DataChangeAuditAspect aspect = new DataChangeAuditAspect(
                event -> published.set((DataChangeAuditEventCommand) event),
                new AuditContentSanitizer(objectMapper), objectMapper, java.util.List.of(provider));
        Method method = Fixture.class.getDeclaredMethod("createBank", Long.class);
        MethodSignature signature = mock(MethodSignature.class);
        when(signature.getMethod()).thenReturn(method);
        ProceedingJoinPoint joinPoint = mock(ProceedingJoinPoint.class);
        when(joinPoint.getSignature()).thenReturn(signature);
        when(joinPoint.getArgs()).thenReturn(new Object[]{7L});
        when(joinPoint.proceed()).thenReturn(ResponseDTO.ok("99"));

        aspect.audit(joinPoint, method.getAnnotation(DataChangeAudit.class));

        assertThat(published.get().targetDataId()).isEqualTo(7L);
        assertThat(published.get().businessType()).isEqualTo(3);
        assertThat(published.get().fields()).extracting("field").contains("accountName");
    }

    private Map<String, Object> snapshot(String name, String password) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", 9L);
        data.put("name", name);
        data.put("password", password);
        return data;
    }

    private static class Fixture {
        @DataChangeAudit(businessType = 1, action = DataChangeLogActionEnum.UPDATE,
                targetDataId = "#args[0]", operation = "修改商品")
        public ResponseDTO<String> update(Long id) {
            return ResponseDTO.ok();
        }

        @DataChangeAudit(businessType = 3, snapshotBusinessType = 5,
                action = DataChangeLogActionEnum.INSERT, targetDataId = "#args[0]",
                snapshotDataId = "#result.data", operation = "新增银行信息")
        public ResponseDTO<String> createBank(Long enterpriseId) {
            return ResponseDTO.ok("99");
        }
    }
}
