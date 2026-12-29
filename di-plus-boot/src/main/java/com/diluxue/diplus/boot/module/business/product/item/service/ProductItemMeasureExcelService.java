package com.diluxue.diplus.boot.module.business.product.item.service;

import static com.diluxue.diplus.boot.module.business.product.item.service.ProductItemTechRules.*;

import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.module.support.excelimport.domain.bo.ExcelImportTemplateColumnBO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.base.module.support.excelimport.service.AbstractExcelImporter;
import com.diluxue.diplus.base.module.support.excelimport.service.ExcelImportErrors;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemMeasureImportDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemTechUpdateDTO;
import com.diluxue.diplus.boot.module.business.product.item.domain.dto.ProductItemTechUpdateDTO.Row;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemMeasureExcelVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemTechVO;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Validator;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.*;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.stereotype.Service;

/** 尺寸、量体和充绒共用字段投影。导入只创建差异补丁，原组服务负责加锁、审核锁、来源和二次授权。 */
@Service
@RequiredArgsConstructor
public class ProductItemMeasureExcelService {
    /** 工作表中的定位列。 */
    private static final List<String> META = List.of("itemId", "group", "version", "rowId");
    /** 模板、重提和导出的字段顺序固定，防止用户键被解释成动态属性路径。 */
    private static final Map<String, String> LABELS = new LinkedHashMap<>();
    static {
        LABELS.put("itemId", "款号主键");
        LABELS.put("group", "技术分组");
        LABELS.put("version", "分组版本");
        LABELS.put("rowId", "行主键");
        LABELS.put("personName", "姓名");
        LABELS.put("personCode", "工号");
        LABELS.put("departmentName", "部门");
        LABELS.put("internalCutNo", "内部裁剪号");
        LABELS.put("matchNo", "配套号");
        LABELS.put("deptNo", "部门号");
        LABELS.put("cutNo", "裁剪号");
        LABELS.put("sex", "性别");
        LABELS.put("deploy", "配置");
        LABELS.put("name", "部位");
        LABELS.put("sizeText", "客户尺寸原文");
        LABELS.put("styleSize", "款码");
        LABELS.put("measureUnit", "尺寸单位");
        LABELS.put("measureValue", "尺寸");
        LABELS.put("positiveError", "正公差");
        LABELS.put("negativeError", "负公差");
        LABELS.put("washValue", "洗后尺寸");
        LABELS.put("originalValue", "原始尺寸");
        LABELS.put("customerValue", "客户尺寸");
        LABELS.put("stepBefore", "前档差");
        LABELS.put("stepAfter", "后档差");
        LABELS.put("stepOverride", "逐码档差");
        LABELS.put("fillArea", "面积");
        LABELS.put("fillRate", "充绒系数");
        LABELS.put("fillWeight", "充绒量（克，只读）");
        LABELS.put("remark", "备注");
    }

    /** 只接受支持独立尺寸工作簿的分组。 */
    private static final Map<Group, String> SHEETS = Map.of(
            Group.CUSTOMER, "客户尺寸",
            Group.GRADE, "分码尺寸", Group.FITTING, "定制量体", Group.FILL, "充绒明细");
    /** 新增所需的业务列。 */
    private static final Map<Group, Set<String>> REQUIRED = Map.of(
            Group.CUSTOMER, Set.of("internalCutNo", "personName", "name", "sizeText"),
            Group.GRADE, Set.of("name", "styleSize", "measureUnit", "measureValue"),
            Group.FITTING, Set.of("personName", "name", "measureUnit", "measureValue"),
            Group.FILL, Set.of("name", "styleSize", "fillArea", "fillRate"));
    /** 先检查格式再构造小数，拒绝科学计数法及极端指数。 */
    private static final Pattern DECIMAL = Pattern.compile("-?[0-9]{1,8}(?:[.][0-9]{1,4})?");
    /** 清空标志，普通空格或空白单元格不清空。 */
    private static final String CLEAR = "#清空#";
    /** 款号技术分组服务。 */
    private final ProductItemTechService tech;
    /** 当前用户字段权限。 */
    private final FieldAccess fields;
    /** 导入和分组参数校验。 */
    private final Validator validator;
    /** 使用与页面保存一致的通知。 */
    private final PageDesignService pages;

    /** 导入与导出采用同一投影。只读列原样保留不算修改，变更时另查新增或修改权限。 */
    private List<String> visible(Group group) {
        check(SHEETS.containsKey(group), "此分组不支持尺寸、量体或充绒表格");
        // 与页面、通知共用尺寸表来源权限，模板和文件都不得暴露未授权的客户部位。
        if (group == Group.CUSTOMER) permit(fields.canView("productItem", "measurements"));
        var keys = LABELS.keySet().stream().filter(key -> {
            if (!fields.canView(group.resource, key)) return false;
            if ("fillWeight".equals(key)) return group == Group.FILL
                    && fields.canView(group.resource, "fillArea") && fields.canView(group.resource, "fillRate");
            return group.keys.contains(key) && (!"styleSize".equals(key) || fields.canView("productItem", "sizes"));
        }).toList();
        permit(!keys.isEmpty());
        return keys;
    }

