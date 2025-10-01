package tiktoc.mbg.model;

import io.swagger.v3.oas.annotations.media.Schema;

import java.io.Serializable;

public class VmsVideoResolution implements Serializable {
    private static final long serialVersionUID = 1L;
    @Schema(title = "主键")
    private Long id;
    @Schema(title = "所属物理文件")
    private String fileId;
    @Schema(title = "分片id")
    private Integer chunkNo;
    @Schema(title = "分辨率")
    private String resolution;
    @Schema(title = "视频url")
    private String videoUrl;
    @Schema(title = "封面url")
    private String coverUrl;
    @Schema(title = "字幕url")
    private String subtitleUrl;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getFileId() {
        return fileId;
    }

    public void setFileId(String fileId) {
        this.fileId = fileId;
    }

    public Integer getChunkNo() {
        return chunkNo;
    }

    public void setChunkNo(Integer chunkNo) {
        this.chunkNo = chunkNo;
    }

    public String getResolution() {
        return resolution;
    }

    public void setResolution(String resolution) {
        this.resolution = resolution;
    }

    public String getVideoUrl() {
        return videoUrl;
    }

    public void setVideoUrl(String videoUrl) {
        this.videoUrl = videoUrl;
    }

    public String getCoverUrl() {
        return coverUrl;
    }

    public void setCoverUrl(String coverUrl) {
        this.coverUrl = coverUrl;
    }

    public String getSubtitleUrl() {
        return subtitleUrl;
    }

    public void setSubtitleUrl(String subtitleUrl) {
        this.subtitleUrl = subtitleUrl;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append(getClass().getSimpleName());
        sb.append(" [");
        sb.append("Hash = ").append(hashCode());
        sb.append(", id=").append(id);
        sb.append(", fileId=").append(fileId);
        sb.append(", chunkNo=").append(chunkNo);
        sb.append(", resolution=").append(resolution);
        sb.append(", videoUrl=").append(videoUrl);
        sb.append(", coverUrl=").append(coverUrl);
        sb.append(", subtitleUrl=").append(subtitleUrl);
        sb.append(", serialVersionUID=").append(serialVersionUID);
        sb.append("]");
        return sb.toString();
    }
}