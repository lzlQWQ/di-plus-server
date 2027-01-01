package com.diluxue.diplus.base.module.support.file.constant;

import lombok.AllArgsConstructor;
import lombok.Getter;
import com.diluxue.diplus.base.common.enumeration.BaseEnum;

/**
 * 文件服务 文件夹位置类型枚举类
 *
 * @author lzl
 * @date 2026-08-19
 */
@AllArgsConstructor
@Getter
public enum FileFolderTypeEnum implements BaseEnum {

    /** 通用附件，使用管理支撑权限读取。 */
    COMMON(1, FileFolderTypeEnum.FOLDER_PRIVATE + "/common/", "通用"),

    /**
     * 帮助中心
     */
    HELP_DOC(3, FileFolderTypeEnum.FOLDER_PRIVATE + "/help-doc/", "帮助中心"),

    /**
     * 意见反馈
     */
    FEEDBACK(4, FileFolderTypeEnum.FOLDER_PRIVATE + "/feedback/", "意见反馈"),

    /**
     * 用户头像私有资源，读取时生成短期签名地址。
     */
    USER_AVATAR(12, FileFolderTypeEnum.FOLDER_PRIVATE + "/user/avatar/", "用户头像"),

    /**
     * 往来单位档案私有目录，预览和下载前必须经往来单位档案服务校验归属与字段查看权。
     */
    PARTNER_ARCHIVE(13, FileFolderTypeEnum.FOLDER_PRIVATE + "/partner/archive/", "往来单位档案"),

    /**
     * 客户档案私有目录，预览和下载前必须经客户档案服务校验归属与对应图片字段查看权。
     */
    CUSTOMER_ARCHIVE(14, FileFolderTypeEnum.FOLDER_PRIVATE + "/customer/archive/", "客户档案"),

    /**
     * 产品技术档案受保护私有目录（工艺说明、尺寸部位、款工艺路线），禁止通用直链读取，统一经业务鉴权流式返回。
     */
    PRODUCT_TECH_ARCHIVE(15, FileFolderTypeEnum.FOLDER_PRIVATE + "/product/tech-archive/", "产品技术档案"),

    /** 异常费用图片，必须经过财务原单和具体图片位校验。 */
    FINANCE_EXPENSE(16, FileFolderTypeEnum.FOLDER_PRIVATE + "/finance/expense/", "异常费用凭据"),

    /** 内部询价附件，仅允许通过原询价明细或报价记录读取。 */
    SRM_BID(17, FileFolderTypeEnum.FOLDER_PRIVATE + "/srm/bid/", "内部询价附件"),

    /** 材质图册及分类封面，仅通过对应原档的图片接口读取。 */
    MATERIAL_GALLERY(18, FileFolderTypeEnum.FOLDER_PRIVATE + "/material/gallery/", "材质图册");

    /**
     * 公用读取文件夹 public
     */
    public static final String FOLDER_PUBLIC = "public";

    /**
     * 私有读取文件夹 private， 私有文件夹会设置 只读权限，并且 文件url 拥有过期时间
     */
    public static final String FOLDER_PRIVATE = "private";

    /** 产品技术档案受保护子目录：工艺说明图片与附件。 */
    public static final String PRODUCT_TECH_SUBFOLDER_CRAFT = "craft";

    /** 产品技术档案受保护子目录：尺寸部位测量示意图与测量图。 */
    public static final String PRODUCT_TECH_SUBFOLDER_SIZE_PART = "size-part";

    /** 产品技术档案受保护子目录：款工艺路线图片与附件。 */
    public static final String PRODUCT_TECH_SUBFOLDER_ITEM_ROUTE = "item-route";

    /** 文件用途编码。 */
    private final Integer value;

    /** 存储目录。 */
    private final String folder;

    /** 用途名称。 */
    private final String desc;

    /**
     * 识别受独立流式入口保护、禁止经通用签名或静态直链读取的对象键。
     *
     * <p>执行流程：步骤一 -> 委托产品技术档案目录前缀判定方法校验对象键是否命中受保护目录。</p>
     *
     * @param key 存储对象键
     * @return 属于禁止通用直链或签名读取的受保护对象键返回 {@code true}
     */
    public static boolean isProtectedKey(String key) {
        // 技术档案、财务凭据和询价附件均纳入受保护键判定，禁止经通用入口签发直链或下载
        return isProductTechArchiveKey(key) || isFinanceExpenseKey(key) || matchesFolderPrefix(key, SRM_BID.folder)
                || matchesFolderPrefix(key, MATERIAL_GALLERY.folder);
    }

    /** 异常费用凭据不走通用文件预览、签名或下载。 */
    public static boolean isFinanceExpenseKey(String key) {
        return matchesFolderPrefix(key, FINANCE_EXPENSE.folder);
    }

    /**
     * 识别归属产品技术档案受保护私有目录的对象键。
     *
     * <p>执行流程：步骤一 -> 委托目录前缀归一化匹配方法判定是否以 PRODUCT_TECH_ARCHIVE 目录开头。</p>
     *
     * @param key 待判定的文件存储对象键
     * @return 属于产品技术档案受保护目录返回 {@code true}
     */
    public static boolean isProductTechArchiveKey(String key) {
        // 归一化对象键并核对产品技术档案受保护目录前缀
        return matchesFolderPrefix(key, PRODUCT_TECH_ARCHIVE.folder);
    }

