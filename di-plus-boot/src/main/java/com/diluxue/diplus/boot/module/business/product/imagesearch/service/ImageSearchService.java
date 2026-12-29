package com.diluxue.diplus.boot.module.business.product.imagesearch.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.diluxue.diplus.base.common.auth.StpAdminUtil;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.permission.FieldAccess;
import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.module.support.file.domain.entity.FileEntity;
import com.diluxue.diplus.base.module.support.file.service.FileService;
import com.diluxue.diplus.boot.module.business.customer.service.CustomerArchiveService;
import com.diluxue.diplus.boot.module.business.material.item.MaterialArchive;
import com.diluxue.diplus.boot.module.business.material.item.dao.MaterialItemDao;
import com.diluxue.diplus.boot.module.business.material.item.domain.entity.MaterialItemEntity;
import com.diluxue.diplus.boot.module.business.partner.archive.service.PartnerArchiveService;
import com.diluxue.diplus.boot.module.business.product.imagesearch.domain.dto.ImageSearchQueryDTO;
import com.diluxue.diplus.boot.module.business.product.imagesearch.domain.vo.ImageSearchVO;
import com.diluxue.diplus.boot.module.business.product.item.constant.ProductImageTypeEnum;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemColorDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemImageDao;
import com.diluxue.diplus.boot.module.business.product.item.dao.ProductItemTechLineDao;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemColorEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemImageEntity;
import com.diluxue.diplus.boot.module.business.product.item.domain.entity.ProductItemTechLineEntity;
import com.diluxue.diplus.boot.module.business.product.item.service.ProductItemService;
import com.diluxue.diplus.boot.module.system.datascope.constant.DataScopeTypeEnum;
import com.diluxue.diplus.boot.module.system.datascope.service.DataScopeOperations;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 只读图库。按档案主键续查，按图片组投影，下载时独立重验关联。
 *
 * @author Codex
 * @since 2026/12/29
 */
@Service
@RequiredArgsConstructor
public class ImageSearchService {
    private static final int BATCH = 80;
    private static final long MAX_SIZE = 10 * 1024 * 1024;
    private final FieldAccess fields;
    private final DataScopeOperations scopes;
    private final ProductItemDao styles;
    private final ProductItemImageDao images;
    private final ProductItemColorDao colors;
    private final ProductItemTechLineDao technical;
    private final MaterialItemDao materials;
    private final FileService files;
    private final PartnerArchiveService partners;
    private final CustomerArchiveService customers;
    private final ProductItemService products;

    /** 先按档案授权读取有限批次，再查可见分组。空页仍保留下一批游标。 */
    @Transactional(readOnly = true)
    public ImageSearchVO queryCandidates(ImageSearchQueryDTO query) {
        var result = candidates(query.getSource(), query.getAfterId(), null);
        RequestUtil.verifyCurrentSession();
        return result;
    }

    /** 检查实时关联和文件用途，复用通用下载的全部档案校验。不接受前端传入的文件键。 */
    public byte[] queryContent(String source, Long id, Long fileId) {
        var current = candidates(source, null, id);
        permit(current.getRows().stream().anyMatch(row -> row.id().equals(id) && row.fileId().equals(fileId)));
        var file = files.getById(fileId);
        if (!usable(file)) throw new BusinessException(UserErrorCode.DATA_NOT_EXIST, "图片不符合读取条件");
        String key = file.getFileKey();
        partners.checkFileAccess(key);
        customers.checkFileAccess(key);
        products.checkImageAccess(key);
        RequestUtil.verifyCurrentSession();
        var result = files.download(key, null);
        if (!Boolean.TRUE.equals(result.getOk())) {
            if (Integer.valueOf(UserErrorCode.DATA_NOT_EXIST.getCode()).equals(result.getCode())) {
                throw new BusinessException(UserErrorCode.DATA_NOT_EXIST, "图片已失效");
            }
            throw new BusinessException(UserErrorCode.PARAM_ERROR, "读取档案图片失败");
        }
        byte[] data = result.getData().getData();
        if (data.length == 0 || data.length > MAX_SIZE) throw new BusinessException(UserErrorCode.DATA_NOT_EXIST, "图片大小不符合要求");
        RequestUtil.verifyCurrentSession();
        return data;
    }

