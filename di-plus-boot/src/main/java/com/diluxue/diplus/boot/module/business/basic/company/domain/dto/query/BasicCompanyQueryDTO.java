package com.diluxue.diplus.boot.module.business.basic.company.domain.dto.query;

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
import com.diluxue.diplus.boot.module.business.basic.company.domain.entity.BasicCompanyEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.apache.commons.lang3.StringUtils;

/**
 * 公司档案查询条件，搜索词仅在当前数据范围内匹配。
 *
 * @author Codex
 * @since 2026/12/23
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "basicCompany", value = {"id:", "code", "name", "shortName", "disabledFlag", "linkName", "linkTel", "companyAddress", "multipleVouchers", "taxNo", "bankName", "bankAccount", "bankAddress", "nameEn", "nameTw", "nameJa", "nameVi", "createTime", "updateTime", "createByName:createBy", "updateByName:updateBy"})
public class BasicCompanyQueryDTO extends com.diluxue.diplus.boot.module.system.design.ExtensionQuery {

    /** 档案资料模糊查询词。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 200, message = "搜索词最多 200 字符")
    private String keyword;

    /** 停用状态。 */
    @Schema(description = "停用状态")
    private Boolean disabledFlag;

    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 160, message = "开户行最多 160 字符")
    private String bankName;

    /**
     * 构造单表查询，调用方必须再应用数据范围。
     *
     * 执行流程：步骤一 -> 去除首尾空白，空词不筛选 -> 步骤二 -> 组合业务过滤与稳定排序。
     *
     * @return 尚未附加数据范围的查询条件
     */
    public LambdaQueryWrapper<BasicCompanyEntity> toWrapper() {
        // 避免空查询构造无意义的全列模糊搜索。
        String term = StringUtils.stripToNull(keyword);
        // 精确筛选与表头使用同一查看权限，禁止通过计数判断隐藏字段。
        var fields = FieldAccess.current();
        if ((disabledFlag != null && !fields.canView("basicCompany", "disabledFlag"))) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "无权使用此筛选条件");
        }
        LambdaQueryWrapper<BasicCompanyEntity> wrapper = Wrappers.lambdaQuery(BasicCompanyEntity.class)
                .eq(disabledFlag != null, BasicCompanyEntity::getDisabledFlag, disabledFlag);
        // 关键字和表头共用列映射，只拼接当前账号可见的文本列。
        if (StringUtils.isNotBlank(bankName)) {
            if (!fields.canView("basicCompany", "bankName")) throw new BusinessException(UserErrorCode.NO_PERMISSION);
            wrapper.like(BasicCompanyEntity::getBankName, bankName.strip());
        }
        var columns = Map.<String, SFunction<BasicCompanyEntity, ?>>ofEntries(
                Map.entry("id", BasicCompanyEntity::getId),
                Map.entry("code", BasicCompanyEntity::getCode),
                Map.entry("name", BasicCompanyEntity::getName),
                Map.entry("shortName", BasicCompanyEntity::getShortName),
                Map.entry("disabledFlag", BasicCompanyEntity::getDisabledFlag),
                Map.entry("linkName", BasicCompanyEntity::getLinkName),
                Map.entry("linkTel", BasicCompanyEntity::getLinkTel),
                Map.entry("companyAddress", BasicCompanyEntity::getCompanyAddress),
                Map.entry("multipleVouchers", BasicCompanyEntity::getMultipleVouchers),
                Map.entry("taxNo", BasicCompanyEntity::getTaxNo),
                Map.entry("bankName", BasicCompanyEntity::getBankName),
                Map.entry("bankAccount", BasicCompanyEntity::getBankAccount),
                Map.entry("bankAddress", BasicCompanyEntity::getBankAddress),
                Map.entry("nameEn", BasicCompanyEntity::getNameEn),
                Map.entry("nameTw", BasicCompanyEntity::getNameTw),
                Map.entry("nameJa", BasicCompanyEntity::getNameJa),
                Map.entry("nameVi", BasicCompanyEntity::getNameVi),
                Map.entry("createTime", BasicCompanyEntity::getCreateTime),
                Map.entry("updateTime", BasicCompanyEntity::getUpdateTime));
        if (term != null) {
            var visible = java.util.List.of("code", "name", "shortName", "nameEn", "nameTw", "nameJa", "nameVi").stream()
                    .filter(key -> fields.canView("basicCompany", key)).map(columns::get).toList();
            // 没有可搜索字段时返回空集，避免空条件退化成全量查询。
            if (visible.isEmpty()) wrapper.isNull(BasicCompanyEntity::getId);
            else wrapper.and(group -> visible.forEach(column -> group.or().like(column, term)));
        }
        // 仅允许页面公开列参与筛选和主排序，默认顺序继续参与同值排序。
        return PageUtil.applyHeaders(this, wrapper, columns)
                .orderByDesc(BasicCompanyEntity::getCreateTime, BasicCompanyEntity::getId);
    }
}
