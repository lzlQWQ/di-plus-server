package com.diluxue.diplus.boot.module.business.partner.archive.service;

import com.diluxue.diplus.base.common.domain.PageParam;

import com.diluxue.diplus.boot.module.business.basic.covenant.service.BasicCovenantService;
import com.diluxue.diplus.boot.module.business.basic.covenant.domain.entity.BasicCovenantEntity;


import com.diluxue.diplus.base.module.support.excelimport.service.ExcelImportErrors;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryImportDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.entity.PartnerFactoryEntity;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.vo.PartnerFactoryVO;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import com.diluxue.diplus.boot.module.business.basic.company.domain.entity.BasicCompanyEntity;
import com.diluxue.diplus.boot.module.business.basic.country.domain.entity.BasicCountryEntity;
import com.diluxue.diplus.boot.module.business.basic.company.service.BasicCompanyService;
import com.diluxue.diplus.boot.module.business.basic.country.service.BasicCountryService;
import com.diluxue.diplus.boot.module.business.basic.currency.service.BasicCurrencyService;
import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

/** 加工厂、供应商共用的来源授权、批量回显及导入匹配。往来单位只存确认时的汇率快照。 */
@Service
@RequiredArgsConstructor
public class PartnerBasicReferences {
    private final BasicCurrencyService currencies;
    private final BasicCompanyService companies;
    private final BasicCountryService countries;
    private final FieldAccess fields;
    private final BasicCovenantService covenants;

    public interface View {
        Long getCovenantId();
        void setCovenantId(Long id);
        void setCovenantName(String value);
        Long getCountryId();
        Long getCurrencyId();
        List<Long> getOrderCompanyIds();
        void setCountryId(Long id);
        void setCountryName(String name);
        void setCurrencyId(Long id);
        void setCurrencyName(String text);
        void setExchangeRate(BigDecimal rate);
        void setOrderCompanyIds(List<Long> ids);
        void setOrderCompanyNames(String text);
    }

    private boolean can(String source, String... keys) {
        var auth = RequestUtil.getUserPermission();
        if (auth == null || auth.getPermissionList() == null
                || !auth.getPermissionList().contains("basic:" + source + ":query")) return false;
        String resource = "basic" + StringUtils.capitalize(source);
        for (String key : keys) if (!fields.canView(resource, key)) return false;
        return true;
    }

    private void require(boolean ok) {
        if (!ok) throw new BusinessException(UserErrorCode.NO_PERMISSION, "请检查基础档案查询和字段权限");
    }

    private void check(boolean ok, String message) {
        if (!ok) throw new BusinessException(UserErrorCode.PARAM_ERROR, message);
    }

