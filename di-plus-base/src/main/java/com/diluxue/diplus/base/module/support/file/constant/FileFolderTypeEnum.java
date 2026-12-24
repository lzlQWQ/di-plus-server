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

    ;

    /**
     * 公用读取文件夹 public
     */
    public static final String FOLDER_PUBLIC = "public";

    /**
     * 私有读取文件夹 private， 私有文件夹会设置 只读权限，并且 文件url 拥有过期时间
     */
    public static final String FOLDER_PRIVATE = "private";

    /** 文件用途编码。 */
    private final Integer value;

    /** 存储目录。 */
    private final String folder;

    /** 用途名称。 */
    private final String desc;

    /**
     * 识别受独立流式入口保护、禁止经通用签名入口读取的对象键（通用底座默认无特例）。
     *
     * 执行流程：步骤一 -> 返回 false，往来单位档案文件改由 FileController 前置校验后走短期签名与受控下载。
     *
     * @param key 存储对象键
     * @return 是否属于禁止通用签名读取的对象键
     */
    public static boolean isProtectedKey(String key) {
        return false;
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
