package tiktoc.mbg.model;

import io.swagger.v3.oas.annotations.media.Schema;

import java.io.Serializable;

public class VmsVideoChunk implements Serializable {
    private static final long serialVersionUID = 1L;
    @Schema(title = "视频版本id")
    private Long id;
    @Schema(title = "所属物理文件id")
    private String fileId;
    @Schema(title = "分段id")
    private Integer chunkNo;
    @Schema(title = "对象存储地址")
    private String url;
    @Schema(title = "状态：00=未上传，01=正在上传，11=正在编码，10=处理完成")
    private Integer status;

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

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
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
        sb.append(", url=").append(url);
        sb.append(", status=").append(status);
        sb.append(", serialVersionUID=").append(serialVersionUID);
        sb.append("]");
        return sb.toString();
    }
}