    /** 排除受保护目录、已删文件、超大文件和任何非规范对象键。 */
    private boolean usable(FileEntity file) {
        if (file == null || !Integer.valueOf(0).equals(file.getDeleted())
                || !FileFolderTypeEnum.COMMON.equalsValue(file.getFolderType())
                || file.getFileType() == null || !Set.of("jpg", "jpeg", "png", "webp").contains(file.getFileType().toLowerCase(Locale.ROOT))
                || file.getFileSize() == null || file.getFileSize() <= 0 || file.getFileSize() > MAX_SIZE) return false;
        String key = file.getFileKey();
        return key != null && key.startsWith("private/common/") && !FileFolderTypeEnum.isProtectedKey(key)
                && key.chars().noneMatch(c -> Character.isISOControl(c) || "\\:,%".indexOf(c) >= 0)
                && Arrays.stream(key.split("/", -1)).noneMatch(part -> part.isBlank() || !part.equals(part.strip()) || part.endsWith("."));
    }

    /** 操作授权与图库白名单在两条读取路径上共用，外部应用另核对原档案接口。 */
    private ImageSearchVO candidates(String source, Long after, Long id) {
        permit(StpAdminUtil.hasPermission("product:imageSearch:query") && StpAdminUtil.hasPermission("support:file:query"));
        return switch (source) {
            case "fabric" -> material(MaterialArchive.FABRIC, after, id);
            case "accessory" -> material(MaterialArchive.ACCESSORY, after, id);
            case "style", "color", "paper", "pattern" -> product(source, after, id);
            default -> throw new BusinessException(UserErrorCode.PARAM_ERROR, "不支持的图库");
        };
    }

    /** 面辅料共表，严格区分档案资源、操作权、标志位和读取范围。 */
    private ImageSearchVO material(MaterialArchive archive, Long after, Long id) {
        permit(StpAdminUtil.hasPermission(archive.permission + "query") && fields.canView(archive.resource, "imageIds"));
        RequestUtil.requireOpenRoute(archive.accessory() ? "GET /openapi/material/accessory/{id}" : "GET /openapi/material/item/{id}");
        boolean code = fields.canView(archive.resource, "code");
        var query = Wrappers.lambdaQuery(MaterialItemEntity.class)
                .select(MaterialItemEntity::getId, MaterialItemEntity::getCode, MaterialItemEntity::getImageIds)
                .eq(MaterialItemEntity::getAccessoryFlag, archive.accessory())
                .eq(id != null, MaterialItemEntity::getId, id).gt(after != null, MaterialItemEntity::getId, after)
                .isNotNull(MaterialItemEntity::getImageIds).orderByAsc(MaterialItemEntity::getId);
        var rows = materials.selectList(new Page<>(1, BATCH, false),
                scopes.read(query, archive.scope, MaterialItemEntity::getDepartmentId));
        var result = new ImageSearchVO();
        if (rows.size() == BATCH) result.setNextId(rows.getLast().getId());
        for (var row : rows) {
            if (row.getImageIds() == null) continue;
            for (String key : row.getImageIds()) {
                add(result, row.getId(), imageId(key), code ? row.getCode() : null, archive.accessory() ? "辅料图" : "面料图");
            }
        }
        return result;
    }

