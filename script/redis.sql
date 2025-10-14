// 删除特定key
EVAL "local keys = redis.call('keys', ARGV[1]) for i=1,#keys do redis.call('del', keys[i]) end return #keys" 0 "LMS*"

// 删除全部key
FLUSHDB

ZSCORE "LMS:LeaderboardData:1:BROADCASTER:111:666:0:[401-MAX]"  "4"