
DELETE  from lms_leaderboard_data ;



SELECT * from tt.lms_leaderboard_data lld   where lld.sub_rank_key ='BROADCASTER:111:666'
order by lld.score  desc;