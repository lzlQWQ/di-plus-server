package com.diluxue.diplus.boot.module.business.customer.domain.bo;

import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

/**
 * 客户档案普通导入与多语言导入预检后的内部准备对象（不对外暴露或绑定）。
 *
 * <p>完整记录每行的物理行号、预期动作（新增或更新）、预检命中的既有客户主键与乐观锁版本、
 * 实际写入字段集合及强类型解析结果，供整批事务保存阶段锁行复核并防止并发串行/新增冲突转更新。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
@Data
public class CustomerPreparedBO {

    /** Excel 原始物理行号（从 2 开始）。 */
    private Integer rowNumber;

    /** 预期写入动作：{@code true} 表示更新既有客户，{@code false} 表示新增客户。 */
    private boolean updateMode;

    /** 预检命中的目标客户主键 ID（仅更新行与多语言导入行非空）。 */
    @SerializeAsString
    private Long targetId;

    /** 预检时读取到的目标客户乐观锁版本号（写入事务锁行后强校验一致）。 */
    private Integer expectedVersion;

    /** 规范化后的客户编码（新增行留空时为 {@code null}，写入事务内批量发号）。 */
    private String code;

    /** 规范化后的客户名称（多语言导入中用于事务内二次核名）。 */
    private String name;

    /** 客户简称。 */
    private String shortName;

    /** 解析后的业务员用户 ID。 */
    @SerializeAsString
    private Long salesmanUserId;

    /** 业务员对应的业务部门 ID（写入事务内锁用户后再次核验）。 */
    @SerializeAsString
    private Long salesmanDepartmentId;

    /** 联系人姓名。 */
    private String contactName;

    /** 交期延后（天）。 */
    private Integer delayDays;

    /** 联系电话。 */
    private String contactPhone;

    /** 联系地址。 */
    private String address;

    /** 解析后的总公司客户 ID（写入事务内锁母公司行后再次复核资格）。 */
    @SerializeAsString
    private Long parentCompanyId;

    /** 授信额度。 */
    private BigDecimal creditLimit;

    /** 解析后的有序品牌 ID 列表（写入事务内锁品牌行后再次复核范围与启用态）。 */
    @SerializeElementsAsString
    private List<Long> brandIds;

    /** 客户等级字典项值。 */
    private String customerGrade;

    /** 付款方式字典项值。 */
    private String payType;

    /** 邮箱地址。 */
    private String email;

    /** 英文联系地址。 */
    private String englishAddress;

    /** 备注。 */
    private String remark;

    /** 税率百分数。 */
    private BigDecimal taxRate;

    /** 面料损耗率百分数。 */
    private BigDecimal fabricWasteRate;

    /** 辅料损耗率百分数。 */
    private BigDecimal accessoryWasteRate;

    /** 预收比例百分数。 */
    private BigDecimal receivableRate;

    /** 预收天数（允许负整数）。 */
    private Integer receivableDays;

    /** 按子款生成制单标记（0 否，1 是）。 */
    private Integer isSubGenMps;

    /** 繁体中文译名（多语言导入专用）。 */
    private String nameTw;

    /** 英语译名（多语言导入专用）。 */
    private String nameEn;

    /** 越南语译名（多语言导入专用）。 */
    private String nameVi;

    /** 日语译名（多语言导入专用）。 */
    private String nameJa;

    /** 本行实际出现非空值且需写入的字段权限标识集合，供事务内二次复核字段修改权。 */
    private Set<String> touchedFields;

    @SerializeAsString
    private Long countryId;

    @SerializeAsString
    private Long defaultCurrencyId;

    @SerializeAsString
    private Long warehouseId;

    @SerializeAsString
    private Long voucherSubjectId;

    /** 按填入顺序解析的系列字典值，未填写时不覆盖。 */
    private List<String> mainCategories;

    /** 收货地址文字快照，非空时在写入事务中整组复核。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private List<String> shippingAddress;

    /** 默认地址在本次导入单元格中的行号，从 1 开始。 */
    private Integer shippingPreferred;
}
