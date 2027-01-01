package com.diluxue.diplus.boot.module.business.material.gallery.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResolvedDataScope;
import com.diluxue.diplus.base.common.domain.UserPermission;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.boot.module.business.material.gallery.dao.MaterialGalleryDao;
import com.diluxue.diplus.boot.module.business.material.gallery.domain.dto.MaterialGalleryAddDTO;
import com.diluxue.diplus.boot.module.business.material.gallery.domain.dto.MaterialGalleryUpdateDTO;
import com.diluxue.diplus.boot.module.business.material.gallery.domain.entity.MaterialGalleryEntity;
import com.diluxue.diplus.boot.module.business.material.gallery.domain.vo.MaterialGalleryExcelVO;
import com.diluxue.diplus.boot.module.business.material.gallery.domain.vo.MaterialGalleryVO;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeResolver;
import com.diluxue.diplus.boot.module.system.design.PageDesignService;
import com.diluxue.diplus.boot.module.system.design.PageModule;
import com.diluxue.diplus.boot.module.system.user.service.UserService;
import com.diluxue.diplus.base.common.enumeration.UserTypeEnum;
import com.diluxue.diplus.base.common.util.BizNoUtil;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.boot.module.business.material.gallery.category.dao.MaterialGalleryCategoryDao;
import com.diluxue.diplus.boot.module.business.material.gallery.category.domain.dto.MaterialGalleryCategoryAddDTO;
import com.diluxue.diplus.boot.module.business.material.gallery.category.domain.dto.MaterialGalleryCategoryUpdateDTO;
import com.diluxue.diplus.boot.module.business.material.gallery.category.domain.entity.MaterialGalleryCategoryEntity;
import com.diluxue.diplus.boot.module.business.material.gallery.category.domain.vo.MaterialGalleryCategoryExcelVO;
import com.diluxue.diplus.boot.module.business.material.gallery.category.domain.vo.MaterialGalleryCategoryVO;
import com.diluxue.diplus.boot.module.business.material.gallery.category.service.MaterialGalleryCategoryService;
import java.util.List;
import java.util.Set;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 材质图册独立授权、父级锁和二次来源范围校验，不需要真实数据库。
 * @author Codex
 * @since 2026/12/31
 */
class MaterialGalleryServiceTest {
    /** 按场景模拟撤权、版本和重复校验。 */
    private final MaterialGalleryDao dao = mock(MaterialGalleryDao.class);
    /** 真实数据范围包装器只读取本用例提供的有效范围。 */
    private final DataScopeResolver resolver = mock(DataScopeResolver.class);
    /** 逐项改变关联、创建与查询的字段权限。 */
    private final FieldAccess access = mock(FieldAccess.class);
    /** 不写实际业务动态值。 */
    private final PageDesignService design = mock(PageDesignService.class);
    /** 独立用户的菜单授权，不借超级管理员绕过检查。 */
    private final UserPermission rights = new UserPermission();
    /** 仅使用人工构造的元数据，不接触旧媒体。 */
    private final MaterialGalleryFiles pictures = mock(MaterialGalleryFiles.class);
    private final MaterialGalleryCategoryDao groups = mock(MaterialGalleryCategoryDao.class);
    private final MaterialGalleryCategoryService categories = new MaterialGalleryCategoryService(groups, design,
            mock(UserService.class), access, new DataScopeOperations(resolver), resolver, pictures, dao, mock(BizNoUtil.class));
    private final MaterialGalleryService service = new MaterialGalleryService(dao, design, mock(UserService.class),
            access, new DataScopeOperations(resolver), resolver, pictures, categories);

