package tiktoc.post.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tiktoc.common.dto.post.PostInteractionDto;
import tiktoc.post.dao.PostInteractionProvider;
import tiktoc.post.service.PostInteractionService;

import java.time.Instant;

@Service
@Slf4j
public class PostInteractionServiceImpl implements PostInteractionService {
    private final PostInteractionProvider interactionProvider;

    @Autowired
    public PostInteractionServiceImpl(PostInteractionProvider interactionProvider) {
        this.interactionProvider = interactionProvider;
    }

    @Override
    public void sendEvent(PostInteractionDto dto) {
        dto.setTimestamp(Instant.now().getEpochSecond());
        try {
            interactionProvider.send(dto)
                    .whenComplete((result, throwable) -> {
                        if (throwable != null) {
                            log.error("Failed to send post interaction event: postId={}, memberId={}, type={}",
                                    dto.getPostId(), dto.getMemberId(), dto.getType(), throwable);
                        } else {
                            log.debug("Post interaction event sent successfully: postId={}, memberId={}, type={}",
                                    dto.getPostId(), dto.getMemberId(), dto.getType());
                        }
                    });
        } catch (Exception e) {
            log.error("Exception occurred while sending post interaction event: postId={}, memberId={}, type={}",
                    dto.getPostId(), dto.getMemberId(), dto.getType(), e);
        }
    }
}