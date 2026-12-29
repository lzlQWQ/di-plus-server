package com.diluxue.diplus.base.module.support.datachangelog.domain.dto.query;

import com.diluxue.diplus.base.common.util.RequestUtil;
import java.util.Map;
import java.util.stream.Stream;
import com.diluxue.diplus.base.common.domain.PageParam;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.diluxue.diplus.base.common.json.annotation.SerializeElementsAsString;
import com.diluxue.diplus.base.common.swagger.SchemaEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

/**
 * 数据变更审计日志分页与导出查询条件。
 *
 * @author lzl
 * @date 2026-08-19
 */
@Data
@EqualsAndHashCode(callSuper = true)
@PageParam.Headers(value = {"occurTime", "operatorUserName", "businessType", "changeAction", "sourceType", "changeSummary", "requestId"})
public class DataChangeLogQueryDTO extends PageParam {

    /**
     * 执行流程：读取业务类型目录 -> 按界面名称包含匹配 -> 返回供数据库参数绑定的类型编码。
     * @param text 已通过表头校验的名称片段
     * @return 符合的业务类型，未匹配时返回空列表且不能扩大现有业务授权范围
     */
    public List<Integer> matchingBusinessTypes(String text) {
        // 与业务类型展示共用枚举目录，避免在日志查询里再维护一份编码翻译。
        return Arrays.stream(DataChangeLogBusinessTypeEnum.values())
                .filter(type -> type.getDesc().contains(text))
                .map(DataChangeLogBusinessTypeEnum::getValue).toList();
    }

    /** 按稳定业务编码筛选变更记录，语义见 {@link DataChangeLogBusinessTypeEnum}。 */
    @SchemaEnum(DataChangeLogBusinessTypeEnum.class)
    private Integer businessType;

    /** 被变更业务数据的主键标识。 */
    @Schema(description = "业务id")
    @SerializeAsString
    private Long targetDataId;

    /** 变更摘要模糊检索关键字。 */
    @Schema(description = "关键字")
    private String keywords;

    /** 操作者用户主键标识。 */
    @SerializeAsString
    private Long operatorUserId;

    /** 操作者名称模糊检索词。 */
    private String operatorUserName;

    /** 变更动作编码筛选。 */
    private Integer changeAction;

    /** 变更来源编码筛选。 */
    private Integer sourceType;

    /** 请求关联标识精确筛选。 */
    private String requestId;

    /** 查询起始日期（含当日零点）。 */
    private LocalDate startDate;

    /** 查询结束日期（含当日结束前）。 */
    private LocalDate endDate;

    /** 共享档案没有记录范围限制，查询权按来源菜单独立核实。 */
    public static final Map<Integer, String> BASIC_RESOURCES = Map.ofEntries(
            Map.entry(DataChangeLogBusinessTypeEnum.AUTOMATION_VALUE, "automation"),
            Map.entry(DataChangeLogBusinessTypeEnum.BASIC_CURRENCY_VALUE, "basicCurrency"),
            Map.entry(DataChangeLogBusinessTypeEnum.BASIC_COUNTRY_VALUE, "basicCountry"),
            Map.entry(DataChangeLogBusinessTypeEnum.BASIC_COVENANT_VALUE, "basicCovenant"),
            Map.entry(DataChangeLogBusinessTypeEnum.BASIC_BANK_ACCOUNT_VALUE, "basicBankAccount"),
            Map.entry(DataChangeLogBusinessTypeEnum.PRODUCT_STANDARD_VALUE, "productStandard"),
            Map.entry(DataChangeLogBusinessTypeEnum.BASIC_TRANSPORT_VALUE, "basicTransport"),
            Map.entry(DataChangeLogBusinessTypeEnum.BASIC_WAREHOUSE_RULE_VALUE, "basicWarehouseRule"),
            Map.entry(DataChangeLogBusinessTypeEnum.WORKDAY_VALUE, "workday"),
            Map.entry(DataChangeLogBusinessTypeEnum.BASIC_DELIVERY_ADDRESS_VALUE, "basicDeliveryAddress"),
            Map.entry(DataChangeLogBusinessTypeEnum.BASIC_DELIVERY_CATEGORY_VALUE, "basicDeliveryCategory"),
            Map.entry(DataChangeLogBusinessTypeEnum.BASIC_DELIVERY_COMPANY_VALUE, "basicDeliveryCompany"),
            Map.entry(DataChangeLogBusinessTypeEnum.PARTNER_SUPPLIER_ADDRESS_VALUE, "partnerSupplierAddress"),
            Map.entry(DataChangeLogBusinessTypeEnum.BASIC_COMPANY_VALUE, "basicCompany"));

    /** 在 SQL 统计和分页前排除无来源查询权的档案，不能由客户端指定。 */
    public static List<Integer> excludedBasicTypes() {
        var grants = RequestUtil.getUserPermission();
        var excluded = BASIC_RESOURCES.entrySet().stream().filter(entry -> {
            // 参数明细另由共享档案差异投影逐字段过滤，禁止返回原始 JSON。
            if (entry.getKey() == DataChangeLogBusinessTypeEnum.AUTOMATION_VALUE) {
                return grants == null || grants.getPermissionList() == null
                        || !grants.getPermissionList().contains("automation:query");
            }
            // 日历是共享规则，查询记录仍需同时持有日历查询与变更记录操作权。
            if (entry.getKey() == DataChangeLogBusinessTypeEnum.WORKDAY_VALUE) {
                // 在分页及统计前排除未授权的历史，避免仅靠系统日志权限查看。
                return grants == null || grants.getPermissionList() == null
                        || !grants.getPermissionList().contains("basic:workday:query")
                        || !grants.getPermissionList().contains("basic:workday:changeLog");
            }
            if ("partnerSupplierAddress".equals(entry.getValue())) {
                var fields = com.diluxue.diplus.base.common.permission.FieldAccess.current();
                return grants == null || grants.getPermissionList() == null
                        || !grants.getPermissionList().contains("partner:supplieraddress:query")
                        || !grants.getPermissionList().contains("partner:supplier:query")
                        || !fields.canView("partnerSupplier", "name")
                        || !fields.canView("partnerSupplierAddress", "supplierId");
            }
            if ("productStandard".equals(entry.getValue())) {
                return grants == null || grants.getPermissionList() == null
                        || !grants.getPermissionList().contains("product:standard:query");
            }
            // 仓库规则保留已登记的驼峰权限，不能沿用早期档案的全小写转换。
            String module = "basicWarehouseRule".equals(entry.getValue()) ? "warehouseRule"
                    : entry.getValue().substring("basic".length()).toLowerCase(java.util.Locale.ROOT);
            return grants == null || grants.getPermissionList() == null
                    || !grants.getPermissionList().contains("basic:" + module + ":query");
        }).map(Map.Entry::getKey);
        // 动态列的业务主键、行键与关联范围只能由原单工作区核验。全局分页、详情和导出一律隔离。
        return Stream.concat(DataChangeLogBusinessTypeEnum.DOCUMENT_HISTORY_TYPES.stream(),
                Stream.concat(Stream.of(DataChangeLogBusinessTypeEnum.PAGE_EXTENSION_VALUE), excluded)).toList();
    }
}
