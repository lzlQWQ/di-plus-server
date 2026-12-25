package com.diluxue.diplus.boot.module.system.design;

import com.diluxue.diplus.boot.config.MvcConfig;
import com.diluxue.diplus.boot.module.business.sample.service.SampleKind;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BusinessWebhookAdviceTest {
    record Command(boolean disabledFlag,List<Target> targets) {}
    record Target(long id) {}

    @Test void registersEverySampleForLoginAndSeparatesAmountFromEdits() {
        var fields = MvcConfig.fieldAccess();
        for (var kind : SampleKind.values()) {
            String code = "sample" + Character.toUpperCase(kind.name().charAt(0))+kind.name().substring(1);
            assertFalse(fields.definition(code, "number").editable());
            assertFalse(fields.definition(code, "status").editable());
            assertTrue(fields.definition(code, "date").editable());
            assertTrue(fields.definition(code+"Create", "lines").editable());
        }
        assertFalse(fields.definition("sampleWage","amount").editable());
    }

    @Test void preservesBatchOrderAndIgnoresUnsupportedTransitions() throws Exception {
        var cmd = new Command(true,List.of(new Target(7),new Target(3),new Target(7)));
        assertEquals(List.of(7L,3L),BusinessWebhookAdvice.identifiers(cmd,PageModule.productBrand,"updateStatus"));
        assertEquals("disable",BusinessWebhookAdvice.action("updateStatus",cmd,new Object[]{cmd}));
        assertEquals("return",BusinessWebhookAdvice.action("executeTransition",cmd,new Object[]{SampleKind.loan,"return",cmd}));
        assertNull(BusinessWebhookAdvice.action("executeTransition",cmd,new Object[]{SampleKind.loan,"unknown",cmd}));
        assertNull(BusinessWebhookAdvice.action("queryDetail",cmd,new Object[]{cmd}));
    }
}
