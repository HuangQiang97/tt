package tiktoc.follow.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tiktoc.common.util.FollowUtil;
import tiktoc.follow.service.FollowDatabaseService;
import tiktoc.mbg.mapper.UmsFollowedMapper;
import tiktoc.mbg.mapper.UmsFollowingMapper;
import tiktoc.mbg.model.UmsFollowed;
import tiktoc.mbg.model.UmsFollowedExample;
import tiktoc.mbg.model.UmsFollowing;
import tiktoc.mbg.model.UmsFollowingExample;

import java.util.ArrayList;
import java.util.List;

/**
 * 关注关系数据库访问服务实现
 *
 * @author huangqiang
 */
@Slf4j
@Service
public class FollowDatabaseServiceImpl implements FollowDatabaseService {

    private final UmsFollowingMapper umsFollowingMapper;
    private final UmsFollowedMapper umsFollowedMapper;

    @Autowired
    public FollowDatabaseServiceImpl(UmsFollowingMapper umsFollowingMapper,
                                     UmsFollowedMapper umsFollowedMapper) {
        this.umsFollowingMapper = umsFollowingMapper;
        this.umsFollowedMapper = umsFollowedMapper;
    }

    @Override
    public List<UmsFollowing> loadFollowing(Long memberId) {
        if (memberId == null) {
            log.warn("Attempted to load following list with null memberId");
            return new ArrayList<>();
        }

        try {
            // 查询该用户关注的所有人
            UmsFollowingExample example = new UmsFollowingExample();
            example.createCriteria().andIdLike(FollowUtil.buildKeyPattern(memberId));
            List<UmsFollowing> followingList = umsFollowingMapper.selectByExample(example);

            // 确保返回的列表不为null
            if (followingList == null) {
                followingList = new ArrayList<>();
            }

            log.debug("Loaded {} following relationships for user {} from database",
                    followingList.size(), memberId);
            return followingList;
        } catch (Exception e) {
            log.error("Failed to load following list for user {} from database", memberId, e);
            return new ArrayList<>();
        }
    }

    @Override
    public List<UmsFollowed> loadFollowed(Long memberId) {
        if (memberId == null) {
            log.warn("Attempted to load followers list with null memberId");
            return new ArrayList<>();
        }

        try {
            // 查询所有关注该用户的人 - 在UmsFollowed表中查询id包含当前用户作为被关注者的记录
            UmsFollowedExample example = new UmsFollowedExample();
            example.createCriteria().andIdLike(FollowUtil.buildKeyPattern(memberId));
            List<UmsFollowed> followersList = umsFollowedMapper.selectByExample(example);

            // 确保返回的列表不为null
            if (followersList == null) {
                followersList = new ArrayList<>();
            }

            log.debug("Loaded {} followers for user {} from database",
                    followersList.size(), memberId);
            return followersList;
        } catch (Exception e) {
            log.error("Failed to load followers list for user {} from database", memberId, e);
            return new ArrayList<>();
        }
    }

    @Override
    public Integer loadFollowingCount(Long memberId) {
        if (memberId == null) {
            log.warn("Attempted to load following count with null memberId");
            return 0;
        }

        try {
            UmsFollowingExample example = new UmsFollowingExample();
            example.createCriteria().andIdLike(FollowUtil.buildKeyPattern(memberId));

            long count = umsFollowingMapper.countByExample(example);
            log.debug("Loaded following count {} for user {} from database", count, memberId);
            return (int) count;
        } catch (Exception e) {
            log.error("Failed to load following count for user {} from database", memberId, e);
            return 0;
        }
    }

    @Override
    public Integer loadFollowedCount(Long memberId) {
        if (memberId == null) {
            log.warn("Attempted to load followers count with null memberId");
            return 0;
        }

        try {
            UmsFollowedExample example = new UmsFollowedExample();
            example.createCriteria().andIdLike(FollowUtil.buildKeyPattern(memberId));

            long count = umsFollowedMapper.countByExample(example);
            log.debug("Loaded followers count {} for user {} from database", count, memberId);
            return (int) count;
        } catch (Exception e) {
            log.error("Failed to load followers count for user {} from database", memberId, e);
            return 0;
        }
    }
}
