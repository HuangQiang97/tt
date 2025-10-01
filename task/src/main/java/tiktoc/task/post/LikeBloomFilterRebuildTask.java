package tiktoc.task.post;


import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tiktoc.common.dto.common.BloomFilterEvent;
import tiktoc.common.service.RedisService;
import tiktoc.mbg.mapper.PmsPostLikeMapper;
import tiktoc.mbg.model.PmsPostLike;
import tiktoc.mbg.model.PmsPostLikeExample;
import tiktoc.mbg.model.UmsFollowing;
import tiktoc.task.dao.FilterEventUpdateProvider;
import tiktoc.task.utils.AbstractBloomFilterRebuildTask;

import java.util.List;

/**
 * 用户点赞bf过滤器重建任务
 */
@Slf4j
@Component
public class LikeBloomFilterRebuildTask extends AbstractBloomFilterRebuildTask<PmsPostLike> {

    private final PmsPostLikeMapper likeMapper;
    @Value("${tasks.like-filter.size}")
    private long expectedInsertions;
    @Value("${tasks.like-filter.fpp}")
    private double falseProbability;

    @Autowired
    public LikeBloomFilterRebuildTask(
            RedissonClient redissonClient,
            RedisService redisService,
            FilterEventUpdateProvider filterEventProvider,
            PmsPostLikeMapper likeMapper) {
        super(redissonClient, redisService, filterEventProvider);
        this.likeMapper = likeMapper;
    }

    @Override
    protected List<PmsPostLike> loadData(int batchSize, int batchCount) {
        log.info("[{}] Loading liked post from database...", getFilterType());
        try (Page<UmsFollowing> ignored = PageHelper.startPage(batchCount, batchSize)) {
            PmsPostLikeExample example = new PmsPostLikeExample();
            example.setOrderByClause("id");
            return likeMapper.selectByExample(example);
        }
    }

    @Override
    protected long getFromId(PmsPostLike record) {
        return record.getMemberId();
    }

    @Override
    protected long getToId(PmsPostLike record) {
        return record.getPostId();
    }


    @Override
    protected BloomFilterEvent.FilterType getFilterType() {
        return BloomFilterEvent.FilterType.LIKE;
    }

    @Override
    protected long getExpectedInsertions() {
        return this.expectedInsertions;
    }

    @Override
    protected double getFalseProbability() {
        return this.falseProbability;
    }
}
