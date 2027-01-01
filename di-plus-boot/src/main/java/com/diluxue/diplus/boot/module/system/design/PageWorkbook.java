package com.diluxue.diplus.boot.module.system.design;

import com.diluxue.diplus.boot.module.business.personnel.domain.vo.EmployeeSkillVO;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemTechService;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductItemVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductSetPartVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductSetSkuVO;
import com.diluxue.diplus.boot.module.business.product.item.domain.vo.ProductSkuVO;
import com.diluxue.diplus.boot.module.business.product.route.domain.vo.ProductItemRouteDetailVO;
import com.diluxue.diplus.boot.module.business.supply.domain.entity.InspectionDetailEntity;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.ExcelUtil.DynamicColumn;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import static com.diluxue.diplus.boot.module.system.design.PageDesignService.*;

/** 不解析或执行公式。导出和回填的权限均取本次请求，不信任文件里的列、版本或主键。 */
@Service
@RequiredArgsConstructor
public class PageWorkbook {
    private final PageRecords records;
    private final com.diluxue.diplus.base.common.permission.FieldAccess access;
    @jakarta.annotation.Resource
    @org.springframework.context.annotation.Lazy
    private ProductItemTechService technical;

    /** 使用已裁剪的款号详情 -> 对照按当前套装规格缩小范围 -> 复核导入动作和停用状态。 */
    public void scopeProductRows(ProductItemVO detail, String section, Long skuId, boolean writing) {
        if (writing && ("measurements".equals(section) || "crafts".equals(section))) {
            // 预览先复核当前状态，正式保存仍在主档锁内校验版本和实际变化。
            require(access.canView("productItem", section + "ApprovedFlag"));
            var approved = "measurements".equals(section) ? detail.getMeasurementsApprovedFlag() : detail.getCraftsApprovedFlag();
            check(Boolean.FALSE.equals(approved), "当前资料不可导入，请先核对审核状态");
        }
        if (!"mappings".equals(section)) return;
        require(detail.getSkus() != null && detail.getMappings() != null && detail.getParts() != null);
        check(skuId != null, "请指定套装规格");
        var selected = detail.getSkus().stream().filter(s -> skuId.equals(s.getId())).findFirst();
        check(selected.isPresent(), "未找到所属款号的规格");
        if (writing) {
            require(allowed("productItem","mapping") && access.canView("productSku","disabledFlag"));
            check(Boolean.TRUE.equals(selected.get().getDisabledFlag()), "请先停用当前套装规格");
        }
        // 仅允许载入本次弹层能实际提交的行，其他规格即使同属该套装也不可导入。
        detail.setMappings(detail.getMappings().stream().filter(m -> skuId.equals(m.getSetSkuId())).toList());
    }

    private List<Object> rowLabels(PageModule module, Collection<DetailColumn> rows, Object record) {
        List<Object> labels = new ArrayList<>();
        Map<Long,ProductSetPartVO> parts = new HashMap<>();
        if (record instanceof ProductItemVO item && item.getParts() != null) {
            item.getParts().forEach(part -> parts.put(part.getId(),part));
        }
        for (var row : rows) {
            var name = new StringJoiner(" · ").add(String.valueOf(labels.size()+1));
            if (row instanceof PartnerRows.Entry partner) partner.appendLabel(name, access);
            // 清单入参已核准员工、工序和分组，识别信息仍仅放授权的工序标签。
            if (row instanceof EmployeeSkillVO.Line entry && access.canView("personnelEmployee", "skillOperationId")
                    && access.canView("processOperation", "name") && entry.getOperationName() != null) {
                name.add(entry.getOperationName());
            }
            if (row instanceof com.diluxue.diplus.boot.module.business.order.domain.vo.OrderLineVO line) {
                var resource = module.source+"Line";
                if (access.canView(resource,"itemCode") && line.getItemCode()!=null) name.add(line.getItemCode());
                if (access.canView(resource,"po") && line.getPo()!=null) name.add(line.getPo());
                if (access.canView(resource,"color") && line.getColor()!=null) name.add(line.getColor());
                if (access.canView(resource,"sizeName") && line.getSizeName()!=null) name.add(line.getSizeName());
            }
            // 检验工作簿只在识别信息展示可见的卷号、疵点或项目名，不用这些字段定位导入行。
            if (row instanceof InspectionDetailEntity.Roll roll && roll.getRollNo() != null
                    && access.canView(module.source,"rollNo")) name.add(roll.getRollNo());
            if (row instanceof InspectionDetailEntity.Flaw flaw) {
                if (flaw.getFlawRollNo() != null && module == PageModule.supplyFabricQuality
                        && access.canView(module.source,"flawRollNo")) name.add(flaw.getFlawRollNo());
                if (flaw.getFlawName() != null && access.canView(module.source,"flawName")) name.add(flaw.getFlawName());
            }
            if (row instanceof InspectionDetailEntity.LabTest test && test.getTestName() != null
                    && access.canView(module.source,"testName")) name.add(test.getTestName());
            if (row instanceof ProductSkuVO sku && sku.getBarcode() != null && access.canView("productBarcode","barcode")) {
                name.add(sku.getBarcode());
            }
            // 对照沿用已按子款范围过滤的组成信息，不额外查询未授权子款。
            ProductSetPartVO part = row instanceof ProductSetPartVO p ? p
                    : row instanceof ProductSetSkuVO mapping ? parts.get(mapping.getPartId()) : null;
            if (part != null) {
                if (part.getChildCode() != null && access.canView("productItem","code")) name.add(part.getChildCode());
                if (part.getChildName() != null && access.canView("productItem","name")) name.add(part.getChildName());
            }
            labels.add(name.toString());
        }
        return labels;
    }