    /** 在内存中初始化真实字段映射和范围，不使用数据库或管理员捷径。 */
    @BeforeEach
    void setup() {
        for (var type : List.of(MaterialGalleryEntity.class, MaterialGalleryCategoryEntity.class)) {
            if (TableInfoHelper.getTableInfo(type) == null) {
                TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), type.getSimpleName()), type);
            }
        }
        // 设置本人可见，分类、业务操作与字段分别授权。
        var user = mock(RequestUser.class);
        when(user.getDepartmentId()).thenReturn(4L);
        when(user.getUserId()).thenReturn(8L);
        when(user.getUserType()).thenReturn(UserTypeEnum.ADMIN_USER);
        RequestUtil.setRequestUser(user);
        RequestUtil.setPermissionSource(() -> rights);
        rights.setPermissionList(List.of("material:gallery:query", "material:gallery:add", "material:gallery:update",
                "material:gallery:delete", "material:gallery:approve", "material:gallery:unapprove",
                "material:galleryCategory:query", "material:galleryCategory:add", "material:galleryCategory:update",
                "material:galleryCategory:move", "material:galleryCategory:delete", "support:file:upload"));
        when(resolver.resolve(any())).thenReturn(new ResolvedDataScope(ResolvedDataScope.Kind.SELF, 8L, List.of(), 4L));
        when(access.canView(anyString(), anyString())).thenReturn(true);
        when(access.canEdit(anyString(), anyString())).thenReturn(true);
    }

    /** 清除应用和用户身份，场景之间不传递有效授权。 */
    @AfterEach
    void release() {
        RequestUtil.remove();
    }

    /** 分类同名但真实主键与编码不同。 */
    private static MaterialGalleryCategoryEntity category(Long id, Long parent) {
        var row = new MaterialGalleryCategoryEntity();
        row.setId(id);
        row.setVersion(2);
        row.setCode("GA" + id);
        row.setName("平纹");
        row.setParentId(parent);
        return row;
    }

    /** 已有材质的主键、来源及状态。 */
    private static MaterialGalleryEntity row(String status) {
        var row = new MaterialGalleryEntity();
        row.setId(91L);
        row.setCategoryId(41L);
        row.setVersion(3);
        row.setStatus(status);
        row.setName("平纹");
        return row;
    }

    /** 审核、撤销与删除都只使用本次原档和版本。 */
    private static MaterialGalleryUpdateDTO.Action action() {
        var op = new MaterialGalleryUpdateDTO.Action();
        op.setId(91L);
        op.setVersion(3);
        return op;
    }

    /** 检查两套字段目录、更新和导出配置，技术参数不能配置为普通业务字段。 */
    @Test
    void distinctRegistries() {
        var fields = new FieldAccess(MaterialGalleryVO.class, MaterialGalleryVO.Create.class,
                MaterialGalleryAddDTO.class, MaterialGalleryUpdateDTO.class, MaterialGalleryExcelVO.class,
                MaterialGalleryCategoryVO.class, MaterialGalleryCategoryVO.Create.class, MaterialGalleryCategoryAddDTO.class,
                MaterialGalleryCategoryUpdateDTO.class, MaterialGalleryCategoryExcelVO.class);
        for (var name : List.of("materialGallery", "materialGalleryCategory")) {
            assertTrue(fields.definition(name, "picture").editable());
            assertTrue(fields.definition(name + "Create", "picture").editable());
            assertFalse(fields.definition(name, "uploader").editable());
        }
        assertFalse(fields.definition("materialGallery", "status").editable());
        assertTrue(fields.catalog().stream().noneMatch(field ->
                Set.of("id", "version", "categoryVersion", "parentVersion", "categoryLabel", "parentLabel").contains(field.fieldCode())));
        assertEquals(Set.of(PageModule.materialGallery), service.referenceModules());
        assertEquals(Set.of(PageModule.materialGalleryCategory), categories.referenceModules());
    }

    /** 名称相同仍使用真实分类和无损主键，临时图片同一事务绑定，仅在保存成功后写动态值。 */
    @Test
    void exactSourceAndPicture() {
        var input = new MaterialGalleryAddDTO();
        input.setName("  平纹 ");
        input.setCategoryId(41L);
        input.setCategoryVersion(2);
        input.setPicture(101L);
        when(groups.selectOne(any())).thenReturn(category(41L, null));
        when(dao.insert(any(MaterialGalleryEntity.class))).thenAnswer(call -> {
            call.getArgument(0, MaterialGalleryEntity.class).setId(9007199254740993L);
            return 1;
        });
        assertEquals("9007199254740993", service.create(input));
        var saved = ArgumentCaptor.forClass(MaterialGalleryEntity.class);
        verify(dao).insert(saved.capture());
        assertEquals(41L, saved.getValue().getCategoryId());
        assertEquals("平纹", saved.getValue().getName());
        assertEquals("DRAFT", saved.getValue().getStatus());
        verify(pictures).bind(101L, false, null, 9007199254740993L);
        verify(design).save("materialGallery", 9007199254740993L, null, true);
    }

    /** 上传者不能绕过新增图片填写权限、上级字段和来源原版本。 */
    @Test
    void sourcePermissionsAndVersion() {
        var input = new MaterialGalleryAddDTO();
        input.setCategoryId(41L);
        input.setCategoryVersion(2);
        input.setName("平纹");
        input.setPicture(101L);
        when(access.canEdit("materialGalleryCreate", "picture")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.create(input));
        when(access.canEdit("materialGalleryCreate", "picture")).thenReturn(true);
        when(access.canView("materialGalleryCategory", "code")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.create(input));
        when(access.canView("materialGalleryCategory", "code")).thenReturn(true);
        when(groups.selectOne(any())).thenReturn(category(41L, null));
        input.setCategoryVersion(1);
        assertThrows(BusinessException.class, () -> service.create(input));
        verifyNoInteractions(dao, pictures);
    }

    /** 旧页签中的材质 ID 不能在来源撤权后继续读图或取得原分类主键。 */
    @Test
    void hiddenSourceClearsIdAndBlocksPicture() throws Exception {
        var row = row("DRAFT");
        row.setPicture(101L);
        when(dao.selectOne(any())).thenReturn(row);
        when(access.canView("materialGalleryCategory", "name")).thenReturn(false);
        var value = service.queryDetail(91L);
        assertNull(value.getCategoryId());
        assertNull(value.getCategoryLabel());
        assertNull(value.getPicture());
        assertThrows(BusinessException.class, () -> service.download(91L, 3, null));
        when(access.canView("materialGallery", "picture")).thenReturn(false);
        assertThrows(BusinessException.class, () -> service.download(91L, 3, null));
        verify(pictures, never()).download(any(), any(), anyBoolean(), any());
    }

    /** 原分类任一跨部门引用仍生效，删除必须受阻。 */
    @Test
    void preventBreakingOtherDepartments() {
        var op = new MaterialGalleryCategoryUpdateDTO.Action();
        op.setId(41L);
        op.setVersion(2);
        when(groups.selectOne(any())).thenReturn(category(41L, null));
        when(groups.selectList(any())).thenReturn(List.of());
        when(dao.selectList(any())).thenReturn(List.of(row("DRAFT")));
        assertThrows(BusinessException.class, () -> categories.delete(op));
        verify(groups, never()).update(any(MaterialGalleryCategoryEntity.class), any());
    }

    /** 在第二层移动时校验整个目标祖先链，不能形成环。 */
    @Test
    void noCycleOrSameTarget() {
        var op = new MaterialGalleryCategoryUpdateDTO();
        op.setId(41L);
        op.setVersion(2);
        op.setParentId(42L);
        op.setParentVersion(2);
        var original = category(41L, null);
        when(groups.selectOne(any())).thenReturn(original, original, category(42L, 41L), original);
        when(access.submitted(op, "parentId")).thenReturn(true);
        assertThrows(BusinessException.class, () -> categories.update(op));
        verify(groups, never()).update(any(MaterialGalleryCategoryEntity.class), any());
    }

    /** 仅有编辑权不可借提交分类键实施移类。 */
    @Test
    void moveRequiresIndependentAction() {
        var op = new MaterialGalleryUpdateDTO();
        op.setId(91L);
        op.setVersion(3);
        op.setCategoryId(42L);
        op.setCategoryVersion(2);
        when(dao.selectOne(any())).thenReturn(row("DRAFT"));
        when(groups.selectOne(any())).thenReturn(category(41L, null));
        when(access.submitted(op, "categoryId")).thenReturn(true);
        assertThrows(BusinessException.class, () -> service.update(op));
        verify(dao, never()).update(any(MaterialGalleryEntity.class), any());
    }

    /** 已审核不允许编辑、删除或重复审核，撤销审核使用原版本。 */
    @Test
    void approvedRecordsAreStable() {
        when(dao.selectOne(any())).thenReturn(row("APPROVED"));
        when(groups.selectOne(any())).thenReturn(category(41L, null));
        var update = new MaterialGalleryUpdateDTO();
        update.setId(91L);
        update.setVersion(3);
        assertThrows(BusinessException.class, () -> service.update(update));
        assertThrows(BusinessException.class, () -> service.delete(action()));
        assertThrows(BusinessException.class, () -> service.approve(action()));
        var stale = action();
        stale.setVersion(2);
        assertThrows(BusinessException.class, () -> service.unapprove(stale));
        when(dao.update(any(MaterialGalleryEntity.class), any())).thenReturn(1);
        service.unapprove(action());
        verify(dao).update(any(MaterialGalleryEntity.class), any());
    }

    /** 受保护图片不能在分类、不同用户、不同应用和不同编辑目标之间重绑。 */
    @Test
    void uploadedFileCannotBeRepurposed() {
        var file = new FileVO();
        file.setId(101L);
        file.setFolderType(FileFolderTypeEnum.MATERIAL_GALLERY.getValue());
        file.setFileType("png");
        file.setCreateBy(8L);
        file.setCreatorUserType(UserTypeEnum.ADMIN_USER.getValue());
        file.setFileKey(FileFolderTypeEnum.MATERIAL_GALLERY.getFolder() + "g-0-91/demo.png");
        assertTrue(FileFolderTypeEnum.isProtectedKey(file.getFileKey()));
        assertTrue(MaterialGalleryFiles.matches(file, false, 91L, true));
        assertFalse(MaterialGalleryFiles.matches(file, true, 91L, true));
        assertFalse(MaterialGalleryFiles.matches(file, false, null, true));
        assertFalse(MaterialGalleryFiles.matches(file, false, 92L, true));
        file.setCreateBy(7L);
        assertFalse(MaterialGalleryFiles.matches(file, false, 91L, true));
        file.setCreateBy(8L);
        file.setBusinessId(91L);
        assertFalse(MaterialGalleryFiles.matches(file, false, 91L, true));
        assertTrue(MaterialGalleryFiles.matches(file, false, 91L, false));
        assertFalse(MaterialGalleryFiles.matches(file, false, 92L, false));
        RequestUtil.setOpenAccount(721L);
        assertFalse(MaterialGalleryFiles.matches(file, false, 91L, false));
        file.setFileKey(FileFolderTypeEnum.MATERIAL_GALLERY.getFolder() + "g-721-91/demo.png");
        assertTrue(MaterialGalleryFiles.matches(file, false, 91L, false));
        // 工作簿也必须匹配文件类型、应用、归属和用途，不能仅替换图片对象后缀。
        file.setFileKey(FileFolderTypeEnum.MATERIAL_GALLERY.getFolder() + "g-721-91/demo.xlsx");
        assertFalse(MaterialGalleryFiles.matches(file, false, 91L, false));
        file.setFileType("xlsx");
        assertTrue(MaterialGalleryFiles.matches(file, false, 91L, false));
        assertFalse(MaterialGalleryFiles.matches(file, true, 91L, false));
        assertFalse(MaterialGalleryFiles.matches(file, false, 90L, false));
        file.setFileType("png");
        file.setFileKey(FileFolderTypeEnum.MATERIAL_GALLERY.getFolder() + "g-721-91/../demo.png");
        assertFalse(MaterialGalleryFiles.matches(file, false, 91L, false));
    }
}
