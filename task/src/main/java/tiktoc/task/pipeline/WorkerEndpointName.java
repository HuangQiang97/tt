package tiktoc.task.pipeline;

import lombok.Getter;

/**
 * 流水线出入口
 */
@Getter
public enum WorkerEndpointName {

    MARK_CHUNK_COMPLETE("Mark_Chunk_Complete"),
    VALIDATE_AUDIO_CONTENT("Validate_Audio_Content"),
    ENCODE_AUDIO("Encode_Audio"),
    UPLOAD_SUBTITLE("Upload_Subtitle"),
    EXTRACT_METADATA("Extract_Metadata"),
    CONFIGURE_PROCESS("Configure_Process"),
    VALIDATE_FILE_CHECKSUM("Validate_File_Checksum"),
    VALIDATE_VIDEO_CONTENT("Validate_Video_Content"),
    UPLOAD_VIDEO_144("Upload_Video_144"),
    UPLOAD_VIDEO_240("Upload_Video_240"),
    UPLOAD_VIDEO_360("Upload_Video_360"),
    UPLOAD_VIDEO_480("Upload_Video_480"),
    UPLOAD_VIDEO_720("Upload_Video_720"),
    UPLOAD_VIDEO_1080("Upload_Video_1080"),
    UPLOAD_VIDEO_1440("Upload_Video_1440"),
    UPLOAD_VIDEO_2160("Upload_Video_2160"),
    UPLOAD_COVER_144("Upload_Cover_144"),
    UPLOAD_COVER_240("Upload_Cover_240"),
    UPLOAD_COVER_360("Upload_Cover_360"),
    UPLOAD_COVER_480("Upload_Cover_480"),
    UPLOAD_COVER_720("Upload_Cover_720"),
    UPLOAD_COVER_1080("Upload_Cover_1080"),
    UPLOAD_COVER_1440("Upload_Cover_1440"),
    UPLOAD_COVER_2160("Upload_Cover_2160");

    private final String name;

    WorkerEndpointName(String name) {
        this.name = name;
    }

    public static WorkerEndpointName fromName(String name) {
        for (WorkerEndpointName endpoint : values()) {
            if (endpoint.name.equals(name)) {
                return endpoint;
            }
        }
        throw new IllegalArgumentException("No enum constant for name: " + name);
    }
}
