package com.diluxue.diplus.boot.module.business.basic.deliveryaddress.domain.dto.query;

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
import com.diluxue.diplus.boot.module.business.basic.deliveryaddress.domain.entity.BasicDeliveryAddressEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.apache.commons.lang3.StringUtils;

/**
 * 送货地址档案查询条件，搜索词仅在当前数据范围内匹配。
 *
 * @author Codex
 * @since 2026/12/24
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(resource = "basicDeliveryAddress", value = {"id:", "code", "name", "shortName", "address", "linkName", "linkTel", "fax", "postalCode", "factoryDeliveryAddress", "nameEn", "addressEn", "nameJa", "addressJa", "remark", "disabledFlag", "createTime", "updateTime", "createByName:createBy", "updateByName:updateBy"})
public class BasicDeliveryAddressQueryDTO extends com.diluxue.diplus.boot.module.system.design.ExtensionQuery {

    /** 档案资料模糊查询词。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    @Size(max = 200, message = "搜索词最多 200 字符")
    private String keyword;

    /** 按已授权默认标记筛选，公司共享。 */
    @Schema(description = "默认送货地址")
    private Boolean defaultFlag;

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
    public LambdaQueryWrapper<BasicDeliveryAddressEntity> toWrapper() {
        // 避免空查询构造无意义的全列模糊搜索。
        String term = StringUtils.stripToNull(keyword);
        // 精确筛选与表头使用同一查看权限，禁止通过计数判断隐藏字段。
        var fields = FieldAccess.current();
        if ((defaultFlag != null && !fields.canView("basicDeliveryAddress", "defaultFlag"))
                || (disabledFlag != null && !fields.canView("basicDeliveryAddress", "disabledFlag"))) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "无权使用此筛选条件");
        }
        LambdaQueryWrapper<BasicDeliveryAddressEntity> wrapper = Wrappers.lambdaQuery(BasicDeliveryAddressEntity.class)
                .eq(defaultFlag != null, BasicDeliveryAddressEntity::getDefaultFlag, defaultFlag)
                .eq(disabledFlag != null, BasicDeliveryAddressEntity::getDisabledFlag, disabledFlag);
        // 关键字和表头共用列映射，只拼接当前账号可见的文本列。
        var columns = Map.<String, SFunction<BasicDeliveryAddressEntity, ?>>ofEntries(
                Map.entry("id", BasicDeliveryAddressEntity::getId),
                Map.entry("code", BasicDeliveryAddressEntity::getCode),
                Map.entry("name", BasicDeliveryAddressEntity::getName),
                Map.entry("shortName", BasicDeliveryAddressEntity::getShortName),
                Map.entry("address", BasicDeliveryAddressEntity::getAddress),
                Map.entry("linkName", BasicDeliveryAddressEntity::getLinkName),
                Map.entry("linkTel", BasicDeliveryAddressEntity::getLinkTel),
                Map.entry("fax", BasicDeliveryAddressEntity::getFax),
                Map.entry("postalCode", BasicDeliveryAddressEntity::getPostalCode),
                Map.entry("factoryDeliveryAddress", BasicDeliveryAddressEntity::getFactoryDeliveryAddress),
                Map.entry("nameEn", BasicDeliveryAddressEntity::getNameEn),
                Map.entry("addressEn", BasicDeliveryAddressEntity::getAddressEn),
                Map.entry("nameJa", BasicDeliveryAddressEntity::getNameJa),
                Map.entry("addressJa", BasicDeliveryAddressEntity::getAddressJa),
                Map.entry("remark", BasicDeliveryAddressEntity::getRemark),
                Map.entry("disabledFlag", BasicDeliveryAddressEntity::getDisabledFlag),
                Map.entry("createTime", BasicDeliveryAddressEntity::getCreateTime),
                Map.entry("updateTime", BasicDeliveryAddressEntity::getUpdateTime));
        if (term != null) {
            var visible = java.util.List.of("code", "name", "shortName", "address", "linkName", "linkTel", "fax", "postalCode", "nameEn", "addressEn", "nameJa", "addressJa", "remark").stream()
                    .filter(key -> fields.canView("basicDeliveryAddress", key)).map(columns::get).toList();
            // 没有可搜索字段时返回空集，避免空条件退化成全量查询。
            if (visible.isEmpty()) wrapper.isNull(BasicDeliveryAddressEntity::getId);
            else wrapper.and(group -> visible.forEach(column -> group.or().like(column, term)));
        }
        // 仅允许页面公开列参与筛选和主排序，默认顺序继续参与同值排序。
        return PageUtil.applyHeaders(this, wrapper, columns)
                .orderByDesc(BasicDeliveryAddressEntity::getCreateTime, BasicDeliveryAddressEntity::getId);
    }
}
