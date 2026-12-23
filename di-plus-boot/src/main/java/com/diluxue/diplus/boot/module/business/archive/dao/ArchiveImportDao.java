package com.diluxue.diplus.boot.module.business.archive.dao;

import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import java.util.List;
import java.util.Set;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 导入前批量查重，仅返回候选键，禁止返回其他范围的档案资料。
 * @author Codex
 * @since 2026/12/23
 */
@Mapper
public interface ArchiveImportDao {
    /** 根据唯一键核对已占用编码，尺码按组区分。 */
    List<String> occupied(@Param("type") BizOrderTypeEnum type, @Param("codes") Set<String> codes);

    /** 核对物料分类同级名称。 */
    List<String> siblings(@Param("names") Set<String> names);
}
