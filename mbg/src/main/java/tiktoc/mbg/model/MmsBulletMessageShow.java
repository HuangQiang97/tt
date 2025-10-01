package tiktoc.mbg.model;

import java.io.Serializable;

public class MmsBulletMessageShow implements Serializable {
    private static final long serialVersionUID = 1L;
    private Long roomId;
    private Integer messageAt;
    private String messageList;

    public Long getRoomId() {
        return roomId;
    }

    public void setRoomId(Long roomId) {
        this.roomId = roomId;
    }

    public Integer getMessageAt() {
        return messageAt;
    }

    public void setMessageAt(Integer messageAt) {
        this.messageAt = messageAt;
    }

    public String getMessageList() {
        return messageList;
    }

    public void setMessageList(String messageList) {
        this.messageList = messageList;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append(getClass().getSimpleName());
        sb.append(" [");
        sb.append("Hash = ").append(hashCode());
        sb.append(", roomId=").append(roomId);
        sb.append(", messageAt=").append(messageAt);
        sb.append(", messageList=").append(messageList);
        sb.append(", serialVersionUID=").append(serialVersionUID);
        sb.append("]");
        return sb.toString();
    }
}