    private static final List<String> FIXED=List.of("模块","页面版本","记录主键","记录版本","编码或单号","名称");
    private static final String CLEAR="#清空";

    private static String title(Visible f) { return f.field().name()+" ["+f.field().code()+"]"; }

    /**
     * 整单及动态工作簿导出 -> 保留原有回填指令转义和字典历史标记 -> 人员只输出授权姓名。
     * @param f 已裁剪的字段及选项
     * @param values 原单选中值
     * @return 兼容原工作簿解析规则的单元格
     */
    public static String display(Visible f,List<String> values) {
        if (values==null || values.isEmpty()) return "";
        if (!f.field().choice()) {
            String v=values.getFirst();
            return v.startsWith("#") ? "#"+v : v;
        }
        return optionText(f, values, false);
    }

    /**
     * 按原选择顺序解析授权选项并区分人员与字典分支：人员分支要求全员可见姓名，字典分支沿用标签和业务编码。
     *
     * 执行流程：步骤一 -> 读取列字段类型判断是否为人员字段 -> 步骤二 -> 人员分支按原顺序逐项核对授权目录中的非空姓名，
     * 任一成员缺失或姓名空白即整格返回「不可见」，全部可见时汇合返回换行拼接的姓名 -> 步骤三 -> 非人员字典分支逐项拼接标签与编码，
     * 缺失项按只读报表或工作簿分别显示「已停用」或带键提示，并汇合返回换行拼接结果。
     *
     * @param column 当前字段及已授权的同一字典或人员目录
     * @param values 非空选中值
     * @param report 是否为只读报表
     * @return 多项换行的展示文字；人员格含任一失权、缺项或空白姓名时返回「不可见」
     */
    private static String optionText(Visible column, List<String> values, boolean report) {
        // 判断是否为单选或多人人员字段，人员分支只输出姓名，字典分支才拼接业务编码
        if (column.field().person()) {
            // 按原选择顺序累积已核授权的姓名，任一成员不可见时整格弃用，不泄漏部分名单、顺序或人数
            var names = new StringJoiner("\n");
            // 遍历当前人员格的全部成员标识，逐项验证其仍存在于本次请求的授权员工目录且姓名非空白
            for (var id : values) {
                // 在当前授权目录中按成员主键精确匹配并提取非空白姓名，不返回目录外的姓名或主键
                var name = column.options().stream().filter(option -> option.id().equals(id))
                        .map(PageDesignDao.Choice::label).filter(label -> label != null && !label.isBlank()).findFirst();
                // 任一成员失权、停用、缺项或姓名为空时整格返回不可见标记，供展示、报表与排序共用同一脱敏结果
                if (name.isEmpty()) {
                    return "不可见";
                }
                // 当前成员姓名已核实可见，按原选择顺序追加到本格拼接器
                names.add(name.get());
            }
            // 全部成员姓名均可见时，按原顺序返回换行分隔的姓名文本
            return names.toString();
        }
        // 普通字典选项沿用标签加业务编码格式，失效项按报表或工作簿口径给出停用提示
        return values.stream().map(id -> column.options().stream().filter(option -> id.equals(option.id()))
                .filter(option -> !report || option.label() != null && !option.label().isBlank())
                .map(option -> option.label() + " [" + option.code() + "]")
                .findFirst().orElseGet(() -> report ? "已停用" : "已停用 [" + id + "]"))
                .collect(Collectors.joining("\n"));
    }

