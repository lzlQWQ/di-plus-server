package com.diluxue.diplus.boot.module.business.partner.bank.domain.dto.query;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.partner.bank.domain.entity.PartnerBankEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.apache.commons.lang3.StringUtils;

import java.util.Map;

/**
 * 往来单位银行目录分页查询参数，支持按开户银行名称、银行代码、开户行行号模糊检索及受控表头筛选排序。
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "partnerBank", value = {"id:", "bankName", "bankCode", "bankNumber", "createBy", "createTime", "updateBy", "updateTime"})
public class PartnerBankQueryDTO extends PageParam {

    /** 开户银行名称模糊搜索词。 */
    @Schema(description = "开户银行名称")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 160, message = "开户银行名称最多 160 个字符")
    private String bankName;

    /** 银行代码模糊搜索词，按文本匹配以保留前导零。 */
    @Schema(description = "银行代码")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 50, message = "银行代码最多 50 个字符")
    private String bankCode;

    /** 开户行行号模糊搜索词，按文本匹配以保留前导零。 */
    @Schema(description = "开户行行号")
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 50, message = "开户行行号最多 50 个字符")
    private String bankNumber;

    /**
     * 构造银行目录单表分页查询条件并叠加受控表头筛选排序与稳定默认排序。
     *
     * <p>执行流程：步骤一 -> 规范化名称、代码与行号模糊搜索词 ->
     * 步骤二 -> 构造 Lambda 查询条件并委托 PageUtil.applyHeaders 附加受控表头条件与排序 ->
     * 步骤三 -> 追加按创建时间降序、主键降序的稳定默认排序后返回。</p>
     *
     * @return 银行目录单表查询条件包装器
     */
    public LambdaQueryWrapper<PartnerBankEntity> toWrapper() {
        // 去除首尾空白并忽略纯空白搜索词，避免构造无意义的空 LIKE 条件
        String nameTerm = StringUtils.stripToNull(bankName);
        // 银行代码保留前导零，仅去除首尾空白后参与文本包含匹配
        String codeTerm = StringUtils.stripToNull(bankCode);
        // 开户行行号保留前导零，仅去除首尾空白后参与文本包含匹配
        String numberTerm = StringUtils.stripToNull(bankNumber);

        // 组装基础筛选条件，逻辑删除过滤由 MyBatis-Plus 全局 @TableLogic 自动附加
        LambdaQueryWrapper<PartnerBankEntity> wrapper = Wrappers.lambdaQuery(PartnerBankEntity.class)
                .like(nameTerm != null, PartnerBankEntity::getBankName, nameTerm)
                .like(codeTerm != null, PartnerBankEntity::getBankCode, codeTerm)
                .like(numberTerm != null, PartnerBankEntity::getBankNumber, numberTerm);

        // 登记允许参与表头筛选与排序的实体属性白名单，禁止拼接客户端原始字段名
        Map<String, SFunction<PartnerBankEntity, ?>> headerColumns = Map.ofEntries(
                Map.entry("id", PartnerBankEntity::getId),
                Map.entry("bankName", PartnerBankEntity::getBankName),
                Map.entry("bankCode", PartnerBankEntity::getBankCode),
                Map.entry("bankNumber", PartnerBankEntity::getBankNumber),
                Map.entry("createBy", PartnerBankEntity::getCreateBy),
                Map.entry("createTime", PartnerBankEntity::getCreateTime),
                Map.entry("updateBy", PartnerBankEntity::getUpdateBy),
                Map.entry("updateTime", PartnerBankEntity::getUpdateTime)
        );
        // 应用受控表头条件与主排序，再固定按创建时间降序、主键降序兜底稳定分页
        return PageUtil.applyHeaders(this, wrapper, headerColumns)
                .orderByDesc(PartnerBankEntity::getCreateTime, PartnerBankEntity::getId);
    }
}
