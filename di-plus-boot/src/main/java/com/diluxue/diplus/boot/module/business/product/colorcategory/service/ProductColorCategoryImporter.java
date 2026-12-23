package com.diluxue.diplus.boot.module.business.product.colorcategory.service;

import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.boot.module.business.archive.service.ArchiveImporter;
import com.diluxue.diplus.boot.module.business.product.colorcategory.domain.dto.ProductColorCategoryAddDTO;
import jakarta.validation.Validator;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * 颜色分类基础资料导入。
 * @author Codex
 * @since 2026/12/23
 */
@Component
public class ProductColorCategoryImporter extends ArchiveImporter<ProductColorCategoryAddDTO> {
    private final ProductColorCategoryService service;

    /** 固定本入口的单号类型与操作权限。 */
    public ProductColorCategoryImporter(Validator validator, ProductColorCategoryService service) {
        super(validator, BizOrderTypeEnum.PRODUCT_COLOR_CATEGORY, "productColorCategory", "product:color");
        this.service = service;
    }

    /** 执行流程：从模板白名单列构建内部新增参数。 */
    @Override
    protected ProductColorCategoryAddDTO prepare(String code, String name, Long parent, Long option) {
        var input = new ProductColorCategoryAddDTO();
        input.setCode(code);
        input.setName(name);
        input.setParentId(parent);
        return input;
    }

    /** 执行流程：委托业务事务一次保存整批档案。 */
    @Override
    protected void save(List<ProductColorCategoryAddDTO> prepared) {
        service.saveImported(prepared);
    }
}
