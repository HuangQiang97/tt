package tiktoc.mbg.model;

import java.io.Serializable;
import java.util.Arrays;
import java.util.List;

public class UmsMemberPermissionRelation implements Serializable {
    private static final long serialVersionUID = 1L;
    private Long memberId;
    private List<String> permissionList;

    public Long getMemberId() {
        return memberId;
    }

    public void setMemberId(Long memberId) {
        this.memberId = memberId;
    }

    public List<String> getPermissionList() {
        return permissionList;
    }

    public void setPermissionList(List<String> permissionList) {
        this.permissionList = permissionList;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append(getClass().getSimpleName());
        sb.append(" [");
        sb.append("Hash = ").append(hashCode());
        sb.append(", memberId=").append(memberId);
        sb.append(", permissionList=").append(Arrays.toString(permissionList.toArray()));
        sb.append(", serialVersionUID=").append(serialVersionUID);
        sb.append("]");
        return sb.toString();
    }
}