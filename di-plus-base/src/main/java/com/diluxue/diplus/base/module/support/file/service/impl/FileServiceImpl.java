package com.diluxue.diplus.base.module.support.file.service.impl;

import java.io.InputStream;
import java.io.IOException;
import java.util.Locale;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.google.common.collect.Lists;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import com.diluxue.diplus.base.common.code.SystemErrorCode;
import com.diluxue.diplus.base.common.code.UserErrorCode;
import com.diluxue.diplus.base.common.constant.StringConst;
import com.diluxue.diplus.base.common.domain.PageResult;
import com.diluxue.diplus.base.common.domain.RequestUser;
import com.diluxue.diplus.base.common.domain.ResponseDTO;
import com.diluxue.diplus.base.common.exception.BusinessException;
import com.diluxue.diplus.base.common.util.BeanUtil;
import com.diluxue.diplus.base.common.util.EnumUtil;
import com.diluxue.diplus.base.common.util.PageUtil;
import com.diluxue.diplus.base.common.util.StringUtil;
import com.diluxue.diplus.base.module.support.file.constant.FileFolderTypeEnum;
import com.diluxue.diplus.base.module.support.file.dao.FileDao;
import com.diluxue.diplus.base.module.support.file.domain.dto.FileUploadDTO;
import com.diluxue.diplus.base.module.support.file.domain.dto.query.FileQueryDTO;
import com.diluxue.diplus.base.module.support.file.domain.entity.FileEntity;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileDownloadVO;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileUploadVO;
import com.diluxue.diplus.base.module.support.file.domain.vo.FileVO;
import com.diluxue.diplus.base.module.support.securityprotect.service.SecurityFileService;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.diluxue.diplus.base.module.support.file.service.FileService;
import com.diluxue.diplus.base.module.support.file.service.IFileStorageService;
import org.springframework.web.multipart.MultipartFile;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 文件服务
 *
 * @author lzl
 * @date 2026-08-19
 */
@Service
@Slf4j
public class FileServiceImpl extends ServiceImpl<FileDao, FileEntity> implements FileService {

    /**
     * 文件名最大长度
     */
    private static final int FILE_NAME_MAX_LENGTH = 100;
    /** 通用上传大小上限，单位为字节。 */
    private static final long GENERAL_FILE_MAX_BYTES = 10L * 1024 * 1024;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private IFileStorageService fileStorageService;
    @Resource
    private SecurityFileService securityFileService;

    /**
     * 上传文件并保存业务关联和可信上传人。
     *
     * @param uploadDTO 上传表单
     * @param requestUser 可信上传用户
     * @return 资源处理结果
     */
    @Override
    public ResponseDTO<FileUploadVO> upload(FileUploadDTO uploadDTO, RequestUser requestUser) {
        MultipartFile file = uploadDTO.getFile();
        Integer folderType = uploadDTO.getFolder();
        String subFolder = uploadDTO.getSubFolder();
        Long businessId = uploadDTO.getBusinessId();
        FileFolderTypeEnum folderTypeEnum = EnumUtil.getEnumByValue(folderType, FileFolderTypeEnum.class);
        if (null == folderTypeEnum) {
            return ResponseDTO.userErrorParam("文件夹错误");
        }

        if (null == file || file.getSize() == 0) {
            return ResponseDTO.userErrorParam("上传文件不能为空");
        }

        String originalFilename = file.getOriginalFilename();
        if (StringUtils.isBlank(originalFilename)) {
            return ResponseDTO.userErrorParam("上传文件名称不能为空");
        }

        if (originalFilename.length() > FILE_NAME_MAX_LENGTH) {
            return ResponseDTO.userErrorParam("文件名称最大长度为：" + FILE_NAME_MAX_LENGTH);
        }

        if (file.getSize() > GENERAL_FILE_MAX_BYTES) {
            return ResponseDTO.userErrorParam("上传文件不能超过10MiB");
        }
        ResponseDTO<String> validateFile = securityFileService.checkFile(file);
        if (!validateFile.getOk()) {
            return ResponseDTO.error(validateFile);
        }

        String folderPath = folderTypeEnum.getFolder();
        if (StringUtils.isNotBlank(subFolder)) {
            String safeSubFolder = subFolder.replaceAll("[^a-zA-Z0-9_\\-]", "");
            if (StringUtils.isNotBlank(safeSubFolder)) {
                folderPath = folderPath + safeSubFolder + "/";
            }
        }

        ResponseDTO<FileUploadVO> response = storage().upload(file, folderPath);
        if (!response.getOk()) {
            return response;
        }

        FileUploadVO uploadVO = response.getData();
        FileEntity fileEntity = new FileEntity();
        fileEntity.setFolderType(folderTypeEnum.getValue());
        fileEntity.setBusinessId(businessId);
        fileEntity.setFileName(originalFilename);
        fileEntity.setFileSize(file.getSize());
        fileEntity.setFileKey(uploadVO.getFileKey());
        fileEntity.setFileType(uploadVO.getFileType());
        fileEntity.setCreateBy(requestUser == null ? null : requestUser.getUserId());
        fileEntity.setCreatorName(requestUser == null ? null : requestUser.getUserName());
        fileEntity.setCreatorUserType(requestUser == null ? null : requestUser.getUserType().getValue());
        try {
            super.baseMapper.insert(fileEntity);
        } catch (RuntimeException failure) {
            log.error("文件上传 - 关联保存失败, fileKey: {}", uploadVO.getFileKey(), failure);
            try {
                ResponseDTO<String> cleanup = storage().delete(uploadVO.getFileKey());
                if (!cleanup.getOk()) {
                    log.error("文件上传 - 对象清理失败, fileKey: {}", uploadVO.getFileKey());
                }
            } catch (RuntimeException cleanupFailure) {
                log.error("文件上传 - 对象清理异常, fileKey: {}", uploadVO.getFileKey(), cleanupFailure);
            }
            throw failure;
        }
        log.info("文件上传 - 保存业务关联, fileId: {}", fileEntity.getId());

        uploadVO.setId(fileEntity.getId());
        uploadVO.setBusinessId(fileEntity.getBusinessId());

        return response;
    }

