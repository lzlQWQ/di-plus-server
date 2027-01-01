package com.diluxue.diplus.boot.module.business.material.gallery.domain.dto.query;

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
import com.diluxue.diplus.boot.module.business.material.gallery.domain.entity.MaterialGalleryEntity;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import jakarta.validation.constraints.*;
import java.util.List;
import java.util.Map;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.apache.commons.lang3.StringUtils;

/**
 * 材质图册按分类、关键词和授权表头筛选。
 * @author Codex
 * @since 2026/12/31
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "materialGallery", value = {
        "name", "remark", "status", "approvedTime", "createTime", "updateTime"})
public class MaterialGalleryQueryDTO extends ExtensionQuery {

    /** 授权文本列关键词。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 100)
    private String keyword;

    /** 按所属分类主键精确过滤，省略时不按分类过滤。 */
    @Positive
    @SerializeAsString
    private Long categoryId;

    /**
     * 建立固定列映射 -> 复核条件授权 -> 仅在可见文本中搜索 -> 追加授权表头和稳定顺序。
     * @return 分页和导出共同使用的单表条件
     */
    public LambdaQueryWrapper<MaterialGalleryEntity> toWrapper() {
        // 页面传入的排序项不得覆盖表头白名单和次排序。
        setSortItemList(null);
        // 获取当前真实账号或受限应用的字段权限。
        var fields = FieldAccess.current();
        // 按本级真实键过滤，不依赖文本。
        var q = Wrappers.lambdaQuery(MaterialGalleryEntity.class);
        // 引用源可见性另由服务层先行核实。
        q.eq(categoryId != null, MaterialGalleryEntity::getCategoryId, categoryId);
        // 仅本表、已明确登记的字段参与表头条件，不搜索文件编号或上级主键。
        var columns = Map.<String, SFunction<MaterialGalleryEntity, ?>>of(
                "name", MaterialGalleryEntity::getName,
                "remark", MaterialGalleryEntity::getRemark,
                "status", MaterialGalleryEntity::getStatus,
                "approvedTime", MaterialGalleryEntity::getApprovedTime,
                "createTime", MaterialGalleryEntity::getCreateTime,
                "updateTime", MaterialGalleryEntity::getUpdateTime);
        // 空白关键词不参与搜索，零可作为真实的文本条件。
        String term = StringUtils.stripToNull(keyword);
        if (term != null) {
            // 按权限取交集，禁止用不可见的文本探测隐藏文本。
            var visible = List.of("name", "remark").stream()
                    .filter(key -> fields.canView("materialGallery", key)).map(columns::get).toList();
            if (visible.isEmpty()) throw new BusinessException(UserErrorCode.NO_PERMISSION, "没有可搜索的字段");
            // 所有关键词条件收拢在同一 AND 括号内。
            q.and(group -> visible.forEach(column -> group.or().like(column, term)));
        }
        // 表头排序和默认排序均用主键作为稳定的最终排序键。
        return PageUtil.applyHeaders(this, q, columns)
                .orderByDesc(MaterialGalleryEntity::getCreateTime, MaterialGalleryEntity::getId);
    }
}
