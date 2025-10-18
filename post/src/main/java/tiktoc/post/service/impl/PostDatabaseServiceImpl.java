package tiktoc.post.service.impl;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tiktoc.common.constant.CacheKeyPrefix;
import tiktoc.common.dto.post.PostInteractionDto;
import tiktoc.common.dto.post.PostPublish;
import tiktoc.common.dto.post.ZSetMember;
import tiktoc.common.service.RedisService;
import tiktoc.common.util.PostLikeUtil;
import tiktoc.mbg.mapper.PmsPostCounterMapper;
import tiktoc.mbg.mapper.PmsPostLikeMapper;
import tiktoc.mbg.mapper.PmsPostMapper;
import tiktoc.mbg.model.*;
import tiktoc.post.service.PostDatabaseService;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class PostDatabaseServiceImpl implements PostDatabaseService {
    private static final String EMPTY_LIKE_PLACEHOLDER = "EMPTY";
    private final PmsPostMapper postPublishMapper;
    private final PmsPostCounterMapper postCounterMapper;
    private final PmsPostLikeMapper postLikeMapper;
    private final RedisService redisService;

    @Autowired
    public PostDatabaseServiceImpl(PmsPostMapper postPublishMapper, PmsPostCounterMapper postCounterMapper,
                                   PmsPostLikeMapper postLikeMapper, RedisService redisService) {
        this.postPublishMapper = postPublishMapper;
        this.postCounterMapper = postCounterMapper;
        this.postLikeMapper = postLikeMapper;
        this.redisService = redisService;
    }

    /**
     * PmsPostCounter转Map
     */
    private static Map<PostInteractionDto.InteractionType, Integer> extractCounterMap(PmsPostCounter counter) {
        Map<PostInteractionDto.InteractionType, Integer> counterMap = new EnumMap<>(PostInteractionDto.InteractionType.class);
        if (counter != null) {
            counterMap.put(PostInteractionDto.InteractionType.VIEW, counter.getViewCount().intValue());
            counterMap.put(PostInteractionDto.InteractionType.LIKE, counter.getLikeCount().intValue());
            counterMap.put(PostInteractionDto.InteractionType.COMMENT, counter.getCommentCount().intValue());
            counterMap.put(PostInteractionDto.InteractionType.FORWARD, counter.getForwardCount().intValue());
        } else {
            // 如果数据库中没有记录，创建默认值
            counterMap.put(PostInteractionDto.InteractionType.VIEW, 0);
            counterMap.put(PostInteractionDto.InteractionType.LIKE, 0);
            counterMap.put(PostInteractionDto.InteractionType.COMMENT, 0);
            counterMap.put(PostInteractionDto.InteractionType.FORWARD, 0);
        }
        return counterMap;
    }


    /**
     * 从数据库批量加载post内容，并写入Redis
     */
    @Override
    public Map<Long, PostPublish> initPostPublishBatch(List<Long> postIds) {
        if (postIds == null || postIds.isEmpty()) {
            return Collections.emptyMap();
        }
        // 从数据库加载post内容
        PmsPostExample example = new PmsPostExample();
        example.createCriteria().andIdIn(postIds);
        List<PmsPost> posts = postPublishMapper.selectByExample(example);

        Map<Long, PostPublish> postPublishes = posts.stream()
                .map(post -> {
                    PostPublish dto = new PostPublish();
                    dto.setId(post.getId());
                    dto.setMemberId(post.getMemberId());
                    dto.setContent(post.getContent());
                    dto.setCreateTime(post.getCreatedAt());
                    return dto;
                })
                .collect(Collectors.toMap(PostPublish::getId, post -> post));

        // 批量写入Redis
        Map<String, Object> cacheMap = new HashMap<>();
        postPublishes.forEach((id, post) -> {
            String key = CacheKeyPrefix.POST_CONTENT_PREFIX + id;
            cacheMap.put(key, post);
        });
        redisService.multiSet(cacheMap);

        return postPublishes;
    }

    /**
     * 批量加载用户发件箱
     */
    @Override
    public Map<Long, List<PostPublish>> initOutboxBatch(List<Long> memberIds) {
        if (memberIds == null || memberIds.isEmpty()) {
            return Collections.emptyMap();
        }
        // 从数据库加载发布内容，时间倒叙排列
        PmsPostExample example = new PmsPostExample();
        example.createCriteria().andMemberIdIn(memberIds);
        example.setOrderByClause("member_id, created_at DESC");
        List<PmsPost> posts = postPublishMapper.selectByExample(example);

        // 按用户ID分组
        Map<Long, List<PostPublish>> postsByMember = posts.stream().collect(Collectors.groupingBy(
                PmsPost::getMemberId,
                Collectors.mapping(post -> {
                            PostPublish dto = new PostPublish();
                            dto.setId(post.getId());
                            dto.setMemberId(post.getMemberId());
                            dto.setContent(post.getContent());
                            dto.setCreateTime(post.getCreatedAt());
                            return dto;
                        },
                        Collectors.toList())));

        // 对value排序
        postsByMember.values().forEach(list ->
                list.sort(Comparator.comparing(PostPublish::getCreateTime).reversed()));

        // 批量写入Redis
        redisService.executePipelined(connection -> {
            for (Long memberId : memberIds) {
                List<PostPublish> memberPosts = postsByMember.getOrDefault(memberId, Collections.emptyList());
                String outboxKey = CacheKeyPrefix.MEMBER_POST_OUTBOX_PREFIX + memberId;
                // 写入postId
                if (!memberPosts.isEmpty()) {
                    for (PostPublish post : memberPosts) {
                        connection.zSetCommands().zAdd(
                                Objects.requireNonNull(redisService.getKeySerializer().serialize(outboxKey)),
                                post.getCreateTime().getTime(),
                                Objects.requireNonNull(redisService.getValueSerializer().serialize(post.getId())));
                        // 写入内容
                        String postKey = CacheKeyPrefix.POST_CONTENT_PREFIX + post.getId();
                        connection.commands().set(
                                Objects.requireNonNull(redisService.getKeySerializer().serialize(postKey)),
                                Objects.requireNonNull(redisService.getValueSerializer().serialize(post)));
                    }
                } else {
                    // postId写入空值
                    connection.zSetCommands().zAdd(
                            Objects.requireNonNull(redisService.getKeySerializer().serialize(outboxKey)),
                            -1L,
                            Objects.requireNonNull(redisService.getValueSerializer().serialize(EMPTY_LIKE_PLACEHOLDER)));
                    // 删除空值
                    connection.zSetCommands().zRem(
                            Objects.requireNonNull(redisService.getKeySerializer().serialize(outboxKey)),
                            Objects.requireNonNull(redisService.getValueSerializer().serialize(EMPTY_LIKE_PLACEHOLDER)));
                }

                // 计算并设置哈希值
                int hash = Objects.hash(memberPosts.toArray());
                String hashKey = CacheKeyPrefix.MEMBER_POST_OUTBOX_CHECKSUM_PREFIX + memberId;
                connection.stringCommands().set(
                        Objects.requireNonNull(redisService.getKeySerializer().serialize(hashKey)),
                        Objects.requireNonNull(redisService.getValueSerializer().serialize(hash)));
            }
            return null;
        });
        return postsByMember;
    }

    /**
     * 加载用户发件箱，跟新发布的postId，post内容，以及发件箱hash值
     */
    @Override
    public List<PostPublish> initOutbox(Long memberId) {
        // 数据库加载发布内容，时间倒叙排列
        PmsPostExample example = new PmsPostExample();
        example.createCriteria().andMemberIdEqualTo(memberId);
        List<PostPublish> posts = postPublishMapper.selectByExample(example).stream()
                .map(post -> {
                    PostPublish dto = new PostPublish();
                    dto.setId(post.getId());
                    dto.setMemberId(post.getMemberId());
                    dto.setContent(post.getContent());
                    dto.setCreateTime(post.getCreatedAt());
                    return dto;
                })
                .sorted(Comparator.comparing(PostPublish::getCreateTime).reversed())
                .toList();
        // 写入发件箱postId zSet
        String outBoxIdKey = CacheKeyPrefix.MEMBER_POST_OUTBOX_PREFIX + memberId;

        if (!posts.isEmpty()) {
            redisService.zSetAddBatch(outBoxIdKey, posts.stream()
                    .collect(Collectors.toMap(
                            post -> String.valueOf(post.getId()),
                            post -> (double) post.getCreateTime().getTime())));
        } else {
            // 如果没有发件箱内容，写入空值
            redisService.zSetAdd(outBoxIdKey, EMPTY_LIKE_PLACEHOLDER, -1L);
            redisService.zSetRemove(outBoxIdKey, EMPTY_LIKE_PLACEHOLDER);
        }

        // 写入post内容
        redisService.executePipelined(connection -> {
            for (PostPublish post : posts) {
                String postKey = CacheKeyPrefix.POST_CONTENT_PREFIX + post.getId();
                connection.commands().set(
                        Objects.requireNonNull(redisService.getKeySerializer().serialize(postKey)),
                        Objects.requireNonNull(redisService.getValueSerializer().serialize(post)));
            }
            return null;
        });

        // 写入发件箱hash
        int hash = Objects.hash(posts.toArray());
        String hashKey = CacheKeyPrefix.MEMBER_POST_OUTBOX_CHECKSUM_PREFIX + memberId;
        redisService.set(hashKey, hash);
        return posts;
    }

    /**
     * 加载用户点赞集合
     */
    @Override
    public void initLikedPost(Long memberId) {
        // 数据库加载点赞post
        PmsPostLikeExample example = new PmsPostLikeExample();
        example.createCriteria().andIdLike(PostLikeUtil.buildKeyPattern(memberId));
        List<ZSetMember> likes = postLikeMapper.selectByExample(example).stream()
                .map(like -> new ZSetMember(like.getPostId(), (double) like.getCreatedAt().getTime()))
                .sorted(Comparator.comparing(ZSetMember::getScore).reversed())
                .toList();
        // 写入Redis ZSet
        String likeKey = CacheKeyPrefix.POST_LIKE_PREFIX + memberId;
        if (!likes.isEmpty()) {
            Map<String, Double> likedPostIds = likes.stream()
                    .collect(Collectors.toMap(
                            like -> String.valueOf(like.getValue()),
                            ZSetMember::getScore));
            redisService.zSetAddBatch(likeKey, likedPostIds);
        } else {
            // 创建空集合，避免重复查询数据库
            redisService.zSetAdd(likeKey, EMPTY_LIKE_PLACEHOLDER, -1L);
            redisService.zSetRemove(likeKey, EMPTY_LIKE_PLACEHOLDER);
        }
    }

    /**
     * 批量加载用户互动计数器
     */
    @Override
    public Map<Long, Map<PostInteractionDto.InteractionType, Integer>> initPostCounterBatch(List<Long> postIds) {
        if (postIds == null || postIds.isEmpty()) {
            return Collections.emptyMap();
        }
        // 从数据库加载post计数器
        PmsPostCounterExample example = new PmsPostCounterExample();
        example.createCriteria().andIdIn(postIds);
        List<PmsPostCounter> counters = postCounterMapper.selectByExample(example);

        Map<Long, PmsPostCounter> counterMap = counters.stream()
                .collect(Collectors.toMap(PmsPostCounter::getId, counter -> counter));

        Map<Long, Map<PostInteractionDto.InteractionType, Integer>> result = new HashMap<>();
        for (Long postId : postIds) {
            PmsPostCounter counter = counterMap.get(postId);
            Map<PostInteractionDto.InteractionType, Integer> interactionMap = extractCounterMap(counter);
            result.put(postId, interactionMap);
        }

        // 批量写入Redis
        redisService.executePipelined(connection -> {
            for (Map.Entry<Long, Map<PostInteractionDto.InteractionType, Integer>> counterEntry : result.entrySet()) {
                Long postId = counterEntry.getKey();
                Map<PostInteractionDto.InteractionType, Integer> interactionMap = counterEntry.getValue();
                // 写入Redis Hash
                String counterKey = CacheKeyPrefix.POST_INTERACTION_COUNTER_PREFIX + postId;
                for (Map.Entry<PostInteractionDto.InteractionType, Integer> entry : interactionMap.entrySet()) {
                    connection.hashCommands().hSet(
                            Objects.requireNonNull(redisService.getKeySerializer().serialize(counterKey)),
                            Objects.requireNonNull(redisService.getHashKeySerializer().serialize(entry.getKey().name())),
                            Objects.requireNonNull(redisService.getHashValueSerializer().serialize(entry.getValue())));
                }
            }

            return null;
        });

        return result;
    }

    @Override
    public void updatePostCounter(Long postId, PostInteractionDto.InteractionType counterType, int count) {
        PmsPostCounter counter = postCounterMapper.selectByPrimaryKey(postId);
        if (counter == null) {
            // 如果不存在，则初始化，一般不会发生
            counter = new PmsPostCounter();
            counter.setId(postId);
            counter.setViewCount(0L);
            counter.setLikeCount(0L);
            counter.setCommentCount(0L);
            counter.setForwardCount(0L);
            postCounterMapper.insert(counter);
        }

        // 更新对应的计数
        switch (counterType) {
            case VIEW:
                counter.setViewCount(counter.getViewCount() + count);
                break;
            case LIKE:
                counter.setLikeCount(counter.getLikeCount() + count);
                break;
            case COMMENT:
                counter.setCommentCount(counter.getCommentCount() + count);
                break;
            case FORWARD:
                counter.setForwardCount(counter.getForwardCount() + count);
                break;
        }
        postCounterMapper.updateByPrimaryKey(counter);
    }

    /**
     * 批量更新帖子计数器
     */
    public void updatePostCounterBatch(Map<Long, Integer> counterMap, PostInteractionDto.InteractionType counterType) {
        if (counterMap == null || counterMap.isEmpty()) {
            return;
        }

        List<Long> postIds = new ArrayList<>(counterMap.keySet());

        // 批量查询现有的计数器记录
        PmsPostCounterExample example = new PmsPostCounterExample();
        example.createCriteria().andIdIn(postIds);
        List<PmsPostCounter> existingCounters = postCounterMapper.selectByExample(example);

        Map<Long, PmsPostCounter> existingCounterMap = existingCounters.stream()
                .collect(Collectors.toMap(PmsPostCounter::getId, counter -> counter));

        List<PmsPostCounter> countersToUpdate = new ArrayList<>();
        List<PmsPostCounter> countersToInsert = new ArrayList<>();

        for (Map.Entry<Long, Integer> entry : counterMap.entrySet()) {
            Long postId = entry.getKey();
            Integer count = entry.getValue();

            PmsPostCounter counter = existingCounterMap.get(postId);
            if (counter == null) {
                // 创建新记录
                counter = new PmsPostCounter();
                counter.setId(postId);
                counter.setViewCount(0L);
                counter.setLikeCount(0L);
                counter.setCommentCount(0L);
                counter.setForwardCount(0L);

                // 设置对应的计数
                setCounterValue(counter, counterType, count.longValue());
                countersToInsert.add(counter);
            } else {
                // 更新现有记录
                incrementCounterValue(counter, counterType, count.longValue());
                countersToUpdate.add(counter);
            }
        }

        // 批量插入新记录
        for (PmsPostCounter counter : countersToInsert) {
            postCounterMapper.insert(counter);
        }

        // 批量更新现有记录
        for (PmsPostCounter counter : countersToUpdate) {
            postCounterMapper.updateByPrimaryKey(counter);
        }
    }

    @Override
    public void savePostLike(Long memberId, Long postId) {
        PmsPostLike like = new PmsPostLike();
        String id = PostLikeUtil.buildLikeKey(memberId, postId);
        like.setId(id);
        like.setMemberId(memberId);
        like.setPostId(postId);
        like.setCreatedAt(new Date());
        postLikeMapper.insert(like);
    }

    /**
     * 设置计数器值
     */
    private void setCounterValue(PmsPostCounter counter, PostInteractionDto.InteractionType counterType, Long value) {
        switch (counterType) {
            case VIEW:
                counter.setViewCount(value);
                break;
            case LIKE:
                counter.setLikeCount(value);
                break;
            case COMMENT:
                counter.setCommentCount(value);
                break;
            case FORWARD:
                counter.setForwardCount(value);
                break;
        }
    }

    /**
     * 增加计数器值
     */
    private void incrementCounterValue(PmsPostCounter counter, PostInteractionDto.InteractionType counterType, Long increment) {
        switch (counterType) {
            case VIEW:
                counter.setViewCount(counter.getViewCount() + increment);
                break;
            case LIKE:
                counter.setLikeCount(counter.getLikeCount() + increment);
                break;
            case COMMENT:
                counter.setCommentCount(counter.getCommentCount() + increment);
                break;
            case FORWARD:
                counter.setForwardCount(counter.getForwardCount() + increment);
                break;
        }
    }
}
