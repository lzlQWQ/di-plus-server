package com.diluxue.diplus.boot.module.business.product.category.service;

import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.boot.module.business.archive.service.ArchiveImporter;
import com.diluxue.diplus.boot.module.business.product.category.domain.dto.ProductCategoryAddDTO;
import jakarta.validation.Validator;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * 款号分类基础资料导入。
 * @author Codex
 * @since 2026/12/23
 */
@Component
public class ProductCategoryImporter extends ArchiveImporter<ProductCategoryAddDTO> {
    private final ProductCategoryService service;

    /** 固定本入口的单号类型与操作权限。 */
    public ProductCategoryImporter(Validator validator, ProductCategoryService service) {
        super(validator, BizOrderTypeEnum.PRODUCT_CATEGORY, "productCategory", "product:category");
        this.service = service;
    }

    /** 执行流程：从模板白名单列构建内部新增参数。 */
    @Override
    protected ProductCategoryAddDTO prepare(String code, String name, Long parent, Long option) {
        var input = new ProductCategoryAddDTO();
        input.setCode(code);
        input.setName(name);
        input.setParentId(parent);
        return input;
    }

    /** 执行流程：委托业务事务一次保存整批档案。 */
    @Override
    protected void save(List<ProductCategoryAddDTO> prepared) {
        service.saveImported(prepared);
    }
}
