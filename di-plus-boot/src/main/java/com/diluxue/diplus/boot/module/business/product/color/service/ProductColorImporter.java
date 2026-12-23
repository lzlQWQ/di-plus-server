package com.diluxue.diplus.boot.module.business.product.color.service;

import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.boot.module.business.archive.service.ArchiveImporter;
import com.diluxue.diplus.boot.module.business.product.color.domain.dto.ProductColorAddDTO;
import jakarta.validation.Validator;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * 颜色基础资料导入。
 * @author Codex
 * @since 2026/12/23
 */
@Component
public class ProductColorImporter extends ArchiveImporter<ProductColorAddDTO> {
    private final ProductColorService service;

    /** 固定本入口的单号类型与操作权限。 */
    public ProductColorImporter(Validator validator, ProductColorService service) {
        super(validator, BizOrderTypeEnum.PRODUCT_COLOR, "productColor", "product:color");
        this.service = service;
    }

    /** 执行流程：从模板白名单列构建内部新增参数。 */
    @Override
    protected ProductColorAddDTO prepare(String code, String name, Long parent, Long option) {
        var input = new ProductColorAddDTO();
        input.setCode(code);
        input.setName(name);
        input.setCategoryId(parent);
        return input;
    }

    /** 执行流程：委托业务事务一次保存整批档案。 */
    @Override
    protected void save(List<ProductColorAddDTO> prepared) {
        service.saveImported(prepared);
    }
}
