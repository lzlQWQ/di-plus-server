package com.diluxue.diplus.boot.module.business.srm.profile.service;

import java.util.List;
import com.baomidou.mybatisplus.extension.service.IService;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.boot.module.business.partner.supplier.domain.vo.PartnerSupplierVO;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.dto.ProfileAddDTO;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.dto.ProfileAdmissionDTO;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.dto.ProfileUpdateDTO;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.dto.ProfileQueryDTO;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.dto.ProfileChangeQueryDTO;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.vo.ProfileVO;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.vo.ProfileChangeVO;
import com.diluxue.diplus.boot.module.business.srm.profile.domain.entity.ProfileEntity;

/**
 * 公司共享供方扩展及按申请部门、创建人、分派人控制的审批记录。
 * @author DiPlus
 * @since 2026/12/29
 */
public interface ProfileService extends IService<ProfileEntity> {
    /** 仅为服务端已读取的供应商详情补齐准入状态和供货类型变更入口，不附带申请或清退信息。 */
    void fillSupplierAdmission(PartnerSupplierVO detail);

    /** 外部准入仅初始化本地供货分类与组合，不建立虚假本地申请或审批记录。 */
    void initializeExternal(Long archiveId, Integer supplierType, List<Long> categoryIds, Long primaryCategoryId, Long ownerId);

    /** 查询供方准入档案。按身份和记录范围返回授权字段。 */
    PageResult<ProfileVO> queryPage(ProfileQueryDTO query);

    /** 查看供方资料及影响范围。按身份和记录范围返回授权字段。 */
    ProfileVO queryDetail(Long id, Integer archiveType);

    /** 查询准入与变更申请。按身份和记录范围返回授权字段。 */
    PageResult<ProfileChangeVO> queryChangePage(ProfileChangeQueryDTO query);

    /** 查看申请前后对比。按身份和记录范围返回授权字段。 */
    ProfileChangeVO queryChange(Long id);

    /** 发起供方准入。校验版本和权限，失败整笔回滚。 */
    Long createAdmission(ProfileAdmissionDTO input);

    /** 发起资料变更。校验版本和权限，失败整笔回滚。 */
    Long createChange(ProfileAddDTO input);

    /** 发起整档启停或清退。校验版本和权限，失败整笔回滚。 */
    Long createStatus(ProfileAddDTO input);

    /** 总监审批档案申请。校验版本和权限，失败整笔回滚。 */
    void updateDecision(ProfileUpdateDTO input);

    /** 财务复核票据资料。校验版本和权限，失败整笔回滚。 */
    void updateFinance(ProfileUpdateDTO input);

    /** 撤回本人档案申请。校验版本和权限，失败整笔回滚。 */
    void updateWithdrawal(ProfileUpdateDTO input);

    /** 修改准入动态资料。校验版本和权限，失败整笔回滚。 */
    void update(ProfileUpdateDTO input);

    /** 私有证照访问。已绑定时复核原档及申请记录，拒绝越权访问，未绑定返回 false。 */
    boolean checkFile(Long fileId);
}
