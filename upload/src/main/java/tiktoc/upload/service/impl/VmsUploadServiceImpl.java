package tiktoc.upload.service.impl;

import io.minio.errors.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tiktoc.common.constant.ResultCode;
import tiktoc.common.constant.VideoProcessStage;
import tiktoc.common.dto.video.*;
import tiktoc.common.exception.ApiException;
import tiktoc.common.util.UploadTokenUtil;
import tiktoc.mbg.mapper.VmsVideoChunkMapper;
import tiktoc.mbg.mapper.VmsVideoMapper;
import tiktoc.mbg.mapper.VmsVideoResolutionMapper;
import tiktoc.mbg.model.*;
import tiktoc.upload.domain.UploadVideoResponse;
import tiktoc.upload.service.VmsUploadService;
import tiktoc.upload.util.ChunkStatusManager;
import tiktoc.upload.util.MinioUtil;

import java.io.IOException;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.util.*;

/**
 * 视频上传
 *
 * @author huangqiang
 * @version 1.0
 */
@Slf4j
@Service
public class VmsUploadServiceImpl implements VmsUploadService {

    private final VmsVideoMapper vmsVideoMapper;
    private final VmsVideoChunkMapper vmsVideoChunkMapper;
    private final VmsVideoResolutionMapper vmsVideoResolutionMapper;
    private final MinioUtil minioUtil;
    private final ChunkStatusManager chunkStatusManager;
    private final UploadTokenUtil jwtUtils;

    @Autowired
    public VmsUploadServiceImpl(MinioUtil minioUtil, VmsVideoMapper vmsVideoMapper, VmsVideoChunkMapper vmsVideoChunkMapper,
                                VmsVideoResolutionMapper vmsVideoResolutionMapper, ChunkStatusManager chunkStatusManager,
                                UploadTokenUtil jwtUtils) {
        this.minioUtil = minioUtil;
        this.vmsVideoMapper = vmsVideoMapper;
        this.vmsVideoChunkMapper = vmsVideoChunkMapper;
        this.vmsVideoResolutionMapper = vmsVideoResolutionMapper;
        this.chunkStatusManager = chunkStatusManager;
        this.jwtUtils = jwtUtils;
    }

    @Override
    public UploadVideoResponse uploadVideo(Long memberId, String md5, Integer chunkNum) {
        UploadVideoResponse response = new UploadVideoResponse();
        // 创建视频对象
        VmsVideo video = createVideo(memberId, md5);

        // 如果存在相同的视频直接返回成功
        if (Objects.equals(video.getState(), VideoProcessStage.VIDEO_COMPLETED.code)) {
            response.setQuickUpload(true);
            vmsVideoMapper.insert(video);
            response.setVideo(video);
            log.info("视频已存在，直接返回视频信息，md5: {}, fileId: {}", md5, video.getFileId());
            return response;
        }

        // 插入数据库
        response.setVideoMeta(new ArrayList<>(chunkNum));
        response.setQuickUpload(false);
        String fileId = md5 + "_" + UUID.randomUUID().toString().replace("-", "");
        video.setFileId(fileId);
        vmsVideoMapper.insert(video);
        response.setVideo(video);

        // minio预分配上传地址
        Long videoId = video.getId();
        response.setVideoMeta(createVideoMeta(chunkNum, fileId, videoId));
        VideoProcessTask videoProcessTask = new VideoProcessTask(videoId.toString(), memberId.toString(), chunkNum);
        String taskToken = jwtUtils.generateToken(videoProcessTask);
        response.setUploadToken(taskToken);

        log.info("创建分片记录，md5: {}, fileId: {}", md5, fileId);
        return response;
    }

    /**
     * 创建视频和视频分片元信息
     */
    private List<VmsVideoChunk> createVideoMeta(Integer chunkNum, String fileId, Long videoId) {
        // 得到minio预分配地址
        Map<Integer, String> urls;
        try {
            urls = minioUtil.preSignedUrl(fileId, chunkNum);
        } catch (ServerException | InsufficientDataException | ErrorResponseException | IOException
                 | NoSuchAlgorithmException | InvalidKeyException | InvalidResponseException | XmlParserException
                 | InternalException e) {
            throw new ApiException(ResultCode.FAILED_PRE_SIGN_UPLOAD_URL);
        }
        // 创建分片记录
        List<VmsVideoChunk> metaList = new ArrayList<>(chunkNum);
        for (int chunk = 0; chunk < chunkNum; chunk++) {
            VmsVideoChunk meta = new VmsVideoChunk();
            meta.setFileId(fileId);
            meta.setUrl(urls.get(chunk));
            meta.setStatus(VideoProcessStage.CHUNK_INIT.code);
            meta.setChunkNo(chunk);
            vmsVideoChunkMapper.insert(meta);
            metaList.add(meta);
        }
        // 全部分片初始化为CHUNK_UPLOADING
        chunkStatusManager.initStatus(videoId, metaList);
        return metaList;
    }