    /**
     * 空值留空 -> 只读文本保留前导井号 -> 字典和人员仅按授权选项展示，无效选项不显示内部键。
     * @param column 已授权的报表来源列
     * @param values 来源原值
     * @return 用于报表显示、排序和导出的文字
     */
    public static String reportText(Visible column, List<String> values) {
        if (values == null || values.isEmpty()) return "";
        return column.field().choice() ? optionText(column, values, true) : values.getFirst();
    }

    /** 用同一份实时授权布局裁剪报表导出列和可排序列，兼容旧版没有外观配置的布局。 */
    public static List<Visible> reportColumns(Schema schema) {
        var hidden = schema.appearance() == null ? null : schema.appearance().hidden();
        return schema.fields().stream().filter(item -> !item.field().detail() && item.field().active()
                && item.field().inList() && (hidden == null || !hidden.contains(item.field().code()))).toList();
    }

    /**
     * 只对来源已授权的单头查询列排序。调用方先按记录范围取数并填充可读值，分页和导出共用裁剪后的顺序。
     * 字典和人员按工作簿可见标签排序，不能用原始 ID 推断不可见人员。
     */
    public static <T> void sortRows(List<T> rows, Schema schema, String code, Boolean asc,
                                    Function<T, Map<String, List<String>>> values) {
        // 目录必须来自当前请求，拒绝任意属性路径、失效条件和未公开的明细字段。
        check(asc != null, "请指定来源列排序方向");
        var column = reportColumns(schema).stream().filter(item -> item.field().code().equals(code)
                && item.field().searchable()).findFirst().orElseThrow(() -> new BusinessException("来源排序列不可用，请重置筛选条件"));
        // 每条记录只解析一次展示名，不把不可见的原始选项带入比较。
        var labels = new IdentityHashMap<T, String>();
        for (var row : rows) {
            // 只读取已裁剪的当前列，缺失和空白统一排在有值记录之后。
            var data = values.apply(row);
            var label = reportText(column, data == null ? null : data.get(code));
            if (!label.isBlank()) labels.put(row, label);
        }
        // 十进制按原始精度比较，日期按规范年月日字符串比较，同值保持来源顺序。
        Comparator<String> compare = column.field().kind() == Kind.NUMBER
                ? Comparator.comparing(java.math.BigDecimal::new) : String.CASE_INSENSITIVE_ORDER;
        rows.sort(Comparator.comparing(labels::get, Comparator.nullsLast(asc ? compare : compare.reversed())));
    }

    /** 根据授权后的列选项解析单元格；人员必须以唯一姓名匹配，重名或越权时拒绝。 */
    public static List<String> parse(Visible f,String cell,int row) {
        if (CLEAR.equals(cell)) return List.of();
        if (!f.field().choice()) return List.of(canonical(f.field().kind(),cell.startsWith("##") ? cell.substring(1) : cell));
        var values=new LinkedHashSet<String>();
        for (String part:cell.split("\\R",-1)) {
            String text=part.strip();
            var options=f.options().stream().filter(o -> text.equals(o.label())
                    || !f.field().person() && (text.equals(o.label()+" ["+o.code()+"]") || text.equals(o.code()))).toList();
            check(options.size()==1,"第 "+row+" 行 "+f.field().name()+" 选项不存在或不唯一");
            check(values.add(options.getFirst().id()),"第 "+row+" 行选项重复");
        }
        return List.copyOf(values);
    }

    private static DynamicColumn column(String name,List<PageRecords.Entry> list,Function<PageRecords.Entry,Object> fn) {
        return new DynamicColumn(name,list.stream().map(fn).toList());
    }

