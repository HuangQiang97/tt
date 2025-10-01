package tiktoc.task.follow;


import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tiktoc.common.dto.common.BloomFilterEvent;
import tiktoc.common.service.RedisService;
import tiktoc.common.util.FollowUtil;
import tiktoc.mbg.mapper.UmsFollowingMapper;
import tiktoc.mbg.model.UmsFollowing;
import tiktoc.mbg.model.UmsFollowingExample;
import tiktoc.task.dao.FilterEventUpdateProvider;
import tiktoc.task.utils.AbstractBloomFilterRebuildTask;

import java.util.List;

/**
 * 用户关注bf过滤器重建任务
 */
@Slf4j
@Component
public class FollowBloomFilterRebuildTask extends AbstractBloomFilterRebuildTask<UmsFollowing> {

    private final UmsFollowingMapper relationsMapper;

    @Value("${tasks.follow-filter.size}")
    private long expectedInsertions;
    @Value("${tasks.follow-filter.fpp}")
    private double falseProbability;

    @Autowired
    public FollowBloomFilterRebuildTask(
            RedissonClient redissonClient,
            RedisService redisService,
            FilterEventUpdateProvider filterEventProvider,
            UmsFollowingMapper relationsMapper) {
        super(redissonClient, redisService, filterEventProvider);
        this.relationsMapper = relationsMapper;
    }

    @Override
    protected List<UmsFollowing> loadData(int batchSize, int batchCount) {
        log.info("[{}] Loading follow relations from database...", getFilterType());
        try (Page<UmsFollowing> ignored = PageHelper.startPage(batchCount, batchSize)) {
            UmsFollowingExample example = new UmsFollowingExample();
            example.setOrderByClause("id");
            return relationsMapper.selectByExample(example);
        }
    }


    @Override
    protected long getFromId(UmsFollowing record) {
        return FollowUtil.extractMember0(record.getId());

    }

    @Override
    protected long getToId(UmsFollowing record) {
        return FollowUtil.extractMember1(record.getId());
    }

    @Override
    protected BloomFilterEvent.FilterType getFilterType() {
        return BloomFilterEvent.FilterType.FOLLOW;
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
