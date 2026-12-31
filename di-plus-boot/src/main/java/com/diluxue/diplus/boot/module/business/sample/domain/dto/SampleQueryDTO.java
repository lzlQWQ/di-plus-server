package com.diluxue.diplus.boot.module.business.sample.domain.dto;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import com.diluxue.diplus.boot.module.business.sample.domain.entity.SampleDocument;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.design.ExtensionQuery;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 样衣列表共用分页、动态筛选和单头表头协议，业务入口另行校验本单据的列与来源。
 *
 * @author DiPlus
 * @since 2026/12/28
 */
@Getter
@Setter
@PageParam.Headers({"number","status","date","styleId","customerId","color","size","laborCost","otherCost",
        "profitRate","dueDate","sampleType","sourceId","repairReviewId","employeeId","result","remark","amount",
        "returnDate","createTime","updateTime"})
public class SampleQueryDTO extends ExtensionQuery {
    /** 单据编号。 */
    @Size(max=100)
    @AuditField(policy=AuditFieldPolicy.IGNORE)
    private String keyword;
    /** 样板派工扫码，仅按完整任务码匹配。 */
    @Size(max=64)
    @AuditField(policy=AuditFieldPolicy.IGNORE)
    private String taskCode;
    /** 单据流转状态。 */
    @Size(max=20)
    private String status;
    /** 已选款号。 */
    @Min(1)
    @AuditField(policy=AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long styleId;
    /** 样品订单。 */
    @Min(1)
    @AuditField(policy=AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long sourceId;
    /** 员工或借用人。 */
    @Min(1)
    @AuditField(policy=AuditFieldPolicy.IGNORE)
    @SerializeAsString
    private Long employeeId;

    /** 继承统一分页协议，并保留原有页码范围。 */
    @Override
    @Min(1)
    @Max(1000000)
    public Long getPageNum() {
        return super.getPageNum();
    }

    /** 先校验白名单和重复条件 -> 汇总需逐项核对查看权限的原始列。 */
    public Set<String> requestedHeaders() {
        PageUtil.validateHeaders(this);
        // 同列筛选与排序只需校验一次来源。
        Set<String> keys=new LinkedHashSet<>();
        if (getHeaderFilters()!=null) getHeaderFilters().forEach(f -> keys.add(f.getField()));
        if (getHeaderSort()!=null) keys.add(getHeaderSort().getField());
        return keys;
    }

    /**
     * 根据已授权页面列生成显示名表达式 -> 统一绑定筛选参数和排序 -> 交由服务追加稳定次序。
     * @param query 单据范围内的业务条件
     * @param keys 已通过业务入口和逐字段权限校验的表头
     * @param resolve 仅取常规来源范围，不包含本人关联扩展
     */
    public void applyHeaders(LambdaQueryWrapper<SampleDocument> query, Set<String> keys,
                             Function<DataScopeTypeEnum,ResolvedDataScope> resolve) {
        if (keys.isEmpty()) return;
        // 只为请求的关联列构造授权投影，未授权来源显示为空，不能退回按主键匹配。
        Map<String,String> labels=new HashMap<>();
        for (String key:keys) {
            switch (key) {
                case "status" -> labels.put(key,"(CASE sample_document.status WHEN 'DRAFT' THEN '草稿' "
                        +"WHEN 'APPROVED' THEN '已审核' WHEN 'RETURNED' THEN '已归还' WHEN 'VOID' THEN '已作废' END)");
                case "styleId","color","size" -> {
                    // 报价色码快照与款号标签共享来源裁剪，款号不可见时三列一并置空。
                    String value=switch (key) {
                        case "color" -> "sample_document.quote_color";
                        case "size" -> "sample_document.quote_size";
                        default -> "CONCAT(s.code,' · ',s.name)";
                    };
                    // 表头排序、模糊查询及色码快照使用同一个授权范围，ALL 仍需核验阶段。
                    ResolvedDataScope itemScope = resolve.apply(DataScopeTypeEnum.PRODUCT_ITEM);
                    // 仅从后端已解析的款类枚举生成固定表达式，空范围或未解析阶段返回空投影。
                    String stage = itemScope == null ? "1=0" : switch (itemScope.productStage()) {
                        case FORMAL -> "s.design_flag=0";
                        case DESIGN -> "s.design_flag=1";
                        case BOTH -> "s.design_flag IN (0,1)";
                        default -> "1=0";
                    };
                    // 本人与部门的并集整体和阶段相交，不能依靠明细筛选探测隐藏款号。
                    labels.put(key, "(SELECT " + value + " FROM product_item s WHERE s.id=sample_document.style_id "
                            + "AND s.deleted=0 AND s.owner_set_id IS NULL AND " + scope(itemScope, false) + " AND " + stage + ")");
                }
                case "customerId" -> labels.put(key,"(SELECT s.name FROM customer_archive s WHERE s.id=sample_document.customer_id AND s.deleted=0)");
                case "employeeId" -> labels.put(key,"(SELECT s.real_name FROM `user` s WHERE s.id=sample_document.employee_id "
                        +"AND s.deleted=0 AND s.real_name<>'' AND s.user_uid NOT LIKE 'open:%' AND "+scope(resolve.apply(DataScopeTypeEnum.USER),true)+")");
                case "sourceId" -> labels.put(key,"(SELECT s.number FROM sample_document s WHERE s.id=sample_document.source_id "
                        +"AND s.kind='order' AND s.deleted=0 AND "+scope(resolve.apply(DataScopeTypeEnum.SAMPLE_ORDER),false)+")");
                case "repairReviewId" -> {
                    // 返修评审同时校验评审单与原样品订单，与详情 repairLabels 的双层范围一致。
                    String parent=scope(resolve.apply(DataScopeTypeEnum.SAMPLE_ORDER),false);
                    String review=scope(resolve.apply(DataScopeTypeEnum.SAMPLE_REVIEW),false);
                    labels.put(key,"(SELECT s.number FROM sample_document s WHERE s.id=sample_document.repair_review_id "
                            +"AND s.kind='review' AND s.deleted=0 AND s.biz_result='返修' AND "+review
                            +" AND s.source_id IN (SELECT s.id FROM sample_document s WHERE s.kind='order' AND s.deleted=0 AND "+parent+"))");
                }
                default -> { /* 单表列统一交由实体映射。 */ }
            }
        }
        // 保留日期和数值的数据库原类型排序，筛选值完全由 PageUtil 绑定。
        Map<String,SFunction<SampleDocument,?>> fields=new HashMap<>();
        fields.put("number",SampleDocument::getNumber);
        fields.put("date",SampleDocument::getDate);
        fields.put("laborCost",SampleDocument::getLaborCost);
        fields.put("otherCost",SampleDocument::getOtherCost);
        fields.put("profitRate",SampleDocument::getProfitRate);
        fields.put("dueDate",SampleDocument::getDueDate);
        fields.put("sampleType",SampleDocument::getSampleType);
        fields.put("result",SampleDocument::getResult);
        fields.put("remark",SampleDocument::getRemark);
        fields.put("amount",SampleDocument::getAmount);
        fields.put("returnDate",SampleDocument::getReturnDate);
        fields.put("createTime",SampleDocument::getCreateTime);
        fields.put("updateTime",SampleDocument::getUpdateTime);
        PageUtil.applyHeaders(this,query,fields,labels);
    }

    /**
     * 将当前身份的只读 Long 集合转成固定别名的来源范围，未知范围始终不可见。
     * @param scope 由服务端解析的常规数据范围
     * @param employee 员工档案本人按主键，其余来源按创建人
     * @return 只含常量和已验证整数的子查询条件，禁止传入页面文本
     */
    private static String scope(ResolvedDataScope scope, boolean employee) {
        if (scope==null) return "1=0";
        // 数据源列固定，严禁将浏览器提交的字段名拼入表达式。
        String self=(employee ? "s.id=" : "s.create_by=")+scope.userId();
        return switch (scope.kind()) {
            case ALL -> "1=1";
            case SELF -> self;
            case DEPARTMENTS, SELF_OR_DEPARTMENTS -> {
                // 部门集合由范围解析器验证为非空正整数列表。
                String departments="s.department_id IN ("+scope.departmentIds().stream().map(String::valueOf).collect(Collectors.joining(","))+")";
                yield scope.kind()==ResolvedDataScope.Kind.DEPARTMENTS ? departments : "("+self+" OR "+departments+")";
            }
            default -> "1=0";
        };
    }
}
