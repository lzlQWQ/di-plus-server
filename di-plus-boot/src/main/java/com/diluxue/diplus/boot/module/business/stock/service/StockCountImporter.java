package com.diluxue.diplus.boot.module.business.stock.service;

import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.ExcelUtil.DynamicColumn;
import com.diluxue.diplus.base.module.support.excelimport.domain.bo.ExcelImportTemplateColumnBO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.base.module.support.excelimport.service.AbstractExcelImporter;
import com.diluxue.diplus.base.module.support.excelimport.service.ExcelImportErrors;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockCountImportDTO;
import com.diluxue.diplus.boot.module.business.stock.domain.dto.StockUpdateDTO;
import com.diluxue.diplus.boot.module.business.stock.domain.vo.StockExcelVO;
import jakarta.validation.Validator;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

import static com.diluxue.diplus.boot.module.business.stock.service.StockKind.count;
import static com.diluxue.diplus.boot.module.business.stock.service.StockService.check;
import static com.diluxue.diplus.boot.module.business.stock.service.StockService.require;

/**
 * 一次导入绑定一张盘点草稿。仅改动实盘数量，保留原批次、序号、备注和动态字段。
 * @author DiPlus
 * @since 2026/12/29
 */
@Component
@Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
public class StockCountImporter extends AbstractExcelImporter<StockCountImportDTO, StockCountImportDTO> {
    private final StockService service;
    private final FieldAccess fields;
    private final StockReferences references;
    /** 来自 URL 的盘点单主键，不允许工作簿选择其他单据。 */
    private Long documentId;

    /** 注入公共校验器和库存授权入口。 */
    public StockCountImporter(Validator validator, StockService service, FieldAccess fields, StockReferences references) {
        super(validator);
        this.service = service;
        this.fields = fields;
        this.references = references;
    }

    /** 绑定本次上传的唯一目标。 */
    public StockCountImporter forDocument(Long id) {
        documentId = id;
        return this;
    }

    /** 文件与纠错重传均验证明细组和修改权，单据与来源在实际保存前重新检查。 */
    @Override
    protected void checkAccess() {
        service.require(count, "workbook");
        service.require(count, "import");
        service.require(count, "update");
        require(fields.canEdit(count.resource, "lines") && fields.canEdit(count.resource, "quantity")
                && List.of("lines", "quantity", "lotId", "number", "warehouseId", "status").stream()
                .allMatch(key -> service.authorized(count, key)));
    }

    /** 文本输入模型保留版本、序号与小数原文。 */
    @Override
    protected Class<StockCountImportDTO> inputType() {
        return StockCountImportDTO.class;
    }

    /** 与导出的动态列保持相同顺序及表头。 */
    @Override
    protected List<ExcelImportTemplateColumnBO> columns() {
        return List.of(column("number", "盘点单号"), column("version", "版本"), column("rowKey", "明细标识"),
                column("lot", "库存批次"), column("quantity", "实盘数量"));
    }

    /** 声明一列工作簿原文。 */
    private ExcelImportTemplateColumnBO column(String key, String title) {
        return ExcelImportTemplateColumnBO.builder().fieldName(key).title(title).build();
    }

    /** 逐行从严格授权的盘点明细生成回填模板，不能下载半张单。 */
    public StockExcelVO template(Long id) {
        var sheet = service.countSheet(id, true).fields();
        var rows = new ArrayList<Map<String, String>>();
        for (var entry : (List<?>) sheet.get("lines")) {
            var item = (Map<?, ?>) entry;
            require(item.get("lotName") != null && item.get("quantity") != null);
            rows.add(Map.of("number", sheet.get("number").toString(), "version", sheet.get("version").toString(),
                    "rowKey", "R" + item.get("id"), "lot", item.get("lotName").toString(),
                    "quantity", item.get("quantity").toString()));
        }
        check(!rows.isEmpty(), "当前盘点单没有可导出的明细");
        var titles = columns().stream().map(column -> new DynamicColumn(column.getTitle(),
                rows.stream().<Object>map(row -> row.get(column.getFieldName())).toList())).toList();
        return new StockExcelVO(rows, titles);
    }

    /** 逐行检查重复键，数值格式交给公共导入校验器。 */
    @Override
    protected List<StockCountImportDTO> validateAndConvert(List<ExcelImportRowDTO<StockCountImportDTO>> rows,
                                                          ExcelImportErrors errors) {
        var originals = new HashMap<String, Integer>();
        for (var row : rows) {
            var first = originals.putIfAbsent(row.getData().getRowKey(), row.getRowNumber());
            if (first != null) errors.add(row.getRowNumber(), "rowKey", "明细标识与第" + first + "行重复");
        }
        return rows.stream().map(ExcelImportRowDTO::getData).toList();
    }

    /** 核对整单版本及每个原始行键，按原行序提交，由库存服务在写事务内复核版本、来源和盘中变动。 */
    @Override
    protected void save(List<StockCountImportDTO> prepared) {
        checkAccess();
        var doc = service.workbook(count, documentId, true);
        check(prepared.size() == doc.lines.size(), "请保留工作簿全部明细，重新下载当前版本核对");
        var byKey = new HashMap<String, StockCountImportDTO>();
        for (var row : prepared) {
            check(doc.number.equals(row.getNumber()) && doc.version.toString().equals(row.getVersion())
                    && byKey.putIfAbsent(row.getRowKey(), row) == null, "单号、版本或明细标识不符，请重新下载工作簿");
        }
        var items = new ArrayList<StockUpdateDTO.Item>();
        boolean changed = false;
        for (var line : doc.lines) {
            var row = byKey.get("R" + line.id);
            check(row != null && row.getLot().equals(references.label(count, "lotId", line.lotId)),
                    "盘点批次与原明细不一致，请重新下载工作簿");
            require(references.canSeeDimension(count, line, "quantity"));
            var item = new StockUpdateDTO.Item();
            item.setId(line.id);
            if (line.quantity.compareTo(new BigDecimal(row.getQuantity())) != 0) {
                item.put("quantity", row.getQuantity());
                changed = true;
            }
            items.add(item);
        }
        check(changed, "实盘数量没有变化");
        var update = new StockUpdateDTO();
        update.setId(doc.id);
        update.setVersion(doc.version);
        update.setLines(items);
        service.save(count, update, false);
    }
}