    /**
     * 更新分片状态
     */
    @Override
    public void updateChunkState(ChunkStatusUpdate result) {
        long id = Long.parseLong(result.getChunkId());
        int status = result.getStatus().code;
        if (VideoProcessStage.CHUNK_INIT.code > status || status > VideoProcessStage.CHUNK_COMPLETED.code) {
            throw new ApiException(ResultCode.INVALID_CHUNK_STATUS);
        }
        VmsVideoChunk videoMeta = new VmsVideoChunk();
        videoMeta.setId(id);
        videoMeta.setStatus(status);
        vmsVideoChunkMapper.updateByPrimaryKeySelective(videoMeta);
    }

    /**
     * 标记分片所有分辨率是视频已处理完成
     */
    @Override
    public void completeChunkProcess(ChunkProcessResult result) {
        VmsVideoChunkExample example = new VmsVideoChunkExample();
        example.createCriteria().andIdEqualTo(Long.valueOf(result.getChunkId()));
        List<VmsVideoChunk> videoMetaList = vmsVideoChunkMapper.selectByExample(example);
        if (videoMetaList == null || videoMetaList.isEmpty()) {
            return;
        }
        VmsVideoChunk videoMeta = videoMetaList.getFirst();
        String fileId = videoMeta.getFileId();
        Integer chunkNo = videoMeta.getChunkNo();
        // 保存各个分辨率处理结果
        for (Map.Entry<String, ResolutionRecord> resolutionEntry : result.getResolutionRecords().entrySet()) {
            String resolution = resolutionEntry.getKey();
            ResolutionRecord generatedRecord = resolutionEntry.getValue();

            VmsVideoResolution vmsVideoResolution = new VmsVideoResolution();
            vmsVideoResolution.setFileId(fileId);
            vmsVideoResolution.setChunkNo(chunkNo);
            vmsVideoResolution.setResolution(resolution);
            vmsVideoResolution.setSubtitleUrl(result.getSubtitleUrl());
            vmsVideoResolution.setCoverUrl(generatedRecord.getCoverUrl());
            vmsVideoResolution.setVideoUrl(generatedRecord.getVideoUrl());
            vmsVideoResolutionMapper.insert(vmsVideoResolution);
        }
    }

    /**
     * 标记视频处理完成
     */
    @Override
    public void completeVideoProcess(VideoProcessResult result) {
        long id = Long.parseLong(result.getVideoId());
        int status = result.getStatus().code;
        if (VideoProcessStage.VIDEO_INIT.code > status || status > VideoProcessStage.VIDEO_COMPLETED.code) {
            throw new ApiException(ResultCode.INVALID_VIDEO_STATUS);
        }
        VmsVideo video = new VmsVideo();
        video.setId(id);
        video.setState(status);
        vmsVideoMapper.updateByPrimaryKeySelective(video);
    }

    /**
     * 创建视频对象
     */
    private VmsVideo createVideo(Long memberId, String md5) {
        VmsVideo video = new VmsVideo();
        video.setMemberId(memberId);
        video.setCreateTime(new Date());
        video.setMd5(md5);
        video.setState(VideoProcessStage.VIDEO_INIT.code);

        // 是否已存在相同的已处理完成视频
        VmsVideoExample example = new VmsVideoExample();
        example.createCriteria().andMd5EqualTo(md5).andStateEqualTo(VideoProcessStage.VIDEO_COMPLETED.code);
        List<VmsVideo> videos = vmsVideoMapper.selectByExample(example);
        // 直接返回
        if (videos != null && !videos.isEmpty()) {
            VmsVideo duplicateVideo = videos.getFirst();
            video.setState(1);
            video.setFileId(duplicateVideo.getFileId());
        }
        return video;
    }

}