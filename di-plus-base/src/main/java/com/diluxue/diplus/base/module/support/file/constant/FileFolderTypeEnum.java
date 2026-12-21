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

    /** 识别受业务隔离保护的对象键（通用底座默认无特例）。 */
    public static boolean isProtectedKey(String key) {
        return false;
    }
}
