package com.diluxue.diplus.boot.module.business.material.category.service;

import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.boot.module.business.archive.service.ArchiveImporter;
import com.diluxue.diplus.boot.module.business.material.category.domain.dto.MaterialCategoryAddDTO;
import jakarta.validation.Validator;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * 物料分类基础资料导入。
 * @author Codex
 * @since 2026/12/23
 */
@Component
public class MaterialCategoryImporter extends ArchiveImporter<MaterialCategoryAddDTO> {
    private final MaterialCategoryService service;

    /** 固定本入口的单号类型与操作权限。 */
    public MaterialCategoryImporter(Validator validator, MaterialCategoryService service) {
        super(validator, BizOrderTypeEnum.MATERIAL_CATEGORY, "materialCategory", "material:category");
        this.service = service;
    }

    /** 执行流程：从模板白名单列构建内部新增参数。 */
    @Override
    protected MaterialCategoryAddDTO prepare(String code, String name, Long parent, Long option) {
        var input = new MaterialCategoryAddDTO();
        input.setCode(code);
        input.setName(name);
        input.setParentId(parent);
        input.setKindId(option);
        return input;
    }

    /** 执行流程：委托业务事务一次保存整批档案。 */
    @Override
    protected void save(List<MaterialCategoryAddDTO> prepared) {
        service.saveImported(prepared);
    }
}