    /**
     * 批量获取文件信息
     *
     * @param fileKeyList
     * @return
     */
    public List<FileVO> getFileList(List<String> fileKeyList) {
        if (CollectionUtils.isEmpty(fileKeyList)) {
            return Lists.newArrayList();
        }

        // 查询数据库，并获取 file url
        HashSet<String> fileKeySet = new HashSet<>(fileKeyList);
        Map<String, FileVO> fileMap = super.baseMapper.selectByFileKeyList(fileKeySet)
                .stream().collect(Collectors.toMap(FileVO::getFileKey, Function.identity()));

        for (FileVO fileVO : fileMap.values()) {
            ResponseDTO<String> fileUrlResponse = storage().getFileUrl(fileVO.getFileKey());
            if (fileUrlResponse.getOk()) {
                fileVO.setFileUrl(fileUrlResponse.getData());
            }
        }

        // 返回结果
        List<FileVO> result = Lists.newArrayListWithCapacity(fileKeyList.size());
        for (String fileKey : fileKeyList) {
            FileVO fileVO = fileMap.get(fileKey);
            if (fileVO != null) {
                result.add(fileVO);
            }
        }

        return result;
    }

    /**
     * 按文件主键集合批量查询文件展示信息。
     *
     * 执行流程：步骤一 -> 校验文件主键集合是否为空，为空时直接返回空列表 -> 步骤二 -> 对文件主键去重并查询未删除的文件记录，若无命中记录则返回空列表 ->
     * 步骤三 -> 将文件实体转换为展示对象并补充签名访问地址 -> 步骤四 -> 按入参主键顺序组装返回列表。
     *
     * @param fileIdList 文件主键集合
     * @return 文件展示信息列表
     */
    @Override
    public List<FileVO> getFileListByIds(List<Long> fileIdList) {
        // 判断入参文件主键列表是否为空，避免发起无效数据库查询
        if (CollectionUtils.isEmpty(fileIdList)) {
            // 入参为空时返回空列表，保证序列化结果始终为数组结构
            return Lists.newArrayList();
        }

        // 去重后的文件主键集合，用于组装单表 IN 查询条件
        HashSet<Long> fileIdSet = new HashSet<>(fileIdList);
        // 查询未逻辑删除且主键在集合内的文件实体列表
        List<FileEntity> fileEntities = super.lambdaQuery()
                .in(FileEntity::getId, fileIdSet)
                .list();
        // 判断数据库查询结果是否为空，未命中任何文件时提前返回
        if (CollectionUtils.isEmpty(fileEntities)) {
            // 数据库无对应有效文件记录时返回空列表
            return Lists.newArrayList();
        }

        // 按文件主键索引的文件展示对象映射，便于按入参顺序还原结果
        Map<Long, FileVO> fileMap = new HashMap<>(fileEntities.size());
        for (FileEntity fileEntity : fileEntities) {
            // 将数据库文件实体复制为前端所需的展示对象
            FileVO fileVO = BeanUtil.copy(fileEntity, FileVO.class);
            // 读取实体的文件字节大小，用于补充与展示对象类型一致的字段
            Long entityFileSize = fileEntity.getFileSize();
            if (entityFileSize != null) {
                // 将长整型文件大小转换为整型写入展示对象
                fileVO.setFileSize(entityFileSize.intValue());
            }
            // 读取文件存储键，用于向存储服务换取可访问的签名地址
            String currentFileKey = fileVO.getFileKey();
            // 获取存储服务实例并查询当前文件的访问地址
            ResponseDTO<String> fileUrlResponse = storage().getFileUrl(currentFileKey);
            // 判断签名地址是否获取成功，仅在成功时写入展示对象
            if (Boolean.TRUE.equals(fileUrlResponse.getOk())) {
                // 提取存储服务返回的文件访问地址
                String signedUrl = fileUrlResponse.getData();
                // 将签名后的文件访问地址写入展示对象
                fileVO.setFileUrl(signedUrl);
            }
            // 读取当前展示对象的文件主键作为映射键
            Long currentFileId = fileVO.getId();
            // 将转换完成的文件展示对象存入主键映射表
            fileMap.put(currentFileId, fileVO);
        }

        // 按入参顺序保存最终文件展示对象的返回列表
        List<FileVO> result = Lists.newArrayListWithCapacity(fileIdList.size());
        for (Long fileId : fileIdList) {
            // 根据入参文件主键从映射表中查找对应的展示对象
            FileVO fileVO = fileMap.get(fileId);
            if (fileVO != null) {
                // 将匹配到的文件展示对象追加到返回列表中
                result.add(fileVO);
            }
        }

        return result;
    }


