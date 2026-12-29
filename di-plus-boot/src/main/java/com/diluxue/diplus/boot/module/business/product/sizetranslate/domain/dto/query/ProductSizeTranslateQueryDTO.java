package com.diluxue.diplus.boot.module.business.product.sizetranslate.domain.dto.query;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.product.sizetranslate.domain.entity.ProductSizeTranslateEntity;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import jakarta.validation.constraints.*;
import java.util.List;
import java.util.Map;
import java.math.BigDecimal;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.apache.commons.lang3.StringUtils;

/**
 * 码制翻译筛选与专用试算参数。
 * @author Codex
 * @since 2026/12/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "productSizeTranslate", value = {"sizeCode", "translation", "addNumber", "addClothingNotes", "createTime", "updateTime"})
public class ProductSizeTranslateQueryDTO extends ExtensionQuery {

    /** 授权文本列关键词。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 100)
    private String keyword;

    /** 保留数字。 */
    private Boolean addNumber;

    /** 加服饰备注。 */
    private Boolean addClothingNotes;

    /** 限定可用字段并应用固定表头映射，分页与导出共用此条件。 */
    public LambdaQueryWrapper<ProductSizeTranslateEntity> toWrapper() {
        // 精确筛选不能绕过当前查看权。
        var fields = FieldAccess.current();
        var wrapper = Wrappers.lambdaQuery(ProductSizeTranslateEntity.class);
        if (addNumber != null) {
            if (!fields.canView("productSizeTranslate", "addNumber")) throw new BusinessException(UserErrorCode.NO_PERMISSION, "无权使用此筛选条件");
            wrapper.eq(ProductSizeTranslateEntity::getAddNumber, addNumber);
        }
        if (addClothingNotes != null) {
            if (!fields.canView("productSizeTranslate", "addClothingNotes")) throw new BusinessException(UserErrorCode.NO_PERMISSION, "无权使用此筛选条件");
            wrapper.eq(ProductSizeTranslateEntity::getAddClothingNotes, addClothingNotes);
        }
        // 字符串字段名仅映射服务端枚举的实体属性。
        var columns = Map.<String, SFunction<ProductSizeTranslateEntity, ?>>ofEntries(
                Map.entry("sizeCode", ProductSizeTranslateEntity::getSizeCode),
                Map.entry("translation", ProductSizeTranslateEntity::getTranslation),
                Map.entry("addNumber", ProductSizeTranslateEntity::getAddNumber),
                Map.entry("addClothingNotes", ProductSizeTranslateEntity::getAddClothingNotes),
                Map.entry("createTime", ProductSizeTranslateEntity::getCreateTime),
                Map.entry("updateTime", ProductSizeTranslateEntity::getUpdateTime));
        // 无授权文本列时不扩大搜索范围。
        String term = StringUtils.stripToNull(keyword);
        if (term != null) {
            var visible = List.of("sizeCode", "translation").stream()
                    .filter(key -> fields.canView("productSizeTranslate", key)).map(columns::get).toList();
            if (visible.isEmpty()) throw new BusinessException(UserErrorCode.NO_PERMISSION, "无授权搜索字段");
            wrapper.and(group -> visible.forEach(column -> group.or().like(column, term)));
        }
        // 同值按创建时间和主键稳定翻页。
        return PageUtil.applyHeaders(this, wrapper, columns)
                .orderByDesc(ProductSizeTranslateEntity::getCreateTime, ProductSizeTranslateEntity::getId);
    }

    /** 仅接受规格与试算条件，不接收原价或源档案数据。 */
    @Data
    public static class Lookup {
        /** 来源规格主键。 */
        @NotNull
        @Positive
        @SerializeAsString
        private Long skuId;

        /** 按规则拼接到译文前的服饰备注。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        @Size(max = 100)
        private String clothingNotes;
    }
}
