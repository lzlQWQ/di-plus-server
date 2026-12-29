package com.diluxue.diplus.boot.module.business.basic.contract.service;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.SelectOptionVO;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.boot.module.business.basic.company.domain.entity.BasicCompanyEntity;
import com.diluxue.diplus.boot.module.business.basic.company.service.BasicCompanyService;
import com.diluxue.diplus.boot.module.business.basic.contract.dao.BasicContractPartyDao;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.dto.BasicContractPartyAddDTO;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.dto.BasicContractPartyQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.dto.BasicContractPartyUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.entity.BasicContractPartyEntity;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.vo.BasicContractPartyVO;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** 合同主体授权、建档及状态流转。 */
@Service
@RequiredArgsConstructor
public class BasicContractPartyService extends ServiceImpl<BasicContractPartyDao, BasicContractPartyEntity> {
    private final PageDesignService design;
    private final ContractAudit audit;
    private final FieldAccess fields;
    private final BizNoUtil numbers;
    private final UserService users;
    private final BasicCompanyService companies;

    /** 校验分页 -> 过滤动态列及范围 -> 批量裁剪关联键和人员信息。 */
    public PageResult<BasicContractPartyVO> queryPage(BasicContractPartyQueryDTO input) {
        // 仅接受可信列名和正数分页。
        check(input.getPageSize() > 0 && input.getPageNum() > 0, "分页参数无效");
        input.setSortItemList(null);
        var q = design.restrict(input.toWrapper(), "basicContractParty", input.getExtensionFilter());
        // 范围参与总数统计。
        Page<BasicContractPartyEntity> page = super.page(PageUtil.convert2PageQuery(input), q);
        return PageUtil.convert2PageResult(page, views(page.getRecords(), false));
    }

    /** 校验原单范围 -> 只返回授权内容。 */
    public BasicContractPartyVO queryDetail(Long id) {
        // 不通过响应区分无权和无记录。
        return views(List.of(read(id)), true).getFirst();
    }

    /** 批量映射 -> 裁剪无权来源 -> 读取允许展示的审计姓名。 */
    private List<BasicContractPartyVO> views(List<BasicContractPartyEntity> rows, boolean detail) {
        // 外键仅供已授权的来源选择器回显。
        var result = BeanUtil.copyList(rows, BasicContractPartyVO.class);
        for (var row : result) {
            if (!can("basic:company:query", "basicCompany", "name")) {
                row.setCompanyId(null);
                row.setSharedIds(null);
            }
        }
        // 只查当前页所需名称，历史停用保留原键和名称。
        var ownerIds = result.stream().map(BasicContractPartyVO::getCompanyId).filter(Objects::nonNull).toList();
        Map<Long, String> names = ownerIds.isEmpty() || !can("basic:company:query", "basicCompany", "name") || !fields.canView("basicContractParty", "companyId")
                ? Map.of() : companies.lambdaQuery().select(BasicCompanyEntity::getId, BasicCompanyEntity::getName)
                .in(BasicCompanyEntity::getId, ownerIds).list().stream()
                .collect(Collectors.toMap(BasicCompanyEntity::getId, BasicCompanyEntity::getName));
        result.forEach(row -> {
            if (row.getCompanyId() != null) {
                row.setCompanyName(names.get(row.getCompanyId()));
                if (row.getCompanyName() == null) row.setCompanyId(null);
            }
        });
        // 避免序列化人员主键。
        users.fillAuditNames(result, "basicContractParty", detail);
        design.fill("basicContractParty", result);
        return result;
    }

    /** 按主键和操作范围重读 -> 无权拒绝。 */
    private BasicContractPartyEntity read(Long id) {
        // 记录范围由服务端计算。
        var q = Wrappers.lambdaQuery(BasicContractPartyEntity.class).eq(BasicContractPartyEntity::getId, id);
        var row = super.getOne(q);
        check(row != null, "合同主体不存在或不可用");
        return row;
    }

    /** 先持锁核对版本 -> 读取当前值供字段合并。 */
    BasicContractPartyEntity lock(Long id, Integer version) {
        // 引用校验可不指定版本，更新调用由 DTO 强制校验版本。
        var current = baseMapper.lockVersion(id);
        check(current != null && (version == null || current.equals(version)), "合同主体已变化或不可用");
        return read(id);
    }

