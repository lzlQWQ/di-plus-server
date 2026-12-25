package com.diluxue.diplus.boot.module.business.basic.country.domain.dto.query;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import java.util.Map;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.basic.country.domain.entity.BasicCountryEntity;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.apache.commons.lang3.StringUtils;

/**
 * 国家地区档案查询条件，搜索词仅在当前数据范围内匹配。
 *
 * @author Codex
 * @since 2026/12/23
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "basicCountry", value = {"id:", "name", "shortCode", "enName", "parentId", "sortOrder", "gspFormName", "gspFormNo", "categoryIdentification", "tagCategory", "mainLabel", "washedLabel", "sizeLabel", "listingLabel", "nameEn", "nameTw", "nameJa", "nameVi", "createTime", "updateTime", "createByName:createBy", "updateByName:updateBy"})
public class BasicCountryQueryDTO extends com.diluxue.diplus.boot.module.system.design.ExtensionQuery {

    /** 档案资料模糊查询词。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 200, message = "搜索词最多 200 字符")
    private String keyword;

    /**
     * 构造单表查询，调用方必须再应用数据范围。
     *
     * 执行流程：步骤一 -> 去除首尾空白，空词不筛选 -> 步骤二 -> 组合业务过滤与稳定排序。
     *
     * @return 尚未附加数据范围的查询条件
     */
    public LambdaQueryWrapper<BasicCountryEntity> toWrapper() {
        // 避免空查询构造无意义的全列模糊搜索。
        String term = StringUtils.stripToNull(keyword);
        // 精确筛选与表头使用同一查看权限，禁止通过计数判断隐藏字段。
        var fields = FieldAccess.current();
        var wrapper = Wrappers.lambdaQuery(BasicCountryEntity.class);
        // 关键字和表头共用列映射，只拼接当前账号可见的文本列。
        var columns = Map.<String, SFunction<BasicCountryEntity, ?>>ofEntries(
                Map.entry("id", BasicCountryEntity::getId),
                Map.entry("name", BasicCountryEntity::getName),
                Map.entry("shortCode", BasicCountryEntity::getShortCode),
                Map.entry("enName", BasicCountryEntity::getEnName),
                Map.entry("parentId", BasicCountryEntity::getParentId),
                Map.entry("sortOrder", BasicCountryEntity::getSortOrder),
                Map.entry("gspFormName", BasicCountryEntity::getGspFormName),
                Map.entry("gspFormNo", BasicCountryEntity::getGspFormNo),
                Map.entry("categoryIdentification", BasicCountryEntity::getCategoryIdentification),
                Map.entry("tagCategory", BasicCountryEntity::getTagCategory),
                Map.entry("mainLabel", BasicCountryEntity::getMainLabel),
                Map.entry("washedLabel", BasicCountryEntity::getWashedLabel),
                Map.entry("sizeLabel", BasicCountryEntity::getSizeLabel),
                Map.entry("listingLabel", BasicCountryEntity::getListingLabel),
                Map.entry("nameEn", BasicCountryEntity::getNameEn),
                Map.entry("nameTw", BasicCountryEntity::getNameTw),
                Map.entry("nameJa", BasicCountryEntity::getNameJa),
                Map.entry("nameVi", BasicCountryEntity::getNameVi),
                Map.entry("createTime", BasicCountryEntity::getCreateTime),
                Map.entry("updateTime", BasicCountryEntity::getUpdateTime));
        if (term != null) {
            var visible = java.util.List.of("name", "shortCode", "enName", "gspFormNo", "categoryIdentification", "nameEn", "nameTw", "nameJa", "nameVi").stream()
                    .filter(key -> fields.canView("basicCountry", key)).map(columns::get).toList();
            // 没有可搜索字段时返回空集，避免空条件退化成全量查询。
            if (visible.isEmpty()) wrapper.isNull(BasicCountryEntity::getId);
            else wrapper.and(group -> visible.forEach(column -> group.or().like(column, term)));
        }
        // 仅允许页面公开列参与筛选和主排序，默认顺序继续参与同值排序。
        return PageUtil.applyHeaders(this, wrapper, columns)
                .orderByAsc(BasicCountryEntity::getSortOrder)
                .orderByDesc(BasicCountryEntity::getCreateTime, BasicCountryEntity::getId);
    }
}
