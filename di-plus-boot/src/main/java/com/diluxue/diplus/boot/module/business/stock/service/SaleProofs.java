package com.diluxue.diplus.boot.module.business.stock.service;

import com.diluxue.diplus.base.common.util.RequestUtil;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.base.module.support.file.service.FileService;
import com.diluxue.diplus.base.module.support.securityprotect.service.SecurityFileService;
import com.diluxue.diplus.boot.module.business.stock.domain.entity.StockDocument;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import static com.diluxue.diplus.boot.module.business.stock.service.StockService.check;
import static com.diluxue.diplus.boot.module.business.stock.service.StockService.granted;
import static com.diluxue.diplus.boot.module.business.stock.service.StockService.require;

/**
 * 销售出库凭图。由库存服务持有单据锁并校验当前版本、归属、字段及动作权限。
 * 保留原首图列，新增的关联只含顺序主键，绝不通过文件名或外部地址查找图片。
 *
 * @author DiPlus
 * @since 2026/12/31
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SaleProofs {
    /** 上传组件默认上限，一张首图和至多九张附图。 */
    private static final int LIMIT = 10;
    /** 不回显文件名、路径或用户提交的原始内容。 */
    private static final String INVALID = "请选择不重复的有效出库凭图，每单最多 10 张";
    /** 失效凭图允许通过原单有权的完整变更移除。 */
    private static final String UNAVAILABLE = "出库凭图已失效或无法读取，请更换或移除后重试";
    private final FileService files;
    private final SecurityFileService security;

    /** 核对数量 -> 仅接收规范的正整数主键 -> 禁止同一张图重复出现。 */
    static List<Long> parse(List<String> keys) {
        check(keys != null && keys.size() <= LIMIT, INVALID);
        // 原样验证，不能去除空白或隐式去重。
        var result = new ArrayList<Long>();
        for (var key : keys) {
            check(key != null && key.matches("[1-9][0-9]{0,18}")
                    && (key.length() < 19 || key.compareTo(Long.toString(Long.MAX_VALUE)) <= 0), INVALID);
            result.add(Long.parseLong(key));
        }
        check(new HashSet<>(result).size() == result.size(), INVALID);
        return List.copyOf(result);
    }

    /** 先读旧首图 -> 原样展开历史附图 -> 对持久层异常也拒绝静默丢图。 */
    static List<Long> original(StockDocument doc) {
        if (doc == null) return List.of();
        var keys = new ArrayList<String>();
        if (doc.receiptImage != null) keys.add(doc.receiptImage.toString());
        if (doc.receiptImageExtras != null) {
            // 不允许无首图的附图自动升格。
            check(doc.receiptImage != null && doc.receiptImageExtras.length() <= 179, INVALID);
            keys.addAll(List.of(doc.receiptImageExtras.split(",", -1)));
        }
        return parse(keys);
    }

    /**
     * 先确认单张或整组意图 -> 核对上传者及存储对象 -> 将完整结果写回同一个待保存单头。
     * @param before 已锁定原单，新建时为空
     * @param draft 已按字段授权合并单图值的草稿
     * @param input 整组传值，使用旧单图接口时为空
     */
    void replace(StockDocument before, StockDocument draft, List<String> input) {
        // 自动联动来源的凭图不可经普通销售单入口补录。
        check(draft.receiptOriginId == null, "入库联动销售不能修改出库凭图");
        var old = original(before);
        if (input == null) {
            // 旧客户端原值回传保留全组。已有多图时不能只改首图或借清空首图移除整组。
            if (Objects.equals(before == null ? null : before.receiptImage, draft.receiptImage)) return;
            check(old.size() <= 1, "该单有多张凭图，请在详情按完整顺序提交全部保留图片");
            input = draft.receiptImage == null ? List.of() : List.of(draft.receiptImage.toString());
        }
        var next = parse(input);
        if (next.equals(old)) return;
        // 只核对最终保留的图片。失效的旧图可移除，不会连带删除原始文件。
        if (!next.isEmpty()) verify(next, Set.copyOf(old), draft.id);
        draft.receiptImage = next.isEmpty() ? null : next.getFirst();
        draft.receiptImageExtras = next.size() <= 1 ? null
                : next.stream().skip(1).map(Object::toString).collect(Collectors.joining(","));
    }

    /** 普通审核及强审都只用锁定原单 -> 重新核对每张图片的归属、类型和真实内容。 */
    void approve(StockDocument doc, boolean visible) {
        // 审核人无需代替上传人具备上传权，但必须具有专门的凭图审核权。
        require(visible && granted("stock:sale:proofApprove"));
        var ids = original(doc);
        check(!ids.isEmpty(), UNAVAILABLE);
        verify(ids, Set.copyOf(ids), doc.id);
    }

    /** 仅在单张已授权详情追加有序主键。首图保持原预览键，管理端额外按主键映射各图，缺失图留空可移除。 */
    void detail(StockDocument doc, Map<String, Object> output, boolean admin) {
        if (!output.containsKey("receiptImage")) return;
        var ids = original(doc);
        if (ids.isEmpty()) return;
        output.put("receiptImages", ids.stream().map(Object::toString).toList());
        // 未授权的档案与无效、跨单文件不获取预览地址。兼容原开放详情的首图用途。
        var available = metadata(admin ? ids : List.of(ids.getFirst()), doc.id);
        var previews = new LinkedHashMap<String, String>();
        for (var id : ids) {
            var file = available.get(id);
            if (file == null || file.getFileUrl() == null || file.getFileUrl().isBlank()) continue;
            if (id.equals(ids.getFirst())) output.put("receiptPreview", file.getFileUrl());
            if (admin) previews.put(id.toString(), file.getFileUrl());
        }
        if (admin) output.put("receiptPreviews", previews);
    }

    /** 仅信任原文件服务返回的有效记录，文件位置、归属单据、类型、大小和上传者必须可核验。 */
    private Map<Long, FileVO> metadata(List<Long> ids, Long documentId) {
        // 只按明确的原键查文件，不允许根据返回顺序错配。
        var result = new HashMap<Long, FileVO>();
        for (var file : files.getFileListByIds(ids)) {
            var key = file.getFileKey();
            var type = file.getFileType();
            var owner = file.getBusinessId();
            if (file.getId() == null || !ids.contains(file.getId()) || !FileFolderTypeEnum.COMMON.equalsValue(file.getFolderType())
                    || owner != null && owner != 0L && !Objects.equals(owner, documentId)
                    || file.getCreateBy() == null || file.getCreateBy() <= 0
                    || file.getFileSize() == null || file.getFileSize() <= 0 || file.getFileSize() >= SecurityFileService.CATEGORY_ICON_MAX_BYTES
                    || key == null || !key.startsWith(FileFolderTypeEnum.COMMON.getFolder())
                    || key.contains("..") || key.contains("\\") || key.contains("?") || key.contains("#")
                    || FileFolderTypeEnum.isProtectedKey(key) || type == null) continue;
            var ext = type.toLowerCase(Locale.ROOT);
            if (!Set.of("jpg", "jpeg", "png", "webp").contains(ext) || !key.toLowerCase(Locale.ROOT).endsWith("." + ext)) continue;
            check(result.put(file.getId(), file) == null, UNAVAILABLE);
        }
        return result;
    }

    /** 分离新增与保留的权限 -> 先核完整归属，再逐个读取实际对象，任一失效则拒绝本次写入。 */
    private void verify(List<Long> ids, Set<Long> retained, Long documentId) {
        if (!retained.containsAll(ids)) require(granted("support:file:upload"));
        var data = metadata(ids, documentId);
        // 避免通过不同文件登记键重复引用同一对象。
        var objects = new HashSet<String>();
        for (var id : ids) {
            var file = data.get(id);
            check(file != null && objects.add(file.getFileKey()), UNAVAILABLE);
            if (!retained.contains(id)) {
                // 开放应用仅能引用本次操作身份上传的凭图，不能借文件管理权限任意选用。
                check(Objects.equals(file.getCreateBy(), RequestUtil.getRequestUserId())
                        || RequestUtil.getOpenAccount() == null && granted("support:file:query"), UNAVAILABLE);
            }
        }
        for (var id : ids) check(readable(data.get(id)), UNAVAILABLE);
    }

    /** 文件记录存在仍可能缺少存储对象。复用授权文件服务和系统真实图片解码校验，不记录异常原文。 */
    private boolean readable(FileVO file) {
        try {
            // 同时适配受控开发环境样本、云存储和本地文件服务。
            var result = files.download(file.getFileKey(), null);
            if (result == null || !Boolean.TRUE.equals(result.getOk()) || result.getData() == null) return false;
            byte[] bytes = result.getData().getData();
            if (bytes == null || bytes.length != file.getFileSize()) return false;
            var image = new StoredImage(file.getFileType().toLowerCase(Locale.ROOT), bytes);
            return Boolean.TRUE.equals(security.checkImage(image, "出库凭图").getOk());
        } catch (RuntimeException failure) {
            // 底层异常可能携带对象位置或签名，仅输出稳定分类。
            log.warn("出库凭图存储读取或解码失败");
            return false;
        }
    }

    /** 只读适配，传入可信文件类型和实际字节。校验器不会接触业务文件名或存储路径。 */
    private record StoredImage(String type, byte[] content) implements MultipartFile {
        @Override public String getName() { return "receiptImage"; }
        @Override public String getOriginalFilename() { return "proof." + type; }
        @Override public String getContentType() { return "image/" + ("jpg".equals(type) ? "jpeg" : type); }
        @Override public boolean isEmpty() { return content.length == 0; }
        @Override public long getSize() { return content.length; }
        @Override public byte[] getBytes() { return content.clone(); }
        @Override public InputStream getInputStream() { return new ByteArrayInputStream(content); }
        @Override public void transferTo(File destination) { throw new UnsupportedOperationException("出库凭图只支持只读校验"); }
    }
}