    /** 所有主键和小数按文本导出。保留姓名、工号和款码的前导零。 */
    public void exportExcel(Long itemId, String code, HttpServletResponse response) throws IOException {
        var group = Group.of(code);
        var keys = visible(group);
        var detail = tech.queryDetail(itemId, code);
        var ids = detail.getRows().stream().map(row -> new ProductItemMeasureExcelVO(itemId.toString(), code,
                detail.getVersion().toString(), row.getId().toString())).toList();
        var data = detail.getRows().stream().map(BeanWrapperImpl::new).toList();
        var columns = keys.stream().map(key -> new ExcelUtil.DynamicColumn(LABELS.get(key), data.stream().map(row -> {
            Object value = row.getPropertyValue(key);
            return value instanceof BigDecimal number ? number.stripTrailingZeros().toPlainString() : value;
        }).toList())).toList();
        ExcelUtil.exportExcelWithDynamicColumns(response, SHEETS.get(group) + ".xlsx", ProductItemMeasureExcelVO.class, ids, columns);
    }

    /** 模板也校验款号范围，避免泄露无权分组。 */
    public void downloadTemplate(Long itemId, String code, HttpServletResponse response) throws IOException {
        new Importer(itemId, Group.of(code)).downloadTemplate(response);
    }

    /** 建立仅存活于本次请求的导入会话，重复提交时重新核验版本。 */
    public AbstractExcelImporter<ProductItemMeasureImportDTO, Row> importer(Long itemId, String code, Integer version) {
        var result = new Importer(itemId, Group.of(code));
        check(result.version.equals(version), "分组版本已变化，请刷新后重新导出");
        return result;
    }

    /** 每个请求捕获当时的可见行，按单组原顺序合并补丁。 */
    private final class Importer extends AbstractExcelImporter<ProductItemMeasureImportDTO, Row> {
        /** 父档案标识。 */
        private final Long itemId;
        /** 目标技术分组。 */
        private final Group group;
        /** 本次读取的乐观锁。 */
        private final Integer version;
        /** 不含定位列的可见字段。 */
        private final List<String> keys;
        /** 原始顺序与单元格快照，只用于比较和保留原行。 */
        private final Map<String, ProductItemTechVO.Row> original = new LinkedHashMap<>();

        /** 核对可见字段、审批状态、记录范围，预加载本组行。 */
        private Importer(Long itemId, Group group) {
            super(ProductItemMeasureExcelService.this.validator);
            this.itemId = itemId;
            this.group = group;
            keys = visible(group);
            permit(ProductItemTechService.canViewState(fields, group.code));
            var detail = tech.queryDetail(itemId, group.code);
            check(!Boolean.TRUE.equals(detail.getApprovedFlag()), "分组已审核，请先撤审");
            version = detail.getVersion();
            detail.getRows().forEach(row -> original.put(row.getId().toString(), row));
        }

        @Override
        protected Class<ProductItemMeasureImportDTO> inputType() {
            return ProductItemMeasureImportDTO.class;
        }

        @Override
        protected String templateFileName() {
            return SHEETS.get(group) + "导入模板.xlsx";
        }

        /** 根据用户可见字段生成文件格式、说明和纠错协议，网格列不由前端指定。 */
        @Override
        protected List<ExcelImportTemplateColumnBO> columns() {
            var all = new ArrayList<>(META);
            all.addAll(keys);
            return all.stream().map(key -> ExcelImportTemplateColumnBO.builder()
                    .fieldName(key).title(LABELS.get(key))
                    .formatDescription(REQUIRED.get(group).contains(key) ? "新增必填，修改不可清空" : "")
                    .options("measureUnit".equals(key) ? List.of("cm", "in") : List.of()).build()).toList();
        }

        /** 指明与整组保存接口不同的增量合并行为。 */
        @Override
        protected List<String> templateInstructions() {
            var instructions = new ArrayList<String>();
            if (keys.contains("measureUnit")) instructions.add("新增单位填写 cm 或 in。已有行不能通过 Excel 更换单位，请在页面「换算单位」后保存并重新导出。");
            instructions.addAll(List.of("本组累计最多 200 行。新增行留空前四列，修改原行请从最新导出文件填写，保留前四列不变。",
                    "空白保留原值，#清空# 清空可选项，未列出的行保留。只读和无修改权的列请留空或保持原值。",
                    group == Group.CUSTOMER
                            ? "客户尺寸原文按文本填写。每个内部裁剪号与本款尺寸表中的部位组合仅一行，人员信息须一致。"
                            : "尺寸须为正数，档差可为负，其余数值非负，最多 8 位整数、4 位小数。"));
            return instructions;
        }

        /** 检查定位列，拒绝将其他款号、组、版本的数据当作该组更新。 */
        private void bind(int number, ProductItemMeasureImportDTO data, boolean existing, ExcelImportErrors errors) {
            var input = new BeanWrapperImpl(data);
            Map.of("itemId", itemId.toString(), "group", group.code, "version", version.toString()).forEach((key, expected) -> {
                String actual = StringUtils.stripToNull((String) input.getPropertyValue(key));
                if ((existing || actual != null) && !expected.equals(actual)) {
                    errors.add(number, key, LABELS.get(key) + "不匹配，请重新导出");
                }
            });
        }