    /**
     * 识别归属产品技术档案指定业务子目录（如 {@code craft}、{@code size-part}、{@code item-route}）的对象键。
     *
     * <p>执行流程：步骤一 -> 校验子目录名称非空白且仅含安全目录字符 ->
     * 步骤二 -> 拼接产品技术档案子目录前缀并委托归一化前缀匹配方法返回结果。</p>
     *
     * @param key 待判定的文件存储对象键
     * @param subFolder 业务子目录名称（不含斜杠）
     * @return 严格归属该产品技术档案业务子目录返回 {@code true}
     */
    public static boolean isProductTechArchiveSubKey(String key, String subFolder) {
        if (subFolder == null || subFolder.isBlank()) {
            return false;
        }
        // 清理首尾空白与可能的前后斜杠，避免调用方拼接斜杠导致前缀错位
        String normalizedSubFolder = subFolder.trim().replace('\\', '/');
        while (normalizedSubFolder.startsWith("/")) {
            normalizedSubFolder = normalizedSubFolder.substring(1);
        }
        while (normalizedSubFolder.endsWith("/")) {
            normalizedSubFolder = normalizedSubFolder.substring(0, normalizedSubFolder.length() - 1);
        }
        if (normalizedSubFolder.isEmpty() || normalizedSubFolder.contains("/") || normalizedSubFolder.contains("..")) {
            return false;
        }
        // 拼接完整受保护子目录前缀后执行统一前缀匹配
        String expectedPrefix = PRODUCT_TECH_ARCHIVE.folder + normalizedSubFolder + "/";
        return matchesFolderPrefix(key, expectedPrefix);
    }

    /**
     * 识别归属工艺说明受保护子目录的对象键。
     *
     * <p>执行流程：步骤一 -> 委托子目录前缀匹配方法校验 {@code craft} 子目录。</p>
     *
     * @param key 待判定的文件存储对象键
     * @return 属于工艺说明受保护子目录返回 {@code true}
     */
    public static boolean isProductCraftKey(String key) {
        // 校验对象键是否归属工艺说明专属受保护子目录
        return isProductTechArchiveSubKey(key, PRODUCT_TECH_SUBFOLDER_CRAFT);
    }

    /**
     * 识别归属尺寸部位受保护子目录的对象键。
     *
     * <p>执行流程：步骤一 -> 委托子目录前缀匹配方法校验 {@code size-part} 子目录。</p>
     *
     * @param key 待判定的文件存储对象键
     * @return 属于尺寸部位受保护子目录返回 {@code true}
     */
    public static boolean isProductSizePartKey(String key) {
        // 校验对象键是否归属尺寸部位专属受保护子目录
        return isProductTechArchiveSubKey(key, PRODUCT_TECH_SUBFOLDER_SIZE_PART);
    }

    /**
     * 识别归属款工艺路线受保护子目录的对象键。
     *
     * <p>执行流程：步骤一 -> 委托子目录前缀匹配方法校验 {@code item-route} 子目录。</p>
     *
     * @param key 待判定的文件存储对象键
     * @return 属于款工艺路线受保护子目录返回 {@code true}
     */
    public static boolean isProductItemRouteKey(String key) {
        // 校验对象键是否归属款工艺路线专属受保护子目录
        return isProductTechArchiveSubKey(key, PRODUCT_TECH_SUBFOLDER_ITEM_ROUTE);
    }

    /**
     * 识别归属往来单位档案私有目录的对象键。
     *
     * 执行流程：步骤一 -> 委托目录前缀归一化匹配方法判定是否以 PARTNER_ARCHIVE 存储目录开头。
     *
     * @param key 待判定的文件存储对象键
     * @return 属于往来单位档案私有目录返回 {@code true}
     */
    public static boolean isPartnerArchiveKey(String key) {
        // 统一归一化对象键并核对往来单位档案私有目录前缀
        return matchesFolderPrefix(key, PARTNER_ARCHIVE.folder);
    }

    /**
     * 识别归属客户档案私有目录的对象键。
     *
     * 执行流程：步骤一 -> 委托目录前缀归一化匹配方法判定是否以 CUSTOMER_ARCHIVE 存储目录开头。
     *
     * @param key 待判定的文件存储对象键
     * @return 属于客户档案私有目录返回 {@code true}
     */
    public static boolean isCustomerArchiveKey(String key) {
        // 统一归一化对象键并核对客户档案私有目录前缀
        return matchesFolderPrefix(key, CUSTOMER_ARCHIVE.folder);
    }

    /**
     * 按规范化后的存储路径判断对象键是否归属指定私有目录前缀。
     *
     * 执行流程：步骤一 -> 对象键为空或空白时直接返回 false ->
     * 步骤二 -> 统一分隔符并剥离前导斜杠 -> 步骤三 -> 严格匹配目标目录前缀并返回结果。
     *
     * @param key 待判定的文件存储对象键
     * @param folderPrefix 目标存储目录前缀
     * @return 匹配目标私有目录前缀返回 {@code true}
     */
    private static boolean matchesFolderPrefix(String key, String folderPrefix) {
        if (key == null || key.isBlank()) {
            return false;
        }
        // 统一路径分隔符并剥离前导斜杠，防止前导斜杠或反斜杠绕过前缀匹配
        String normalized = key.trim().replace('\\', '/');
        while (normalized.startsWith("/")) {
            normalized = normalized.substring(1);
        }
        // 严格匹配目标私有目录前缀
        return normalized.startsWith(folderPrefix);
    }
}
