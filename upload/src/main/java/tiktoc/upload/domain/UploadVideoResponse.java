package tiktoc.upload.domain;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import tiktoc.mbg.model.VmsVideo;
import tiktoc.mbg.model.VmsVideoChunk;

import java.util.List;

/**
 * 上传响应
 *
 * @author huangqiang
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class UploadVideoResponse {
    // 分片信息，如该分片在对象存储中预分配的上传地址
    private List<VmsVideoChunk> videoMeta;
    // 视频对象
    private VmsVideo video;
    // 是否存在相同视频，如果存在直接返回成功
    private Boolean quickUpload;
    // 上传token,载荷为上传元数据，避免后续大量传参
    private String uploadToken;
}