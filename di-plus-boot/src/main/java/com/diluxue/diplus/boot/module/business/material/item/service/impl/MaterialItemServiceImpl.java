package com.diluxue.diplus.boot.module.business.material.item.service.impl;

import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.base.common.util.DateUtil;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialSupplierHistoryDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialSupplierHistoryEntity;
import com.diluxue.diplus.boot.module.business.partner.archive.domain.entity.PartnerArchiveEntity;
import com.diluxue.diplus.boot.module.business.srm.selection.service.SrmSelectionService;
import com.diluxue.diplus.boot.module.business.srm.rules.constant.SrmSwitchEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.constant.PartnerArchiveEnum;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import jakarta.annotation.Resource;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialBarcodeDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialBarcodeEntity;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductMaterialService;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import java.math.BigDecimal;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.boot.module.business.material.conversion.service.MaterialConversionService.Ratio;
import com.diluxue.diplus.boot.module.business.material.conversion.service.MaterialConversionService.AuxiliaryInput;
import com.diluxue.diplus.boot.module.business.material.item.service.MaterialItemImporter;
import com.diluxue.diplus.boot.module.business.material.item.service.MaterialItemLinks;
import com.diluxue.diplus.boot.module.business.material.item.domain.dto.MaterialBatchDTO;
import com.diluxue.diplus.boot.module.business.material.item.service.MaterialItemDetails;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import org.springframework.beans.factory.ObjectProvider;
import com.diluxue.diplus.base.common.enumeration.BizOrderTypeEnum;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.common.json.annotation.SerializeAsString;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.boot.module.business.basic.warehouse.dao.BasicWarehouseDao;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.module.support.file.domain.entity.FileEntity;
import com.diluxue.diplus.base.module.support.file.service.FileService;
import com.diluxue.diplus.boot.module.business.material.category.service.MaterialCategoryService;
import com.diluxue.diplus.boot.module.business.material.control.dao.MaterialOverageControlDao;
import com.diluxue.diplus.boot.module.business.material.conversion.service.MaterialConversionService;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.dto.MaterialItemAddDTO;
import com.diluxue.diplus.boot.module.business.material.item.domain.dto.MaterialItemUpdateDTO;
import com.diluxue.diplus.boot.module.business.material.item.domain.dto.query.MaterialItemQueryDTO;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.material.item.domain.vo.MaterialItemVO;
import com.diluxue.diplus.boot.module.business.material.item.service.MaterialItemService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import java.util.HashMap;
import java.util.stream.Collectors;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemLocationEntity;
import com.diluxue.diplus.boot.module.business.material.item.domain.bo.MaterialItemParts;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.math.NumberUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 面辅料档案服务，统一校验记录范围、字段授权和档案版本。
 *
 * @author Codex
 * @since 2026/12/23
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MaterialItemServiceImpl extends ServiceImpl<MaterialItemDao, MaterialItemEntity> implements MaterialItemService {
    @Resource
    private PageDesignService pageDesign;

    @Resource
    private MaterialItemLinks links;

    @Resource
    private UserService auditUsers;

    @Resource
    private BasicWarehouseDao warehouses;

    /** 先锁固定根，防止检查引用期间库位移动或新增关联。 */
    private void lockWarehouseRoot() {
        check(warehouses.lockRoot() != null, "仓库根节点不存在");
    }


    @Resource
    private PartnerArchiveService partnerArchives;
    @Resource
    private SrmSelectionService selection;
    @Resource
    private MaterialSupplierHistoryDao supplierHistory;

    /** 供应商主档及规范类别是不同的开放操作，分别核对应用授权。 */
    private static final String SUPPLIER_PAGE = "GET /openapi/partner/supplier/page";
    /** 规范库使用经过授权的目录映射。 */
    private static final String DIRECTORY_PAGE = "GET /openapi/srm/directory/page";
    /** 列表按物料图片排序展示正背两张，详情保留全部图。 */
    private static final int PREVIEW_SIDES = 2;

    private final FieldAccess fields;
    private final MaterialItemDetails details;
    private final ObjectProvider<MaterialItemService> audited;
    private final MaterialCategoryService categories;
    private final BizNoUtil numbers;
    private final MaterialConversionService conversions;
    private final FileService files;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;
    private final MaterialOverageControlDao materialOverageControlDao;

    /** 待审申请锁定原档案，防止普通更新或批量迁移绕过审核。 */
    private static final String PENDING = "PENDING";
    /** 最近一次审核已写入，允许在未发生后续变更时撤审。 */
    private static final String APPROVED = "APPROVED";
    /** 撤销申请或审核后的历史状态。 */
    private static final String REVOKED = "REVOKED";

    @Resource
    private MaterialBarcodeDao barcodes;
    @Resource
    private ObjectProvider<ProductMaterialService> productMaterials;

    /** 物料档案与库存入口均以真实来源类型复核，不能混用面、辅料授权。 */
    private void requireBarcodeAccess(MaterialArchive archive) {
        check(StpAdminUtil.hasPermission(archive.permission + "query")
                && fields.canView(archive.resource, "barcodes") && fields.canView(archive.resource, "colors")
                && fields.canView(archive.resource, "specifications"), "无权查看物料规格条码");
    }

    /** 只在父档案已授权的入口读取，不使用条码反查未授权物料。 */
    private List<MaterialBarcodeEntity> barcodeRows(Long id) {
        return barcodes.selectList(Wrappers.lambdaQuery(MaterialBarcodeEntity.class)
                .eq(MaterialBarcodeEntity::getMaterialId, id)
                .orderByDesc(MaterialBarcodeEntity::getCreateTime, MaterialBarcodeEntity::getId));
    }

    /** 来源记录范围使用可操作范围，停用档案与无权档案均拒绝。 */
    @Override
    public List<MaterialBatchDTO.Barcode> queryBarcodes(Long id, MaterialArchive archive) {
        // 列与记录都满足才能返回包含色号和规格的条码。
        requireBarcodeAccess(archive);
        var query = super.lambdaQuery().eq(MaterialItemEntity::getId, id)
                .eq(MaterialItemEntity::getAccessoryFlag, archive.accessory()).eq(MaterialItemEntity::getDisabledFlag, false);
        check(scopes.query(query, archive.scope, MaterialItemEntity::getDepartmentId).exists(), "物料不可用或无权查看");
        return BeanUtil.copyList(barcodeRows(id), MaterialBatchDTO.Barcode.class);
    }

    /** 空维度只生成一个无色或无规格的组合，绝不省略整件物料。 */
    private static List<String> dimension(List<String> values) {
        return values == null || values.isEmpty() ? List.of("") : values;
    }

    /** 按两个独立维度去重，色号和规格可以包含分隔符。返回尚未分配条码的新行。 */
    static List<MaterialBarcodeEntity> missingCodes(MaterialItemEntity row, List<MaterialBarcodeEntity> issued) {
        // 字段对直接作为键，防止拼接歧义。
        var existing = issued.stream().map(code -> List.of(code.getColorCode(), code.getSpec())).collect(Collectors.toSet());
        var missing = new java.util.ArrayList<MaterialBarcodeEntity>();
        var colors = colorDimension(row);
        check(colors.stream().distinct().count() == colors.size(), "同一色号对应多个颜色，不能生成条码，请核对");
        for (String color : colors) {
            for (String spec : dimension(row.getSpecifications())) {
                if (!existing.add(List.of(color, spec))) continue;
                // 发码维度完全由服务端读取，不接受请求传入自定义组合。
                var next = new MaterialBarcodeEntity();
                next.setMaterialId(row.getId());
                next.setColorCode(color);
                next.setSpec(spec);
                missing.add(next);
            }
        }
        return missing;
    }

    /** 只存色号的条码无法表示没有色号的颜色行。 */
    private static List<String> colorDimension(MaterialItemEntity row) {
        if (row.getColors() == null || row.getColors().isEmpty()) return List.of("");
        var colors = row.getColors().stream().map(MaterialItemParts.Color::getCode).toList();
        check(colors.stream().noneMatch(StringUtils::isBlank), "颜色缺少色号，无法确定条码对应的颜色");
        return colors;
    }

    /** 已发码的维度可能被库存引用。拒绝删除、改名和把无维度条码解释成有维度条码。 */
    static void verifyIssuedCodes(MaterialItemEntity row, List<MaterialBarcodeEntity> issued) {
        if (issued.isEmpty()) return;
        var colors = colorDimension(row);
        var specs = dimension(row.getSpecifications());
        check(issued.stream().allMatch(code -> java.util.Collections.frequency(colors, code.getColorCode()) == 1
                        && specs.contains(code.getSpec())), "已发码的色号、规格不可移除或改名，色号须唯一对应颜色");
    }

    /** 合并来源只保留历史，待审时只能审核或撤销。 */
    private static void requireMutable(MaterialItemEntity row) {
        check(row.getMergedIntoId() == null && !PENDING.equals(row.getChangeState()), "已合并或待审核的档案不能修改");
    }

    /** 生成规格条码。锁定所属档案，字段与来源校验失败时回滚全部写入。 */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.MATERIAL_ITEM_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].id", operation = "生成规格条码")
    public void generateBarcodes(MaterialBatchDTO.Target input) {
        // 同一物料串行补码，同一组合的数据库唯一键兜底。
        requireBarcodeAccess(MaterialArchive.current());
        var row = lock(input.getId(), input.getVersion());
        requireMutable(row);
        check(!row.getDisabledFlag(), "停用物料不能发码");
        var missing = missingCodes(row, barcodeRows(row.getId()));
        if (missing.isEmpty()) return;
        // 先分配整批号码，再在同一事务中保存明细和主版本。
        var codes = numbers.generateOrderNos(BizOrderTypeEnum.MATERIAL_BARCODE, missing.size()).iterator();
        missing.forEach(entry -> entry.setBarcode(codes.next()));
        var results = barcodes.insert(missing);
        check(results.stream().mapToInt(result -> result.getUpdateCounts().length).sum() == missing.size(), "条码写入不完整");
        persist(row, new MaterialItemEntity(), Wrappers.lambdaUpdate(MaterialItemEntity.class)
                .eq(MaterialItemEntity::getId, row.getId()).set(MaterialItemEntity::getDisabledFlag, false));
    }

    /** 申请必须能读拟变更字段和原因，且具备对应原字段的修改权。审核人须能核实相同来源。 */
    private void verifyChange(String name, Long categoryId, boolean creating) {
        var resource = MaterialArchive.current().resource;
        check(fields.canView(resource, "changeState") && fields.canView(resource, "changeReason"), "缺少变更状态或原因查看权");
        if (creating) fields.requireEdit(resource + "Create", "changeReason");
        if (name != null) {
            // 名称不能借申请绕过原档字段权限。
            fields.requireEdit(resource, "name");
            check(fields.canView(resource, "name") && fields.canView(resource, "changeName"), "无权查看拟变更名称");
            if (creating) fields.requireEdit(resource + "Create", "changeName");
        }
        if (categoryId != null) {
            // 分类复核级别与原批量迁移一致。
            fields.requireEdit(resource, "categoryId");
            check(fields.canView(resource, "categoryId") && fields.canView(resource, "changeCategoryId") && canReadCategory()
                    && StpAdminUtil.hasPermission(MaterialArchive.current().permission + "move"), "缺少分类查看或移动权限");
            if (creating) fields.requireEdit(resource + "Create", "changeCategoryId");
            categories.active(categoryId);
            check(Boolean.valueOf(MaterialArchive.current().accessory()).equals(super.baseMapper.categoryAccessory(categoryId)),
                    "不能跨面料、辅料变更分类");
        }
    }

    /** 来源可见列至少包含可辨认的名称或编码。 */
    private boolean canReadCategory() {
        return StpAdminUtil.hasPermission("material:category:query")
                && (fields.canView("materialCategory", "name") || fields.canView("materialCategory", "code"));
    }

    /** 提交变更申请。锁定所属档案，字段与来源校验失败时回滚全部写入。 */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.MATERIAL_ITEM_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].id", operation = "提交变更申请")
    public void applyChange(MaterialBatchDTO.Change input) {
        // 只保留申请中的差异，禁止用空申请覆盖上次审核记录。
        var row = lock(input.getId(), input.getVersion());
        check(!row.getDisabledFlag() && row.getMergedIntoId() == null, "停用或已合并物料不能提交申请");
        String name = StringUtils.stripToNull(input.getChangeName());
        Long category = input.getChangeCategoryId();
        // 再次提交待审申请时，未提交的拟变更列保留原值，不能清空无权列。
        if (PENDING.equals(row.getChangeState())) {
            var archive = MaterialArchive.current();
            check(StpAdminUtil.hasPermission(archive.permission + "update"), "缺少档案修改权限");
            fields.requireEdit(archive.resource, "changeReason");
            if (name != null) fields.requireEdit(archive.resource, "changeName");
            else name = row.getChangeName();
            if (category != null) fields.requireEdit(archive.resource, "changeCategoryId");
            else category = row.getChangeCategoryId();
            verifyChange(name, category, false);
            check(!Objects.equals(name, row.getChangeName()) || !Objects.equals(category, row.getChangeCategoryId())
                    || !input.getChangeReason().strip().equals(row.getChangeReason()), "申请内容未变化");
        } else {
            verifyChange(name, category, true);
        }
        check(name != null || category != null, "请指定新名称或新分类");
        check((name == null || !row.getName().equals(name)) && (category == null || !category.equals(row.getCategoryId())),
                "拟变更值与原值相同");
        if (category != null) {
            // 申请时先校验目标分类与当前主供方，避免提交不可落档的申请。
            var target = BeanUtil.copy(row, MaterialItemEntity.class);
            target.setCategoryId(category);
            selection.validateMaterial(target, null, null, null);
        }
        // 清除上次审批版本，保存原值仅供当前申请撤审使用。
        persist(row, new MaterialItemEntity(), Wrappers.lambdaUpdate(MaterialItemEntity.class)
                .eq(MaterialItemEntity::getId, row.getId())
                .set(MaterialItemEntity::getChangeState, PENDING)
                .set(MaterialItemEntity::getChangeName, name).set(MaterialItemEntity::getChangeCategoryId, category)
                .set(MaterialItemEntity::getChangeReason, input.getChangeReason().strip())
                .set(MaterialItemEntity::getPriorName, name == null ? null : row.getName())
                .set(MaterialItemEntity::getPriorCategoryId, category == null ? null : row.getCategoryId())
                .set(MaterialItemEntity::getApprovalVersion, null));
    }

    /** 审核只写申请中指定的列。撤审只恢复原值，禁止覆盖审核后的其他写入。 */
    private void finalizeChange(MaterialItemEntity row, boolean approve) {
        // 撤销未审核申请时不改主档名称和分类。
        boolean pending = PENDING.equals(row.getChangeState());
        check(!row.getDisabledFlag() && (pending || !approve && APPROVED.equals(row.getChangeState())), "申请状态已变化");
        if (!pending) check(Objects.equals(row.getApprovalVersion(), row.getVersion()), "审核后档案已变化，不能撤审");
        // 复核来源、字段，再计算本次落档值。
        String name = approve ? row.getChangeName() : row.getPriorName();
        Long category = approve ? row.getChangeCategoryId() : row.getPriorCategoryId();
        verifyChange(name, category, false);
        boolean apply = approve || !pending;
        var changes = Wrappers.lambdaUpdate(MaterialItemEntity.class).eq(MaterialItemEntity::getId, row.getId())
                .set(MaterialItemEntity::getChangeState, approve ? APPROVED : REVOKED)
                .set(MaterialItemEntity::getApprovalVersion, approve ? row.getVersion() + 1 : null)
                .set(apply && name != null, MaterialItemEntity::getName, name)
                .set(apply && category != null, MaterialItemEntity::getCategoryId, category);
        // 旧版本由框架自动核验递增，审批版本仅记录撤审边界。
        var patch = new MaterialItemEntity();
        // 变更事件使用乐观锁实际推进后的版本，撤销待审申请不产生选商变化。
        persist(row, patch, changes);
        if (apply && category != null) {
            // 生效及撤审均用实际落档的分类重验，失败时与审批一起回滚。
            row.setCategoryId(category);
            // 同一申请也改名时，选商事实使用真正生效的名称。
            if (name != null) row.setName(name);
            row.setVersion(patch.getVersion());
            selection.material(row, false, null, null, null);
        }
    }

    /** 审核变更申请。锁定所属档案，字段与来源校验失败时回滚全部写入。 */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.MATERIAL_ITEM_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].id", operation = "审核变更申请")
    public void approveChange(MaterialBatchDTO.Target input) {
        // 原档案待审期间不接受其他写入。
        finalizeChange(lock(input.getId(), input.getVersion()), true);
    }


    /** 撤销变更申请。锁定所属档案，字段与来源校验失败时回滚全部写入。 */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.MATERIAL_ITEM_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].id", operation = "撤销变更申请")
    public void revokeChange(MaterialBatchDTO.Target input) {
        // 待审时取消，已审时校验未发生后续变更再还原。
        finalizeChange(lock(input.getId(), input.getVersion()), false);
    }


    /** 合并物料并重定向款号用料。锁定所属档案，字段与来源校验失败时回滚全部写入。 */
    @Override
    @Transactional(rollbackFor = Exception.class, isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public void mergeMaterial(MaterialBatchDTO.Merge input) {
        // 先验证整批标识，再按固定顺序调用原档案审计代理，任何一份失败都回滚。
        var sources = new java.util.TreeMap<Long, Integer>();
        sources.put(input.getId(), input.getVersion());
        if (input.getAdditionalSources() != null) {
            for (var row : input.getAdditionalSources()) {
                check(sources.put(row.getId(), row.getVersion()) == null, "合并来源重复");
            }
        }
        check(!sources.containsKey(input.getTargetId()), "不能合并到自身");
        sources.forEach((id, version) -> {
            // 每份来源按各自版本复核，不接受请求伪造目标信息。
            var selected = new MaterialBatchDTO.Merge();
            selected.setId(id);
            selected.setVersion(version);
            selected.setTargetId(input.getTargetId());
            selected.setTargetVersion(input.getTargetVersion());
            audited.getObject().mergeSingle(selected);
        });
    }

    /** 单份来源与目标的锁和快照在外层批次内提交。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.MATERIAL_ITEM_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].id", operation = "合并物料并重定向款号用料")
    public void mergeSingle(MaterialBatchDTO.Merge input) {
        // 合并来源被永久停用，已审业务、已发条码及未授权款号都不能静默改写。
        check(!input.getId().equals(input.getTargetId()), "不能合并到自身");
        var archive = MaterialArchive.current();
        fields.requireEdit(archive.resource, "disabledFlag");
        check(fields.canView(archive.resource, "mergedIntoId") && fields.canView(archive.resource, "name")
                && StpAdminUtil.hasPermission(archive.permission + "disabled"), "无权查看合并目标或停用原物料");
        // 与原档更新保持相同锁序，两个档案按主键排序防止相向合并。
        lockWarehouseRoot();
        boolean sourceFirst = input.getId() < input.getTargetId();
        var first = sourceFirst ? lock(input.getId(), input.getVersion()) : lock(input.getTargetId(), input.getTargetVersion());
        var second = sourceFirst ? lock(input.getTargetId(), input.getTargetVersion()) : lock(input.getId(), input.getVersion());
        var source = sourceFirst ? first : second;
        var target = sourceFirst ? second : first;
        requireMutable(source);
        requireMutable(target);
        check(!source.getDisabledFlag() && !target.getDisabledFlag(), "只能合并启用的档案");
        check(Objects.equals(source.getPurchaseUnitId(), target.getPurchaseUnitId())
                && Objects.equals(source.getProcessUnitId(), target.getProcessUnitId()), "采购单位和工艺单位必须一致");
        // 只重定向允许同步的款号用料行，其他业务引用不允许改写。
        requireNoMergeHistory(source);
        check(!super.baseMapper.usedByOrder(source.getId()) && !super.baseMapper.referencedByLocation(source.getId())
                && !super.baseMapper.hasLocationBinding(source.getId())
                && !materialOverageControlDao.existsByMaterialIds(List.of(source.getId())), "原物料已有不可转移的业务引用");
        productMaterials.getObject().redirect(input);
        persist(source, new MaterialItemEntity(), Wrappers.lambdaUpdate(MaterialItemEntity.class)
                .eq(MaterialItemEntity::getId, source.getId())
                .set(MaterialItemEntity::getMergedIntoId, target.getId()).set(MaterialItemEntity::getDisabledFlag, true));
    }

    /** 反向保护条码与合并链。父档案已在当前范围内锁定，只返回引用是否存在。 */
    private void requireNoMergeHistory(MaterialItemEntity row) {
        check(barcodeRows(row.getId()).isEmpty()
                && !super.lambdaQuery().eq(MaterialItemEntity::getMergedIntoId, row.getId()).exists(),
                "已发码或已被合并引用的物料不可删除或再次合并");
    }

    /**
     * 分页查询面辅料档案。
     *
     * 执行流程：步骤一 -> 固定档案排序并附加行范围 -> 步骤二 -> 同条件统计并组装授权输出。
     *
     * @param query 业务筛选条件
     * @return 当前页及同范围总数
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    @Override
    public PageResult<MaterialItemVO> queryPage(MaterialItemQueryDTO query) {
        // 表头条件与总数统计复用同一数据范围。
        log.info("面辅料档案 - 分页查询, pageNum: {}", query.getPageNum());
        // 忽略旧版自由排序，表头排序仅接受授权列。禁止负数页大小关闭分页。
        if (query.getPageNum() < 1 || query.getPageSize() < 1) {
            throw failure(UserErrorCode.PARAM_ERROR, "页码和页大小必须为正数", null);
        }
        // 当前业务不支持自定义排序。
        query.setSortItemList(null);
        // 由统一工具构造分页，并对列表与总数应用同一范围。
        Page<MaterialItemEntity> page = PageUtil.convert2PageQuery(query);
        page.setRecords(selectRows(query, page));
        // 转为受字段权限保护的视图。
        return PageUtil.convert2PageResult(page, views(page.getRecords(), false, MaterialArchive.current()));
    }

    /**
     * 查询面辅料档案详情。
     *
     * 执行流程：步骤一 -> 按主键和范围查询 -> 步骤二 -> 未命中统一拒绝，否则按列表相同规则转换。
     *
     * @param id 档案标识
     * @return 档案资料
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    @Override
    @Transactional(readOnly = true)
    public MaterialItemVO queryDetail(Long id) {
        return loadSource(id, MaterialArchive.current(),true);
    }

    /** Webhook 与详情共用一次取数，发送前校验本次映射使用的关联。 */
    @Override
    @Transactional(readOnly = true)
    public MaterialItemVO queryWebhook(Long id, Set<String> paths) {
        var result = queryDetail(id);
        links.verifyWebhook(result, paths);
        return result;
    }

    /** 款号选料使用按来源确定的范围，档案入口只使用自身范围。 */
    @Override
    public MaterialItemVO querySource(Long id, MaterialArchive archive) {
        return loadSource(id,archive,false);
    }
    private MaterialItemVO loadSource(Long id, MaterialArchive archive,boolean display) {
        // 详情和列表使用相同的范围来源。
        log.info("面辅料档案 - 查询详情, id: {}", id);
        // 范围外与不存在保持相同结果。
        var query=super.lambdaQuery().eq(MaterialItemEntity::getAccessoryFlag, archive.accessory()).eq(MaterialItemEntity::getId,id);
        MaterialItemEntity row = (display ? scopes.read(query,archive.scope,MaterialItemEntity::getDepartmentId)
                : scopes.query(query,archive.scope,MaterialItemEntity::getDepartmentId)).one();
        if (row == null) {
            throw failure(UserErrorCode.DATA_NOT_EXIST, "档案不存在或不可访问", id);
        }
        // 同一映射确保详情和列表遵守相同的字段限制。
        var result = views(List.of(row), true, archive).get(0);
        details.fill(row, result);
        pageDesign.fillRows(MaterialArchive.current().resource,row.getId(),"specs",result.getSpecs(), r -> r.getId());
        pageDesign.fillRows(MaterialArchive.current().resource,row.getId(),"units",result.getUnits(), r -> r.getId());
        pageDesign.fillRows(MaterialArchive.current().resource,row.getId(),"seasons",result.getSeasons(), r -> r.getId());
        pageDesign.fillRows(MaterialArchive.current().resource,row.getId(),"elements",result.getElements(), r -> r.getId());
        pageDesign.fillRows(MaterialArchive.current().resource,row.getId(),"attributes",result.getAttributes(), r -> r.getId());
        pageDesign.fillRows(MaterialArchive.current().resource,row.getId(),"risks",result.getRisks(), r -> r.getId());

        return result;
    }

    /**
     * 批量转换面辅料档案视图。
     *
     * 执行流程：步骤一 -> 从实体复制公开属性 -> 步骤二 -> 交由统一序列化做字段裁剪。
     *
     * @param rows 当前范围内的有效档案集合
     * @return 保持原顺序的展示集合
     */
    private List<MaterialItemVO> views(List<MaterialItemEntity> rows, boolean detail, MaterialArchive archive) {
        // 使用明确登记的输出类，避免实体中的内部字段透出。
        List<MaterialItemVO> result = BeanUtil.copyList(rows, MaterialItemVO.class);
        // 历史申请值须同时满足原档和来源字段权限。合并目标另按当前范围批量复核。
        var mergedIds = rows.stream().map(MaterialItemEntity::getMergedIntoId).filter(Objects::nonNull).distinct().toList();
        Map<Long, String> visibleTargets = Map.of();
        if (!mergedIds.isEmpty() && fields.canView(archive.resource, "mergedIntoId")
                && StpAdminUtil.hasPermission(archive.permission + "query") && fields.canView(archive.resource, "name")) {
            var targets = super.lambdaQuery().select(MaterialItemEntity::getId, MaterialItemEntity::getName)
                    .eq(MaterialItemEntity::getAccessoryFlag, archive.accessory()).in(MaterialItemEntity::getId, mergedIds);
            visibleTargets = scopes.query(targets, archive.scope, MaterialItemEntity::getDepartmentId)
                    .list().stream().collect(Collectors.toMap(MaterialItemEntity::getId, MaterialItemEntity::getName));
        }
        for (var row : result) {
            if (row.getMergedIntoId() != null) {
                row.setMergedIntoName(visibleTargets.get(row.getMergedIntoId()));
                if (row.getMergedIntoName() == null) row.setMergedIntoId(null);
            }
            if (!fields.canView(archive.resource, "name")) row.setChangeName(null);
            if (!fields.canView(archive.resource, "categoryId") || !canReadCategory()) row.setChangeCategoryId(null);
        }
        protectSuppliers(result);
        // 当前目录、供应商名称与物料原始关联分开读取，不回刷旧档。
        fillSupply(result, archive);
        links.fill(result, archive, false);
        auditUsers.fillAuditNames(result, "materialItem", detail);
        // 文件权限与主记录统一裁剪。
        attach(result, detail, archive);
        // 跨入口查询使用来源物料的实际类别。
        fillLocations(result, archive, detail);
        pageDesign.fill(archive.resource,result);
        return result;
    }

    /**
     * 校验新增记录归属。
     *
     * 执行流程：步骤一 -> 由会话提取建档部门 -> 步骤二 -> 无有效部门或范围不含新记录时拒绝写入。
     *
     * @param scope 当前业务数据范围
     * @return 经过授权校验的创建部门
     * @throws BusinessException 校验失败或数据超出授权范围时拒绝操作
     */
    @SerializeAsString
    private Long creationDepartment(ResolvedDataScope scope) {
        // 建档归属固定来自会话，不能由前端代传。
        Long department = RequestUtil.getRequestUser().getDepartmentId();
        // 纯指定部门范围必须包含建档部门，含本人时由创建人归属保证可见。
        if (department == null || department <= 0 || scope.kind() == ResolvedDataScope.Kind.NONE
                || (scope.kind() == ResolvedDataScope.Kind.DEPARTMENTS && !scope.departmentIds().contains(department))) {
            throw failure(UserErrorCode.NO_PERMISSION, "当前部门不在可建档范围", department);
        }
        return department;
    }


    /** 执行流程：在授权范围锁定版本 -> 检查调用端版本 -> 按实体类型处理器读取最新资料。 */
    private MaterialItemEntity lock(Long id, Integer version) {
        var row = lockedArchive(id, version);
        // 同一事务若已有较早的一致性快照，现读实体也必须与请求版本一致。
        if (version == null || row == null || !version.equals(row.getVersion())) {
            throw failure(UserErrorCode.AUTHORIZATION_CONFLICT, "记录已变更，请刷新", id);
        }
        return row;
    }

    /** 接收事务先锁仓库根，再在当前面辅料范围内取原值和版本。 */
    @Override
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.MANDATORY)
    public MaterialItemEntity lockSource(Long id) {
        lockWarehouseRoot();
        return lockedArchive(id, null);
    }

    /** 所有写入均先校验当前档案类型及记录范围。 */
    private MaterialItemEntity lockedArchive(Long id, Integer expectedVersion) {
        // 带范围的锁定读取得当前版本，先核实档案类型，避免通过冲突提示探测其他类型的记录。
        Integer locked = super.baseMapper.lockVersion(id, resolver.resolve(MaterialArchive.current().scope));
        if (locked == null || !Boolean.valueOf(MaterialArchive.current().accessory()).equals(super.baseMapper.accessory(id))) throw failure(UserErrorCode.DATA_NOT_EXIST, "记录不存在或不可访问", id);
        // 编辑和删除必须在读取详情前拒绝旧版本。同步接收锁定原值时尚无调用端版本。
        if (expectedVersion != null && !expectedVersion.equals(locked)) {
            throw failure(UserErrorCode.AUTHORIZATION_CONFLICT, "记录已变更，请刷新", id);
        }
        // 锁定记录后继续限定同一范围。
        return scopes.query(super.lambdaQuery().eq(MaterialItemEntity::getAccessoryFlag, MaterialArchive.current().accessory()).eq(MaterialItemEntity::getId, id), MaterialArchive.current().scope, MaterialItemEntity::getDepartmentId).one();
    }

    /** 执行流程：整理用户文本 -> 使用业务默认值 -> 保留显式清空。 */
    private void normalize(MaterialItemEntity row) {
        // 统一物料名称的空白语义。
        row.setName(StringUtils.stripToNull(row.getName()));
        // 统一成分的空白语义。
        row.setComposition(StringUtils.stripToNull(row.getComposition()));
        // 统一供应商的空白语义。
        row.setSupplierName(StringUtils.stripToNull(row.getSupplierName()));
        // 统一供应商料号的空白语义。
        row.setSupplierCode(StringUtils.stripToNull(row.getSupplierCode()));
        // 统一备注的空白语义。
        row.setRemark(StringUtils.stripToNull(row.getRemark()));
    }

    /** 执行流程：确定建档范围 -> 核对依赖 -> 校验会话并写入，重复键回滚。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.MATERIAL_ITEM_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "新增面辅料档案")
    public String create(MaterialItemAddDTO input) {
        return insertArchive(input);
    }

    /** 执行流程：复用单笔建档的锁、归属和审计写入。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.MATERIAL_ITEM_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "导入面辅料档案")
    public String createImported(MaterialItemAddDTO input) {
        return insertArchive(input);
    }

    /** 建档及其明细在同一事务内落库。 */
    private String insertArchive(MaterialItemAddDTO input) {
        // 仅复制入口授权通过的业务字段。
        log.info("面辅料档案 - 新建, userId: {}", RequestUtil.getRequestUserId());
        if (input.getLocations() != null) lockWarehouseRoot();
        var row = BeanUtil.copy(input, MaterialItemEntity.class);
        if (input instanceof MaterialItemImporter.Prepared ready) row.setDisabledFlag(ready.disabled());
        row.setDepartmentId(creationDepartment(resolver.resolve(MaterialArchive.current().scope)));
        normalize(row);
        resolveSupplier(row, null);
        links.verify(row, null, null, true);
        validate(row, null, true);
        // 目录路径只作选择时的版本依据，不能接受客户端直接指定规范映射。
        verifyDirectory(row, input.getSrmCategoryId());
        // 与库表默认版本一致，使首存事实能引用真实来源版本。
        row.setVersion(0);
        var data = BeanUtil.copy(input, MaterialItemUpdateDTO.class);
        details.prepare(data, row, null);
        pageDesign.validateRequired(MaterialArchive.current().resource, row, null);
        // 事务中校验当前会话，失败同步回滚关联更新。
        RequestUtil.verifyCurrentSession();
        try {
            check(super.save(row), "未能保存记录");
        } catch (DuplicateKeyException duplicate) {
            throw failure(UserErrorCode.PARAM_ERROR, "物料编码已存在，请核对后重试", null);
        }
        if (data.getLocations() != null) details.saveLocations(row, data.getLocations());
        details.save(row, null, data);
        if (row.getCustomerIds() != null && !row.getCustomerIds().isEmpty()) links.save(row.getId(), row.getCustomerIds());
        pageDesign.save(MaterialArchive.current().resource,row.getId(),data.getExtensions(),true);
        // 首存包括未选，和主档、关联明细同事务。导入、复制与普通新增共用此处。
        selection.material(row, true, input.getSelectionConfirmed(), input.getSelectionReason(), input.getSelectionStamp());
        return row.getId().toString();
    }

    /** 执行流程：锁定原行 -> 仅合并有权修改的提交属性 -> 验证依赖 -> 仅写差异。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.MATERIAL_ITEM_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].id", operation = "修改面辅料档案")
    public void update(MaterialItemUpdateDTO input) {
        // 不读取或覆盖未获授权的客户端值。
        log.info("面辅料档案 - 编辑, id: {}", input.getId());
        boolean checkLocations = fields.submitted(input, "locations") || fields.submitted(input, "specs")
                || fields.submitted(input, "specifications") || fields.submitted(input, "colors");
        if (checkLocations) lockWarehouseRoot();
        var old = lock(input.getId(), input.getVersion());
        requireMutable(old);
        // 从实际请求键判定纯动态修改，混合提交（包括显式清空）仍走下方完整业务校验。
        var submitted = RequestUtil.getSubmittedProperties(input);
        if (input.getExtensions() != null && submitted != null && Set.of("id", "version", "extensions").containsAll(submitted)) {
            // 无需重验或改写既有规格、供应商、货位。真实变更仍与主档版本及审计列同事务提交。
            if (pageDesign.save(MaterialArchive.current().resource, old.getId(), input.getExtensions(), false)) {
                persist(old, new MaterialItemEntity(), Wrappers.lambdaUpdate(MaterialItemEntity.class)
                        .eq(MaterialItemEntity::getId, old.getId()));
            }
            return;
        }
        old.setCustomerIds(links.customerIds(old.getId()));
        var original = details.read(old);
        org.springframework.beans.BeanUtils.copyProperties(old, original);
        var merged = fields.merge(original, input);
        var row = BeanUtil.copy(merged, MaterialItemEntity.class);
        normalize(row);
        // 只规范化已授权提交的编码，保留未提交的历史原码、条码和来源快照。
        if (fields.submitted(input, "code")) row.setCode(row.getCode().strip());
        // 事件的原档记录范围取自已锁定的物料。
        row.setDepartmentId(old.getDepartmentId());
        row.setCreateBy(old.getCreateBy());
        resolveSupplier(row, old);
        links.verify(row, old, input, true);
        validate(row, old, false);
        // 用户指定规范路径时核对映射，避免同一旧节点改挂后静默改类。
        verifyDirectory(row, merged.getSrmCategoryId());
        // 供方及分类未动时，表单重新提交供方仍复核资格，不写重复事实。
        boolean changedSelection = !Objects.equals(row.getSupplierId(), old.getSupplierId())
                || !Objects.equals(row.getCategoryId(), old.getCategoryId());
        if (!changedSelection && row.getSupplierId() != null && (fields.submitted(input, "supplierId")
                || fields.submitted(input, "supplierName") || fields.submitted(input, "selectionStamp"))) {
            // 非选商字段的局部补丁不要求补录历史档案的选商依据。
            selection.validateMaterial(row, merged.getSelectionConfirmed(), merged.getSelectionReason(), merged.getSelectionStamp());
        }
        details.prepare(merged, row, original);
        // 明细归一化后再校验完整维度，防止通过规格明细绕过条码保护。
        if (!Objects.equals(row.getSpecifications(), old.getSpecifications()) || !Objects.equals(row.getColors(), old.getColors())) {
            verifyIssuedCodes(row, barcodeRows(old.getId()));
        }
        pageDesign.validateRequired(MaterialArchive.current().resource, row, old);
        row.setId(old.getId());
        boolean locationsChanged = checkLocations && details.saveLocations(row, merged.getLocations());
        // 只更新改变的列，包括显式清空。
        var update = Wrappers.lambdaUpdate(MaterialItemEntity.class).eq(MaterialItemEntity::getId, old.getId());
        var patch = new MaterialItemEntity();
        // 先复核完整旧集合，再允许按显式提交的目标集合覆盖，未提交绝不改写。
        boolean customersChanged = fields.submitted(input, "customerIds") && links.save(old.getId(), row.getCustomerIds());
        update.set(!Objects.equals(old.getVoucherSubjectId(), row.getVoucherSubjectId()),
                MaterialItemEntity::getVoucherSubjectId, row.getVoucherSubjectId());
        update.set(!Objects.equals(old.getBindItemId(), row.getBindItemId()),
                MaterialItemEntity::getBindItemId, row.getBindItemId());
        update.set(!Objects.equals(old.getClothingCategoryId(), row.getClothingCategoryId()),
                MaterialItemEntity::getClothingCategoryId, row.getClothingCategoryId());
        // 物料图片按合并结果比较。
        if (!Objects.equals(old.getImageIds(), row.getImageIds())) {
            if (row.getImageIds() == null) update.set(MaterialItemEntity::getImageIds, null);
            else patch.setImageIds(row.getImageIds());
        }
        // 只有编码实际改变时将当前编码标记为手填，仍由同一版本和唯一键保护。
        if (!Objects.equals(old.getCode(), row.getCode())) {
            update.set(MaterialItemEntity::getCode, row.getCode()).set(MaterialItemEntity::getAutoCode, false);
        }
        // 物料名称按合并结果比较。
        update.set(!Objects.equals(old.getName(), row.getName()), MaterialItemEntity::getName, row.getName());
        // 物料分类按合并结果比较。
        update.set(!Objects.equals(old.getCategoryId(), row.getCategoryId()), MaterialItemEntity::getCategoryId, row.getCategoryId());
        // 规格按合并结果比较。
        if (!Objects.equals(old.getSpecifications(), row.getSpecifications())) {
            if (row.getSpecifications() == null) update.set(MaterialItemEntity::getSpecifications, null);
            else patch.setSpecifications(row.getSpecifications());
        }
        // 颜色及色号按合并结果比较。
        if (!Objects.equals(old.getColors(), row.getColors())) {
            if (row.getColors() == null) update.set(MaterialItemEntity::getColors, null);
            else patch.setColors(row.getColors());
        }
        // 成分按合并结果比较。
        update.set(!Objects.equals(old.getComposition(), row.getComposition()), MaterialItemEntity::getComposition, row.getComposition());
        // 克重（g/㎡）按合并结果比较。
        update.set(!Objects.equals(old.getGramWeight() == null ? null : old.getGramWeight().stripTrailingZeros(), row.getGramWeight() == null ? null : row.getGramWeight().stripTrailingZeros()), MaterialItemEntity::getGramWeight, row.getGramWeight());
        // 幅宽（cm）按合并结果比较。
        update.set(!Objects.equals(old.getFabricWidth() == null ? null : old.getFabricWidth().stripTrailingZeros(), row.getFabricWidth() == null ? null : row.getFabricWidth().stripTrailingZeros()), MaterialItemEntity::getFabricWidth, row.getFabricWidth());
        // 经缩率（%）按合并结果比较。
        update.set(!Objects.equals(old.getShrinkWarp() == null ? null : old.getShrinkWarp().stripTrailingZeros(), row.getShrinkWarp() == null ? null : row.getShrinkWarp().stripTrailingZeros()), MaterialItemEntity::getShrinkWarp, row.getShrinkWarp());
        // 纬缩率（%）按合并结果比较。
        update.set(!Objects.equals(old.getShrinkWeft() == null ? null : old.getShrinkWeft().stripTrailingZeros(), row.getShrinkWeft() == null ? null : row.getShrinkWeft().stripTrailingZeros()), MaterialItemEntity::getShrinkWeft, row.getShrinkWeft());
        // 损耗率（%）按合并结果比较。
        update.set(!Objects.equals(old.getLossRate() == null ? null : old.getLossRate().stripTrailingZeros(), row.getLossRate() == null ? null : row.getLossRate().stripTrailingZeros()), MaterialItemEntity::getLossRate, row.getLossRate());
        // 采购单位按合并结果比较。
        update.set(!Objects.equals(old.getPurchaseUnitId(), row.getPurchaseUnitId()), MaterialItemEntity::getPurchaseUnitId, row.getPurchaseUnitId());
        // 工艺单位按合并结果比较。
        update.set(!Objects.equals(old.getProcessUnitId(), row.getProcessUnitId()), MaterialItemEntity::getProcessUnitId, row.getProcessUnitId());
        // 供应商按合并结果比较。
        update.set(!Objects.equals(old.getSupplierId(), row.getSupplierId()), MaterialItemEntity::getSupplierId, row.getSupplierId());
        update.set(!Objects.equals(old.getSupplierName(), row.getSupplierName()), MaterialItemEntity::getSupplierName, row.getSupplierName());
        // 供应商料号按合并结果比较。
        update.set(!Objects.equals(old.getSupplierCode(), row.getSupplierCode()), MaterialItemEntity::getSupplierCode, row.getSupplierCode());
        // 成本价按合并结果比较。
        update.set(!Objects.equals(old.getCostPrice() == null ? null : old.getCostPrice().stripTrailingZeros(), row.getCostPrice() == null ? null : row.getCostPrice().stripTrailingZeros()), MaterialItemEntity::getCostPrice, row.getCostPrice());
        // 含税采购价按合并结果比较。
        update.set(!Objects.equals(old.getPurchasePrice() == null ? null : old.getPurchasePrice().stripTrailingZeros(), row.getPurchasePrice() == null ? null : row.getPurchasePrice().stripTrailingZeros()), MaterialItemEntity::getPurchasePrice, row.getPurchasePrice());
        // 未税采购价按合并结果比较。
        update.set(!Objects.equals(old.getNetPrice() == null ? null : old.getNetPrice().stripTrailingZeros(), row.getNetPrice() == null ? null : row.getNetPrice().stripTrailingZeros()), MaterialItemEntity::getNetPrice, row.getNetPrice());
        // 起订量按合并结果比较。
        update.set(!Objects.equals(old.getMinOrder() == null ? null : old.getMinOrder().stripTrailingZeros(), row.getMinOrder() == null ? null : row.getMinOrder().stripTrailingZeros()), MaterialItemEntity::getMinOrder, row.getMinOrder());
        // 采购周期（天）按合并结果比较。
        update.set(!Objects.equals(old.getLeadDays(), row.getLeadDays()), MaterialItemEntity::getLeadDays, row.getLeadDays());
        // 安全库存按合并结果比较。
        update.set(!Objects.equals(old.getSafetyStock() == null ? null : old.getSafetyStock().stripTrailingZeros(), row.getSafetyStock() == null ? null : row.getSafetyStock().stripTrailingZeros()), MaterialItemEntity::getSafetyStock, row.getSafetyStock());
        // 附件按合并结果比较。
        if (!Objects.equals(old.getAttachmentIds(), row.getAttachmentIds())) {
            if (row.getAttachmentIds() == null) update.set(MaterialItemEntity::getAttachmentIds, null);
            else patch.setAttachmentIds(row.getAttachmentIds());
        }
        // 备注按合并结果比较。
        update.set(!Objects.equals(old.getRemark(), row.getRemark()), MaterialItemEntity::getRemark, row.getRemark());
        // 纯明细更新也推进主档版本，防止并发覆盖。
        boolean extraChanged = pageDesign.save(MaterialArchive.current().resource,old.getId(),input.getExtensions(),false);
        if ((details.save(old, original, merged) || locationsChanged || customersChanged || extraChanged) && StringUtils.isBlank(update.getSqlSet())) {
            update.set(MaterialItemEntity::getName, old.getName());
        }
        if (StringUtils.isBlank(update.getSqlSet()) && patch.getImageIds() == null && patch.getSpecifications() == null && patch.getColors() == null && patch.getAttachmentIds() == null) return;
        persist(old, patch, update);
        if (changedSelection) {
            // 仅在真实版本落档后记事件，失败时物料、转供记录和选商事件全部回滚。
            row.setVersion(patch.getVersion());
            selection.material(row, false, merged.getSelectionConfirmed(), merged.getSelectionReason(), merged.getSelectionStamp());
            recordTransfer(old, row);
        }
    }

    /** 执行流程：核实修改权 -> 检查引用或生效条件 -> 按原状态更新。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.MATERIAL_ITEM_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#args[0].id", operation = "修改面辅料档案启停状态")
    public void updateStatus(MaterialItemUpdateDTO.Status input) {
        // 启停有独立操作和字段权限。
        log.info("面辅料档案 - 启停, id: {}", input.getId());
        fields.requireEdit("materialItem", "disabledFlag");
        lockWarehouseRoot();
        var row = lock(input.getId(), input.getVersion());
        requireMutable(row);
        if (row.getDisabledFlag().equals(input.getDisabledFlag())) return;
        // 停用前检查引用，启用前重新校验依赖。
        if (!input.getDisabledFlag()) {
            validate(row, row, false);
        }
        persist(row, new MaterialItemEntity(), Wrappers.lambdaUpdate(MaterialItemEntity.class).eq(MaterialItemEntity::getId, row.getId())
                .eq(MaterialItemEntity::getDisabledFlag, row.getDisabledFlag()).set(MaterialItemEntity::getDisabledFlag, input.getDisabledFlag()));
    }

    /** 执行流程：锁定可见记录 -> 排除引用 -> 在范围内按版本逻辑删除。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.MATERIAL_ITEM_VALUE,
            action = DataChangeLogActionEnum.DELETE, targetDataId = "#args[0].id", operation = "删除面辅料档案")
    public void delete(MaterialItemUpdateDTO input) {
        // 删除与停用复用相同的引用校验。
        log.info("面辅料档案 - 删除, id: {}", input.getId());
        lockWarehouseRoot();
        var row = lock(input.getId(), input.getVersion());
        requireMutable(row);
        check(!super.baseMapper.usedByOrder(row.getId()), "已有单据引用，不能删除");
        if (super.baseMapper.referencedByLocation(row.getId())) {
            throw failure(UserErrorCode.PARAM_ERROR, "请先解除库位对该辅料的引用", row.getId());
        }
        // 锁内反向拦截：存在未删除的物料超数控制规则引用时禁止删除面辅料
        if (materialOverageControlDao.existsByMaterialIds(List.of(row.getId()))) {
            throw failure(UserErrorCode.PARAM_ERROR, "该面辅料已被物料超数控制规则引用，请先解除引用后再删除", row.getId());
        }
        // 先完成档案原有反向引用校验，最后复核新增条码、合并目标和款号用料。
        requireNoMergeHistory(row);
        check(!productMaterials.getObject().hasUsage(row.getId()), "已有款号用料引用，不能删除");
        details.clearLocations(row.getId());
        links.save(row.getId(), List.of());
        persist(row, new MaterialItemEntity(), Wrappers.lambdaUpdate(MaterialItemEntity.class).eq(MaterialItemEntity::getId, row.getId())
                .set(MaterialItemEntity::getDeleted, true));
        details.save(row, details.read(row), null);
    }

    /** 执行流程：绑定旧版本 -> 复核会话和范围 -> 检查受影响行数及唯一约束。 */
    private void persist(MaterialItemEntity current, MaterialItemEntity patch, LambdaUpdateWrapper<MaterialItemEntity> update) {
        // 乐观锁、审计字段与 JSON 类型处理器由带实体更新触发。
        patch.setVersion(current.getVersion());
        RequestUtil.verifyCurrentSession();
        try {
            if (!super.update(patch, scopes.update(update, MaterialArchive.current().scope, MaterialItemEntity::getDepartmentId))) {
                throw failure(UserErrorCode.AUTHORIZATION_CONFLICT, "记录已变更，请刷新", current.getId());
            }
        } catch (DuplicateKeyException duplicate) {
            throw failure(UserErrorCode.PARAM_ERROR, "物料编码已存在，请核对后重试", current.getId());
        }
    }

    /** 执行流程：验证跨字段条件 -> 不满足时返回业务错误并回滚。 */
    private static void check(boolean valid, String message) {
        if (!valid) throw failure(UserErrorCode.PARAM_ERROR, message, null);
    }

    /** 执行流程：验证分类与单位 -> 校验规格及文件 -> 仅首次建档时发号。 */
    private void validate(MaterialItemEntity row, MaterialItemEntity old, boolean generate) {
        // 使用有效分类，分类变更不重新发号。
        categories.active(row.getCategoryId());
        check(Boolean.valueOf(MaterialArchive.current().accessory()).equals(super.baseMapper.categoryAccessory(row.getCategoryId())),
                "分类不属于当前档案，不能跨面料和辅料操作");
        row.setAccessoryFlag(MaterialArchive.current().accessory());
        conversions.verifyPair(row.getPurchaseUnitId(), row.getProcessUnitId(), row.getGramWeight(), row.getFabricWidth());
        row.setSpecifications(labels(row.getSpecifications()));
        // 空列表与未关联文件统一写为 NULL，支持按封面存在性查询。
        if (row.getImageIds() != null && row.getImageIds().isEmpty()) row.setImageIds(null);
        if (row.getAttachmentIds() != null && row.getAttachmentIds().isEmpty()) row.setAttachmentIds(null);
        // 文件只持久化文件管理主键，已有文件不重复上传。
        if (old == null || !Objects.equals(old.getImageIds(), row.getImageIds())) verifyFiles(row.getImageIds(), true);
        if (old == null || !Objects.equals(old.getAttachmentIds(), row.getAttachmentIds())) verifyFiles(row.getAttachmentIds(), false);
        if (generate) {
            // 兼容有权录入的旧编码。只在新建且编码为空时申请通用单号。
            row.setAutoCode(StringUtils.isBlank(row.getCode()));
            if (row.getAutoCode()) row.setCode(numbers.generateOrderNo(BizOrderTypeEnum.MATERIAL_ITEM));
            else row.setCode(row.getCode().strip());
        }
    }

    /** 执行流程：去除首尾空白 -> 按原顺序排重，空集合写空。 */
    private List<String> labels(List<String> values) {
        if (values == null || values.isEmpty()) return null;
        // 同名多选项不能产生两个规格。
        var result = values.stream().map(StringUtils::stripToNull).distinct().toList();
        check(result.stream().noneMatch(Objects::isNull) && result.size() == values.size(), "规格不能为空或重复");
        return result;
    }

    /** 执行流程：解析文件主键 -> 核对通用目录及上传人或来源范围 -> 校验图片类型。 */
    private void verifyFiles(List<String> ids, boolean image) {
        if (ids == null || ids.isEmpty()) return;
        // 容器约束之外，再校验文件主键的范围及唯一性。
        check(ids.stream().allMatch(id -> NumberUtils.toLong(id) > 0 && !id.startsWith("0"))
                && new HashSet<>(ids).size() == ids.size(), "文件编号无效或重复");
        // 验证阶段仅读取元数据，不给未授权的文件签发地址。物料表单与导入均使用通用目录。
        var actual = files.list(Wrappers.lambdaQuery(FileEntity.class)
                .select(FileEntity::getId, FileEntity::getFileType, FileEntity::getCreateBy, FileEntity::getCreatorUserType)
                .eq(FileEntity::getFolderType, FileFolderTypeEnum.COMMON.getValue())
                .in(FileEntity::getId, ids.stream().map(Long::valueOf).toList()));
        check(actual.size() == ids.size(), "文件不存在或不可用于当前物料");
        // 本人上传的文件可直接绑定；复制或导入他人已有文件必须按原物料入口、文件组及数据范围复核。
        var actor = RequestUtil.getRequestUserId();
        var referenced = actual.stream().filter(file -> actor == null || !actor.equals(file.getCreateBy())
                        || !UserTypeEnum.ADMIN_USER.equalsValue(file.getCreatorUserType()))
                .map(FileEntity::getId).toList();
        if (!referenced.isEmpty()) {
            // 同名文件不作自动关联，图片与附件的查看权不能相互替代。
            var archive = MaterialArchive.current();
            if (!StpAdminUtil.hasPermission(archive.permission + "query")
                    || !fields.canView(archive.resource, image ? "imageIds" : "attachmentIds")) {
                throw failure(UserErrorCode.NO_PERMISSION, "无权复用来源物料文件", null);
            }
            // 旧档复制沿用真实文件 ID，仅允许来自有权读取的同类物料。
            RequestUtil.requireOpenRoute(archive.accessory() ? "GET /openapi/material/accessory/page" : "GET /openapi/material/item/page");
            check(super.baseMapper.visibleFileCount(referenced, image, archive.accessory(), resolver.resolve(archive.scope))
                    == referenced.size(), "文件不存在或不可用于当前物料");
        }
        if (image) check(actual.stream().allMatch(file -> StringUtils.equalsAnyIgnoreCase(file.getFileType(),
                "jpg", "jpeg", "png", "webp")), "物料图片仅支持 JPG、PNG 和 WebP");
    }

    /** 执行流程：按查看权汇总 ID -> 批量签发链接 -> 按保存顺序回填，列表取正面和背面。 */
    private void attach(List<MaterialItemVO> rows, boolean detail, MaterialArchive archive) {
        // 两组文件分别授权，列表不加载附件内容。
        boolean images = fields.canView(archive.resource, "imageIds");
        boolean attachments = detail && fields.canView(archive.resource, "attachmentIds");
        // 按页去重，避免逐行查询。
        Set<Long> ids = new HashSet<>();
        Set<Long> imageIds = new HashSet<>();
        for (var row : rows) {
            if (!images) row.setImageIds(null);
            else if (row.getImageIds() != null && !detail) row.setImageIds(row.getImageIds().stream().limit(PREVIEW_SIDES).toList());
            if (!attachments) row.setAttachmentIds(null);
            if (row.getImageIds() != null) row.getImageIds().forEach(id -> imageIds.add(Long.valueOf(id)));
            if (row.getAttachmentIds() != null) row.getAttachmentIds().forEach(id -> ids.add(Long.valueOf(id)));
        }
        ids.addAll(imageIds);
        if (ids.isEmpty()) return;
        // 仅回传公共预览所需字段。
        Map<String, FileVO> indexed = new HashMap<>();
        for (var file : files.getFileListByIds(List.copyOf(ids))) {
            // 拒绝旧档误绑的其他专用目录，不能通过物料预览取得证照或其他业务附件。
            if (!FileFolderTypeEnum.COMMON.equalsValue(file.getFolderType())) continue;
            var preview = new FileVO();
            preview.setId(file.getId());
            preview.setFileName(file.getFileName());
            preview.setFileType(file.getFileType());
            preview.setFileUrl(file.getFileUrl());
            // 仅有权查看的通用图片使用鉴权缩略图入口，普通附件仍只返回原预览信息。
            if (imageIds.contains(file.getId()) && StringUtils.startsWith(file.getFileKey(), FileFolderTypeEnum.COMMON.getFolder())) {
                preview.setFileKey(file.getFileKey());
            }
            indexed.put(file.getId().toString(), preview);
        }
        for (var row : rows) {
            // 缺失文件不向前端签发链接。
            if (row.getImageIds() != null) row.setImageFiles(row.getImageIds().stream().map(indexed::get).filter(Objects::nonNull).toList());
            if (row.getAttachmentIds() != null) row.setAttachmentFiles(row.getAttachmentIds().stream().map(indexed::get).filter(Objects::nonNull).toList());
        }
    }
    /**
     * 统一记录并构造业务拒绝。
     *
     * 执行流程：步骤一 -> 按项目错误码构造异常 -> 步骤二 -> 仅记录定位主键后返回异常。
     *
     * @param code 业务错误类别
     * @param reason 可公开的提示
     * @param id 定位标识，未分配时为空
     * @return 供抛出的业务异常
     */
    private static BusinessException failure(UserErrorCode code, String reason, Long id) {
        // 消息中不包含用户提交的档案原值或越界记录信息。
        BusinessException error = new BusinessException(code, reason);
        // 调用点抛出此异常，触发整体回滚。
        log.error("面辅料档案 - 操作被拒绝, id: {}", id, error);
        return error;
    }

    /** 执行流程：整批事务复核会话和引用，复用建档持久化步骤。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveImported(java.util.List<MaterialItemAddDTO> rows) {
        for (var input : rows) {
            var id = audited.getObject().createImported(input);
            if (input instanceof MaterialItemImporter.Prepared ready) ready.inserted(id);
        }
    }
    /** 锁按主键排序，每条经原更新入口执行范围、版本和变更审计。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void move(MaterialBatchDTO.Move input) {
        fields.requireEdit("materialItem", "categoryId");
        var selected = new java.util.TreeMap<Long, Integer>();
        for (var row : input.getRows()) check(selected.put(row.getId(), row.getVersion()) == null, "档案重复");
        categories.active(input.getCategoryId());
        selected.forEach((id, version) -> {
            var patch = new MaterialItemUpdateDTO();
            patch.setId(id);
            patch.setVersion(version);
            patch.setCategoryId(input.getCategoryId());
            RequestUtil.recordSubmittedProperties(patch, Set.of("categoryId"));
            audited.getObject().update(patch);
        });
    }
    @Override
    public void validateImport(MaterialItemAddDTO input) {
        var row = BeanUtil.copy(input, MaterialItemEntity.class);
        normalize(row);
        // 逐行预检时读取真实供方，禁止手填冒用、跨身份或绕过低等级确认。
        resolveSupplier(row, null);
        links.verify(row, null, null, false);
        validate(row, null, false);
        // 批量预检只读；正式写入仍在 insertArchive 锁内再次复核。
        selection.validateMaterial(row, input.getSelectionConfirmed(), input.getSelectionReason(), input.getSelectionStamp());
        details.prepare(BeanUtil.copy(input, MaterialItemUpdateDTO.class), row, null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<MaterialItemVO> exportRows(MaterialItemQueryDTO query) {
        PageUtil.validateHeaders(query);
        // 与分页共享同一筛选，导出不截断当前页。
        var rows = selectRows(query, null);
        var result = BeanUtil.copyList(rows, MaterialItemVO.class);
        protectSuppliers(result);
        for (int pos = 0; pos < result.size(); pos += 500) {
            // 按原有批次加载，避免为每件物料查询一次库位。
            var batch = result.subList(pos, Math.min(pos + 500, result.size()));
            details.fillAll(batch);
            links.fill(batch, MaterialArchive.current(), true);
            fillLocations(batch, MaterialArchive.current(), false);
        }
        return result;
    }
    /**
     * 步骤一 -> 合并原筛选与类别范围 -> 步骤二 -> 无货位条件沿用单表，否则校验来源并执行存在性查询。
     * @param query 物料筛选条件
     * @param page 分页请求，全部导出时为空
     * @return 主档列表，货位越权筛选抛出权限异常
     */
    private List<MaterialItemEntity> selectRows(MaterialItemQueryDTO query, Page<MaterialItemEntity> page) {
        // 供应商可见性、表头排序及类别保持与原查询一致。
        var archive = MaterialArchive.current();
        var wrapper = query.toWrapper(canReadSupplier())
                .eq(MaterialItemEntity::getAccessoryFlag, archive.accessory());
        // 供方与分类筛选须先复核来源查看权，禁止通过总数推测未授权值。
        boolean supplyFilter = verifySupplyFilters(query, archive);
        // 当前主供方仅由物料的真实外键决定，料号、报价和订单不参与。
        wrapper.eq(query.getSupplierId() != null, MaterialItemEntity::getSupplierId, query.getSupplierId());
        if (query.getSupplyArchiveId() != null && selection.enabled(SrmSwitchEnum.PURCHASE.name())) {
            // 由采购共用候选规则返回可供节点，空集不允许放宽为全部物料。
            RequestUtil.requireOpenRoute("GET /openapi/srm/selection/candidates");
            var nodes = selection.purchasableNodes(query.getSupplyArchiveId());
            // 即使可供节点为空，也必须执行其他授权筛选的校验，不能提前返回。
            if (nodes.isEmpty()) wrapper.isNull(MaterialItemEntity::getId);
            else wrapper.in(MaterialItemEntity::getCategoryId, nodes);
        }
        boolean customerFilter = query.hasLinkFilters() && query.getCustomerId() != null;
        if (query.hasLinkFilters()) {
            links.verifyFilters(query);
            wrapper.eq(query.getBindItemId() != null, MaterialItemEntity::getBindItemId, query.getBindItemId())
                    .eq(query.getVoucherSubjectId() != null, MaterialItemEntity::getVoucherSubjectId, query.getVoucherSubjectId())
                    .eq(query.getClothingCategoryId() != null, MaterialItemEntity::getClothingCategoryId, query.getClothingCategoryId());
        }
        String name = StringUtils.stripToNull(query.getLocationName());
        if (supplyFilter || customerFilter || StringUtils.isNotBlank(query.getExtensionFilter())) {
            if (name != null && !MaterialItemDetails.canListLocations(fields, archive)) {
                throw failure(UserErrorCode.NO_PERMISSION, "无权按货位查询", null);
            }
            return super.baseMapper.selectExtended(page, scopes.read(wrapper, archive.scope, MaterialItemEntity::getDepartmentId),
                    name, name == null ? null : resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY),
                    archive.resource, StringUtils.isBlank(query.getExtensionFilter()) ? List.of()
                            : pageDesign.filters(archive.resource, query.getExtensionFilter()), query.getCustomerId(), query);
        }
        if (name == null) {
            // 不带货位条件时不关联库位表。
            return super.baseMapper.selectList(page, scopes.read(wrapper, archive.scope, MaterialItemEntity::getDepartmentId));
        }
        if (!MaterialItemDetails.canListLocations(fields, archive)) {
            // 即使请求伪造筛选也不得通过计数推测其他仓库内容。
            throw failure(UserErrorCode.NO_PERMISSION, "无权按货位查询", null);
        }
        // 主档和仓库分别按当前账号实际可查范围限制。
        var scope = resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY);
        return super.baseMapper.selectWithLocation(page, scopes.read(wrapper, archive.scope, MaterialItemEntity::getDepartmentId), name, scope);
    }

    /**
     * 步骤一 -> 批量读取可见组合并去重汇总 -> 步骤二 -> 仅详情按各列和来源权限补充明细。
     * @param rows 当前批次已授权的物料
     * @param archive 当前物料类别
     * @param detail 是否是详情请求
     */
    private void fillLocations(List<MaterialItemVO> rows, MaterialArchive archive, boolean detail) {
        if (rows.isEmpty() || !MaterialItemDetails.canListLocations(fields, archive)) return;
        // 标签来自本次联查，不使用物料主档中缓存的仓库归属。
        var groups = super.baseMapper.selectLocations(rows.stream().map(MaterialItemVO::getId).toList(),
                resolver.resolve(DataScopeTypeEnum.WAREHOUSE_QUERY)).stream()
                .collect(Collectors.groupingBy(MaterialItemLocationEntity::getItemId));
        for (var row : rows) {
            // 同一库位可承载多个组合，汇总只显示一次。
            var locations = groups.getOrDefault(row.getId(), List.of());
            row.setLocationNames(locations.stream().map(MaterialItemLocationEntity::getLocationName)
                    .distinct().collect(Collectors.joining("、")));
            if (detail) {
                // 新建和回显都不能借货位组获取不可读的规格或色号。
                row.setLocations(locations.stream().map(entry -> locationView(entry, archive.resource)).toList());
            }
        }
    }

    /**
     * 步骤一 -> 写入可读库位 -> 步骤二 -> 逐列核对规格、颜色及所属仓。
     * @param row 来源库位和仓库均已通过范围检查的货位
     * @param resource 面料或辅料资源
     * @return 仅含可见值的组合
     */
    private MaterialItemParts.LocationView locationView(MaterialItemLocationEntity row, String resource) {
        var view = new MaterialItemParts.LocationView();
        // 明细行主键只用于后续归属校验，不能当作业务标签。
        view.setId(row.getId());
        view.setLocationId(row.getLocationId());
        view.setLocationName(row.getLocationName());
        if (fields.canView(resource, "locationSpecName") && fields.canView(resource, "specifications")) {
            view.setSpecName(row.getSpecName());
        }
        if (fields.canView(resource, "locationColorCode") && fields.canView(resource, "colors")) {
            view.setColorCode(row.getColorCode());
        }
        if (fields.canView("basicLocation", "warehouseId") && fields.canView("basicWarehouse", "name")) {
            view.setWarehouseId(row.getWarehouseId());
            view.setWarehouseName(row.getWarehouseName());
        }
        if (fields.canView("basicLocation", "enabled") && fields.canView("basicWarehouse", "enabled")) {
            view.setEnabled(row.getEnabled());
        }
        return view;
    }

    /** 按已授权的单位对换算，分子分母交叉相乘，只在最终结果舍入。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public BigDecimal calculate(MaterialBatchDTO.Trial input) {
        String resource = MaterialArchive.current().resource;
        if (!fields.canView(resource, "purchaseUnitId")) throw new BusinessException(UserErrorCode.NO_PERMISSION);
        var row = lock(input.getId(), input.getVersion());
        // 仅显式选择公式时按已保存的辅助单位参数计算，原比率试算不改变。
        if (input.getRollMode() != null) return calculateRoll(input, row);
        Map<Long, Ratio> rates = new HashMap<>();
        rates.put(row.getPurchaseUnitId(), new Ratio(BigDecimal.ONE, BigDecimal.ONE));
        if (fields.canView(resource, "units")) {
            for (var unit : details.read(row).getUnits()) {
                rates.put(unit.getUnitId(), new Ratio(unit.getPurchaseQty(), unit.getUnitQty()));
            }
        }
        Long process = row.getProcessUnitId();
        if (!rates.containsKey(process) && (process.equals(input.getFromUnitId()) || process.equals(input.getToUnitId()))) {
            if (!fields.canView(resource, "processUnitId") || !StpAdminUtil.hasPermission("material:conversion:query")) {
                throw new BusinessException(UserErrorCode.NO_PERMISSION);
            }
            rates.put(process, conversions.ratio(row.getPurchaseUnitId(), process, row.getGramWeight(), row.getFabricWidth()));
        }
        Ratio from = rates.get(input.getFromUnitId());
        Ratio to = rates.get(input.getToUnitId());
        check(from != null && to != null, "请选择当前档案中的有效单位");
        return convert(input.getQuantity(), from, to);
    }

    /** 执行流程：先检查指定公式的参数查看权 -> 限定当前档案的一组采购与辅助单位 -> 双向折算。 */
    private BigDecimal calculateRoll(MaterialBatchDTO.Trial input, MaterialItemEntity row) {
        // 采用当前请求已匹配的面料或辅料权限，不接受其他入口的字段权。
        String resource = MaterialArchive.current().resource;
        List<String> required = switch (input.getRollMode()) {
            case "NET_YARD" -> List.of("gramWeight", "fabricWidth", "clothWeight", "spaceDiff", "paperPot");
            case "NET_METRE" -> List.of("gramWeight", "fabricWidth", "clothWeight", "spaceDiff");
            case "YARD_FACTOR", "YARD_PERCENT", "METRE_FACTOR" -> List.of("spaceDiff");
            case "GRAM_PER_YARD" -> List.of("gramWeight");
            // 两种英寸试算均读取已授权的克重和厘米幅宽，无需卷重与扣重字段。
            case "INCH_ALLOWANCE", "INCH_YARD_KG" -> List.of("gramWeight", "fabricWidth");
            default -> throw new BusinessException("辅助单位公式不正确");
        };
        if (!fields.canView(resource, "purchaseUnitId") || !fields.canView(resource, "units")
                || required.stream().anyMatch(key -> !fields.canView(resource, key))) throw new BusinessException(UserErrorCode.NO_PERMISSION);
        // 只接受一个辅助单位与采购单位互转，不能使用其他物料或工艺单位参数。
        Long purchase = row.getPurchaseUnitId();
        boolean reverse = purchase.equals(input.getToUnitId());
        check(reverse != purchase.equals(input.getFromUnitId()), "公式试算须选择采购单位和一个辅助单位");
        Long auxiliary = reverse ? input.getFromUnitId() : input.getToUnitId();
        var unit = details.read(row).getUnits().stream().filter(v -> auxiliary.equals(v.getUnitId())).findFirst().orElse(null);
        check(unit != null, "请选择本档案中的辅助单位");
        // 无扣重须明确填零，不能将漏填值自动当作零。
        Ratio roll = conversions.auxiliaryRatio(purchase, auxiliary, new AuxiliaryInput(input.getRollMode(),
                required.contains("gramWeight") ? row.getGramWeight() : null, required.contains("fabricWidth") ? row.getFabricWidth() : null,
                required.contains("clothWeight") ? unit.getClothWeight() : null, required.contains("spaceDiff") ? unit.getSpaceDiff() : null,
                required.contains("paperPot") ? unit.getPaperPot() : null));
        Ratio base = new Ratio(BigDecimal.ONE, BigDecimal.ONE);
        return reverse ? convert(input.getQuantity(), roll, base) : convert(input.getQuantity(), base, roll);
    }

    static BigDecimal convert(BigDecimal amount, Ratio from, Ratio to) {
        return amount.multiply(from.purchase()).multiply(to.process())
                .divide(from.process().multiply(to.purchase()), 8, java.math.RoundingMode.HALF_UP);
    }

    /**
     * 受控迁移归档旧单位和分类，禁止普通编辑界面覆盖。参加调用方迁移批次事务，
     * 预检的业务错误交回批次逐行汇总，不允许单行失败给整批预检标记回滚。
     * 执行流程：按真实档案确定授权入口 -> 检查范围和已有来源 -> 预检返回或按原版本保存。
     */
    @Override
    public void importOrigin(Long targetId, String sourceId, String purchaseUnitText, String categoryAlias, boolean save) {
        // 类别以持久化记录为准，迁移行不能自行指定低权限入口。
        var accessory = super.baseMapper.accessory(targetId);
        check(accessory != null, "迁移目标物料不存在或不可访问");
        // 迁移权限由上游按批次核验，原档案的查询、导入权仍独立必需。
        var archive = MaterialArchive.of(accessory);
        if (!StpAdminUtil.hasPermission(archive.permission + "query") || !StpAdminUtil.hasPermission(archive.permission + "import")) {
            throw failure(UserErrorCode.NO_PERMISSION, "缺少目标物料查询或导入权限", targetId);
        }
        if (save) {
            // 开放应用的迁移授权不能替代原档案的导入操作授权。
            RequestUtil.requireOpenRoute(archive.accessory() ? "POST /openapi/material/accessory/imports"
                    : "POST /openapi/material/item/imports");
        }
        // 在独立的面辅料范围中读取，不因迁移账户而扩大到追加查看范围。
        var query = super.lambdaQuery().eq(MaterialItemEntity::getAccessoryFlag, accessory).eq(MaterialItemEntity::getId, targetId);
        var row = scopes.query(query, archive.scope, MaterialItemEntity::getDepartmentId).one();
        check(row != null, "迁移目标物料不存在或不可访问");
        // 在审或已合并记录不接受来源变更，来源键冲突须先人工核对。
        requireMutable(row);
        check(StringUtils.isNotBlank(sourceId) && (row.getSourceId() == null || row.getSourceId().equals(sourceId)),
                "物料来源缺失或与已登记的原档案不符");
        if (!save) return;
        // 主档仅补充来源字段，未提供的历史文本不清空，实际版本变化会阻止并发覆盖。
        var patch = new MaterialItemEntity();
        patch.setSourceId(sourceId);
        patch.setPurchaseUnitText(purchaseUnitText);
        patch.setCategoryAlias(categoryAlias);
        patch.setLastSyncTime(DateUtil.now());
        // 复用原入口的范围、版本及会话检查，返回时恢复批次上下文。
        archive.withImportTarget(() -> {
            persist(row, patch, Wrappers.lambdaUpdate(MaterialItemEntity.class).eq(MaterialItemEntity::getId, targetId)
                    .eq(MaterialItemEntity::getAccessoryFlag, accessory));
            return null;
        });
    }

    /** 执行流程：检查开放应用的来源路由 -> 无权隐藏可选投影，其他会话异常原样抛出。 */
    private static boolean readableRoute(String route) {
        try {
            // 普通管理端在网关工具中直接通过，开放平台分别核对应用和代办权限。
            RequestUtil.requireOpenRoute(route);
            return true;
        } catch (BusinessException denied) {
            // 隐藏可选来源不会扩大物料访问，显式使用该筛选或录入关联时由调用方拒绝。
            if (denied.getErrorCode() == UserErrorCode.NO_PERMISSION) return false;
            throw denied;
        }
    }

    /** 执行流程：验证人员的供应商查询及名称权 -> 复核应用对来源操作的授权。 */
    private boolean canReadSupplier() {
        // 统一约束物料回显、搜索、筛选、导出和主供方变更。
        return partnerArchives.canReference(PartnerArchiveEnum.SUPPLIER) && readableRoute(SUPPLIER_PAGE);
    }

    /** 执行流程：按档案入口核对原分类权限 -> 同时检查规范路径三个来源字段。 */
    private boolean canReadDirectory(MaterialArchive archive) {
        // 路径、物料节点映射和启用状态都参与目录筛选，不能借拼接内容反推不可见值。
        return fields.canView(archive.resource, "categoryId") && canReadCategory()
                && StpAdminUtil.hasPermission("srm:directory:query")
                && fields.canView("srmDirectory", "mainName") && fields.canView("srmDirectory", "firstName")
                && fields.canView("srmDirectory", "name") && fields.canView("srmDirectory", "enabled")
                && fields.canView("srmDirectory", "materialCategoryIds") && readableRoute(DIRECTORY_PAGE);
    }

    /** 执行流程：归一化筛选 -> 校验当前及历史供应商、目录和采购来源 -> 返回是否需要联查。 */
    private boolean verifySupplyFilters(MaterialItemQueryDTO query, MaterialArchive archive) {
        // 空白不触发来源查找，也不允许以空白匹配所有有供方的记录。
        query.setFirstName(StringUtils.stripToNull(query.getFirstName()));
        query.setSupplierArchiveName(StringUtils.stripToNull(query.getSupplierArchiveName()));
        query.setSupplierArchiveCode(StringUtils.stripToNull(query.getSupplierArchiveCode()));
        // 只有已规范库才有可用的两级路径，不能对 NOT EXISTS 追加分类而误收其他规范记录。
        boolean path = query.getFirstName() != null || query.getSrmCategoryId() != null;
        check(!path || !Boolean.FALSE.equals(query.getNormalized()), "待整理清单不能按规范路径筛选");
        // 按主档实时名称查找时只查询供应商身份，禁止用供应商料号替代。
        boolean supplierText = query.getSupplierArchiveCode() != null || query.getSupplierArchiveName() != null;
        // 曾供方历史是独立操作；当前供方与采购可供范围属于不同业务含义。
        boolean bySupplier = supplierText || query.getSupplierId() != null || query.getFormerSupplierId() != null;
        if (((path || query.getNormalized() != null) && !canReadDirectory(archive))
                || (query.getNormalized() != null && !fields.canView(archive.resource, "normalizeIssue"))
                || (bySupplier && !fields.canView(archive.resource, "supplierName"))
                || ((bySupplier || query.getSupplyArchiveId() != null) && !canReadSupplier())
                || (query.getSupplierArchiveCode() != null && !fields.canView("partnerSupplier", "code"))
                || (query.getFormerSupplierId() != null && !StpAdminUtil.hasPermission(archive.permission + "supplierHistory"))
                || (query.getSupplyArchiveId() != null && (!fields.canView(archive.resource, "categoryId")
                    || !StpAdminUtil.hasPermission("srm:selection:select")))) {
            // 避免在提示中披露其他档案或授权细节。
            throw failure(UserErrorCode.NO_PERMISSION, "无权使用此供货筛选条件", null);
        }
        return path || bySupplier || query.getNormalized() != null;
    }

    /** 执行流程：按已授权列表去重 -> 批量读取规范路径 -> 按来源权限批量读取实时供方档案。 */
    private void fillSupply(List<MaterialItemVO> rows, MaterialArchive archive) {
        if (rows.isEmpty()) return;
        if (canReadDirectory(archive)) {
            // 仅查询当前页已经通过记录范围校验的物料所引用的节点。
            var ids = rows.stream().map(MaterialItemVO::getCategoryId).filter(Objects::nonNull).distinct().toList();
            // 一节点最多一个规范二级，数据库唯一约束保证同一时点不多解。
            var paths = super.baseMapper.directoryRows(ids, archive.accessory(), false).stream()
                    .collect(Collectors.toMap(MaterialItemVO::getCategoryId, item -> item));
            // 回填前复核是否允许显示待整理原因。
            boolean issue = fields.canView(archive.resource, "normalizeIssue");
            for (var row : rows) {
                // 映射失败不得展示为可选路径。
                var path = paths.get(row.getCategoryId());
                if (path == null || path.getNormalizeIssue() != null) {
                    if (issue) row.setNormalizeIssue(path == null ? "原分类缺失或已删除" : path.getNormalizeIssue());
                    continue;
                }
                // 所有路径字段同时满足物料分类及供应目录查看权。
                row.setMainName(path.getMainName());
                row.setFirstName(path.getFirstName());
                row.setSrmCategoryId(path.getSrmCategoryId());
                row.setSrmCategoryName(path.getSrmCategoryName());
            }
        }
        // 已由 protectSuppliers 隐去无权的关联，手填名称不进行猜测关联。
        var suppliers = rows.stream().map(MaterialItemVO::getSupplierId).filter(Objects::nonNull).distinct().toList();
        if (suppliers.isEmpty() || !fields.canView(archive.resource, "supplierName")) return;
        // 编码和名称使用往来单位各自的原字段权限，不允许料号冒充档案编码。
        boolean code = fields.canView("partnerSupplier", "code");
        // 限定当前公司供应商身份，仍可展示已停用的既有主供方。
        var current = partnerArchives.lambdaQuery().select(PartnerArchiveEntity::getId, PartnerArchiveEntity::getName,
                        PartnerArchiveEntity::getCode)
                .eq(PartnerArchiveEntity::getArchiveType, PartnerArchiveEnum.SUPPLIER_VALUE)
                .in(PartnerArchiveEntity::getId, suppliers).list().stream()
                .collect(Collectors.toMap(PartnerArchiveEntity::getId, item -> item));
        for (var row : rows) {
            // 原绑定名快照仅供追溯，页面同时提供当前名称。
            var supplier = current.get(row.getSupplierId());
            if (supplier == null) continue;
            if (code) row.setSupplierArchiveCode(supplier.getCode());
            row.setSupplierArchiveName(supplier.getName());
        }
    }

    /** 手填历史名称由物料字段单独授权，已绑定档案的名称快照还需供应商查询和名称权。 */
    private void protectSuppliers(List<MaterialItemVO> rows) {
        if (rows.stream().noneMatch(row -> row.getSupplierId() != null)) return;
        if (fields.canView(MaterialArchive.current().resource, "supplierName")
                && canReadSupplier()) return;
        for (var row : rows) {
            if (row.getSupplierId() != null) {
                row.setSupplierName(null);
                row.setSupplierId(null);
            }
        }
    }

    /** 执行流程：检查原节点及入口权限 -> 锁定现行对应 -> 拒绝提交期间改变或失效的路径。 */
    private void verifyDirectory(MaterialItemEntity row, Long expectedId) {
        if (expectedId == null) return;
        // 规范库必须在同一事务中核验映射，即使没有选择主供方也不能静默回到旧库。
        if (!canReadDirectory(MaterialArchive.current())) {
            throw failure(UserErrorCode.NO_PERMISSION, "无权使用规范供货分类", row.getId());
        }
        // 仅以原物料节点查询，不信任客户端的规范二级键。
        var paths = super.baseMapper.directoryRows(List.of(row.getCategoryId()), MaterialArchive.current().accessory(), true);
        check(paths.size() == 1 && paths.get(0).getNormalizeIssue() == null && expectedId.equals(paths.get(0).getSrmCategoryId()),
                "规范分类映射已变化，请刷新并重新选择分类");
    }

    /** 执行流程：检查是否真实转出 -> 记录旧供方、新供方和实际物料版本。 */
    private void recordTransfer(MaterialItemEntity old, MaterialItemEntity row) {
        // 首次补选和单纯改类没有转出方，不产生曾供方记录。
        if (old.getSupplierId() == null || old.getSupplierId().equals(row.getSupplierId())) return;
        // 仅使用锁内旧值与服务器落档版本，即使旧档从未有首存选商事实也能追溯。
        var history = new MaterialSupplierHistoryEntity();
        history.setMaterialId(old.getId());
        history.setPreviousSupplierId(old.getSupplierId());
        history.setNextSupplierId(row.getSupplierId());
        history.setMaterialVersion(row.getVersion());
        check(supplierHistory.insert(history) == 1, "供应商变更记录保存失败");
    }

    /** 绑定时用服务端名称，未动关联保留快照，解除关联同样校验权限。 */
    private void resolveSupplier(MaterialItemEntity row, MaterialItemEntity old) {
        Long previous = old == null ? null : old.getSupplierId();
        if (previous == null && row.getSupplierId() == null) {
            // 旧文本允许原样保留或清空，启用后新增或变更的名称必须来自真实档案。
            if (row.getSupplierName() != null && (old == null || !Objects.equals(row.getSupplierName(), old.getSupplierName()))) {
                check(!selection.enabled(SrmSwitchEnum.MATERIAL.name()), "请选择供应商档案，不能只填写供应商名称");
            }
            return;
        }
        if (previous != null && !previous.equals(row.getSupplierId()) && selection.enabled(SrmSwitchEnum.MATERIAL.name())) {
            // 转供和解除均须当前档案的独立操作权。取消绑定时同步清除旧名称。
            if (!StpAdminUtil.hasPermission(MaterialArchive.current().permission + "transfer")) {
                throw failure(UserErrorCode.NO_PERMISSION, "无权转供或解除主供方", row.getId());
            }
            if (row.getSupplierId() == null) {
                check(row.getSupplierName() == null || Objects.equals(old.getSupplierName(), row.getSupplierName()),
                        "解除供应商时不能改为手填名称");
                row.setSupplierName(null);
            }
        }
        if (Objects.equals(previous, row.getSupplierId()) && Objects.equals(old.getSupplierName(), row.getSupplierName())) return;
        if (!canReadSupplier()) {
            throw new BusinessException(UserErrorCode.NO_PERMISSION);
        }
        if (row.getSupplierId() != null) {
            row.setSupplierName(partnerArchives.referenceMaterialSupplier(row.getSupplierId()));
        }
    }
}
