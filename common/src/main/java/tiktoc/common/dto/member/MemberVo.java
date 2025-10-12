package tiktoc.common.dto.member;

import com.fasterxml.jackson.annotation.JsonTypeInfo;

@JsonTypeInfo(use = JsonTypeInfo.Id.CLASS, property = "@class")
public record MemberVo(Long memberId, String memberName) {
}
