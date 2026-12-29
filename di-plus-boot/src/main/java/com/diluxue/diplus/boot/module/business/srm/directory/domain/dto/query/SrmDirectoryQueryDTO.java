package com.diluxue.diplus.boot.module.business.srm.directory.domain.dto.query;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.srm.directory.constant.SrmMainEnum;
import com.diluxue.diplus.boot.module.business.srm.directory.domain.entity.SrmDirectoryEntity;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import jakarta.validation.constraints.Size;
import jakarta.validation.groups.Default;
import java.util.List;
import java.util.Map;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;

/**
 * 树、选项及分页共用规范路径筛选条件。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@Slf4j
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "srmDirectory", value = {"id:", "code", "mainName", "firstName",
        "name", "importance", "enabled", "remark", "createTime", "updateTime"})
public class SrmDirectoryQueryDTO extends ExtensionQuery {
    /** 选中树的规范末级。 */
    @SerializeAsString
    private Long id;
    /** 仅搜索当前有权查看的文本列。 */
    @Size(max = 200, groups = {Default.class, PageParam.Filter.class})
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private String keyword;
    /** 主分类或原料厂父组，见 {@link SrmMainEnum}。 */
    @Size(max = 10, groups = {Default.class, PageParam.Filter.class})
    private String mainName;
    /** 限定一级父路径。 */
    @Size(max = 100, groups = {Default.class, PageParam.Filter.class})
    private String firstName;
    /** 仅筛选，不影响定级及选商。 */
    private Integer importance;
    /** 列表可查看历史停用类。 */
    private Boolean enabled;

    /** 按字段检查筛选权 -> 拼装树和关键词条件 -> 使用公共表头排序并补稳定顺序。 */
    public LambdaQueryWrapper<SrmDirectoryEntity> toWrapper() {
        // 只允许对有权读取的列筛选，避免从家数或分页反推隐藏值。
        var access = FieldAccess.current();
        if ((enabled != null && !access.canView("srmDirectory", "enabled"))
                || (importance != null && !access.canView("srmDirectory", "importance"))
                || (mainName != null && !access.canView("srmDirectory", "mainName"))
                || (firstName != null && !access.canView("srmDirectory", "firstName"))) {
            // 不回显未经授权的筛选值。
            log.error("供货分类 - 无权筛选, id: {}", id);
            throw new BusinessException(UserErrorCode.NO_PERMISSION);
        }
        // 原料厂聚合两个主分类，其余按单路径匹配。
        boolean grouped = SrmMainEnum.MATERIAL_GROUP.equals(mainName);
        var query = Wrappers.lambdaQuery(SrmDirectoryEntity.class)
                .eq(id != null, SrmDirectoryEntity::getId, id)
                .eq(enabled != null, SrmDirectoryEntity::getEnabled, enabled)
                .eq(importance != null, SrmDirectoryEntity::getImportance, importance)
                .eq(firstName != null, SrmDirectoryEntity::getFirstName, firstName)
                .eq(!grouped && mainName != null, SrmDirectoryEntity::getMainName, mainName)
                .ne(grouped, SrmDirectoryEntity::getMainName, SrmMainEnum.FACTORY.getValue());
        // 字段白名单阻止把任意请求参数转成数据库列。
        var columns = Map.<String, SFunction<SrmDirectoryEntity, ?>>of(
                "id", SrmDirectoryEntity::getId,
                "code", SrmDirectoryEntity::getCode,
                "mainName", SrmDirectoryEntity::getMainName,
                "firstName", SrmDirectoryEntity::getFirstName,
                "name", SrmDirectoryEntity::getName,
                "importance", SrmDirectoryEntity::getImportance,
                "enabled", SrmDirectoryEntity::getEnabled,
                "remark", SrmDirectoryEntity::getRemark,
                "createTime", SrmDirectoryEntity::getCreateTime,
                "updateTime", SrmDirectoryEntity::getUpdateTime);
        // 无可见搜索列时不允许空条件退化为全量查询。
        if (StringUtils.isNotBlank(keyword)) {
            var terms = List.of("code", "mainName", "firstName", "name", "remark").stream()
                    .filter(key -> access.canView("srmDirectory", key)).map(columns::get).toList();
            if (terms.isEmpty()) query.isNull(SrmDirectoryEntity::getId);
            else query.and(part -> terms.forEach(term -> part.or().like(term, keyword.strip())));
        }
        // 表头筛选和排序纳入分页前的 SQL。
        return PageUtil.applyHeaders(this, query, columns)
                .orderByDesc(SrmDirectoryEntity::getCreateTime, SrmDirectoryEntity::getId);
    }
}
