package tiktoc.common.dto.message;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import tiktoc.common.constant.PushMessageType;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 用户消息发送请求
 *
 * @author huangqiang 2025/4/23 下午4:37
 * @version 1.0
 * @since 1.0
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class PushMessageReq implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    // msg类型：broadcast live_room, video_room, member
    @NotNull(message = "type 不能为空")
    @Min(value = 0, message = "type 必须大于等于0")
    private PushMessageType type;
    // broadcast时速度
    private Integer speed;
    // live_room, video_room房间号
    private String room;
    // video_room消息展示时刻
    private Integer messageAt;
    // member收件人
    private List<String> recipients;
    @NotBlank(message = "msg 不能为空")
    // 内容
    private String msg;
    // 发件人
    private Long memberId;

}