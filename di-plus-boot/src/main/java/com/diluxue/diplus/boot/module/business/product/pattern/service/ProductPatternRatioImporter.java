package com.diluxue.diplus.boot.module.business.product.pattern.service;

import com.diluxue.diplus.base.module.support.excelimport.domain.bo.ExcelImportTemplateColumnBO;
import com.diluxue.diplus.base.module.support.excelimport.domain.dto.ExcelImportRowDTO;
import com.diluxue.diplus.base.module.support.excelimport.service.AbstractExcelImporter;
import com.diluxue.diplus.base.module.support.excelimport.service.ExcelImportErrors;
import com.diluxue.diplus.boot.module.business.product.pattern.domain.dto.ProductPatternRatioDTO;
import com.diluxue.diplus.boot.module.business.product.pattern.domain.dto.ProductPatternRatioImportDTO;
import jakarta.validation.Validator;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

/**
 * 单张已保存版单的尺码比整批导入。同一原始行协议用于文件上传和纠错，无跨请求缓存。
 * @author Codex
 * @since 2027/01/01
 */
@Component
@Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
public class ProductPatternRatioImporter extends AbstractExcelImporter<ProductPatternRatioImportDTO, ProductPatternRatioDTO.Row> {
    private final ProductPatternRatioService service;
    /** 路径中的原版单键，不能由文件覆盖。 */
    private Long id;
    /** 打开尺码比时取得的版单乐观版本。 */
    private Integer version;
    /** 本次打开时取得的款号版本，防止录入期间换码。 */
    private Integer itemVersion;
    /** 每次公共入口均先复核当前权限和真实尺码。 */
    private ProductPatternRatios book;

    /** 注入公共校验器和经事务代理的版单服务。 */
    public ProductPatternRatioImporter(Validator validator, ProductPatternRatioService service) {
        super(validator);
        this.service = service;
    }

    /** 只绑定本次请求传来的目标和并发条件，记录归属及有效性仍由后端重新检查。 */
    public ProductPatternRatioImporter forPattern(Long id, Integer version, Integer itemVersion) {
        this.id = id;
        this.version = version;
        this.itemVersion = itemVersion;
        return this;
    }

    /** 模板、首次上传与纠错都独立复核操作、版单、款号及字段范围。 */
    @Override
    protected void checkAccess() {
        // 当前请求的来源索引与输入原文始终分离。
        book = service.importSource(id, version, itemVersion);
    }

    /** 只承接固定的六个业务文本列。 */
    @Override
    protected Class<ProductPatternRatioImportDTO> inputType() {
        return ProductPatternRatioImportDTO.class;
    }

    /** 统一模板、导入校验和纠错字段的精确顺序。 */
    @Override
    protected List<ExcelImportTemplateColumnBO> columns() {
        // 前三列防止误将另一版次的文件上传到当前页，尺码仍须唯一匹配本款。
        return List.of(
                ExcelImportTemplateColumnBO.builder().fieldName("itemCode").title("款号编码").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("patternCode").title("版号").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("revision").title("版次").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("sizeCode").title("本款尺码编码").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("coefficient").title("尺码系数")
                        .formatDescription("非负小数，整数最多十二位、小数最多四位，例如 1.2500").build(),
                ExcelImportTemplateColumnBO.builder().fieldName("total").title("导入系数合计")
                        .formatDescription("选填，仅核本批文件内的系数合计").build());
    }

    /** 独立模板文件名，避免与明细动态列工作簿混用。 */
    @Override
    protected String templateFileName() {
        return "版单尺码比导入模板.xlsx";
    }

    /** 合计按本次文件内所有尺码计算，不能与未导入的原版系数合计混用。 */
    @Override
    protected List<String> templateInstructions() {
        // 公共组件另提供行数、大小和纠错方式，模板不嵌入业务明细。
        return List.of("每次只填写当前版单，款号编码、版号和版次须完全一致。每个本款尺码编码只填一行。",
                "校验全部通过后自动更新文件中列出的尺码系数，其他款码和已有动态值保留。空白不能清除，清除请回到尺码比页面。",
                "导入系数合计可留空，填写时须等于本次全部系数之和。");
    }

    /** 空白统一为无内容，仅清理首尾空白，不猜测尺码名、款号大小写或科学计数法。 */
    private static String clean(String value) {
        return value == null ? "" : value.strip();
    }