    public void fill(List<? extends View> list) {
        if (list == null || list.isEmpty()) return;
        Set<Long> contracts = list.stream().map(View::getCovenantId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, String> names = !contracts.isEmpty() && can("covenant", "name", "covenantType")
                ? covenants.listByIds(contracts).stream().collect(Collectors.toMap(BasicCovenantEntity::getId,
                c -> c.getCovenantType() + " · " + c.getName())) : Map.of();
        Set<Long> money = new HashSet<>();
        Set<Long> regions = new HashSet<>();
        Set<Long> orders = new HashSet<>();
        for (var row : list) {
            if (row.getCurrencyId() != null) money.add(row.getCurrencyId());
            if (row.getCountryId() != null) regions.add(row.getCountryId());
            if (row.getOrderCompanyIds() != null) orders.addAll(row.getOrderCompanyIds());
            if (row instanceof PartnerFactoryVO f && f.getPayCompanyId() != null) orders.add(f.getPayCompanyId());
        }
        var labels = currencies.referenceLabels(money);
        Map<Long, String> partners = !orders.isEmpty() && can("company", "code", "name")
                ? companies.listByIds(orders).stream().collect(Collectors.toMap(BasicCompanyEntity::getId,
                c -> c.getCode() + " · " + c.getName())) : Map.of();
        Map<Long, String> places = !regions.isEmpty() && can("country", "name")
                ? countries.listByIds(regions).stream().collect(Collectors.toMap(BasicCountryEntity::getId, BasicCountryEntity::getName)) : Map.of();
        boolean rate = can("currency", "code", "name", "exchangeRate");
        for (var row : list) {
            if (row.getCovenantId() != null) {
                row.setCovenantName(names.get(row.getCovenantId()));
                if (!names.containsKey(row.getCovenantId())) row.setCovenantId(null);
            }
            if (!rate) row.setExchangeRate(null);
            if (row.getCurrencyId() != null) {
                row.setCurrencyName(labels.get(row.getCurrencyId()));
                if (!labels.containsKey(row.getCurrencyId())) row.setCurrencyId(null);
            } else if (!can("currency", "code", "name")) row.setCurrencyName(null);
            if (row.getCountryId() != null) {
                row.setCountryName(places.get(row.getCountryId()));
                if (row instanceof PartnerFactoryVO f) {
                    if (places.containsKey(row.getCountryId())) f.setCountryRegion(places.get(row.getCountryId()));
                    else if (!can("country", "name")) f.setCountryRegion(null);
                }
                if (!places.containsKey(row.getCountryId())) row.setCountryId(null);
            }
            if (row.getOrderCompanyIds() != null) {
                if (partners.keySet().containsAll(row.getOrderCompanyIds())) {
                    row.setOrderCompanyNames(row.getOrderCompanyIds().stream().map(partners::get).collect(Collectors.joining("、")));
                } else row.setOrderCompanyIds(null);
            }
            if (row instanceof PartnerFactoryVO f && f.getPayCompanyId() != null) {
                f.setPayCompanyName(partners.get(f.getPayCompanyId()));
                if (f.getPayCompanyName() == null) f.setPayCompanyId(null);
            }
        }
    }

    public void apply(PartnerArchiveEntity row, Long country, Long currency, BigDecimal rate, List<Long> companyIds) {
        if (!Objects.equals(country, row.getCountryId())) {
            require(can("country", "name"));
            if (country != null) check(country != 1 && countries.lambdaQuery().eq(BasicCountryEntity::getId, country)
                    .last("FOR SHARE").one() != null, "请选择有效的国家地区");
            row.setCountryId(country);
        }
        if (!Objects.equals(currency, row.getCurrencyId())) {
            currencies.verifyReference(currency);
            row.setCurrencyId(currency);
            row.setCurrencyName(currency == null ? null : currencies.getById(currency).getName());
        }
        if (!Objects.equals(row.getExchangeRate(), rate) && (rate == null || row.getExchangeRate() == null
                || rate.compareTo(row.getExchangeRate()) != 0)) {
            require(can("currency", "code", "name", "exchangeRate"));
            row.setExchangeRate(rate);
        }
        var ids = companyIds == null ? List.<Long>of() : companyIds;
        if (!Objects.equals(ids, row.getOrderCompanyIds()) && !(row.getOrderCompanyIds() == null && ids.isEmpty())) {
            require(can("company", "code", "name"));
            check(ids.size() <= 500 && ids.stream().noneMatch(Objects::isNull)
                    && new HashSet<>(ids).size() == ids.size(), "接单公司重复或数量超限");
            var added = new HashSet<>(ids);
            if (row.getOrderCompanyIds() != null) added.removeAll(row.getOrderCompanyIds());
            if (!added.isEmpty()) check(companies.lambdaQuery().in(BasicCompanyEntity::getId, added)
                    .eq(BasicCompanyEntity::getDisabledFlag, false).last("FOR SHARE").list().size() == added.size(), "接单公司已停用或不存在");
        }
        row.setOrderCompanyIds(ids);
    }

    public void payment(PartnerFactoryEntity row, Long company) {
        if (Objects.equals(row.getPayCompanyId(), company)) return;
        require(can("company", "code", "name"));
        if (company != null) check(companies.lambdaQuery().eq(BasicCompanyEntity::getId, company)
                .eq(BasicCompanyEntity::getDisabledFlag, false).last("FOR SHARE").one() != null, "付款公司已停用或不存在");
        row.setPayCompanyId(company);
    }

    public interface ImportRow {
        String getCovenantName();
        String getCurrency();
        String getExchangeRate();
        String getOrderCompanies();
        String getCountry();
    }

    /** 非空才修改，旧模板缺列保持既有值。 */
    public void applyImport(PartnerArchiveEntity archive, ImportRow row, boolean update) {
        if (StringUtils.isNotBlank(row.getCovenantName())) {
            Long id = resolveCovenant(row, update);
            check(id != null, "合同条款未匹配或有重名，请核对适用单据与名称");
            covenant(archive, id);
        }
        String resource = row instanceof PartnerFactoryImportDTO ? "partnerFactory" : "partnerSupplier";
        Long country = archive.getCountryId();
        Long currency = archive.getCurrencyId();
        var orders = archive.getOrderCompanyIds();
        var rate = archive.getExchangeRate();
        if (StringUtils.isNotBlank(row.getCurrency())) {
            fields.requireEdit(resource, "currencyId");
            require(can("currency", "code", "name"));
            currency = match(currencies.importOptions(), row.getCurrency(), "币种");
        }
        if (StringUtils.isNotBlank(row.getExchangeRate())) {
            fields.requireEdit(resource, "exchangeRate");
            require(can("currency", "code", "name", "exchangeRate"));
            check(row.getExchangeRate().strip().matches("[0-9]{1,14}([.][0-9]{1,10})?"), "汇率格式错误");
            rate = new BigDecimal(row.getExchangeRate().strip());
            check(rate.signum() > 0, "汇率必须大于零");
        }
        if (StringUtils.isNotBlank(row.getCountry())) {
            fields.requireEdit(resource, row instanceof PartnerFactoryImportDTO ? "countryRegion" : "countryId");
            require(can("country", "name"));
            var matches = countries.queryOptions().stream().filter(o -> o.getLabel().equals(row.getCountry().strip())).toList();
            check(matches.size() <= 1 && (!matches.isEmpty() || row instanceof PartnerFactoryImportDTO), "国家地区不存在或重名");
            country = matches.isEmpty() ? null : matches.get(0).getValue();
        }
        if (StringUtils.isNotBlank(row.getOrderCompanies())) {
            fields.requireEdit(resource, "orderCompanyIds");
            require(can("company", "code", "name"));
            var options = companies.queryOptions();
            orders = java.util.Arrays.stream(row.getOrderCompanies().split("[,，;；、]"))
                    .map(v -> match(options, v, "接单公司")).toList();
        }
        apply(archive, country, currency, rate, orders);
    }

    public void importExtension(PartnerFactoryEntity extension, PartnerFactoryImportDTO row) {
        if (StringUtils.isNotBlank(row.getCountry())) extension.setCountryRegion(row.getCountry().strip());
        if (StringUtils.isNotBlank(row.getPayCompany())) {
            fields.requireEdit("partnerFactory", "payCompanyId");
            require(can("company", "code", "name"));
            payment(extension, match(companies.queryOptions(), row.getPayCompany(), "付款公司"));
        }
    }

    private Long match(List<SelectOptionVO> options, String key, String label) {
        var candidates = options.stream().filter(o -> o.getLabel().equals(key.strip())
                || o.getLabel().startsWith(key.strip() + " · ") || o.getLabel().endsWith(" · " + key.strip())).toList();
        check(candidates.size() == 1, label + "不存在、不可用或有重名，请用唯一编码");
        return candidates.get(0).getValue();
    }

    /** 将关联歧义定位到导入工作表的物理行和列。保存仍要在事务内复核来源状态。 */
    public void validateColumns(ImportRow row, int line, ExcelImportErrors errors) {
        boolean factory = row instanceof PartnerFactoryImportDTO;
        var resource = factory ? "partnerFactory" : "partnerSupplier";
        if (StringUtils.isNotBlank(row.getCurrency())) {
            fields.requireEdit(resource, "currencyId");
            require(can("currency", "code", "name"));
            validateOption(currencies.importOptions(), row.getCurrency(), "currency", line, errors);
        }
        if (StringUtils.isNotBlank(row.getOrderCompanies())) {
            fields.requireEdit(resource, "orderCompanyIds");
            require(can("company", "code", "name"));
            var options = companies.queryOptions();
            var ids = new HashSet<Long>();
            for (String key : row.getOrderCompanies().split("[,，;；、]", -1)) {
                var id = validateOption(options, key, "orderCompanies", line, errors);
                if (id != null && !ids.add(id)) errors.add(line, "orderCompanies", "接单公司重复");
            }
        }
        if (row instanceof PartnerFactoryImportDTO ext && StringUtils.isNotBlank(ext.getPayCompany())) {
            fields.requireEdit(resource, "payCompanyId");
            require(can("company", "code", "name"));
            validateOption(companies.queryOptions(), ext.getPayCompany(), "payCompany", line, errors);
        }
        if (StringUtils.isNotBlank(row.getCountry())) {
            fields.requireEdit(resource, factory ? "countryRegion" : "countryId");
            require(can("country", "name"));
            long count = countries.queryOptions().stream().filter(o -> o.getLabel().equals(row.getCountry().strip())).count();
            if (count > 1 || !factory && count == 0) errors.add(line, "country", "国家地区不存在或有重名");
        }
        if (StringUtils.isNotBlank(row.getExchangeRate())) {
            fields.requireEdit(resource, "exchangeRate");
            require(can("currency", "code", "name", "exchangeRate"));
            String rate = row.getExchangeRate().strip();
            if (!rate.matches("[0-9]{1,14}([.][0-9]{1,10})?") || new BigDecimal(rate).signum() <= 0) {
                errors.add(line, "exchangeRate", "汇率须为正数，最多 14 位整数、10 位小数");
            }
        }
    }

    private Long validateOption(List<SelectOptionVO> options, String key, String field, int line, ExcelImportErrors errors) {
        try {
            return match(options, key, field);
        } catch (BusinessException ex) {
            errors.add(line, field, "档案不可用或匹配不唯一，请检查编码与有效期");
            return null;
        }
    }

    /** 保留未变动的历史条款，新关联只接受启用的明确选项。 */
    public void covenant(PartnerArchiveEntity archive, Long id) {
        if (Objects.equals(archive.getCovenantId(), id)) return;
        require(can("covenant", "name", "covenantType"));
        if (id != null) {
            check(covenants.lambdaQuery().eq(BasicCovenantEntity::getId, id)
                    .eq(BasicCovenantEntity::getDisabledFlag, false).last("FOR SHARE").one() != null,
                    "合同条款已停用或移除，请重新选择");
        }
        archive.setCovenantId(id);
    }

    public void validateCovenant(ImportRow row, boolean update, int line, ExcelImportErrors errors) {
        if (resolveCovenant(row, update) == null) {
            errors.add(line, "covenantName", "合同条款不存在、已停用或重名，请填写“适用单据 · 名称”");
        }
    }

    private Long resolveCovenant(ImportRow row, boolean update) {
        String resource = row instanceof PartnerFactoryImportDTO ? "partnerFactory" : "partnerSupplier";
        fields.requireEdit(update ? resource : resource + "Create", "covenantId");
        require(can("covenant", "name", "covenantType"));
        String text = row.getCovenantName().strip();
        var matches = covenants.queryOptions().stream().filter(option -> {
            String label = option.getLabel();
            return label.equals(text) || label.substring(label.indexOf(" · ") + 3).equals(text);
        }).toList();
        return matches.size() == 1 ? matches.getFirst().getValue() : null;
    }

    /** 表头条件与列表回显共用来源权限，避免仅按排序或返回数量推断隐藏数据。 */
    public void verifyQuery(PageParam query) {
        if (query.getHeaderSort() != null) verifyHeader(query.getHeaderSort().getField());
        if (query.getHeaderFilters() != null) {
            for (var filter : query.getHeaderFilters()) if (filter != null) verifyHeader(filter.getField());
        }
    }

    private void verifyHeader(String field) {
        if (field == null) return;
        switch (field) {
            case "covenantName" -> require(can("covenant", "name", "covenantType"));
            case "currencyName" -> require(can("currency", "code", "name"));
            case "exchangeRate" -> require(can("currency", "code", "name", "exchangeRate"));
            case "orderCompanyNames", "payCompanyName" -> require(can("company", "code", "name"));
            case "countryName" -> require(can("country", "name"));
            default -> { }
        }
    }
}
