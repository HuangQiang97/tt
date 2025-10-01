package tiktoc.follow.config;


import com.alibaba.csp.sentinel.slots.block.RuleConstant;
import com.alibaba.csp.sentinel.slots.block.flow.FlowRule;
import com.alibaba.csp.sentinel.slots.block.flow.FlowRuleManager;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.List;

/**
 * Sentinel流控规则配置类
 *
 * @author huangqiang 2025/5/18 下午8:03
 * @version 1.0
 * @since 1.0
 */
@Slf4j
@Configuration
public class SentinelRuleConfig {

    @PostConstruct
    public void initRules() {
        List<FlowRule> rules = new ArrayList<>();

        // 为资源 "followMemberApi" 配置流控规则
        FlowRule followRule = new FlowRule();
        followRule.setResource("followMemberApi");
        // 按QPS限流
        followRule.setGrade(RuleConstant.FLOW_GRADE_QPS);
        // 每秒允许10个请求
        followRule.setCount(10);
        // 直接拒绝
        followRule.setControlBehavior(RuleConstant.CONTROL_BEHAVIOR_DEFAULT);
        rules.add(followRule);

        // 为资源 "unfollowMemberApi" 配置流控规则
        FlowRule unfollowRule = new FlowRule();
        unfollowRule.setResource("unfollowMemberApi");
        unfollowRule.setGrade(RuleConstant.FLOW_GRADE_QPS);
        unfollowRule.setCount(10);
        rules.add(unfollowRule);

        // 为资源 "followStateApi" 配置流控规则
        FlowRule followStateRule = new FlowRule();
        followStateRule.setResource("followStateApi");
        followStateRule.setGrade(RuleConstant.FLOW_GRADE_QPS);
        followStateRule.setCount(10);
        rules.add(followStateRule);

        // 为资源 "followingStateApi" 配置流控规则
        FlowRule followingStateRule = new FlowRule();
        followingStateRule.setResource("followingStateApi");
        followingStateRule.setGrade(RuleConstant.FLOW_GRADE_QPS);
        followingStateRule.setCount(10);
        rules.add(followingStateRule);

        // followedStateApi
        FlowRule followedStateRule = new FlowRule();
        followedStateRule.setResource("followingStateApi");
        followedStateRule.setGrade(RuleConstant.FLOW_GRADE_QPS);
        followedStateRule.setCount(10);
        rules.add(followedStateRule);

        FlowRuleManager.loadRules(rules);
        log.info("Sentinel rules loaded via code.");
    }
}