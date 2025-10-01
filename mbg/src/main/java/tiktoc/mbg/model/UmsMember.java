package tiktoc.mbg.model;

import io.swagger.v3.oas.annotations.media.Schema;

import java.io.Serializable;
import java.util.Date;

public class UmsMember implements Serializable {
    private static final long serialVersionUID = 1L;
    private Long id;
    @Schema(title = "用户名")
    private String username;
    @Schema(title = "密码")
    private String password;
    @Schema(title = "帐号启用状态:0->禁用；1->启用")
    private Integer status;
    @Schema(title = "注册时间")
    private Date createTime;
    @Schema(title = "手机号")
    private String phone;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public Date getCreateTime() {
        return createTime;
    }

    public void setCreateTime(Date createTime) {
        this.createTime = createTime;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    @Override
    public String toString() {
        return getClass().getSimpleName() +
                " [" +
                "Hash = " + hashCode() +
                ", id=" + id +
                ", username=" + username +
                ", password=" + password +
                ", status=" + status +
                ", createTime=" + createTime +
                ", phone=" + phone +
                ", serialVersionUID=" + serialVersionUID +
                "]";
    }
}