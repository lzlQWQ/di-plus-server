package com.diluxue.diplus.boot.module.business.partner.factory.service;

import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryTypeAddDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.dto.PartnerFactoryTypeUpdateDTO;
import com.diluxue.diplus.boot.module.business.partner.factory.domain.vo.PartnerFactoryTypeVO;

import java.util.Collection;
import java.util.List;

/**
 * 加工厂专管加工类型服务接口。
 *
 * <p>固定绑定专管字典目录 {@code partner_factory_type}，禁止调用方指定字典目录；
 * 维护动作通过锁行并核对提交的可见原值防止并发覆写，删除前核对 {@code partner_factory_type}
 * 全部有效加工厂引用（含停用档案与多选非首位）。</p>
 *
 * @author lzl
 * @since 2026/12/23
 */
public interface PartnerFactoryTypeService {

    /** 加工类型字段权限资源标识。 */
    String RESOURCE_FACTORY_TYPE = "partnerFactoryType";

    /**
     * 按排序号升序、创建时间与主键降序查询全部有效加工类型列表。
     *
     * @return 有序加工类型展示视图列表
     */
    List<PartnerFactoryTypeVO> queryList();

    /**
     * 在专管字典目录 {@code partner_factory_type} 下新增加工类型。
     *
     * @param input 经过字段权限过滤的新增请求参数
     * @return 新建加工类型主键 ID
     */
    Long create(PartnerFactoryTypeAddDTO input);

    /**
     * 锁定专管加工类型行、比对提交的可见原值并按字段权限更新差异字段。
     *
     * @param input 含主键、可见原值与待变更字段的编辑参数
     */
    void update(PartnerFactoryTypeUpdateDTO input);

    /**
     * 锁定专管加工类型行、比对提交的可见原值并在无有效加工厂引用时执行逻辑删除。
     *
     * @param input 仅含主键与可见原值的删除参数
     */
    void delete(PartnerFactoryTypeUpdateDTO input);

    /**
     * 按主键升序锁定并校验一组加工类型均属于专管有效字典项，供加工厂档案保存与移动类型在同事务复用。
     *
     * @param typeIds 待校验的加工类型主键集合
     * @return 按原输入顺序去重后的有效加工类型主键列表
     */
    List<Long> lockAndValidateTypeIds(Collection<Long> typeIds);
}