    /** 复核导出权限和模板写权 -> 按业务导出范围取值 -> 仅导出有权的主表动态列。 */
    public void download(PageModule m,String keyword,String filter,boolean template,HttpServletResponse response) throws IOException {
        var schema=records.excel(m,false);
        if (template) records.excel(m,true);
        // 本人关联只能查看的单据不进入财务、制单、领料通知工作簿及维护模板。
        var result=records.exportRows(m,keyword,filter);
        check(result.total()<=1000,"最多导出 1000 行，请缩小筛选范围");
        var list=result.rows().stream().filter(r -> !template || r.isEditable()).toList();
        check(!list.isEmpty(),"当前范围没有符合条件的记录");
        var columns=new ArrayList<DynamicColumn>();
        columns.add(column(FIXED.get(0),list,r -> m.name()));
        columns.add(column(FIXED.get(1),list,r -> String.valueOf(schema.revision())));
        columns.add(column(FIXED.get(2),list,r -> r.getId().toString()));
        columns.add(column(FIXED.get(3),list,r -> r.getVersion().toString()));
        columns.add(column(FIXED.get(4),list,PageRecords.Entry::getCode));
        columns.add(column(FIXED.get(5),list,PageRecords.Entry::getLabel));
        for (var f:schema.fields()) {
            if (f.field().detail()) continue;
            if (!template || f.edit()) columns.add(column(title(f),list,r -> display(f,r.getExtensions().get(f.field().code()))));
        }
        check(columns.size()>FIXED.size(),"没有可用的动态字段");
        ExcelUtil.exportExcelWithDynamicColumns(response,m.title+(template?"动态字段维护":"动态字段")+".xlsx",null,list,columns);
    }

    /** 通过原控制器加载已授权详情，不用客户端提供的行号、名称或主键拼出查询。 */
    private record DetailSheet(int revision, Integer groupVersion, List<Visible> fields, Map<String,DetailColumn> rows) {}

    private DetailSheet details(PageModule module,String section,Object record,boolean writing) {
        check(DetailColumn.sections(module.name()).containsKey(section),"未知明细分组");
        Schema schema;
        if (module.extensionOnly()) {
            // 只处理原业务控制器按范围、版本及状态核准的行，不开放通用主表查询和更新。
            require(!module.projection() && granted(module.prefix+(writing ? "import" : "export")));
            String permission = DetailColumn.permission(section);
            require(access.canView(module.source,permission));
            if (writing) require(granted(module.updatePermission()) && access.canEdit(module.source,permission));
            schema = records.schema(module);
        } else schema = records.excel(module,writing);
        String group = DetailColumn.group(section);
        var columns = schema.fields().stream().filter(v -> section.equals(v.field().section()) && (!writing || v.edit())).toList();
        require(!columns.isEmpty());
        var result = new LinkedHashMap<String,DetailColumn>();
        var bean = new org.springframework.beans.BeanWrapperImpl(record);
        if (record instanceof ProductItemRouteDetailVO r) {
            check(r.getHeader()!=null && (!writing || Integer.valueOf(0).equals(r.getHeader().getCheckState())),
                    "尚未保存或已审核的路线不允许导入");
        }
        // 客户的状态仅代表启停。客户接口独立核验审核状态、字段权限和开放应用的来源范围。
        if (writing && !module.extensionOnly() && module != PageModule.customer && bean.isReadableProperty("status")) {
            // 调整组仅能填入已审单的待提交申请，不开放已审原单普通明细。
            boolean adjustment = (module == PageModule.cooperationProcess || module == PageModule.cooperationMaterial)
                    && DetailColumn.adjustment(section);
            check((adjustment ? "APPROVED" : "DRAFT").equals(bean.getPropertyValue("status")),"当前状态不允许导入");
        }
        Integer groupVersion = null;
        Object source;
        String technicalGroup = DetailColumn.technicalGroup(module.name(),section);
        if (technicalGroup != null) {
            // 独立保存的技术资料按分组版本验旧，不能使用款号主表版本覆盖并发修改。
            var detail = technical.queryDetail(((PageDesignService.Row) record).getId(),technicalGroup);
            require(detail != null && detail.getVersion() != null);
            check(!writing || !ProductItemTechService.reviewable(technicalGroup) || Boolean.FALSE.equals(detail.getApprovedFlag()),
                    "审核状态不可见或已审核的技术资料不允许导入");
            groupVersion = detail.getVersion();
            source = detail.getRows();
        } else source = bean.getPropertyValue(group);
        if (source instanceof List<?> rows) for (Object entry : rows) {
            var wrapper = new org.springframework.beans.BeanWrapperImpl(entry);
            Object id = wrapper.getPropertyValue("factories".equals(group) ? "factoryId" : "id");
            check(id != null,"历史明细没有稳定行键，请先保存明细后再导出");
            check(result.put(id.toString(),(DetailColumn)entry)==null,"明细主键重复");
        }
        check(!result.isEmpty() && result.size()<=1000,"仅支持 1 至 1000 条已保存明细");
        return new DetailSheet(schema.revision(),groupVersion,columns,result);
    }

