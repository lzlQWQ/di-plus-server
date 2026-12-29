package com.diluxue.diplus.boot.module.business.basic.freight.service;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.math.BigDecimal;
import java.util.stream.Collectors;
import com.diluxue.diplus.boot.module.business.basic.currency.service.BasicCurrencyService;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.boot.module.business.basic.freight.dao.BasicFreightDao;
import com.diluxue.diplus.boot.module.business.basic.transport.service.BasicTransportService;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import lombok.extern.slf4j.Slf4j;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.base.module.support.excelimport.service.ExcelImportErrors;
import com.diluxue.diplus.base.module.support.excelimport.domain.bo.ExcelImportTemplateColumnBO;
import com.diluxue.diplus.base.module.support.excelimport.service.AbstractExcelImporter;
import com.diluxue.diplus.boot.module.business.basic.freight.domain.dto.BasicFreightImportDTO;
import com.diluxue.diplus.boot.module.business.basic.freight.domain.dto.BasicFreightAddDTO;
import jakarta.validation.Validator;
import java.util.Objects;
import com.diluxue.diplus.boot.module.business.basic.freight.domain.entity.BasicFreightEntity;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.Map;
import java.util.ArrayList;
import java.util.HashSet;
import org.springframework.stereotype.Component;
import org.apache.commons.lang3.StringUtils;

/** 只新增，重复和歧义均返回原行修正。不覆盖原档案，不接受外部文件地址。 */
@Slf4j
@Component
public class BasicFreightImporter extends AbstractExcelImporter<BasicFreightImportDTO, BasicFreightAddDTO> {
    private final BasicFreightService service;
    private final FieldAccess fields;
    private final BasicFreightDao dao;
    private final BasicTransportService transports;
    private final PartnerArchiveService archives;
    private final BasicCurrencyService currencies;

    public BasicFreightImporter(Validator validator, BasicFreightService service, FieldAccess fields,
                                 BasicFreightDao dao, BasicTransportService transports, PartnerArchiveService archives,
                                 BasicCurrencyService currencies) {

        super(validator);
        this.service = service;
        this.fields = fields;
        this.dao = dao;
        this.transports = transports;
        this.archives = archives;
        this.currencies = currencies;
    }

    @Override
    protected void checkAccess() {
        // 重传与首次上传均先核对来源、表单和全部必填列。
        var user = RequestUtil.getUserPermission();
        if (!archives.canReference(PartnerArchiveEnum.SUPPLIER) || !fields.canView("partnerSupplier", "code")
                || user == null || user.getPermissionList() == null || !user.getPermissionList().contains("basic:transport:query")
                || !fields.canView("basicTransport", "name")) {
            var error = new BusinessException(UserErrorCode.NO_PERMISSION, "导入要求供应商编码、名称及运输方式查看权");
            log.error("分段运价 - 拒绝导入, userId: {}", RequestUtil.getRequestUserId(), error);
            throw error;
        }
        for (var key : List.of("name", "supplierId", "transportId", "depart", "destination", "unit", "beginDate", "endDate", "minQty", "maxQty", "price")) {
            if (!fields.canView("basicFreight", key)) {
                var error = new BusinessException(UserErrorCode.NO_PERMISSION, "缺少导入必填字段查看权");
                log.error("分段运价 - 拒绝导入, userId: {}", RequestUtil.getRequestUserId(), error);
                throw error;
            }
        }
        fields.requireEdit("basicFreightCreate", "name");
        fields.requireEdit("basicFreightCreate", "supplierId");
        fields.requireEdit("basicFreightCreate", "transportId");
        fields.requireEdit("basicFreightCreate", "depart");
        fields.requireEdit("basicFreightCreate", "destination");
        fields.requireEdit("basicFreightCreate", "beginDate");
        fields.requireEdit("basicFreightCreate", "endDate");
        fields.requireEdit("basicFreightCreate", "minQty");
        fields.requireEdit("basicFreightCreate", "maxQty");
        fields.requireEdit("basicFreightCreate", "unit");
        fields.requireEdit("basicFreightCreate", "price");

    }

    @Override
    protected Class<BasicFreightImportDTO> inputType() {
        return BasicFreightImportDTO.class;
    }

    @Override
    protected String templateFileName() {
        return "分段运价导入.xlsx";
    }

