package com.diluxue.diplus.base.common.json.serializer;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.google.common.collect.Lists;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.base.module.support.file.service.FileService;
import jakarta.annotation.Resource;
import java.io.IOException;
import java.util.Collections;
import java.util.List;

/**
 * 文件主键序列化器，用于将长整型文件主键序列化为前端上传与预览组件所需的文件列表结构。
 *
 * @author lzl
 * @date 2026-11-10
 */
public class FileIdVoSerializer extends JsonSerializer<Long> {

    @Resource
    private FileService fileService;

    /**
     * 将长整型文件主键序列化为文件展示对象列表。
     *
     * 执行流程：步骤一 -> 判断文件主键是否为空，为空时写出空数组 ->
     * 步骤二 -> 若文件服务未注入（如纯内存单元测试场景），写出仅包含当前文件主键的回退文件列表 ->
     * 步骤三 -> 调用文件服务按主键查询完整文件展示信息并写出文件列表。
     *
     * @param value 文件主键
     * @param jsonGenerator JSON 生成器
     * @param serializerProvider 序列化提供者
     * @throws IOException JSON 写出失败时抛出异常
     */
    @Override
    public void serialize(Long value, JsonGenerator jsonGenerator, SerializerProvider serializerProvider) throws IOException {
        if (value == null) {
            // 构建空文件列表，供前端预览与上传组件安全处理空值
            List<FileVO> emptyList = Lists.newArrayList();
            // 将空文件列表写入 JSON 响应
            jsonGenerator.writeObject(emptyList);
            return;
        }
        if (fileService == null) {
            // 在未接入 Spring 容器的序列化场景下构造回退文件展示对象
            FileVO fallbackFileVO = new FileVO();
            // 保留原始文件主键，确保前端仍能读取字符串形式的 id
            fallbackFileVO.setId(value);
            // 将回退文件对象封装为单元素列表以匹配前端数组协议
            List<FileVO> fallbackList = Lists.newArrayList(fallbackFileVO);
            // 写出回退文件列表
            jsonGenerator.writeObject(fallbackList);
            return;
        }
        // 将单个文件主键封装为单元素集合以复用批量查询接口
        List<Long> fileIdList = Collections.singletonList(value);
        // 调用文件服务按主键集合获取包含签名地址的完整文件展示列表
        List<FileVO> fileVOList = fileService.getFileListByIds(fileIdList);
        // 将查询到的文件展示列表写入 JSON 响应
        jsonGenerator.writeObject(fileVOList);
    }
}
