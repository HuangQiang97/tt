package tiktoc.common.constant;

/**
 * api返回值码枚举
 */
public enum ResultCode {
    OK(0L, "OK"),
    UNAUTHORIZED(1L, "Unauthorized"),
    FORBIDDEN(2L, "Forbidden"),
    EMPTY_USERNAME(3L, "Validate Failed"),
    EMPTY_PASSWORD(4L, "Empty Password"),
    EMPTY_AUTH_CODE(5L, "Empty AuthCode"),
    EMPTY_PHONE(6L, "Empty Phone"),
    INVALID_PHONE(7L, "Invalid Phone"),
    DUPLICATE_USERNAME_PHONE(8L, "Duplicate Username"),
    INVALID_PLATFORM(9L, "Invalid Platform"),
    WRONG_USERNAME_PASSWORD(10L, "Wrong Username or Password"),
    NO_SUCH_USER(11L, "No Such User"),
    FOLLOW_FAILED(12L, "Follow Failed"),
    FOLLOW_SELF(13L, "Follow Self"),
    REPLICATE_REQUEST(14L, "Replicate Request"),
    ILLEGAL_PARAMETER(15L, "Illegal Parameter"),
    INTERNAL_SERVER_ERROR(16L, "Internal Server Error"),
    FOLLOW_SERVER_BUSY(17L, "Follow Server Busy"),
    UNFOLLOW_SERVER_BUSY(18L, "Unfollow Server Busy"),
    REPLICATE_FOLLOW(19L, "Replicate Follow"),
    REPLICATE_UNFOLLOW(54L, "Replicate Un-follow"),
    FOLLOW_STATE_SERVER_BUSY(20L, "State Server Busy"),
    EMPTY_ROOM_ID(21L, "Empty Room ID"),
    FOLLOWING_STATE_SERVER_BUSY(22L, "Following State Server Busy"),
    FOLLOWED_STATE_SERVER_BUSY(23L, "Followed State Server Busy"),
    MINIO_DOWNLOAD_FAILED(24L, "MinIO Download Failed"),
    AUDIO_ENCODE_FAILED(25L, "Audio Encode Failed"),
    SUBTITLE_GENERATE_FAILED(26L, "Subtitle Generate Failed"),
    MINIO_UPLOAD_FAILED(27L, "MinIO Upload Failed"),
    MARK_CHUNK_FINISH_FAILED(28L, "Mark Chunk Finish Failed"),
    ASSEMBLE_VIDEO_FAILED(29L, "Assemble Video Failed"),
    EXTRACT_METADATA_FAILED(30L, "Extract Metadata Failed"),
    ADD_WATERMARK_FAILED(31L, "Add Watermark Failed"),
    ENCODE_VIDEO_FAILED(32L, "Encode Video Failed"),
    GENERATE_VIDEO_COVER_FAILED(32L, "Generate Video Cover Failed"),
    FAILED_PRE_SIGN_UPLOAD_URL(33L, "Failed Pre Sign Upload URL"),
    INVALID_CHUNK_STATUS(34L, "Invalid Chunk Status"),
    INVALID_VIDEO_STATUS(35L, "Invalid Video Status"),
    UPLOAD_VIDEO_SERVER_BUSY(36L, "Upload Video Server Busy"),
    INVALID_MINIO_EVENT(37L, "Invalid MinIO Event"),
    EMPTY_POST_CONTENT(38L, "Empty Post content"),
    ID_GENERATION_FAILED(39L, "ID Generation Failed"),
    POST_CONTENT_SERIALIZATION_FAILED(40L, "Post Content Serialization Failed"),
    FAILED_PARSE_JSON(41L, "Failed Parse Json"),
    TOKEN_EXPIRED(42L, "Token Expired"),
    INVALID_TOKEN(43L, "Invalid Token"),
    NO_SUCH_SUBKEY(44L, "No Such SubKey"),
    NO_SUCH_ALGORITHM(45L, "No Such Algorithm"),
    EMPTY_HEARTBEAT_QUEUE(46L, "Empty Heartbeat Queue"),
    PUSH_LIVE_ROOM_ERROR(47L, "Push Live Room Error"),
    EMPTY_PLATFORM_KEY(48L, "Empty Platform Key"),
    MISSING_TOKEN(49L, "Missing Token"),
    MISSING_SESSION(50L, "Missing Session"),
    MISSING_PLATFORM_KEY(51L, "Missing Platform Key"),
    LEADERBOARD_CONFIG_NOT_FOUND(52L, "Leaderboard Config Not Found"),
    THREAD_INTERRUPTED(53L, "Thread Interrupted"),
    POST_PUBLISH_FAILED(55L, "Post Publish Failed"),
    SAVE_POST_FAILED(56L, "Save Post Failed"),
    COMPRESSION_FAILED(57L, "Compression Failed"),
    NETTY_SERVER_START_FAILED(58L, "Netty Server Start Failed"),
    COMET_INIT_BUCKET_FAILED(59L, "Comet Init Bucket Failed"),
    QUERY_SCORE_RANGE_FAILED(60L, "Query Score Range Failed"),
    QUERY_RANK_OFFSET_FAILED(61L, "Query Rank Offset Failed"),
    QUERY_SCORE_DISTRIBUTION_FAILED(62L, "Query Score Distribution Failed"),
    PUSH_POST_FAILED(63L, "Push Post Failed");

    public final Long code;
    public final String message;

    ResultCode(Long code, String message) {
        this.code = code;
        this.message = message;
    }
}