    @Override
    protected List<String> templateInstructions() {
        return List.of("按供应商编码与运输方式名称匹配。日期用 yyyy-MM-dd，数量为正整数，单价最多四位小数。", "运输天数、备注和报价币种可空。币种按“编码 · 名称”填写，例如 CNY · 人民币，重名时请在档案中选择。分段区间含首尾。");
    }

    @Override
    protected List<ExcelImportTemplateColumnBO> columns() {
        return List.of(
                ExcelImportTemplateColumnBO.builder().fieldName("name").title("运价名称").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("supplierId").title("供应商编码").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("transportId").title("运输方式").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("depart").title("出发地").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("destination").title("目的地").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("beginDate").title("生效日期").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("endDate").title("截止日期").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("minQty").title("起始数量").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("maxQty").title("截止数量").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("unit").title("计价单位").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("price").title("单价").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("arrivalDays").title("运输天数").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("remark").title("备注").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("currencyId").title("报价币种").build()).stream()
                .filter(column -> !"currencyId".equals(column.getFieldName()) || canImportCurrency())
                .filter(column -> fields.canView("basicFreight", column.getFieldName()) && fields.canEdit("basicFreightCreate", column.getFieldName()))
                .toList();
    }

    /**
     * 兼容当前账号升级前的原模板。
     * 执行流程：取得裁剪后列数 -> 仅在新增末列可用时允许少一列 -> 由基类逐一复核旧表头。
     * @return 允许的旧版列数
     */
    @Override
    protected Set<Integer> legacyColumnCounts() {
        // 币种固定为末列，不允许其他位置少列。
        return canImportCurrency() ? Set.of(columns().size() - 1) : Set.of();
    }

    /**
     * 复核币种关联权限。
     * 执行流程：检查运价字段的读写权限 -> 复核币种档案查询和编码名称权。
     * @return 是否可填入币种
     */
    private boolean canImportCurrency() {
        // 模板和更正提交使用同一组权限，防止向隐藏列伪造输入。
        var user = RequestUtil.getUserPermission();
        // 运价以公司为范围，来源仍由币种服务筛选。
        return user != null && user.getPermissionList() != null && user.getPermissionList().contains("basic:currency:query")
                && fields.canView("basicCurrency", "code") && fields.canView("basicCurrency", "name")
                && fields.canView("basicFreight", "currencyId") && fields.canEdit("basicFreightCreate", "currencyId");
    }