    private static final List<String> ROW_HEADER = List.of("模块","明细分组","页面版本","记录主键","记录版本","明细主键","原行序及识别信息（只读）");
    private static List<String> identity(PageModule m,String section,int revision,Object record,Integer version) {
        return List.of(m.name(),section,String.valueOf(revision),(record instanceof ProductItemRouteDetailVO r ? r.getItemId() : ((PageDesignService.Row)record).getId()).toString(),version.toString());
    }

    /** 只导出所选分组的动态列。PO 按实际尺码明细展开，保证每条有稳定主键。 */
    public void exportRows(PageModule m,String section,Object record,Integer version,HttpServletResponse response) throws IOException {
        var data=details(m,section,record,false);
        var fixed=identity(m,section,data.revision(),record,data.groupVersion()==null?version:data.groupVersion());
        var ids=new ArrayList<>(data.rows.keySet());
        var columns=new ArrayList<DynamicColumn>();
        for (int i=0;i<fixed.size();i++) columns.add(new DynamicColumn(ROW_HEADER.get(i),Collections.nCopies(ids.size(),fixed.get(i))));
        columns.add(new DynamicColumn(ROW_HEADER.get(5),new ArrayList<>(ids)));
        columns.add(new DynamicColumn(ROW_HEADER.get(6),rowLabels(m,data.rows.values(),record)));
        for (var f:data.fields) {
            List<Object> values=new ArrayList<>();
            for (var row:data.rows.values()) values.add(display(f,row.getRowExtensions()==null ? null : row.getRowExtensions().get(f.field().code())));
            columns.add(new DynamicColumn(title(f),values));
        }
        ExcelUtil.exportExcelWithDynamicColumns(response,m.title+"-"+DetailColumn.sections(m.name()).get(section)+".xlsx",null,ids,columns);
    }

    /** 导入仅返回草稿补丁。真正写入仍走原表单的版本、状态、范围和逐列权限校验。 */
    public Map<String,Map<String,List<String>>> previewRows(PageModule m,String section,Object record,Integer version,
                                                            MultipartFile file) {
        var data=details(m,section,record,true);
        check(!file.isEmpty() && file.getSize()<=10485760,"请上传不超过 10 MB 的 xlsx 文件");
        var fixed=identity(m,section,data.revision(),record,data.groupVersion()==null?version:data.groupVersion());
        var allowed=data.fields.stream().collect(Collectors.toMap(PageWorkbook::title,Function.identity()));
        var result=new LinkedHashMap<String,Map<String,List<String>>>();
        try (var input=file.getInputStream();var book=new XSSFWorkbook(input)) {
            check(book.getNumberOfSheets()==1,"只允许一个工作表");
            var sheet=book.getSheetAt(0);
            var header=sheet.getRow(0);
            int count=header.getLastCellNum();
            check(count>ROW_HEADER.size() && count<=ROW_HEADER.size()+100 && sheet.getLastRowNum()<=1000,"明细表头或行数不正确");
            for (int i=0;i<ROW_HEADER.size();i++) check(ROW_HEADER.get(i).equals(text(header.getCell(i))),"请保留明细固定列");
            var columns=new ArrayList<Visible>();
            for(int i=ROW_HEADER.size();i<count;i++) {
                var column=allowed.remove(text(header.getCell(i)));
                check(column!=null,"存在无修改权、已停用或重复列，请移除后重试");
                columns.add(column);
            }
            for (int n=1;n<=sheet.getLastRowNum();n++) {
                var row=sheet.getRow(n);
                if (row==null) continue;
                check(row.getLastCellNum()<=count,"存在没有标题的列");
                for (int i=0;i<fixed.size();i++) check(fixed.get(i).equals(text(row.getCell(i))),"记录或布局版本不符，请重新导出");
                String key=text(row.getCell(5));
                text(row.getCell(6));
                var patch=new LinkedHashMap<String,List<String>>();
                check(data.rows.containsKey(key) && result.put(key,patch)==null,"明细重复或不属于当前记录");
                for (int i=0;i<columns.size();i++) {
                    var f=columns.get(i);
                    var value=text(row.getCell(i+ROW_HEADER.size()));
                    if (!value.isBlank()) patch.put(f.field().code(),parse(f,value,n+1));
                }
            }
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException("请使用导出的明细 xlsx 文件");
        }
        check(!result.isEmpty(),"文件内没有明细");
        return result;
    }