    /** 检查业务前置条件 -> 条件未满足时整单回滚。 */
    private static void check(boolean valid, String reason) {
        if (!valid) throw new BusinessException(UserErrorCode.PARAM_ERROR, reason);
    }

    /** 按来源查看权查询可选记录 -> 仅返回启用项的名称。 */
    public List<SelectOptionVO> queryOptions() {
        // 无名称权时不提供选项主键。
        if (!fields.canView("basicContractParty", "name")) return List.of();
        return super.lambdaQuery().select(BasicContractPartyEntity::getId, BasicContractPartyEntity::getName)
                .eq(BasicContractPartyEntity::getDisabledFlag, false)
                .orderByDesc(BasicContractPartyEntity::getCreateTime, BasicContractPartyEntity::getId).list().stream()
                .map(row -> new SelectOptionVO(row.getId(), row.getName())).toList();
    }

    /** 整理文本 -> 校验主从来源与状态 -> 校验已发布的字段规则。 */
    private void validate(BasicContractPartyEntity row, BasicContractPartyEntity old) {
        // 用户输入和原记录经字段权限合并后统一规范化。
        row.setName(StringUtils.stripToNull(row.getName()));
        row.setShortName(StringUtils.stripToNull(row.getShortName()));
        row.setNameEn(StringUtils.stripToNull(row.getNameEn()));
        row.setNameTw(StringUtils.stripToNull(row.getNameTw()));
        row.setNameVi(StringUtils.stripToNull(row.getNameVi()));
        row.setNameJa(StringUtils.stripToNull(row.getNameJa()));
        row.setLegalRepresentative(StringUtils.stripToNull(row.getLegalRepresentative()));
        row.setCompanyAddress(StringUtils.stripToNull(row.getCompanyAddress()));
        row.setLinkName(StringUtils.stripToNull(row.getLinkName()));
        row.setLinkTel(StringUtils.stripToNull(row.getLinkTel()));
        row.setRemark(StringUtils.stripToNull(row.getRemark()));
        // 校验来源身份和业务约束，异常由外层事务处理。
        requireCompany(row.getCompanyId());
        check(old == null || row.getCompanyId().equals(old.getCompanyId()), "已建档的合同主体不能更换所属公司");
        if (row.getDisabledFlag() == null) row.setDisabledFlag(false);
        design.validateRequired("basicContractParty", row, old);
    }

