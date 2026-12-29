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
import com.diluxue.diplus.boot.module.business.basic.contract.dao.BasicContractTitleDao;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.dto.BasicContractTitleAddDTO;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.dto.BasicContractTitleQueryDTO;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.dto.BasicContractTitleUpdateDTO;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.entity.BasicContractPartyEntity;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.entity.BasicContractTitleEntity;
import com.diluxue.diplus.boot.module.business.basic.contract.domain.vo.BasicContractTitleVO;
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

/** 合同抬头授权、建档及状态流转。 */
@Service
@RequiredArgsConstructor
public class BasicContractTitleService extends ServiceImpl<BasicContractTitleDao, BasicContractTitleEntity> {
    private final PageDesignService design;
    private final ContractAudit audit;
    private final FieldAccess fields;
    private final BizNoUtil numbers;
    private final UserService users;
    private final BasicContractPartyService parties;

    /** 校验分页 -> 过滤动态列及范围 -> 批量裁剪关联键和人员信息。 */
    public PageResult<BasicContractTitleVO> queryPage(BasicContractTitleQueryDTO input) {
        // 仅接受可信列名和正数分页。
        check(input.getPageSize() > 0 && input.getPageNum() > 0, "分页参数无效");
        input.setSortItemList(null);
        var q = design.restrict(input.toWrapper(), "basicContractTitle", input.getExtensionFilter());
        // 范围参与总数统计。
        Page<BasicContractTitleEntity> page = super.page(PageUtil.convert2PageQuery(input), q);
        return PageUtil.convert2PageResult(page, views(page.getRecords(), false));
    }

    /** 校验原单范围 -> 只返回授权内容。 */
    public BasicContractTitleVO queryDetail(Long id) {
        // 不通过响应区分无权和无记录。
        return views(List.of(read(id)), true).getFirst();
    }

    /** 批量映射 -> 裁剪无权来源 -> 读取允许展示的审计姓名。 */
    private List<BasicContractTitleVO> views(List<BasicContractTitleEntity> rows, boolean detail) {
        // 外键仅供已授权的来源选择器回显。
        var result = BeanUtil.copyList(rows, BasicContractTitleVO.class);
        for (var row : result) {
            if (!parties.can("basic:contractParty:query", "basicContractParty", "name")) row.setPartyId(null);
        }
        // 只查当前页所需名称，历史停用保留原键和名称。
        var ownerIds = result.stream().map(BasicContractTitleVO::getPartyId).filter(Objects::nonNull).toList();
        Map<Long, String> names = ownerIds.isEmpty() || !parties.can("basic:contractParty:query", "basicContractParty", "name") || !fields.canView("basicContractTitle", "partyId")
                ? Map.of() : parties.lambdaQuery().select(BasicContractPartyEntity::getId, BasicContractPartyEntity::getName)
                .in(BasicContractPartyEntity::getId, ownerIds).list().stream()
                .collect(Collectors.toMap(BasicContractPartyEntity::getId, BasicContractPartyEntity::getName));
        result.forEach(row -> {
            if (row.getPartyId() != null) {
                row.setPartyName(names.get(row.getPartyId()));
                if (row.getPartyName() == null) row.setPartyId(null);
            }
        });
        // 避免序列化人员主键。
        users.fillAuditNames(result, "basicContractTitle", detail);
        design.fill("basicContractTitle", result);
        return result;
    }

    /** 按主键和操作范围重读 -> 无权拒绝。 */
    private BasicContractTitleEntity read(Long id) {
        // 记录范围由服务端计算。
        var q = Wrappers.lambdaQuery(BasicContractTitleEntity.class).eq(BasicContractTitleEntity::getId, id);
        var row = super.getOne(q);
        check(row != null, "合同抬头不存在或不可用");
        return row;
    }

    /** 先持锁核对版本 -> 读取当前值供字段合并。 */
    BasicContractTitleEntity lock(Long id, Integer version) {
        // 引用校验可不指定版本，更新调用由 DTO 强制校验版本。
        var current = baseMapper.lockVersion(id);
        check(current != null && (version == null || current.equals(version)), "合同抬头已变化或不可用");
        return read(id);
    }

    /** 检查业务前置条件 -> 条件未满足时整单回滚。 */
    private static void check(boolean valid, String reason) {
        if (!valid) throw new BusinessException(UserErrorCode.PARAM_ERROR, reason);
    }

    /** 按来源查看权查询可选记录 -> 仅返回启用项的名称。 */
    public List<SelectOptionVO> queryOptions() {
        // 无名称权时不提供选项主键。
        if (!fields.canView("basicContractTitle", "name")) return List.of();
        return super.lambdaQuery().select(BasicContractTitleEntity::getId, BasicContractTitleEntity::getName)
                .eq(BasicContractTitleEntity::getDisabledFlag, false)
                .orderByDesc(BasicContractTitleEntity::getCreateTime, BasicContractTitleEntity::getId).list().stream()
                .map(row -> new SelectOptionVO(row.getId(), row.getName())).toList();
    }