    /**
     * 根据文件绝对路径 获取文件URL
     * 支持单个 key 逗号分隔的形式
     *
     * @param fileKeys
     * @return
     */
    /**
     * getUrl 方法按资源条件执行数据访问。
     *
     * 执行流程：步骤一 -> 接收并校验业务参数 -> 步骤二 -> 调用数据访问或领域组件完成资源处理 -> 步骤三 -> 返回处理结果。
     *
     * @param fileKeys 业务请求参数
     * @return 资源处理结果
     */
    public ResponseDTO<String> getUrl(String fileKeys) {
        if (StringUtils.isBlank(fileKeys)) {
        // 调用协作组件完成当前资源处理，并将结果返回给调用方
            return ResponseDTO.error(UserErrorCode.PARAM_ERROR);
        }

        // 保存当前步骤的中间结果，供后续分页转换或响应封装使用
        List<String> fileKeyArray = StrUtil.split(fileKeys, StringConst.SEPARATOR);
        // 保存当前步骤的中间结果，供后续分页转换或响应封装使用
        List<String> fileUrlList = Lists.newArrayListWithCapacity(fileKeyArray.size());
        for (String fileKey : fileKeyArray) {
            // 方案专用键不进入普通签名入口。
            if (FileFolderTypeEnum.isProtectedKey(fileKey)) return ResponseDTO.userErrorParam("请从对应业务入口读取附件");
        // 保存当前步骤的中间结果，供后续分页转换或响应封装使用
            ResponseDTO<String> fileUrlResponse = storage().getFileUrl(fileKey);
            if (fileUrlResponse.getOk()) {
        // 调用协作组件执行当前步骤，保证数据访问链路与公开方法命名一致
                fileUrlList.add(fileUrlResponse.getData());
            }
        }
        // 调用协作组件完成当前资源处理，并将结果返回给调用方
        return ResponseDTO.ok(StringUtil.join(StringConst.SEPARATOR, fileUrlList));
    }


    /**
     * 根据文件服务类型 和 FileKey 下载文件
     */
    /**
     * download 方法按资源条件执行数据访问。
     *
     * 执行流程：步骤一 -> 接收并校验业务参数 -> 步骤二 -> 调用数据访问或领域组件完成资源处理 -> 步骤三 -> 返回处理结果。
     *
     * @param fileKey 业务请求参数
     * @param userAgent 业务请求参数
     * @return 资源处理结果
     */
    public ResponseDTO<FileDownloadVO> download(String fileKey, String userAgent) {
        // 保存当前步骤的中间结果，供后续分页转换或响应封装使用
        FileVO fileVO = super.baseMapper.getByFileKey(fileKey);
        if (fileVO == null) {
        // 调用协作组件完成当前资源处理，并将结果返回给调用方
            return ResponseDTO.userErrorParam("文件不存在");
        }

        // 根据文件服务类 获取对应文件服务 查询 url
        ResponseDTO<FileDownloadVO> download = storage().download(fileKey);
        if (download.getOk()) {
        // 调用协作组件执行当前步骤，保证数据访问链路与公开方法命名一致
            download.getData().getMetadata().setFileName(fileVO.getFileName());
        }
        return download;
    }

    /**
     * 分页查询
     */
    /**
     * queryPage 方法按资源条件执行数据访问。
     *
     * 执行流程：步骤一 -> 接收并校验业务参数 -> 步骤二 -> 调用数据访问或领域组件完成资源处理 -> 步骤三 -> 返回处理结果。
     *
     * @param queryDTO 业务请求参数
     * @return 资源处理结果
     */
    public PageResult<FileVO> queryPage(FileQueryDTO queryDTO) {
        Page<?> page = PageUtil.convert2PageQuery(queryDTO);
        List<FileVO> list = super.baseMapper.queryPage(page, queryDTO);
        return PageUtil.convert2PageResult(page, list);
    }

    /** 获取已配置的存储适配器。执行流程：检查集成 -> 返回适配器。
     * @return 当前存储；未配置时明确拒绝调用
     */
    private IFileStorageService storage() {
        if (fileStorageService == null) {
            log.error("文件服务 - 存储集成未配置");
            throw new BusinessException(SystemErrorCode.SYSTEM_ERROR, "文件存储尚未配置");
        }
        return fileStorageService;
    }
}