    /** 校验建档范围 -> 取号保存 -> 同事务写入动态字段和审计。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String create(BasicContractPartyAddDTO input) {
        // 同时要求原档可见和新增填写，避免撤销查看权后凭旧表单写入。
        if (input.getCompanyId() != null) check(fields.canView("basicContractParty", "companyId")
                && fields.canEdit("basicContractPartyCreate", "companyId"), "请检查所属公司新增权限");
        if (input.getName() != null) check(fields.canView("basicContractParty", "name")
                && fields.canEdit("basicContractPartyCreate", "name"), "请检查名称新增权限");
        if (input.getShortName() != null) check(fields.canView("basicContractParty", "shortName")
                && fields.canEdit("basicContractPartyCreate", "shortName"), "请检查简称新增权限");
        if (input.getNameEn() != null) check(fields.canView("basicContractParty", "nameEn")
                && fields.canEdit("basicContractPartyCreate", "nameEn"), "请检查英文名称新增权限");
        if (input.getNameTw() != null) check(fields.canView("basicContractParty", "nameTw")
                && fields.canEdit("basicContractPartyCreate", "nameTw"), "请检查繁体名称新增权限");
        if (input.getNameVi() != null) check(fields.canView("basicContractParty", "nameVi")
                && fields.canEdit("basicContractPartyCreate", "nameVi"), "请检查越南语名称新增权限");
        if (input.getNameJa() != null) check(fields.canView("basicContractParty", "nameJa")
                && fields.canEdit("basicContractPartyCreate", "nameJa"), "请检查日文名称新增权限");
        if (input.getLegalRepresentative() != null) check(fields.canView("basicContractParty", "legalRepresentative")
                && fields.canEdit("basicContractPartyCreate", "legalRepresentative"), "请检查法定代表人新增权限");
        if (input.getCompanyAddress() != null) check(fields.canView("basicContractParty", "companyAddress")
                && fields.canEdit("basicContractPartyCreate", "companyAddress"), "请检查公司地址新增权限");
        if (input.getLinkName() != null) check(fields.canView("basicContractParty", "linkName")
                && fields.canEdit("basicContractPartyCreate", "linkName"), "请检查联系人新增权限");
        if (input.getLinkTel() != null) check(fields.canView("basicContractParty", "linkTel")
                && fields.canEdit("basicContractPartyCreate", "linkTel"), "请检查联系电话新增权限");
        if (input.getDisabledFlag() != null) check(fields.canView("basicContractParty", "disabledFlag")
                && fields.canEdit("basicContractPartyCreate", "disabledFlag"), "请检查停用新增权限");
        if (input.getRemark() != null) check(fields.canView("basicContractParty", "remark")
                && fields.canEdit("basicContractPartyCreate", "remark"), "请检查备注新增权限");
        // 不允许指定编号和状态。
        var row = BeanUtil.copy(input, BasicContractPartyEntity.class);
        validate(row, null);
        // 单号统一由服务端发放，数据库再保证唯一性。
        RequestUtil.verifyCurrentSession();
        row.setNumber(numbers.generateOrderNo(BizOrderTypeEnum.BASIC_CONTRACT_PARTY));
        row.setVersion(0);
        try {
            check(super.save(row), "保存合同主体失败");
        } catch (DuplicateKeyException conflict) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "合同主体业务键重复，请检查后重试");
        }
        // 扩展字段失败回滚主记录。
        design.save("basicContractParty", row.getId(), input.getExtensions(), true);
        audit.record(DataChangeLogBusinessTypeEnum.BASIC_CONTRACT_PARTY_VALUE, row.getId(), "新增合同主体", 0, true);
        return row.getId().toString();
    }

    /** 锁定最新记录 -> 合并可改字段 -> 差异保存，未提交字段保留。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void update(BasicContractPartyUpdateDTO input) {
        // 不用裁剪后的展示对象做更新基线。
        var old = lock(input.getId(), input.getVersion());
        var merged = fields.merge(BeanUtil.copy(old, BasicContractPartyUpdateDTO.class), input);
        var row = BeanUtil.copy(merged, BasicContractPartyEntity.class);
        validate(row, old);
        // 只写实际发生变化的授权字段，显式清空保留为 NULL。
        var changes = Wrappers.lambdaUpdate(BasicContractPartyEntity.class);
        changes.set(!Objects.equals(old.getCompanyId(), row.getCompanyId()), BasicContractPartyEntity::getCompanyId, row.getCompanyId());
        changes.set(!Objects.equals(old.getName(), row.getName()), BasicContractPartyEntity::getName, row.getName());
        changes.set(!Objects.equals(old.getShortName(), row.getShortName()), BasicContractPartyEntity::getShortName, row.getShortName());
        changes.set(!Objects.equals(old.getNameEn(), row.getNameEn()), BasicContractPartyEntity::getNameEn, row.getNameEn());
        changes.set(!Objects.equals(old.getNameTw(), row.getNameTw()), BasicContractPartyEntity::getNameTw, row.getNameTw());
        changes.set(!Objects.equals(old.getNameVi(), row.getNameVi()), BasicContractPartyEntity::getNameVi, row.getNameVi());
        changes.set(!Objects.equals(old.getNameJa(), row.getNameJa()), BasicContractPartyEntity::getNameJa, row.getNameJa());
        changes.set(!Objects.equals(old.getLegalRepresentative(), row.getLegalRepresentative()), BasicContractPartyEntity::getLegalRepresentative, row.getLegalRepresentative());
        changes.set(!Objects.equals(old.getCompanyAddress(), row.getCompanyAddress()), BasicContractPartyEntity::getCompanyAddress, row.getCompanyAddress());
        changes.set(!Objects.equals(old.getLinkName(), row.getLinkName()), BasicContractPartyEntity::getLinkName, row.getLinkName());
        changes.set(!Objects.equals(old.getLinkTel(), row.getLinkTel()), BasicContractPartyEntity::getLinkTel, row.getLinkTel());
        changes.set(!Objects.equals(old.getDisabledFlag(), row.getDisabledFlag()), BasicContractPartyEntity::getDisabledFlag, row.getDisabledFlag());
        changes.set(!Objects.equals(old.getRemark(), row.getRemark()), BasicContractPartyEntity::getRemark, row.getRemark());
        // 扩展单独变化时同样递增版本。
        boolean dynamic = input.getExtensions() != null && design.save("basicContractParty", old.getId(), input.getExtensions(), false);
        if (!dynamic && StringUtils.isBlank(changes.getSqlSet())) return;
        persist(old, changes, "修改合同主体");
    }

    /** 在相同数据范围内按旧版本更新 -> 审计成功操作。 */
    private void persist(BasicContractPartyEntity old, LambdaUpdateWrapper<BasicContractPartyEntity> changes, String operation) {
        // 框架负责版本条件与自增。
        var patch = new BasicContractPartyEntity();
        patch.setVersion(old.getVersion());
        changes.eq(BasicContractPartyEntity::getId, old.getId());
        RequestUtil.verifyCurrentSession();
        try {
            check(super.update(patch, changes), "记录已变化，请刷新");
        } catch (DuplicateKeyException conflict) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "合同主体业务键重复，请检查");
        }
        // 审计事件跟随外层事务。
        audit.record(DataChangeLogBusinessTypeEnum.BASIC_CONTRACT_PARTY_VALUE, old.getId(), operation, old.getVersion(), false);
    }

    /** 依执行人真实权限和来源字段判断，不相信来自表单的来源名称。 */
    boolean can(String permission, String resource, String key) {
        // 独立应用与网页均复核当前身份。
        var user = RequestUtil.getRequestUser();
        if (user == null || !fields.canView(resource, key)) return false;
        if (Boolean.TRUE.equals(user.getAdministratorFlag())) return true;
        var grants = RequestUtil.getUserPermission();
        return grants != null && grants.getPermissionList() != null && grants.getPermissionList().contains(permission);
    }

    /** 核对公司档案权限 -> 验证所有被选择的公司启用状态。 */
    private void requireCompany(Long id) {
        // 所属和共享公司均使用同一档案，并非外部租户。
        check(can("basic:company:query", "basicCompany", "name") && companies.lambdaQuery()
                .eq(BasicCompanyEntity::getId, id).eq(BasicCompanyEntity::getDisabledFlag, false).exists(), "公司不可用");
    }

    /** 锁定主体 -> 核对主体归属或共享关系 -> 返回可引用主体。 */
    BasicContractPartyEntity requireParty(Long id, Long company) {
        // 关联字段的授权不替代来源的名称权限。
        check(can("basic:contractParty:query", "basicContractParty", "name"), "无权读取合同主体");
        var party = lock(id, null);
        check(!party.getDisabledFlag(), "合同主体已停用");
        requireCompany(party.getCompanyId());
        if (company != null && !company.equals(party.getCompanyId())) {
            // 不按公司名称猜测，必须明确指定了使用公司。
            check(fields.canView("basicContractParty", "sharedIds") && party.getSharedIds() != null
                    && party.getSharedIds().contains(company.toString()), "合同主体未共享给当前公司");
            requireCompany(company);
        } else {
            check(fields.canView("basicContractParty", "companyId"), "无权读取所属公司");
        }
        return party;
    }

    /** 锁定主体 -> 校验共享操作及目标公司 -> 仅写共享差异。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void share(BasicContractPartyUpdateDTO.Action input) {
        // 普通更新不能夹带共享列表。
        fields.requireEdit("basicContractParty", "sharedIds");
        var old = lock(input.getId(), input.getVersion());
        check(can("basic:company:query", "basicCompany", "name")
                && fields.canView("basicContractParty", "companyId"), "无共享公司查看权");
        var ids = input.getSharedIds().stream().sorted().distinct().toList();
        check(!ids.contains(old.getCompanyId().toString()) && ids.size() == input.getSharedIds().size(),
                "请移除所属公司或重复的公司");
        if (!ids.isEmpty()) {
            // 共享只能引用本系统已启用的公司。
            check(!old.getDisabledFlag() && companies.lambdaQuery().in(BasicCompanyEntity::getId, ids.stream().map(Long::valueOf).toList())
                    .eq(BasicCompanyEntity::getDisabledFlag, false).count() == ids.size(), "主体或目标公司不可用");
        }
        if (Objects.equals(ids, old.getSharedIds()) || ids.isEmpty() && old.getSharedIds() == null) return;
        // 使用类型处理器保存强类型主键数组。
        var changes = Wrappers.lambdaUpdate(BasicContractPartyEntity.class)
                .set(BasicContractPartyEntity::getSharedIds, ids, "typeHandler=com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler");
        persist(old, changes, "调整合同主体共享公司");
    }
}
