package com.diluxue.diplus.boot.module.business.material.gallery.domain.vo;

import com.diluxue.diplus.base.module.support.audit.security.AuditField;
import com.diluxue.diplus.base.module.support.audit.security.AuditFieldPolicy;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 受控附件的工作簿文字预览。只含公开工作表中的可见单元格，不包含内部文件路径或公式。
 * @author Codex
 * @since 2026/12/31
 */
@Getter
@AllArgsConstructor
public class MaterialGalleryPreviewVO {
    /** 依原始工作表顺序返回的受限文字片段。 */
    @AuditField(policy = AuditFieldPolicy.IGNORE)
    private final List<Worksheet> sheets;
    /** 预览容量已达上限时明确提示，不影响授权原件下载。 */
    private final boolean truncated;

    /**
     * 一张可见工作表中按原单元格位置排列的文字，隐藏行列不会输出。
     * @author Codex
     * @since 2026/12/31
     */
    @Getter
    @AllArgsConstructor
    public static class Worksheet {
        /** 工作表显示名称，不作为网络地址或 HTML 使用。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private final String title;
        /** 列字母，删除已隐藏的列。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private final List<String> columns;
        /** 返回原行号，使中间的空行可辨认。 */
        private final List<Integer> numbers;
        /** 每行仅包含当前可显示的列，空格子用空字符串。 */
        @AuditField(policy = AuditFieldPolicy.IGNORE)
        private final List<List<String>> rows;
    }
}
