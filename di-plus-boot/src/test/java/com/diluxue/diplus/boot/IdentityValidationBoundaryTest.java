package com.diluxue.diplus.boot;

import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.boot.module.system.user.domain.dto.UserAddDTO;
import com.diluxue.diplus.boot.module.system.user.domain.dto.UserUpdateDTO;
import com.diluxue.diplus.boot.module.system.user.service.impl.UserServiceImpl;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** DTO 绑定顺序与内部写入边界回归。@author Codex @since 2026/09/16 */
class IdentityValidationBoundaryTest {
    
    /** 执行流程：构造非法号码 -> 直接调用无数据库依赖的 Service 实例 -> 确认在首次写入前抛业务异常。 */
    @Test
    void internalWritesRejectInvalidNumbersBeforeDependencies() {
        // 内部用户开户允许缺邮箱，但号码必须先检查。
        UserAddDTO user = new UserAddDTO();
        // 宽松旧规则曾接受的号段现在必须拒绝。
        user.setPhone("12000000000");
        // 若访问任何依赖会报空指针，业务异常证明前置校验生效。
        assertThrows(BusinessException.class, () -> new UserServiceImpl().addUser(user));
    }

    /** 执行流程：枚举全部真实写入 DTO -> JSON 绑定每个号码字段 -> 校验合法、非法、缺失值。 */
    @Test
    void everyNumberFieldUsesContractIncludingInheritedFields() throws Exception {
        // 覆盖七类表单新增更新及实际评估任务写入口，不扫描查询 DTO。
        String[] dtoNames = {
            "system.user.domain.dto.UserAddDTO", "system.user.domain.dto.UserUpdateDTO", "system.user.domain.dto.UserUpdateCenterDTO"
        };
        // 仅列举契约号码字段，不让其他必填字段干扰边界断言。
        String[] fields = {"phone", "contactPhone", "guardianPhone", "idCard"};
        // 使用生产默认 setter 绑定策略。
        ObjectMapper mapper = new ObjectMapper();
        // 统一关闭校验器工厂。
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            // 每个 DTO 都独立验证，继承 setter 通过 getMethod 发现。
            for (String name : dtoNames) {
                // 按已枚举的实际领域类型加载，不依赖文件顺序。
                Class<?> type = Class.forName("com.diluxue.diplus.boot.module." + name);
                // 每种字段仅在目标 DTO 确实拥有时验证。
                for (String field : fields) {
                    // JavaBean 大写属性尾部用于 getter/setter。
                    String suffix = Character.toUpperCase(field.charAt(0)) + field.substring(1);
                    // 缺失字段表示该表单不承载该号码，并非校验缺失。
                    java.lang.reflect.Method setter;
                    try {
                        // getMethod 同时查找父类方法，覆盖继承 DTO。
                        setter = type.getMethod("set" + suffix, String.class);
                    } catch (NoSuchMethodException exception) {
                        continue;
                    }
                    // 选择各类号码对应的有效标准值。
                    String valid = field.equals("idCard") ? "11010519491231002X" : "13800000000";
                    // 身份证特意传入小写校验位，首尾同时加入 Unicode 空白。
                    String raw = "\uFEFF " + valid.toLowerCase(java.util.Locale.ROOT) + " \u00A0";
                    // 使用 JSON 绑定证明标准化发生在约束校验前。
                    Object input = mapper.readValue(mapper.writeValueAsString(java.util.Map.of(field, raw)), type);
                    // 确认 setter 保存的是标准值。
                    assertEquals(valid, type.getMethod("get" + suffix).invoke(input), name + "." + field);
                    // UserUpdateDTO 的业务字段约束已移入更新校验组，新增与个人中心继续沿用默认校验组。
                    Class<?>[] groups = type == UserUpdateDTO.class
                            ? new Class<?>[]{FieldAccess.Update.class}
                            : new Class<?>[0];
                    // 标准号码必须通过字段级格式约束。
                    assertTrue(factory.getValidator().validateProperty(input, field, groups).isEmpty(), name + "." + field);
                    // 旧宽松规则能接受的非法样例现在必须失败。
                    setter.invoke(input, field.equals("idCard") ? "110105194912310021" : "12000000000");
                    // 验证不是只检查长度。
                    assertFalse(factory.getValidator().validateProperty(input, field, groups).isEmpty(), name + "." + field);
                    // 全部当前号码字段按契约必填。
                    setter.invoke(input, (Object) null);
                    // 缺值必须在请求边界被拒绝。
                    assertFalse(factory.getValidator().validateProperty(input, field, groups).isEmpty(), name + "." + field);
                    if (type == UserUpdateDTO.class) {
                        // 默认组不再对未提交的编辑业务字段报缺失，仅定位 id 留在默认组。
                        assertTrue(factory.getValidator().validateProperty(input, field).isEmpty(), name + "." + field + ".defaultGroup");
                    }
                }
            }
        }
    }
}
