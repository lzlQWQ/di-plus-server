package com.diluxue.diplus.boot.module.system.design;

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
    private static final List<String> FIXED=List.of("模块","页面版本","记录主键","记录版本","编码或单号","名称");
    private static final String CLEAR="#清空";

    private static String title(Visible f) { return f.field().name()+" ["+f.field().code()+"]"; }

    static String display(Visible f,List<String> values) {
        if (values==null || values.isEmpty()) return "";
        if (!f.field().choice()) {
            String v=values.getFirst();
            return v.startsWith("#") ? "#"+v : v;
        }
        return values.stream().map(id -> f.options().stream().filter(o -> id.equals(o.id()))
                .map(o -> o.label()+" ["+o.code()+"]").findFirst().orElse("已停用 ["+id+"]"))
                .collect(Collectors.joining("\n"));
    }

    static List<String> parse(Visible f,String cell,int row) {
        if (CLEAR.equals(cell)) return List.of();
        if (!f.field().choice()) return List.of(canonical(f.field().kind(),cell.startsWith("##") ? cell.substring(1) : cell));
        var values=new LinkedHashSet<String>();
        for (String part:cell.split("\\R",-1)) {
            String text=part.strip();
            var options=f.options().stream().filter(o -> text.equals(o.label()+" ["+o.code()+"]")
                    || text.equals(o.label()) || text.equals(o.code())).toList();
            check(options.size()==1,"第 "+row+" 行 "+f.field().name()+" 字典值不存在或不唯一");
            check(values.add(options.getFirst().id()),"第 "+row+" 行选项重复");
        }
        return List.copyOf(values);
    }

    private static DynamicColumn column(String name,List<PageRecords.Entry> list,Function<PageRecords.Entry,Object> fn) {
        return new DynamicColumn(name,list.stream().map(fn).toList());
    }

    public void download(PageModule m,String keyword,String filter,boolean template,HttpServletResponse response) throws IOException {
        var schema=records.excel(m,false);
        if (template) records.excel(m,true);
        var result=records.list(m,keyword,filter,1,1000,null);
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
            if (!template || f.edit()) columns.add(column(title(f),list,r -> display(f,r.getExtensions().get(f.field().code()))));
        }
        check(columns.size()>FIXED.size(),"没有可用的动态字段");
        ExcelUtil.exportExcelWithDynamicColumns(response,m.title+(template?"动态字段维护":"动态字段")+".xlsx",null,list,columns);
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
        for (var f:schema.fields()) if (f.edit()) allowed.put(title(f),f);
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
