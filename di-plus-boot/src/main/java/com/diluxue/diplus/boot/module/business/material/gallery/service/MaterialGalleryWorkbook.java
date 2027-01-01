package com.diluxue.diplus.boot.module.business.material.gallery.service;

import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.boot.module.business.material.gallery.constant.MaterialGalleryFormat;
import com.diluxue.diplus.boot.module.business.material.gallery.domain.vo.MaterialGalleryPreviewVO;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.zip.ZipInputStream;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.openxml4j.opc.PackageRelationship;
import org.apache.poi.openxml4j.opc.TargetMode;
import org.apache.poi.poifs.filesystem.FileMagic;
import org.apache.poi.poifs.filesystem.POIFSFileSystem;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellReference;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.web.multipart.MultipartFile;

/**
 * 仅校验材质模板原件并生成静态文字预览，不求值、不连外部数据源、不把工作表写成业务记录。
 * @author Codex
 * @since 2026/12/31
 */
@Slf4j
final class MaterialGalleryWorkbook {
    /** 附件字节上限与业务上传控件一致，服务端取更严格的全局限制。 */
    private static final int MAX_BYTES = 10 * 1024 * 1024;
    /** 打开工作簿对象前限制整个压缩包实际展开量，防止小文件耗尽堆。 */
    private static final int MAX_EXPANDED = 16 * 1024 * 1024;
    /** 一次预览最多展示的工作表数。 */
    private static final int MAX_SHEETS = 8;
    /** 每张表最多返回的可见行。 */
    private static final int MAX_ROWS = 200;
    /** 每张表最多展示前 50 列，超出部分仅保留原件。 */
    private static final int MAX_COLUMNS = 50;
    /** 同一次预览的总字符数上限。 */
    private static final int MAX_CHARS = 200000;
    /** 只在当前请求有效的格式化对象，禁止跨用户共享。 */
    private final DataFormatter formatter = new DataFormatter(Locale.SIMPLIFIED_CHINESE);
    /** 已消耗的文字容量，按 Java 字符累计。 */
    private int characters;
    /** 各工作表是否有任一超出预览的可见区域。 */
    private boolean truncated;

    /** 只使用工作簿保存的值，不得运行公式或调用外部网络。 */
    private MaterialGalleryWorkbook() {
        formatter.setUseCachedValuesForFormulaCells(true);
    }

    /** 对超限、损坏、类型不一致和不支持的工作簿统一给出业务提示。 */
    private static BusinessException invalid() {
        return new BusinessException(UserErrorCode.PARAM_ERROR, "请上传小于 10 MB 的有效 XLS 或 XLSX，移除加密、宏、嵌入对象和外部链接");
    }

    /** 不信任请求中的大小、文件名或 MIME，实际内容需再次通过完整检查。 */
    static void validate(MultipartFile file, MaterialGalleryFormat format) {
        if (file.isEmpty() || file.getSize() >= MAX_BYTES) throw invalid();
        try (var stream = file.getInputStream()) {
            preview(stream, format);
        } catch (IOException error) {
            log.error("材质工作簿上传流读取失败，类型 {}", format);
            throw invalid();
        }
    }

    /** 读取原始容器 -> 核验类型及内部关联 -> 返回受控文字。输入流由调用方负责关闭。 */
    static MaterialGalleryPreviewVO preview(InputStream stream, MaterialGalleryFormat format) {
        if (format == null || !format.isWorkbook()) throw invalid();
        try {
            // 对存储端重读也施加相同上限，不能只依赖第一次上传的文件表元数据。
            byte[] bytes = stream.readNBytes(MAX_BYTES);
            if (bytes.length == 0 || bytes.length >= MAX_BYTES) throw invalid();
            var magic = FileMagic.valueOf(bytes);
            if (format == MaterialGalleryFormat.XLSX && magic == FileMagic.OOXML) {
                inspectZip(bytes);
                try (var book = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
                    if (book.isMacroEnabled() || !book.getExternalLinksTable().isEmpty()) throw invalid();
                    // 仅允许包内引用，不跟随工作表、超链接或图片的外部关系。
                    inspectRelations(book.getPackage().getRelationships());
                    for (var part : book.getPackage().getParts()) {
                        if (!part.isRelationshipPart()) inspectRelations(part.getRelationships());
                    }
                    return new MaterialGalleryWorkbook().view(book);
                }
            }
            if (format == MaterialGalleryFormat.XLS && magic == FileMagic.OLE2) {
                try (var container = new POIFSFileSystem(new ByteArrayInputStream(bytes))) {
                    // 仅接受工作簿及普通文档摘要流。嵌入对象、加密包及 VBA 子目录均拒绝。
                    var allowed = Set.of("Workbook", "Book", "\005SummaryInformation", "\005DocumentSummaryInformation");
                    if (!allowed.containsAll(container.getRoot().getEntryNames())) throw invalid();
                    try (var book = new HSSFWorkbook(container)) {
                        if (!book.getAllEmbeddedObjects().isEmpty()) throw invalid();
                        return new MaterialGalleryWorkbook().view(book);
                    }
                }
            }
            throw invalid();
        } catch (BusinessException error) {
            throw error;
        } catch (Exception error) {
            // 不把可能含文件内容、路径和外部关系地址的第三方异常写入日志。
            log.error("材质工作簿解析失败，类型 {}，异常类别 {}", format, error.getClass().getSimpleName());
            throw invalid();
        }
    }

