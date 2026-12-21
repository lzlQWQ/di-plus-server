package com.diluxue.diplus.base.module.support.codegenerator.constant;

import com.diluxue.diplus.base.common.enumeration.BaseEnum;

/**
 * 前端组件类型
 *
 * @author lzl
 * @date 2026-08-19
 */
public enum CodeFrontComponentEnum implements BaseEnum {

    INPUT("Input", "输入框"),

    INPUT_NUMBER("InputNumber", "数字输入框"),

    TEXTAREA("Textarea", " 文本"),

    BOOLEAN_SELECT("BooleanSelect", "布尔下拉框"),

    ENUM_SELECT("EnumSelect", "枚举下拉"),

    DICT_SELECT("DictSelect", "字典下拉"),

    DATE("Date", "日期选择"),

    DATE_TIME("DateTime", "时间选择"),

    FILE_UPLOAD("FileUpload", "文件上传"),

    /** 使用公共上传组件的图片卡片模式，仅选择图片文件。 */
    IMAGE_UPLOAD("ImageUpload", "图片上传");

    /**
     * 判断组件是否使用文件列表传输和文件标识存储。
     *
     * 执行流程：匹配文件上传组件 -> 未命中时匹配图片上传组件 -> 返回是否共用上传数据转换。
     *
     * @param component 配置保存的前端组件编码
     * @return 文件上传或图片上传时返回 true
     */
    public static boolean isUpload(String component) {
        // 两种上传方式只在展示和文件格式上有区别，保存与回显使用同一套文件列表协议。
        return FILE_UPLOAD.equalsValue(component) || IMAGE_UPLOAD.equalsValue(component);
    }

    private String value;

    private String desc;

    CodeFrontComponentEnum(String value, String desc) {
        this.value = value;
        this.desc = desc;
    }

    @Override
    public String getValue() {
        return value;
    }

    @Override
    public String getDesc() {
        return desc;
    }
}
