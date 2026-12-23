package com.diluxue.diplus.boot.module.business.product.brand.service;

import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.boot.module.business.archive.service.ArchiveImporter;
import com.diluxue.diplus.boot.module.business.product.brand.domain.dto.ProductBrandAddDTO;
import jakarta.validation.Validator;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * 品牌基础资料导入。
 * @author Codex
 * @since 2026/12/23
 */
@Component
public class ProductBrandImporter extends ArchiveImporter<ProductBrandAddDTO> {
    private final ProductBrandService service;

    /** 固定本入口的单号类型与操作权限。 */
    public ProductBrandImporter(Validator validator, ProductBrandService service) {
        super(validator, BizOrderTypeEnum.PRODUCT_BRAND, "productBrand", "product:brand");
        this.service = service;
    }

    /** 执行流程：从模板白名单列构建内部新增参数。 */
    @Override
    protected ProductBrandAddDTO prepare(String code, String name, Long parent, Long option) {
        var input = new ProductBrandAddDTO();
        input.setCode(code);
        input.setName(name);

        return input;
    }

    /** 执行流程：委托业务事务一次保存整批档案。 */
    @Override
    protected void save(List<ProductBrandAddDTO> prepared) {
        service.saveImported(prepared);
    }
}