    /** 拒绝超量和非自包含工作簿。直接累计每个条目的真实展开字节，不采用声明尺寸。 */
    private static void inspectZip(byte[] bytes) throws IOException {
        try (var zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            // 不在本地释放压缩包内容，不读取外部对象。
            var names = new HashSet<String>();
            var buffer = new byte[8192];
            int expanded = 0;
            for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                var key = entry.getName().toLowerCase(Locale.ROOT);
                if (!names.add(key) || names.size() > 512 || key.startsWith("/") || key.contains("..")
                        || key.contains("\\") || key.endsWith(".bin") || key.contains("/activex/")
                        || key.startsWith("xl/embeddings/") || key.startsWith("xl/externallinks/")
                        || key.startsWith("xl/querytables/") || key.equals("xl/connections.xml")
                        || key.startsWith("xl/macrosheets/")) throw invalid();
                for (int count = zip.read(buffer); count != -1; count = zip.read(buffer)) {
                    expanded += count;
                    if (expanded > MAX_EXPANDED) throw invalid();
                }
            }
            if (!names.contains("[content_types].xml") || !names.contains("xl/workbook.xml")) throw invalid();
        }
    }

    /** 工作表及整个 OOXML 容器都不接受外部目标。 */
    private static void inspectRelations(Iterable<PackageRelationship> entries) {
        for (var relation : entries) if (relation.getTargetMode() == TargetMode.EXTERNAL) throw invalid();
    }

    /** 排除隐藏工作表，只显示真实可见内容。没有可见工作表的文件不可处理。 */
    private MaterialGalleryPreviewVO view(Workbook book) {
        var sheets = new ArrayList<MaterialGalleryPreviewVO.Worksheet>();
        for (int index = 0; index < book.getNumberOfSheets(); index++) {
            if (book.isSheetHidden(index) || book.isSheetVeryHidden(index)) continue;
            if (sheets.size() == MAX_SHEETS || characters >= MAX_CHARS) {
                truncated = true;
                break;
            }
            sheets.add(sheet(book.getSheetAt(index)));
        }
        if (sheets.isEmpty()) throw invalid();
        return new MaterialGalleryPreviewVO(sheets, truncated);
    }

    /** 公式只读取已保存的标量结果。未知缓存既不返回公式文本，也不创建公式计算器。 */
    private String text(Cell cell) {
        if (cell.getCellType() != CellType.FORMULA) return formatter.formatCellValue(cell);
        return switch (cell.getCachedFormulaResultType()) {
            case BOOLEAN -> cell.getBooleanCellValue() ? "TRUE" : "FALSE";
            case STRING -> cell.getStringCellValue();
            case NUMERIC -> formatter.formatRawCellContents(cell.getNumericCellValue(),
                    cell.getCellStyle().getDataFormat(), cell.getCellStyle().getDataFormatString());
            case ERROR -> "计算结果异常";
            default -> "";
        };
    }

    /** 预览保持可见列的原始顺序和行号，不将合并单元格内容复制到其他位置。 */
    private MaterialGalleryPreviewVO.Worksheet sheet(Sheet sheet) {
        var indices = new ArrayList<Integer>();
        var columns = new ArrayList<String>();
        for (int i = 0; i < MAX_COLUMNS; i++) {
            if (sheet.isColumnHidden(i)) continue;
            indices.add(i);
            columns.add(CellReference.convertNumToColString(i));
        }
        var numbers = new ArrayList<Integer>();
        var values = new ArrayList<List<String>>();
        int width = 0;
        for (var row : sheet) {
            if (row.getZeroHeight()) continue;
            if (numbers.size() == MAX_ROWS || characters >= MAX_CHARS) {
                truncated = true;
                break;
            }
            if (row.getLastCellNum() > MAX_COLUMNS) truncated = true;
            var line = new ArrayList<String>();
            for (int index : indices) {
                if (index >= row.getLastCellNum()) break;
                var cell = row.getCell(index);
                String text = "";
                if (cell != null) {
                    text = text(cell);
                    if (text.length() > MAX_CHARS - characters) {
                        text = "";
                        truncated = true;
                        characters = MAX_CHARS;
                    }
                    characters += text.length();
                }
                line.add(text);
            }
            width = Math.max(width, line.size());
            numbers.add(row.getRowNum() + 1);
            values.add(line);
        }
        return new MaterialGalleryPreviewVO.Worksheet(sheet.getSheetName(), columns.subList(0, width), numbers, values);
    }
}