        /** 导入已有行可保留原值，不得重复提交同一行；新增必须具备全部必填列。 */
        @Override
        protected List<Row> validateAndConvert(List<ExcelImportRowDTO<ProductItemMeasureImportDTO>> rows, ExcelImportErrors errors) {
            var seen = new HashSet<String>();
            var result = new ArrayList<Row>();
            int total = original.size();
            for (var line : rows) {
                var data = line.getData();
                var number = line.getRowNumber();
                var input = new BeanWrapperImpl(data);
                // 防止 JSON 重提越过 Excel 的严格表头检查。
                for (var key : LABELS.keySet()) {
                    if (!META.contains(key) && !keys.contains(key)) permit(input.getPropertyValue(key) == null);
                }
                var id = StringUtils.stripToNull(data.getRowId());
                bind(number, data, id != null, errors);
                var old = original.get(id);
                if (id != null && (old == null || !seen.add(id))) {
                    errors.add(number, "rowId", "行主键无效或重复，请重新导出");
                    continue;
                }
                if (id == null) {
                    permit(keys.containsAll(REQUIRED.get(group)));
                    if (++total > 200) errors.add(number, "rowId", "本组最多保留 200 行");
                }
                var row = new Row();
                if (old != null) row.setId(old.getId());
                var before = old == null ? null : new BeanWrapperImpl(old);
                var target = new BeanWrapperImpl(row);
                var clear = new ArrayList<String>();
                for (var key : keys) {
                    var value = StringUtils.stripToNull((String) input.getPropertyValue(key));
                    var previous = before == null ? null : before.getPropertyValue(key);
                    if (old == null && value == null && REQUIRED.get(group).contains(key)) {
                        errors.add(number, key, LABELS.get(key) + "新增必填");
                    }
                    if (value == null) continue;
                    patch(number, key, value, previous, old == null, target, clear, errors);
                }
                if (!clear.isEmpty()) row.setClearFields(clear);
                validator.validate(row).forEach(issue -> {
                    var key = issue.getPropertyPath().toString();
                    errors.add(number, key, LABELS.get(key) + issue.getMessage());
                });
                result.add(row);
            }
            return result;
        }

        /** 数字按十进制比较，防止小数尾零被误判为修改。只读计算值只允许原文回填。 */
        private void patch(int number, String key, String text, Object previous, boolean create,
                           BeanWrapperImpl target, List<String> clear, ExcelImportErrors errors) {
            if ("fillWeight".equals(key)) {
                if (!(previous instanceof BigDecimal value) || !value.stripTrailingZeros().toPlainString().equals(text)) {
                    errors.add(number, key, "充绒量自动计算，请留空或保留原值");
                }
                return;
            }
            // 空白表示沿用旧值，无法断定用户是否连同公差和档差一起换算。已有行只能在界面显式换算。
            if (!create && "measureUnit".equals(key) && !text.equals(previous)) {
                errors.add(number, key, "已有行不能通过 Excel 更换单位，请在页面「换算单位」后保存并重新导出");
                return;
            }
            Object value = text;
            boolean erase = CLEAR.equals(text);
            if (!erase && target.getPropertyType(key) == BigDecimal.class) {
                if (!DECIMAL.matcher(text).matches()) {
                    errors.add(number, key, LABELS.get(key) + "请填写最多 8 位整数和 4 位小数");
                    return;
                }
                var decimal = new BigDecimal(text);
                if (previous instanceof BigDecimal old && decimal.compareTo(old) == 0) return;
                value = decimal;
            } else if (text.equals(previous)) {
                return;
            }
            if (!fields.canEdit(group.resource + (create ? "Create" : ""), key)) {
                errors.add(number, key, LABELS.get(key) + "没有填写权限，请留空");
            } else if (erase) {
                if (create || REQUIRED.get(group).contains(key)) errors.add(number, key, LABELS.get(key) + "不能清空");
                else clear.add(key);
            } else {
                target.setPropertyValue(key, value);
            }
        }

        /** 未上传行仅传原行主键。原有顺序不变，新增行按工作表顺序附加到末尾。 */
        @Override
        protected void save(List<Row> prepared) {
            var merged = new LinkedHashMap<Long, Row>();
            original.values().forEach(old -> {
                var row = new Row();
                row.setId(old.getId());
                merged.put(row.getId(), row);
            });
            var added = new ArrayList<Row>();
            for (var row : prepared) {
                if (row.getId() == null) added.add(row);
                else merged.put(row.getId(), row);
            }
            var all = new ArrayList<>(merged.values());
            all.addAll(added);
            var request = new ProductItemTechUpdateDTO();
            request.setRows(all);
            request.setVersion(version);
            tech.update(itemId, group.code, request);
            pages.notifySuccess("productItem", group.section, List.of(itemId));
        }
    }
}
