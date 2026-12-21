package com.diluxue.diplus.base.common.enumeration;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BaseEnumInfoFormatterTest {

    @Test
    void keepsRawStringAndNumberValuesInDocumentFormat() {
        assertEquals("  <br>  export const SAMPLE_ENUM = <BR> {<br>&nbsp;&nbsp;SAMPLE:{<br>&nbsp;&nbsp;&nbsp;&nbsp;value:1,<br>&nbsp;&nbsp;&nbsp;&nbsp;desc:'示例'<br>&nbsp;&nbsp;},<br>&nbsp;&nbsp;TEXT:{<br>&nbsp;&nbsp;&nbsp;&nbsp;value:'text',<br>&nbsp;&nbsp;&nbsp;&nbsp;desc:'文本'<br>&nbsp;&nbsp;}<br>} <br>",
                BaseEnum.getInfo(SampleEnum.class));
    }

    private enum SampleEnum implements BaseEnum {
        SAMPLE,
        TEXT;

        @Override
        public Object getValue() {
            return this == TEXT ? "text" : 1;
        }

        @Override
        public String getDesc() {
            return this == TEXT ? "文本" : "示例";
        }
    }
}
