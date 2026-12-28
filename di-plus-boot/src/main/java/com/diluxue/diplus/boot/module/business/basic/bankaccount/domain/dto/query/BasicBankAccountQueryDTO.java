package com.diluxue.diplus.boot.module.business.basic.bankaccount.domain.dto.query;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import java.util.Map;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.basic.bankaccount.domain.entity.BasicBankAccountEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.apache.commons.lang3.StringUtils;

/**
 * 银行账号档案查询条件，搜索词仅在当前数据范围内匹配。
 *
 * @author Codex
 * @since 2026/12/24
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "basicBankAccount", value = {"id:", "name", "bankName", "bankAccount", "accountOwner", "creditLimit", "voucherSubjectName", "remark", "disabledFlag", "createTime", "updateTime", "createByName:createBy", "updateByName:updateBy"})
public class BasicBankAccountQueryDTO extends com.diluxue.diplus.boot.module.system.design.ExtensionQuery {

    /** 档案资料模糊查询词。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 200, message = "搜索词最多 200 字符")
    private String keyword;

    /** 停用状态。 */
    @Schema(description = "停用状态")
    private Boolean disabledFlag;

    /**
     * 构造单表查询，调用方必须再应用数据范围。
     *
     * 执行流程：步骤一 -> 去除首尾空白，空词不筛选 -> 步骤二 -> 组合业务过滤与稳定排序。
     *
     * @return 尚未附加数据范围的查询条件
     */
    public LambdaQueryWrapper<BasicBankAccountEntity> toWrapper() {
        return toWrapper(false);
    }

    /**
     * 对有来源权限的用户按关联标签检索，其他用户仍可按历史文字检索。
     * @param subjectVisible 允许查阅科目编码和名称
     * @return 只使用固定表达式和绑定参数的查询
     */
    public LambdaQueryWrapper<BasicBankAccountEntity> toWrapper(boolean subjectVisible) {
        // 避免空查询构造无意义的全列模糊搜索。
        String term = StringUtils.stripToNull(keyword);
        // 精确筛选与表头使用同一查看权限，禁止通过计数判断隐藏字段。
        var fields = FieldAccess.current();
        if ((disabledFlag != null && !fields.canView("basicBankAccount", "disabledFlag"))) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "无权使用此筛选条件");
        }
        LambdaQueryWrapper<BasicBankAccountEntity> wrapper = Wrappers.lambdaQuery(BasicBankAccountEntity.class)
                .eq(disabledFlag != null, BasicBankAccountEntity::getDisabledFlag, disabledFlag);
        // 关键字和表头共用列映射，只拼接当前账号可见的文本列。
        var columns = Map.<String, SFunction<BasicBankAccountEntity, ?>>ofEntries(
                Map.entry("id", BasicBankAccountEntity::getId),
                Map.entry("name", BasicBankAccountEntity::getName),
                Map.entry("bankName", BasicBankAccountEntity::getBankName),
                Map.entry("bankAccount", BasicBankAccountEntity::getBankAccount),
                Map.entry("accountOwner", BasicBankAccountEntity::getAccountOwner),
                Map.entry("creditLimit", BasicBankAccountEntity::getCreditLimit),
                Map.entry("voucherSubjectName", BasicBankAccountEntity::getVoucherSubjectName),
                Map.entry("remark", BasicBankAccountEntity::getRemark),
                Map.entry("disabledFlag", BasicBankAccountEntity::getDisabledFlag),
                Map.entry("createTime", BasicBankAccountEntity::getCreateTime),
                Map.entry("updateTime", BasicBankAccountEntity::getUpdateTime));
        // 未授权时只允许搜索真实的历史手填文字，不可用结果数量、排序推测被隐藏的关联。
        // 旧值为 utf8mb4_0900_as_cs，科目表跟随建库默认排序规则；两个分支显式统一后再做 LIKE 和排序。
        String subject = subjectVisible
                ? "CASE WHEN voucher_subject_id IS NULL THEN voucher_subject_name COLLATE utf8mb4_0900_as_cs "
                + "ELSE (SELECT CONCAT(r.number, ' · ', r.name) COLLATE utf8mb4_0900_as_cs FROM supply_record r WHERE r.deleted=0 "
                + "AND r.kind='Subject' AND r.status IN ('APPROVED','DISABLED') AND r.id=basic_bank_account.voucher_subject_id) END"
                : "CASE WHEN voucher_subject_id IS NULL THEN voucher_subject_name END";
        var expressions = Map.of("voucherSubjectName", subject);
        if (term != null) {
            var visible = java.util.List.of("name", "bankName", "accountOwner", "voucherSubjectName", "remark").stream()
                    .filter(key -> fields.canView("basicBankAccount", key)).toList();
            // 没有可搜索字段时返回空集，避免空条件退化成全量查询。
            if (visible.isEmpty()) wrapper.isNull(BasicBankAccountEntity::getId);
            else wrapper.and(group -> visible.forEach(key -> {
                if (expressions.containsKey(key)) group.or().apply(expressions.get(key) + " LIKE {0}", "%" + term + "%");
                else group.or().like(columns.get(key), term);
            }));
        }
        // 仅允许页面公开列参与筛选和主排序，默认顺序继续参与同值排序。
        return PageUtil.applyHeaders(this, wrapper, columns, expressions)
                .orderByDesc(BasicBankAccountEntity::getCreateTime, BasicBankAccountEntity::getId);
    }
}