    /**
     * 执行流程：校验版单身份和真实尺码 -> 汇总同码重复、数值与合计错误 -> 返回仅含真实款码键的准备行。
     * @param rows 公共组件保留的完整原始行
     * @param errors 按原工作表行号和实际字段记录的错误
     * @return 无错误时一一对应的全部准备行，有错时父类禁止保存
     */
    @Override
    protected List<ProductPatternRatioDTO.Row> validateAndConvert(
            List<ExcelImportRowDTO<ProductPatternRatioImportDTO>> rows, ExcelImportErrors errors) {
        // 首行和后续重复行同样允许纠错。
        var seen = new LinkedHashMap<String, Integer>();
        // 每个显式填写合计的物理行都要复核。
        var totals = new LinkedHashMap<Integer, BigDecimal>();
        // 只计算本轮文件值，不透露或比较未列出的旧系数。
        var sum = BigDecimal.ZERO;
        // 有无效单项时暂不误报齐全的合计，重传再做完整比较。
        boolean complete = true;
        // 准备对象不携带原始文件、机构、审批、历史键或动态值。
        var result = new ArrayList<ProductPatternRatioDTO.Row>();
        for (var row : rows) {
            // 原始行号用于纠错，不能使用分页行序。
            var line = row.getRowNumber();
            // 读取文本后只做本轮转换，保留原文供公共组件回传。
            var input = row.getData();
            if (!Objects.equals(book.item.getCode(), clean(input.getItemCode()))) errors.add(line, "itemCode", "与当前款号编码不符");
            if (!Objects.equals(book.pattern.getPatternCode(), clean(input.getPatternCode()))) errors.add(line, "patternCode", "与当前版号不符");
            if (!Objects.equals(book.pattern.getRevision(), clean(input.getRevision()))) errors.add(line, "revision", "与当前版次不符");
            // 本款唯一编码映射到真实行键，绝不按同名尺码或其他款号匹配。
            var code = clean(input.getSizeCode());
            // 名称可重复，按原始编码精确匹配。
            var size = book.codes.get(code);
            if (size == null || size.getDisabledFlag()) errors.add(line, "sizeCode", "不是本款可用的尺码编码");
            // 回标第一条重复行，确保修正任意一条后可重新评估全批。
            var first = seen.putIfAbsent(code, line);
            if (first != null && !code.isEmpty()) {
                errors.add(first, "sizeCode", "本批尺码编码重复");
                errors.add(line, "sizeCode", "本批尺码编码重复");
            }
            // 数值非法时聚合行错误，不终止其他尺码的检查。
            var amount = ProductPatternRatios.number(clean(input.getCoefficient()), false);
            if (amount == null) {
                complete = false;
                errors.add(line, "coefficient", "请填非负系数，整数最多十二位、小数最多四位");
            } else {
                // 合计采用原始定点小数，导入零值和省略记录语义不同。
                sum = sum.add(amount);
                if (size != null && !size.getDisabledFlag()) {
                    // 保存时将按此键、行版本及两侧主档版本再次复核。
                    result.add(new ProductPatternRatioDTO.Row(size.getId(), size.getVersion(), amount.toPlainString(), false, null));
                }
            }
            // 可选合计不参与实际持久化。
            var total = clean(input.getTotal());
            if (!total.isEmpty()) {
                // 允许一千条最大系数之和，不使用容差或四舍五入。
                var value = ProductPatternRatios.number(total, true);
                if (value == null) errors.add(line, "total", "请填非负合计，小数最多四位");
                else totals.put(line, value);
            }
        }
        if (complete) {
            // 一个文件内出现多个合计时，每个都须精确匹配。
            for (var entry : totals.entrySet()) {
                if (sum.compareTo(entry.getValue()) != 0) errors.add(entry.getKey(), "total", "与本次导入系数之和不符");
            }
        }
        return result;
    }

    /** 公共组件在整批零错误时调用一次，当前类不通过自调用开启事务。 */
    @Override
    protected void save(List<ProductPatternRatioDTO.Row> prepared) {
        // 独立服务代理重新核验版本与范围，失败不保留前面已经写入的尺码。
        service.saveImported(id, version, itemVersion, prepared);
    }
}
