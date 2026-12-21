package com.diluxue.diplus.base.common.util;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** 号码契约跨语言样例验证。@author Codex @since 2026/09/16 */
class VerificationUtilTest {
    /** 执行流程：读取冻结样例 -> 验证全部标准化、合法性、身份派生与日期边界。 */
    @Test
    void matchesSharedContract() throws Exception {
        // 主版本样例由两种语言共同消费，避免测试自行复制生产规则。
        JsonNode contract = new ObjectMapper().readTree(getClass().getResourceAsStream("/validation/identity-validation-v1.json"));
        // 固定业务日期使年龄与未来日期测试可重复。
        LocalDate today = LocalDate.parse(contract.get("today").asText());
        // 手机号每条样例均检查标准化及非空合法性。
        for (JsonNode sample : contract.get("phoneCases")) {
            // JSON null 保留为 Java null，区分空字符串。
            String input = sample.get("input").isNull() ? null : sample.get("input").asText();
            // 期望值来自共享契约。
            String expected = sample.get("normalized").isNull() ? null : sample.get("normalized").asText();
            // 断言包含场景名以便失败定位，不输出真实业务数据。
            assertEquals(expected, VerificationUtil.normalizePhone(input), sample.get("name").asText());
            // 检查接受范围与前端契约一致。
            assertEquals(sample.get("valid").asBoolean(), VerificationUtil.isPhone(input), sample.get("name").asText());
        }
        // 身份证样例覆盖结构、校验位、真实日期、空白及大小写。
        for (JsonNode sample : contract.get("idCardCases")) {
            // 保留原始空值语义。
            String input = sample.get("input").isNull() ? null : sample.get("input").asText();
            // 标准化期望独立于合法性，即非法字符也应确定性转大写。
            String expected = sample.get("normalized").isNull() ? null : sample.get("normalized").asText();
            // 以固定日期获取完整身份快照。
            VerificationUtil.IdentityInfo identity = VerificationUtil.parseIdCard(input, today);
            // 两端必须保存同一标准号码。
            assertEquals(expected, VerificationUtil.normalizeIdCard(input), sample.get("name").asText());
            // 非法号码不得返回部分身份信息。
            assertEquals(sample.get("valid").asBoolean(), identity != null, sample.get("name").asText());
            if (identity != null) {
                // 对合法样例逐项确认派生字段。
                assertEquals(sample.get("identity").get("gender").asInt(), identity.gender());
                // 周岁必须与共享基准一致。
                assertEquals(sample.get("identity").get("age").asInt(), identity.age());
                // 出生日期只来自已验证身份证。
                assertEquals(sample.get("identity").get("birthDate").asText(), identity.birthDate().toString());
            }
        }
        // 固定绝对时间验证北京时间跨日，不新增生产日期接口。
        for (JsonNode sample : contract.get("dateCases")) {
            // 明确使用系统业务时区，不能依赖运行环境默认时区。
            assertEquals(sample.get("today").asText(), Instant.parse(sample.get("instant").asText()).atZone(DateUtil.ZONE_ID).toLocalDate().toString());
        }
    }
    /** 执行流程：以非闰年二月底和三月一日分别解析 -> 确认闰日生日按月日比较增岁。 */
    @Test
    void leapBirthdayIncreasesAgeOnMarchFirst() {
        // 固定有效合成号码，避免算法自生成测试预期。
        String idCard = "110101200002290018";
        // 二月二十八日尚未到原出生月日。
        assertEquals(24, VerificationUtil.parseIdCard(idCard, LocalDate.of(2025, 2, 28)).age());
        // 三月一日已过原出生月日。
        assertEquals(25, VerificationUtil.parseIdCard(idCard, LocalDate.of(2025, 3, 1)).age());
    }
}