    /** 按技术组或款图组校验，排除无独立入口的内建子款。只查询本批授权主键的关联行。 */
    private ImageSearchVO product(String source, Long after, Long id) {
        permit(StpAdminUtil.hasPermission("product:item:query"));
        RequestUtil.requireOpenRoute("GET /openapi/product/item/{id}");
        if ("style".equals(source) || "color".equals(source)) {
            permit(fields.canView("productItem", "style".equals(source) ? "images" : "colors"));
        } else {
            permit(StpAdminUtil.hasPermission("product:item:techQuery") && fields.canView(
                    "paper".equals(source) ? "productItemTechPaper" : "productItemTechPattern", "picture"));
            RequestUtil.requireOpenRoute("GET /openapi/product/item/{itemId}/tech/{group}");
        }
        var query = Wrappers.lambdaQuery(ProductItemEntity.class)
                .select(ProductItemEntity::getId, ProductItemEntity::getCode).isNull(ProductItemEntity::getOwnerSetId)
                .eq(id != null, ProductItemEntity::getId, id).gt(after != null, ProductItemEntity::getId, after)
                .orderByAsc(ProductItemEntity::getId);
        var rows = styles.selectList(new Page<>(1, BATCH, false),
                scopes.read(query, DataScopeTypeEnum.PRODUCT_ITEM, ProductItemEntity::getDepartmentId));
        var result = new ImageSearchVO();
        if (rows.isEmpty()) return result;
        if (rows.size() == BATCH) result.setNextId(rows.getLast().getId());
        var codes = new HashMap<Long, String>();
        boolean code = fields.canView("productItem", "code");
        rows.forEach(row -> codes.put(row.getId(), code ? row.getCode() : null));
        collect(source, codes, result);
        return result;
    }

    /** 不读取纸样原件、工艺、报价或其他分组。重复使用的图片保留不同业务用途。 */
    private void collect(String source, Map<Long, String> codes, ImageSearchVO result) {
        if ("style".equals(source)) {
            var rows = images.selectList(Wrappers.lambdaQuery(ProductItemImageEntity.class)
                    .in(ProductItemImageEntity::getItemId, codes.keySet()).orderByAsc(ProductItemImageEntity::getId));
            for (var row : rows) {
                var kind = Arrays.stream(ProductImageTypeEnum.values()).filter(type -> type.equalsValue(row.getImageType()))
                        .map(ProductImageTypeEnum::getDesc).findFirst().orElse("款图");
                add(result, row.getItemId(), row.getFileId(), codes.get(row.getItemId()), kind);
            }
        } else if ("color".equals(source)) {
            var rows = colors.selectList(Wrappers.lambdaQuery(ProductItemColorEntity.class)
                    .select(ProductItemColorEntity::getItemId, ProductItemColorEntity::getImageFileId, ProductItemColorEntity::getGarmentFileId)
                    .in(ProductItemColorEntity::getItemId, codes.keySet()).orderByAsc(ProductItemColorEntity::getId));
            for (var row : rows) {
                add(result, row.getItemId(), row.getImageFileId(), codes.get(row.getItemId()), "款色图");
                add(result, row.getItemId(), row.getGarmentFileId(), codes.get(row.getItemId()), "成衣图");
            }
        } else {
            var rows = technical.selectList(Wrappers.lambdaQuery(ProductItemTechLineEntity.class)
                    .select(ProductItemTechLineEntity::getItemId, ProductItemTechLineEntity::getPicture)
                    .eq(ProductItemTechLineEntity::getGroupCode, source)
                    .in(ProductItemTechLineEntity::getItemId, codes.keySet()).orderByAsc(ProductItemTechLineEntity::getId));
            for (var row : rows) {
                add(result, row.getItemId(), imageId(row.getPicture()), codes.get(row.getItemId()),
                        "paper".equals(source) ? "纸样图" : "图样");
            }
        }
    }

    /** 只识别档案真实保存的文件主键，不猜测历史 URL 对应关系。 */
    private Long imageId(String key) {
        return key != null && key.matches("[1-9][0-9]{0,18}") && (key.length() < 19 || key.compareTo("9223372036854775807") <= 0)
                ? Long.valueOf(key) : null;
    }

    /** 空白图片槽不产生候选行。 */
    private void add(ImageSearchVO result, Long id, Long file, String code, String kind) {
        if (file != null) result.getRows().add(new ImageSearchVO.Row(id, file, code, kind));
    }

    /** 对无权、来源变化与错配统一拒绝。 */
    private void permit(boolean allowed) {
        if (!allowed) throw new BusinessException(UserErrorCode.NO_PERMISSION);
    }
}
