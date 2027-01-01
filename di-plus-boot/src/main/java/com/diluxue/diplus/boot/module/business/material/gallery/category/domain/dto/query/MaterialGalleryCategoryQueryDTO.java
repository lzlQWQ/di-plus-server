package com.diluxue.diplus.boot.module.business.material.gallery.category.domain.dto.query;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.material.gallery.category.domain.entity.MaterialGalleryCategoryEntity;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import jakarta.validation.constraints.*;
import java.util.List;
import java.util.Map;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.apache.commons.lang3.StringUtils;

/**
 * 材质分类按分类、关键词和授权表头筛选。
 * @author Codex
 * @since 2026/12/31
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "materialGalleryCategory", value = {
        "code", "name", "sortOrder", "remark", "createTime", "updateTime"})
public class MaterialGalleryCategoryQueryDTO extends ExtensionQuery {

    /** 授权文本列关键词。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 100)
    private String keyword;

    /** 按上级分类主键精确过滤，省略时不按分类过滤。 */
    @Positive
    @SerializeAsString
    private Long parentId;

    /** 树形入口选择根层，列表入口可跨层搜索。 */
    private Boolean rootsOnly;

    /**
     * 建立固定列映射 -> 复核条件授权 -> 仅在可见文本中搜索 -> 追加授权表头和稳定顺序。
     * @return 分页和导出共同使用的单表条件
     */
    public LambdaQueryWrapper<MaterialGalleryCategoryEntity> toWrapper() {
        // 页面传入的排序项不得覆盖表头白名单和次排序。
        setSortItemList(null);
        // 获取当前真实账号或受限应用的字段权限。
        var fields = FieldAccess.current();
        // 按本级真实键过滤，不依赖文本。
        var q = Wrappers.lambdaQuery(MaterialGalleryCategoryEntity.class);
        // 引用源可见性另由服务层先行核实。
        q.eq(parentId != null, MaterialGalleryCategoryEntity::getParentId, parentId);
        if (Boolean.TRUE.equals(rootsOnly)) {
            // 根层不能混入具体上级，禁止通过数量探测不可查看的上级关系。
            if (parentId != null || !fields.canView("materialGalleryCategory", "parentId")) throw new BusinessException(UserErrorCode.NO_PERMISSION);
            q.isNull(MaterialGalleryCategoryEntity::getParentId);
        }
        // 仅本表、已明确登记的字段参与表头条件，不搜索文件编号或上级主键。
        var columns = Map.<String, SFunction<MaterialGalleryCategoryEntity, ?>>of(
                "code", MaterialGalleryCategoryEntity::getCode,
                "name", MaterialGalleryCategoryEntity::getName,
                "sortOrder", MaterialGalleryCategoryEntity::getSortOrder,
                "remark", MaterialGalleryCategoryEntity::getRemark,
                "createTime", MaterialGalleryCategoryEntity::getCreateTime,
                "updateTime", MaterialGalleryCategoryEntity::getUpdateTime);
        // 空白关键词不参与搜索，零可作为真实的文本条件。
        String term = StringUtils.stripToNull(keyword);
        if (term != null) {
            // 按权限取交集，禁止用不可见的文本探测隐藏文本。
            var visible = List.of("code", "name", "remark").stream()
                    .filter(key -> fields.canView("materialGalleryCategory", key)).map(columns::get).toList();
            if (visible.isEmpty()) throw new BusinessException(UserErrorCode.NO_PERMISSION, "没有可搜索的字段");
            // 所有关键词条件收拢在同一 AND 括号内。
            q.and(group -> visible.forEach(column -> group.or().like(column, term)));
        }
        // 表头排序和默认排序均用主键作为稳定的最终排序键。
        return PageUtil.applyHeaders(this, q, columns)
                .orderByAsc(MaterialGalleryCategoryEntity::getSortOrder, MaterialGalleryCategoryEntity::getId);
    }
}