    /** 整理文本 -> 校验主从来源与状态 -> 校验已发布的字段规则。 */
    private void validate(BasicContractTitleEntity row, BasicContractTitleEntity old) {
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
        row.setTaxNo(StringUtils.stripToNull(row.getTaxNo()));
        row.setBankName(StringUtils.stripToNull(row.getBankName()));
        row.setBankAccount(StringUtils.stripToNull(row.getBankAccount()));
        row.setRemark(StringUtils.stripToNull(row.getRemark()));
        // 校验来源身份和业务约束，异常由外层事务处理。
        parties.requireParty(row.getPartyId(), null);
        check(old == null || row.getPartyId().equals(old.getPartyId()), "已建档的抬头不能更换主体");
        if (row.getDisabledFlag() == null) row.setDisabledFlag(false);
        design.validateRequired("basicContractTitle", row, old);
    }

    /** 校验建档范围 -> 取号保存 -> 同事务写入动态字段和审计。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public String create(BasicContractTitleAddDTO input) {
        // 同时要求原档可见和新增填写，避免撤销查看权后凭旧表单写入。
        if (input.getPartyId() != null) check(fields.canView("basicContractTitle", "partyId")
                && fields.canEdit("basicContractTitleCreate", "partyId"), "请检查合同主体新增权限");
        if (input.getName() != null) check(fields.canView("basicContractTitle", "name")
                && fields.canEdit("basicContractTitleCreate", "name"), "请检查名称新增权限");
        if (input.getShortName() != null) check(fields.canView("basicContractTitle", "shortName")
                && fields.canEdit("basicContractTitleCreate", "shortName"), "请检查简称新增权限");
        if (input.getNameEn() != null) check(fields.canView("basicContractTitle", "nameEn")
                && fields.canEdit("basicContractTitleCreate", "nameEn"), "请检查英文名称新增权限");
        if (input.getNameTw() != null) check(fields.canView("basicContractTitle", "nameTw")
                && fields.canEdit("basicContractTitleCreate", "nameTw"), "请检查繁体名称新增权限");
        if (input.getNameVi() != null) check(fields.canView("basicContractTitle", "nameVi")
                && fields.canEdit("basicContractTitleCreate", "nameVi"), "请检查越南语名称新增权限");
        if (input.getNameJa() != null) check(fields.canView("basicContractTitle", "nameJa")
                && fields.canEdit("basicContractTitleCreate", "nameJa"), "请检查日文名称新增权限");
        if (input.getLegalRepresentative() != null) check(fields.canView("basicContractTitle", "legalRepresentative")
                && fields.canEdit("basicContractTitleCreate", "legalRepresentative"), "请检查法定代表人新增权限");
        if (input.getCompanyAddress() != null) check(fields.canView("basicContractTitle", "companyAddress")
                && fields.canEdit("basicContractTitleCreate", "companyAddress"), "请检查公司地址新增权限");
        if (input.getLinkName() != null) check(fields.canView("basicContractTitle", "linkName")
                && fields.canEdit("basicContractTitleCreate", "linkName"), "请检查联系人新增权限");
        if (input.getLinkTel() != null) check(fields.canView("basicContractTitle", "linkTel")
                && fields.canEdit("basicContractTitleCreate", "linkTel"), "请检查联系电话新增权限");
        if (input.getDisabledFlag() != null) check(fields.canView("basicContractTitle", "disabledFlag")
                && fields.canEdit("basicContractTitleCreate", "disabledFlag"), "请检查停用新增权限");
        if (input.getTaxNo() != null) check(fields.canView("basicContractTitle", "taxNo")
                && fields.canEdit("basicContractTitleCreate", "taxNo"), "请检查税号新增权限");
        if (input.getBankName() != null) check(fields.canView("basicContractTitle", "bankName")
                && fields.canEdit("basicContractTitleCreate", "bankName"), "请检查开户银行新增权限");
        if (input.getBankAccount() != null) check(fields.canView("basicContractTitle", "bankAccount")
                && fields.canEdit("basicContractTitleCreate", "bankAccount"), "请检查银行账号新增权限");
        if (input.getRemark() != null) check(fields.canView("basicContractTitle", "remark")
                && fields.canEdit("basicContractTitleCreate", "remark"), "请检查备注新增权限");
        // 不允许指定编号和状态。
        var row = BeanUtil.copy(input, BasicContractTitleEntity.class);
        validate(row, null);
        // 单号统一由服务端发放，数据库再保证唯一性。
        RequestUtil.verifyCurrentSession();
        row.setNumber(numbers.generateOrderNo(BizOrderTypeEnum.BASIC_CONTRACT_TITLE));
        row.setVersion(0);
        try {
            check(super.save(row), "保存合同抬头失败");
        } catch (DuplicateKeyException conflict) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "合同抬头业务键重复，请检查后重试");
        }
        // 扩展字段失败回滚主记录。
        design.save("basicContractTitle", row.getId(), input.getExtensions(), true);
        audit.record(DataChangeLogBusinessTypeEnum.BASIC_CONTRACT_TITLE_VALUE, row.getId(), "新增合同抬头", 0, true);
        return row.getId().toString();
    }

    /** 锁定最新记录 -> 合并可改字段 -> 差异保存，未提交字段保留。 */
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public void update(BasicContractTitleUpdateDTO input) {
        // 不用裁剪后的展示对象做更新基线。
        var old = lock(input.getId(), input.getVersion());
        var merged = fields.merge(BeanUtil.copy(old, BasicContractTitleUpdateDTO.class), input);
        var row = BeanUtil.copy(merged, BasicContractTitleEntity.class);
        validate(row, old);
        // 只写实际发生变化的授权字段，显式清空保留为 NULL。
        var changes = Wrappers.lambdaUpdate(BasicContractTitleEntity.class);
        changes.set(!Objects.equals(old.getPartyId(), row.getPartyId()), BasicContractTitleEntity::getPartyId, row.getPartyId());
        changes.set(!Objects.equals(old.getName(), row.getName()), BasicContractTitleEntity::getName, row.getName());
        changes.set(!Objects.equals(old.getShortName(), row.getShortName()), BasicContractTitleEntity::getShortName, row.getShortName());
        changes.set(!Objects.equals(old.getNameEn(), row.getNameEn()), BasicContractTitleEntity::getNameEn, row.getNameEn());
        changes.set(!Objects.equals(old.getNameTw(), row.getNameTw()), BasicContractTitleEntity::getNameTw, row.getNameTw());
        changes.set(!Objects.equals(old.getNameVi(), row.getNameVi()), BasicContractTitleEntity::getNameVi, row.getNameVi());
        changes.set(!Objects.equals(old.getNameJa(), row.getNameJa()), BasicContractTitleEntity::getNameJa, row.getNameJa());
        changes.set(!Objects.equals(old.getLegalRepresentative(), row.getLegalRepresentative()), BasicContractTitleEntity::getLegalRepresentative, row.getLegalRepresentative());
        changes.set(!Objects.equals(old.getCompanyAddress(), row.getCompanyAddress()), BasicContractTitleEntity::getCompanyAddress, row.getCompanyAddress());
        changes.set(!Objects.equals(old.getLinkName(), row.getLinkName()), BasicContractTitleEntity::getLinkName, row.getLinkName());
        changes.set(!Objects.equals(old.getLinkTel(), row.getLinkTel()), BasicContractTitleEntity::getLinkTel, row.getLinkTel());
        changes.set(!Objects.equals(old.getDisabledFlag(), row.getDisabledFlag()), BasicContractTitleEntity::getDisabledFlag, row.getDisabledFlag());
        changes.set(!Objects.equals(old.getTaxNo(), row.getTaxNo()), BasicContractTitleEntity::getTaxNo, row.getTaxNo());
        changes.set(!Objects.equals(old.getBankName(), row.getBankName()), BasicContractTitleEntity::getBankName, row.getBankName());
        changes.set(!Objects.equals(old.getBankAccount(), row.getBankAccount()), BasicContractTitleEntity::getBankAccount, row.getBankAccount());
        changes.set(!Objects.equals(old.getRemark(), row.getRemark()), BasicContractTitleEntity::getRemark, row.getRemark());
        // 扩展单独变化时同样递增版本。
        boolean dynamic = input.getExtensions() != null && design.save("basicContractTitle", old.getId(), input.getExtensions(), false);
        if (!dynamic && StringUtils.isBlank(changes.getSqlSet())) return;
        persist(old, changes, "修改合同抬头");
    }

