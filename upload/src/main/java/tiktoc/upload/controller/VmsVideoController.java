package tiktoc.upload.controller;

import com.alibaba.csp.sentinel.annotation.SentinelResource;
import com.alibaba.csp.sentinel.slots.block.BlockException;
import lombok.extern.slf4j.Slf4j;
import org.apache.logging.log4j.util.Strings;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tiktoc.common.constant.ResultCode;
import tiktoc.common.dto.common.CommonResult;
import tiktoc.upload.domain.UploadVideoResponse;
import tiktoc.upload.service.VmsUploadService;
import tiktoc.upload.util.StpMemberUtil;

/**
 * 视频上传接口
 *
 * @author huangqiang
 * @version 1.0
 */
@Slf4j
@RestController
@RequestMapping("/video")
public class VmsVideoController {
    private final VmsUploadService uploadService;

    @Autowired
    public VmsVideoController(VmsUploadService uploadService) {
        this.uploadService = uploadService;
    }

    /**
     * 上传视频
     */
    @PostMapping(value = "/upload")
    @SentinelResource(value = "uploadVideoApi", blockHandler = "handleUploadVideoBlock")
    public CommonResult<UploadVideoResponse> upload(@RequestParam String md5,
                                                    @RequestParam Integer sliceNum) {
        Object idObject = StpMemberUtil.getLoginId();
        if (idObject == null) {
            return CommonResult.validateFailed(ResultCode.UNAUTHORIZED);
        }
        Long memberId = Long.parseLong(String.valueOf(idObject));
        if (Strings.isBlank(md5) || sliceNum == null || 0 >= sliceNum) {
            return CommonResult.validateFailed(ResultCode.ILLEGAL_PARAMETER);
        }

        return CommonResult.success(uploadService.uploadVideo(memberId, md5, sliceNum));
    }

    /**
     * unfollowUserApi 的 Sentinel block handler
     */
    public CommonResult<String> handleUploadVideoBlock(Long toId, BlockException ex) {
        log.warn("API /video/upload/{} blocked by Sentinel: {}", toId, ex.getClass().getSimpleName(), ex);
        return CommonResult.failed(HttpStatus.TOO_MANY_REQUESTS, ResultCode.UNFOLLOW_SERVER_BUSY);

    }
}