    @Override
    protected List<BasicFreightAddDTO> validateAndConvert(List<ExcelImportRowDTO<BasicFreightImportDTO>> rows, ExcelImportErrors errors) {
        var result = new ArrayList<BasicFreightAddDTO>();
        var suppliers = dao.suppliers(null, true, true).stream().collect(Collectors.toMap(SelectOptionVO::getLabel, SelectOptionVO::getValue));
        var modes = transports.queryOptions().stream().collect(Collectors.toMap(SelectOptionVO::getLabel, SelectOptionVO::getValue));
        // 按完整标签分组，多个有效期间或本位币组同名时绝不选取第一条。
        Map<String, List<SelectOptionVO>> byCurrency = canImportCurrency()
                ? currencies.importOptions().stream().collect(Collectors.groupingBy(SelectOptionVO::getLabel)) : Map.of();
        var seen = new HashSet<List<?>>();
        // 对当前文件涉及的供应商一次查询，避免已有分段触发写入阶段的唯一键冲突。
        var supplierIds = rows.stream().map(source -> suppliers.get(StringUtils.stripToEmpty(source.getData().getSupplierId())))
                .filter(Objects::nonNull).distinct().toList();
        if (!supplierIds.isEmpty()) {
            service.lambdaQuery().in(BasicFreightEntity::getSupplierId, supplierIds)
                    .select(BasicFreightEntity::getSupplierId, BasicFreightEntity::getTransportId, BasicFreightEntity::getDepart,
                            BasicFreightEntity::getDestination, BasicFreightEntity::getUnit, BasicFreightEntity::getBeginDate,
                            BasicFreightEntity::getEndDate, BasicFreightEntity::getMinQty, BasicFreightEntity::getMaxQty)
                    .list().forEach(row -> seen.add(Arrays.asList(row.getSupplierId(), row.getTransportId(), row.getDepart(),
                            row.getDestination(), row.getUnit(), row.getBeginDate(), row.getEndDate(), row.getMinQty(), row.getMaxQty())));
        }
        // 只保存本批已校验的原始值转换结果，保留出错行的全部原文。
        for (var source : rows) {
            int line = source.getRowNumber();
            var row = source.getData();
            var input = new BasicFreightAddDTO();
            input.setName(StringUtils.stripToNull(row.getName()));
            input.setSupplierId(suppliers.get(StringUtils.stripToEmpty(row.getSupplierId())));
            input.setTransportId(modes.get(StringUtils.stripToEmpty(row.getTransportId())));
            if (input.getSupplierId() == null) errors.add(line, "supplierId", "供应商编码不存在或不可用");
            if (input.getTransportId() == null) errors.add(line, "transportId", "运输方式不存在或不可用");
            input.setDepart(StringUtils.stripToNull(row.getDepart()));
            input.setDestination(StringUtils.stripToNull(row.getDestination()));
            input.setUnit(StringUtils.stripToNull(row.getUnit()));
            if (StringUtils.isNotBlank(row.getRemark())) fields.requireEdit("basicFreightCreate", "remark");
            input.setRemark(StringUtils.stripToNull(row.getRemark()));
            // 原始单元格留给错误重传，仅唯一、有效且获授权的关联可转为主键。
            if (StringUtils.isNotBlank(row.getCurrencyId())) {
                // 从本批有效币种中精确定位完整文本。
                var choices = byCurrency.getOrDefault(row.getCurrencyId().strip(), List.of());
                if (choices.size() != 1) {
                    // 无权、失效和歧义使用相同错误，不能借此推测受限档案。
                    errors.add(line, "currencyId", "请填写唯一有效且有权使用的报价币种（编码 · 名称）");
                } else {
                    // 写入事务中仍需由币种服务加锁复核。
                    input.setCurrencyId(choices.getFirst().getValue());
                }
            }
            try {
                input.setBeginDate(LocalDate.parse(StringUtils.stripToEmpty(row.getBeginDate())));
            } catch (DateTimeParseException invalid) {
                errors.add(line, "beginDate", "生效日期格式错误");
            }
            try {
                input.setEndDate(LocalDate.parse(StringUtils.stripToEmpty(row.getEndDate())));
            } catch (DateTimeParseException invalid) {
                errors.add(line, "endDate", "截止日期格式错误");
            }
            if (input.getBeginDate() != null && input.getEndDate() != null && input.getBeginDate().isAfter(input.getEndDate())) {
                errors.add(line, "endDate", "截止日期不能早于生效日期");
            }
            input.setMinQty(quantity(row.getMinQty(), "minQty", errors, line, 1));
            input.setMaxQty(quantity(row.getMaxQty(), "maxQty", errors, line, 1));
            if (input.getMinQty() != null && input.getMaxQty() != null && input.getMinQty() > input.getMaxQty()) {
                errors.add(line, "maxQty", "截止数量不能小于起始数量");
            }
            if (StringUtils.isNotBlank(row.getArrivalDays())) {
                fields.requireEdit("basicFreightCreate", "arrivalDays");
                input.setArrivalDays(quantity(row.getArrivalDays(), "arrivalDays", errors, line, 0));
            }
            try {
                var price = new BigDecimal(StringUtils.stripToEmpty(row.getPrice()));
                if (price.signum() < 0 || price.scale() > 4 || price.precision() - price.scale() > 14) {
                    errors.add(line, "price", "单价为非负数，整数最多14位，小数最多4位");
                } else {
                    input.setPrice(price);
                }
            } catch (NumberFormatException invalid) {
                errors.add(line, "price", "请输入有效单价");
            }
            var segment = Arrays.asList(input.getSupplierId(), input.getTransportId(), input.getDepart(),
                    input.getDestination(), input.getUnit(), input.getBeginDate(), input.getEndDate(), input.getMinQty(), input.getMaxQty());
            if (!seen.add(segment)) errors.add(line, "minQty", "路线、日期和数量区间与档案或本批重复");
            result.add(input);
        }
        return result;
    }

    /** 数量和天数只接受对应下限内的整数，出错保留行号。 */
    private Integer quantity(String value, String key, ExcelImportErrors errors, int line, int floor) {
        try {
            int parsed = Integer.parseInt(StringUtils.stripToEmpty(value));
            if (parsed >= floor) return parsed;
        } catch (NumberFormatException invalid) {
            // 与越界一起报告该列。
        }
        errors.add(line, key, "请输入不小于" + floor + "的整数");
        return null;
    }

    @Override
    protected void save(List<BasicFreightAddDTO> prepared) {
        service.saveImported(prepared);
    }
}
