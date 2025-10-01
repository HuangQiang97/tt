package tiktoc.common.dto.member;

import lombok.*;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 登录信息
 *
 * @author huangqiang
 */
@Data
@EqualsAndHashCode(callSuper = false)
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MemberDto implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    private Long memberId;
    private String memberName;
    // 平台标识key
    private String platformKey;
    // 权限
    private List<String> permissionList;
    // 角色
    private List<String> roleList;
}
