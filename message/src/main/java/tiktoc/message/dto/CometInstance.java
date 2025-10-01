package tiktoc.message.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.Getter;

/**
 * comet实例元数据
 *
 * @author huangqiang 2025/4/28 下午5:16
 * @version 1.0
 * @since 1.0
 */
@Getter
@Data
@AllArgsConstructor
public class CometInstance {
    private String host;
    private int nettyPort;
    private int weight;
    private String serverId;

}