    /** 在相同数据范围内按旧版本更新 -> 审计成功操作。 */
    private void persist(BasicContractTitleEntity old, LambdaUpdateWrapper<BasicContractTitleEntity> changes, String operation) {
        // 框架负责版本条件与自增。
        var patch = new BasicContractTitleEntity();
        patch.setVersion(old.getVersion());
        changes.eq(BasicContractTitleEntity::getId, old.getId());
        RequestUtil.verifyCurrentSession();
        try {
            check(super.update(patch, changes), "记录已变化，请刷新");
        } catch (DuplicateKeyException conflict) {
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "合同抬头业务键重复，请检查");
        }
        // 审计事件跟随外层事务。
        audit.record(DataChangeLogBusinessTypeEnum.BASIC_CONTRACT_TITLE_VALUE, old.getId(), operation, old.getVersion(), false);
    }

    /** 采购引用 -> 锁定抬头及所属主体 -> 核对订单公司共享关系。 */
    public BasicContractTitleEntity forOrder(Long id, Long company) {
        // 只把抬头名称映射到原采购单，银行资料仍在独立档案授权。
        check(company != null && parties.can("basic:contractTitle:query", "basicContractTitle", "name")
                && fields.canView("basicContractTitle", "partyId"), "请选择公司并检查合同抬头权限");
        var title = lock(id, null);
        check(!title.getDisabledFlag(), "合同抬头已停用");
        parties.requireParty(title.getPartyId(), company);
        return title;
    }
}