    private static String text(Cell c) {
        if (c==null || c.getCellType()==CellType.BLANK) return "";
        if (c.getCellType()==CellType.STRING) return c.getStringCellValue().strip();
        if (c.getCellType()==CellType.NUMERIC && DateUtil.isCellDateFormatted(c))
            return c.getLocalDateTimeCellValue().toLocalDate().toString();
        if (c instanceof org.apache.poi.xssf.usermodel.XSSFCell x && c.getCellType()==CellType.NUMERIC) {
            var number=new java.math.BigDecimal(x.getRawValue()).stripTrailingZeros();
            check(number.precision()<=15 && Math.abs((long)number.scale())<=32,"长数字请使用文本格式");
            return number.toPlainString();
        }
        throw new BusinessException("请移除公式、布尔值或错误单元格");
    }

    public int upload(PageModule m,MultipartFile file) {
        var schema=records.excel(m,true);
        check(!file.isEmpty() && file.getSize()<=10485760,"请上传不超过 10 MB 的 xlsx 文件");
        var allowed=new HashMap<String,Visible>();
        for (var f:schema.fields()) if (!f.field().detail() && f.edit()) allowed.put(title(f),f);
        var patches=new ArrayList<PageRecords.Patch>();
        try (var input=file.getInputStream(); var book=new XSSFWorkbook(input)) {
            check(book.getNumberOfSheets()==1,"仅支持一个工作表");
            var sheet=book.getSheetAt(0);
            var header=sheet.getRow(0);
            check(header!=null && header.getLastCellNum()>FIXED.size() && header.getLastCellNum()<=106
                    && sheet.getLastRowNum()<=1000,"模板不完整或超过 1000 行");
            for (int i=0;i<FIXED.size();i++) check(FIXED.get(i).equals(text(header.getCell(i))),"请保留前六列");
            var fields=new ArrayList<Visible>();
            for (int i=FIXED.size();i<header.getLastCellNum();i++) {
                Visible f=allowed.get(text(header.getCell(i)));
                check(f!=null && !fields.contains(f),"第 "+(i+1)+" 列未授权、已变化或重复，请重新下载维护模板");
                fields.add(f);
            }
            for (var row:sheet) {
                int n=row.getRowNum()+1;
                if (n==1 || row.getPhysicalNumberOfCells()==0) continue;
                check(row.getLastCellNum()<=header.getLastCellNum(),"第 "+n+" 行超出表头范围");
                for (Cell c:row) check(c.getCellType()!=CellType.FORMULA,"第 "+n+" 行含公式");
                check(m.name().equals(text(row.getCell(0))),"第 "+n+" 行模块不符");
                var patch=new HashMap<String,List<String>>();
                for (int i=0;i<fields.size();i++) {
                    String value=text(row.getCell(i+FIXED.size()));
                    if (!value.isEmpty()) patch.put(fields.get(i).field().code(),parse(fields.get(i),value,n));
                }
                patches.add(new PageRecords.Patch(Long.valueOf(text(row.getCell(2))),Integer.valueOf(text(row.getCell(3))),
                        Integer.valueOf(text(row.getCell(1))),patch));
            }
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException("请使用导出的 xlsx 文件，保留原主键与版本文本");
        }
        return records.update(m,patches);
    }
}
