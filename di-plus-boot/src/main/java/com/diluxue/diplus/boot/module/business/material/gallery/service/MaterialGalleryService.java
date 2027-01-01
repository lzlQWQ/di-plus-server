package com.diluxue.diplus.boot.module.business.material.gallery.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.ExcelUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.datachangelog.annotation.DataChangeAudit;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogActionEnum;
import com.diluxue.diplus.base.module.support.datachangelog.constant.DataChangeLogBusinessTypeEnum;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.boot.module.business.material.gallery.category.domain.entity.MaterialGalleryCategoryEntity;
import com.diluxue.diplus.boot.module.business.material.gallery.category.service.MaterialGalleryCategoryService;
import com.diluxue.diplus.boot.module.business.material.gallery.constant.MaterialGalleryStatus;
import com.diluxue.diplus.boot.module.business.material.gallery.dao.MaterialGalleryDao;
import com.diluxue.diplus.boot.module.business.material.gallery.domain.dto.MaterialGalleryAddDTO;
import com.diluxue.diplus.boot.module.business.material.gallery.domain.dto.MaterialGalleryUpdateDTO;
import com.diluxue.diplus.boot.module.business.material.gallery.domain.dto.query.MaterialGalleryQueryDTO;
import com.diluxue.diplus.boot.module.business.material.gallery.domain.entity.MaterialGalleryEntity;
import com.diluxue.diplus.boot.module.business.material.gallery.domain.vo.MaterialGalleryExcelVO;
import com.diluxue.diplus.boot.module.business.material.gallery.domain.vo.MaterialGalleryVO;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.design.PageRecords;
import com.diluxue.diplus.boot.module.system.design.PageWorkbook;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.diluxue.diplus.boot.module.business.material.gallery.domain.vo.MaterialGalleryPreviewVO;
import com.diluxue.diplus.boot.module.business.material.gallery.constant.MaterialGalleryFormat;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * 材质图册的原档校验与版本化维护。
 * @author Codex
 * @since 2026/12/31
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MaterialGalleryService implements PageRecords.ReferenceSource {

    /** 当前公司的参数资源。 */
    private static final String RESOURCE = "materialGallery";
    private final MaterialGalleryDao dao;
    private final PageDesignService design;
    private final UserService users;
    private final FieldAccess fields;
    private final DataScopeOperations scopes;
    private final DataScopeResolver resolver;

    private final MaterialGalleryFiles pictures;
    private final MaterialGalleryCategoryService categories;

    /** 上级与明细各取当前操作人自己的部门及本人范围。 */
    private static final DataScopeTypeEnum SCOPE = DataScopeTypeEnum.MATERIAL_GALLERY;
    /** 统一不可读、缺失和版本冲突提示，不回显目录或部门信息。 */
    private static final String CHANGED = "档案已变化或不在可用范围内，请重新查询";

    /** 判断业务条件 -> 失败仅记录固定原因 -> 抛出业务异常并由调用事务回滚。 */
    private static void check(boolean valid, String reason) {
        if (!valid) {
            // 不写名称、用户输入和请求体。
            log.error("材质图册校验失败，原因 {}", reason);
            throw new BusinessException(UserErrorCode.PARAM_ERROR, reason);
        }
    }

    /** 权限取交集 -> 任一缺失时阻断查询或变更。 */
    private static void require(boolean allowed) {
        if (!allowed) {
            // 记录当前操作人，拒绝响应不包含业务资料。
            log.error("材质图册权限不足，操作人 {}", RequestUtil.getRequestUserId());
            throw new BusinessException(UserErrorCode.NO_PERMISSION, "请核对材质图册的操作权、字段与记录范围");
        }
    }

    /** 获取当前用户与有效权限 -> 区分系统管理员身份与普通角色 -> 仅接受精确操作码。 */
    private static boolean allowed(String action) {
        // 开放应用和代办人使用当前受限身份，不按角色名特判。
        var user = RequestUtil.getRequestUser();
        var permissions = RequestUtil.getUserPermission();
        return user != null && (Boolean.TRUE.equals(user.getAdministratorFlag()) || permissions != null
                && permissions.getPermissionList() != null
                && permissions.getPermissionList().contains("material:gallery:" + action));
    }

    /** 复核查询与目标操作 -> 变更前重新校验有效会话。 */
    private static void writable(String action) {
        // 写入不能借新增、删除权限绕过查询。
        require(allowed("query") && allowed(action));
        RequestUtil.verifyCurrentSession();
    }

    /** 校验查看和新增填写的交集 -> 未给值的非必填字段不要求授权。 */
    private void creating(String key, Object value) {
        // 可选字段未填写时不必授予编辑权，提供了受控值才核验。
        if (value != null) require(fields.canView(RESOURCE, key) && fields.canEdit(RESOURCE + "Create", key));
    }

    /** 绑定当前部门和本人范围 -> 保持分页、详情、导出与引用在同一边界。 */
    private LambdaQueryWrapper<MaterialGalleryEntity> scoped(LambdaQueryWrapper<MaterialGalleryEntity> query) {
        // 禁止以额外人员查看范围扩展分类可选项。
        return scopes.query(query, SCOPE, MaterialGalleryEntity::getDepartmentId, MaterialGalleryEntity::getCreateBy);
    }

    /**
     * 校验查询条件 -> 按真实主键限定本人或部门 -> 写入口再对该行加排它锁 -> 拒绝失效记录。
     * @param id 目标目录记录
     * @param lock 是否在当前写事务内锁定该记录
     * @return 当前有权操作的记录
     */
    private MaterialGalleryEntity record(Long id, boolean lock) {
        // 先交给既有权限包装器再追加锁，避免原始 SQL 侵入权限条件。
        require(allowed("query"));
        var q = scoped(Wrappers.lambdaQuery(MaterialGalleryEntity.class).eq(MaterialGalleryEntity::getId, id));
        if (lock) q.last("FOR UPDATE");
        // 数据不存在和授权不足给予同一提示，禁止探测范围外的记录。
        var row = dao.selectOne(q);
        check(row != null, CHANGED);
        return row;
    }

    /** 当前档案必须有关系字段查看权，选择与移类另核实原分类权限及真实来源。 */
    private MaterialGalleryCategoryEntity source(Long id, boolean lock) {
        if (id == null) return null;
        require(fields.canView(RESOURCE, "categoryId"));
        // 所属分类不按主档的缓存、同名字段或前端显示文本推断。
        return categories.readSource(id, lock);
    }

    /** 检查真实分类及可见列 -> 按范围筛选 -> 表头、搜索、动态条件共同参与总数。 */
    private LambdaQueryWrapper<MaterialGalleryEntity> conditions(MaterialGalleryQueryDTO query) {
        require(allowed("query"));
        source(query.getCategoryId(), false);
        return scoped(design.restrict(query.toWrapper(), RESOURCE, query.getExtensionFilter()));
    }

    /** 仅对当前页主键批量读取来源、审计和动态值。 */
    @Transactional(readOnly = true)
    public PageResult<MaterialGalleryVO> queryPage(MaterialGalleryQueryDTO input) {
        var filter = conditions(input);
        Page<MaterialGalleryEntity> page = dao.selectPage(PageUtil.convert2PageQuery(input), filter);
        return PageUtil.convert2PageResult(page, views(page.getRecords(), false));
    }

    /** 先确认本级读取范围 -> 按同一逻辑裁剪二次来源与图片。 */
    @Transactional(readOnly = true)
    public MaterialGalleryVO queryDetail(Long id) {
        // 不信任浏览器上一次查询所带出的主键和分类关系。
        return views(List.of(record(id, false)), true).getFirst();
    }

    /** 批量查分类与已绑定原件 -> 仅回传仍获准的来源键、名称和图片存在标志 -> 补充公司布局。 */
    private List<MaterialGalleryVO> views(List<MaterialGalleryEntity> rows, boolean detail) {
        var result = BeanUtil.copyList(rows, MaterialGalleryVO.class);
        var ids = rows.stream().map(MaterialGalleryEntity::getCategoryId).filter(Objects::nonNull).collect(Collectors.toSet());
        var labels = fields.canView(RESOURCE, "categoryId") ? categories.labels(ids) : Map.<Long, String>of();
        // 文件元数据和上传人姓名需要各自的查看权，不把文件表主键和对象键返回客户端。
        var originals = fields.canView(RESOURCE, "picture")
                ? pictures.load(rows.stream().map(MaterialGalleryEntity::getPicture).filter(Objects::nonNull).toList())
                : Map.<Long, FileVO>of();
        var authorized = new HashMap<Long, FileVO>();
        for (int index = 0; index < rows.size(); index++) {
            var row = rows.get(index);
            var value = result.get(index);
            var key = row.getCategoryId();
            // 来源撤权、超出范围或已失效时同时清除标签和主键。
            boolean visible = key == null || labels.containsKey(key);
            if (!visible) value.setCategoryId(null);
            else if (key != null) value.setCategoryLabel(labels.get(key));
            if (!visible || row.getPicture() == null) continue;
            var file = originals.get(row.getPicture());
            if (MaterialGalleryFiles.matches(file, false, row.getId(), false)) {
                authorized.put(row.getId(), file);
                value.setPicture(true);
                // 授权后只提供预览分流所需的标准类型。
                value.setPictureType(MaterialGalleryFormat.find(file.getFileType()).getValue());
                if (fields.canView(RESOURCE, "uploadedAt")) value.setUploadedAt(file.getCreateTime());
            }
        }
        // 员工范围按当前身份实时解析，禁止回退到文件表中的快照姓名。
        if (!authorized.isEmpty() && fields.canView(RESOURCE, "uploader")) {
            var names = users.visibleNames(authorized.values().stream().map(FileVO::getCreateBy)
                    .filter(Objects::nonNull).distinct().toList());
            for (var value : result) {
                var file = authorized.get(value.getId());
                if (file != null && file.getCreateBy() != null) value.setUploader(names.get(file.getCreateBy()));
            }
        }
        users.fillAuditNames(result, RESOURCE, detail);
        design.fill(RESOURCE, result);
        return result;
    }

    /** 校验通用上传权限 -> 对应新增或编辑图片权限 -> 编辑还要复查原档版本及其分类。 */
    private void uploadRight(Long id, Integer version) {
        writable(id == null ? "add" : "update");
        var user = RequestUtil.getRequestUser();
        var permissions = RequestUtil.getUserPermission();
        require(Boolean.TRUE.equals(user.getAdministratorFlag()) || permissions != null
                && permissions.getPermissionList() != null && permissions.getPermissionList().contains("support:file:upload"));
        require(fields.canView(RESOURCE, "picture") && fields.canEdit(id == null ? RESOURCE + "Create" : RESOURCE, "picture"));
        if (id == null) {
            check(version == null, CHANGED);
            RequestUtil.requireOpenRoute("POST /openapi/material/gallery");
        } else {
            RequestUtil.requireOpenRoute("PUT /openapi/material/gallery");
            var old = record(id, false);
            check(old.getVersion().equals(version), CHANGED);
            source(old.getCategoryId(), false);
            draft(old);
        }
    }

    /** 仅授权的新增或编辑者可上传私有图片，未绑定前不可预览原件。 */
    public String upload(Long id, Integer version, MultipartFile file) {
        // 前后两次授权之间使用独立的临时文件，不写入档案。
        uploadRight(id, version);
        return pictures.upload(file, false, id);
    }

    /** 放弃本人同一用途、同一上传目标的未绑定对象，不碰已绑定文件。 */
    @Transactional(rollbackFor = Exception.class)
    public void discard(Long id, Integer version, Long fileId) {
        // 绑定和丢弃在文件服务中共用条件写。
        uploadRight(id, version);
        pictures.discard(fileId, false, id);
    }

    /** 每次读图重新核对原档详情、字段、版本、分类及文件绑定，旧地址不携带授权。 */
    private MaterialGalleryEntity originalAttachment(Long id, Integer version) {
        require(fields.canView(RESOURCE, "picture"));
        RequestUtil.requireOpenRoute("GET /openapi/material/gallery/{id}");
        var row = record(id, false);
        check(row.getVersion().equals(version), CHANGED);
        source(row.getCategoryId(), false);
        return row;
    }

    /** 原件读取不接受客户端指定的文件主键、存储路径或 MIME。 */
    public void download(Long id, Integer version, HttpServletResponse response) throws IOException {
        var row = originalAttachment(id, version);
        pictures.download(row.getId(), row.getPicture(), false, response);
    }

    /** 工作簿预览与原件读取使用相同的档案、字段、来源、版本及应用边界。 */
    public MaterialGalleryPreviewVO previewWorkbook(Long id, Integer version) throws IOException {
        RequestUtil.requireOpenRoute("GET /openapi/material/gallery/{id}/picture");
        var row = originalAttachment(id, version);
        return pictures.preview(row.getId(), row.getPicture(), false);
    }

    /** 复核本层和上级 -> 按完整查询取全部行 -> 转换枚举与姓名 -> 同序追加公司可见动态列。 */
    @Transactional(readOnly = true)
    public MaterialGalleryExcelVO.Sheet exportRows(MaterialGalleryQueryDTO input) {
        // 导出操作、查询、表头和动态字段四项共同控制返回内容。
        require(allowed("export"));
        // 多取一条识别超限，禁止静默截断或只导出当前页。
        var source = dao.selectList(new Page<>(1, 10001, false), conditions(input));
        check(!source.isEmpty() && source.size() <= 10000, "没有可导出数据或超过一万条，请调整条件");
        // 固定字段由 ExcelUtil 依据字段目录再次裁剪，不输出父键和审计账号主键。
        var values = views(source, false);
        var rows = values.stream().map(value -> {
            // 不导出文件地址、原始键及人员账号。
            var row = BeanUtil.copy(value, MaterialGalleryExcelVO.class);
            row.setUploadedAt(Objects.toString(value.getUploadedAt(), null));
            row.setPicture(Boolean.TRUE.equals(value.getPicture()) ? "已上传" : null);
            row.setStatus(MaterialGalleryStatus.valueOf(value.getStatus()).getDesc());
            row.setApprovedTime(Objects.toString(value.getApprovedTime(), null));
            row.setCreateTime(Objects.toString(value.getCreateTime(), null));
            row.setUpdateTime(Objects.toString(value.getUpdateTime(), null));
            return row;
        }).toList();
        // 与列表完全一致的列顺序，统一解析人员与字典文字。
        var columns = PageWorkbook.reportColumns(design.schema(RESOURCE)).stream().map(column ->
                new ExcelUtil.DynamicColumn(column.field().name(), values.stream().<Object>map(row ->
                        PageWorkbook.reportText(column, row.getExtensions() == null ? null
                                : row.getExtensions().get(column.field().code()))).toList())).toList();
        return new MaterialGalleryExcelVO.Sheet(rows, columns);
    }

    /** 读取执行人的实际部门 -> 校验新增记录能在本人或部门范围内回读。 */
    private Long department() {
        // 新建归属只从当前可信身份取得。
        var id = RequestUtil.getRequestUser().getDepartmentId();
        var scope = resolver.resolve(SCOPE);
        require(id != null && id > 0 && (scope.kind() == ResolvedDataScope.Kind.ALL
                || scope.kind() == ResolvedDataScope.Kind.SELF || scope.kind() == ResolvedDataScope.Kind.SELF_OR_DEPARTMENTS
                || scope.kind() == ResolvedDataScope.Kind.DEPARTMENTS && scope.departmentIds().contains(id)));
        return id;
    }

    /** 保存前核对名称与本类字段，空白备注视作清空。 */
    private static void normalize(MaterialGalleryEntity row) {
        row.setName(StringUtils.stripToNull(row.getName()));
        check(row.getName() != null && row.getName().length() <= 120, "请填写有效名称");
        row.setRemark(StringUtils.stripToNull(row.getRemark()));
        check(row.getCategoryId() != null, "请选择所属分类");
    }

    /** 复核新增授权与字段 -> 验证所选分类的原版本 -> 锁定可用上级 -> 本级与扩展同事务建档。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.MATERIAL_GALLERY_VALUE,
            action = DataChangeLogActionEnum.INSERT, targetDataId = "#result", operation = "新增材质图册")
    public String create(MaterialGalleryAddDTO input) {
        // 不允许新增角色写入普通查看范围外的列。
        writable("add");
        creating("categoryId", input.getCategoryId());
        creating("name", input.getName());
        creating("picture", input.getPicture());
        creating("remark", input.getRemark());
        // 仅接受当前可选的真实分类，来源与版本缺一不可。
        check((input.getCategoryId() == null) == (input.getCategoryVersion() == null), "请重新选择所属分类");
        var root = source(input.getCategoryId(), true);
        if (root != null) check(root.getVersion().equals(input.getCategoryVersion()), CHANGED);
        var row = BeanUtil.copy(input, MaterialGalleryEntity.class);
        row.setDepartmentId(department());
        row.setVersion(0);
        row.setStatus(MaterialGalleryStatus.DRAFT.name());
        normalize(row);
        design.validateRequired(RESOURCE, row, null);
        RequestUtil.verifyCurrentSession();
        // 不用同名材质覆盖原记录。
        check(dao.insert(row) == 1, CHANGED);
        if (row.getPicture() != null) {
            RequestUtil.requireOpenRoute("POST /openapi/material/gallery/pictures");
            uploadRight(null, null);
            pictures.bind(row.getPicture(), false, null, row.getId());
        }
        // 原档、文件绑定和动态字段任一失败均回滚。
        design.save(RESOURCE, row.getId(), input.getExtensions(), true);
        log.info("材质图册新增，主键 {}", row.getId());
        return row.getId().toString();
    }

    /** 按原档及来源键定位 -> 先锁所属分类再锁本行 -> 复核版本和真实归属。 */
    private MaterialGalleryEntity locked(Long id, Integer version) {
        var first = record(id, false);
        source(first.getCategoryId(), true);
        var row = record(id, true);
        check(row.getVersion().equals(version) && Objects.equals(first.getCategoryId(), row.getCategoryId()), CHANGED);
        return row;
    }

    /** 锁定原版本 -> 只合并授权且明确提交的字段 -> 同事务保存动态值 -> 重新约束版本和范围更新。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.MATERIAL_GALLERY_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "修改材质图册")
    public void update(MaterialGalleryUpdateDTO input) {
        // 校验归属与预期版本后，框架增量合并会拒绝未授权提交。
        writable("update");
        var old = locked(input.getId(), input.getVersion());
        draft(old);
        boolean assigning = fields.submitted(input, "categoryId");
        if (assigning) {
            // 移类不能借普通更新绕开操作授权或复用失效的选项。
            require(fields.canView(RESOURCE, "categoryId") && fields.canEdit(RESOURCE, "categoryId"));
            if (!Objects.equals(input.getCategoryId(), old.getCategoryId())) require(allowed("move"));
            check((input.getCategoryId() == null) == (input.getCategoryVersion() == null), "请重新选择所属分类");
            var target = source(input.getCategoryId(), true);
            if (target != null) check(target.getVersion().equals(input.getCategoryVersion()), CHANGED);
        } else {
            check(input.getCategoryVersion() == null, "请重新选择所属分类");
        }
        var merged = fields.merge(BeanUtil.copy(old, MaterialGalleryUpdateDTO.class), input);
        var row = BeanUtil.copy(merged, MaterialGalleryEntity.class);
        normalize(row);
        // 公司追加规则按原值和合并结果判断，无权或既有空值不强制补录。
        design.validateRequired(RESOURCE, row, old);
        // 逐列仅写明确提交且归一化后有变化的字段，不覆盖隐藏值和原分类。
        var patch = Wrappers.lambdaUpdate(MaterialGalleryEntity.class)
                .eq(MaterialGalleryEntity::getId, old.getId()).eq(MaterialGalleryEntity::getVersion, old.getVersion());
        // 只针对明确提交且当前仍可编辑的变化列写入，隐藏列和版本不从请求回填。
        patch.set(fields.submitted(input, "categoryId") && !Objects.equals(old.getCategoryId(), row.getCategoryId()),
                MaterialGalleryEntity::getCategoryId, row.getCategoryId());
        patch.set(fields.submitted(input, "name") && !Objects.equals(old.getName(), row.getName()),
                MaterialGalleryEntity::getName, row.getName());
        patch.set(fields.submitted(input, "remark") && !Objects.equals(old.getRemark(), row.getRemark()),
                MaterialGalleryEntity::getRemark, row.getRemark());
        if (fields.submitted(input, "picture") && !Objects.equals(old.getPicture(), row.getPicture())) {
            require(fields.canView(RESOURCE, "picture") && fields.canEdit(RESOURCE, "picture"));
            if (row.getPicture() != null) {
                RequestUtil.requireOpenRoute("POST /openapi/material/gallery/{id}/pictures");
                uploadRight(old.getId(), old.getVersion());
                pictures.bind(row.getPicture(), false, old.getId(), old.getId());
            }
            patch.set(MaterialGalleryEntity::getPicture, row.getPicture());
        }
        boolean extra = input.getExtensions() != null && design.save(RESOURCE, old.getId(), input.getExtensions(), false);
        if (!extra && StringUtils.isBlank(patch.getSqlSet())) return;
        // 原版本和部门范围必须在提交时仍然有效。
        patch.set(MaterialGalleryEntity::getVersion, old.getVersion() + 1);
        RequestUtil.verifyCurrentSession();
        check(dao.update(new MaterialGalleryEntity(), scopes.update(patch, SCOPE,
                MaterialGalleryEntity::getDepartmentId, MaterialGalleryEntity::getCreateBy)) == 1, CHANGED);
        // 日志只记录目标主键，不含字段内容。
        log.info("材质图册修改，主键 {}", old.getId());
    }

    /** 锁原记录 -> 全范围锁读仍在用的子级 -> 确认无引用后按原版本与范围逻辑删除。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.MATERIAL_GALLERY_VALUE,
            action = DataChangeLogActionEnum.DELETE, targetDataId = "#input.id", operation = "删除材质图册")
    public void delete(MaterialGalleryUpdateDTO.Action input) {
        // 先复核当前操作人，不将上级范围代替子级范围。
        writable("delete");
        var old = locked(input.getId(), input.getVersion());
        draft(old);
        var patch = Wrappers.lambdaUpdate(MaterialGalleryEntity.class)
                .eq(MaterialGalleryEntity::getId, old.getId()).eq(MaterialGalleryEntity::getVersion, old.getVersion())
                .set(MaterialGalleryEntity::getDeleted, true).set(MaterialGalleryEntity::getVersion, old.getVersion() + 1);
        RequestUtil.verifyCurrentSession();
        check(dao.update(new MaterialGalleryEntity(), scopes.update(patch, SCOPE,
                MaterialGalleryEntity::getDepartmentId, MaterialGalleryEntity::getCreateBy)) == 1, CHANGED);
        // 不输出关联或受控名称。
        log.info("材质图册删除，主键 {}", old.getId());
    }

    /** 原档提交审核 -> 逐项复核已保存的材质和原分类 -> 仅修改审核状态及审计信息。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.MATERIAL_GALLERY_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "审核材质图册")
    public void approve(MaterialGalleryUpdateDTO.Action input) {
        // 已审核行不能重复办理。
        transition(input, true);
    }

    /** 撤销审核 -> 保留材质、图片与扩展 -> 清除本轮审核人和时间。 */
    @Transactional(rollbackFor = Exception.class)
    @DataChangeAudit(businessType = DataChangeLogBusinessTypeEnum.MATERIAL_GALLERY_VALUE,
            action = DataChangeLogActionEnum.UPDATE, targetDataId = "#input.id", operation = "撤销审核材质图册")
    public void unapprove(MaterialGalleryUpdateDTO.Action input) {
        // 不因重新打开而自动复制、替换或解除图片绑定。
        transition(input, false);
    }

    /** 按原行版本和状态单向转换 -> 审核人、审核时间由服务端生成。 */
    private void transition(MaterialGalleryUpdateDTO.Action input, boolean approve) {
        writable(approve ? "approve" : "unapprove");
        require(fields.canView(RESOURCE, "name") && fields.canView(RESOURCE, "status"));
        var old = locked(input.getId(), input.getVersion());
        String from = approve ? MaterialGalleryStatus.DRAFT.name() : MaterialGalleryStatus.APPROVED.name();
        String to = approve ? MaterialGalleryStatus.APPROVED.name() : MaterialGalleryStatus.DRAFT.name();
        check(from.equals(old.getStatus()), "当前状态不允许此操作");
        // 审核前必须仍能读取当前原件，撤销审核允许修复已失效图片。
        if (approve && old.getPicture() != null) {
            require(fields.canView(RESOURCE, "picture"));
            var file = pictures.load(List.of(old.getPicture())).get(old.getPicture());
            require(MaterialGalleryFiles.matches(file, false, old.getId(), false));
        }
        var patch = Wrappers.lambdaUpdate(MaterialGalleryEntity.class)
                .eq(MaterialGalleryEntity::getId, old.getId()).eq(MaterialGalleryEntity::getVersion, old.getVersion())
                .eq(MaterialGalleryEntity::getStatus, from)
                .set(MaterialGalleryEntity::getStatus, to).set(MaterialGalleryEntity::getVersion, old.getVersion() + 1)
                .set(MaterialGalleryEntity::getApprovedBy, approve ? RequestUtil.getRequestUserId() : null)
                .set(MaterialGalleryEntity::getApprovedTime, approve ? LocalDateTime.now() : null);
        RequestUtil.verifyCurrentSession();
        check(dao.update(new MaterialGalleryEntity(), scopes.update(patch, SCOPE,
                MaterialGalleryEntity::getDepartmentId, MaterialGalleryEntity::getCreateBy)) == 1, CHANGED);
        log.info("材质审核状态变更，主键 {}，状态 {}", old.getId(), to);
    }

    /** 修改、移动、删除或重新上传只对可见的草稿生效。 */
    private void draft(MaterialGalleryEntity row) {
        require(fields.canView(RESOURCE, "status"));
        check(MaterialGalleryStatus.DRAFT.name().equals(row.getStatus()), "请先撤销审核");
    }

    /** 当前扩展来源限定为本档案自身。 */
    @Override
    public Set<PageModule> referenceModules() {
        // 关联分类与图册是不同的来源，不共享主键集。
        return Set.of(PageModule.materialGallery);
    }

    /** 引用预览与投影不能绕开查询、应用路径及本人或部门范围。 */
    @Override
    @Transactional(readOnly = true)
    public List<Long> referenceIds(PageModule module, List<Long> ids) {
        require(module == PageModule.materialGallery && allowed("query"));
        if (ids.isEmpty()) return List.of();
        RequestUtil.requireOpenRoute("GET /openapi/material/gallery/{id}");
        // 仅返回本次申请且可读的真实主键。
        return dao.selectList(scoped(Wrappers.lambdaQuery(MaterialGalleryEntity.class)
                .select(MaterialGalleryEntity::getId).in(MaterialGalleryEntity::getId, ids)))
                .stream().map(MaterialGalleryEntity::getId).toList();
    }
}
