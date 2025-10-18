package tiktoc.leaderboard.config;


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

        // 为资源 "leaderApi" 配置流控规则
        FlowRule leaderRule = new FlowRule();
        leaderRule.setResource("leaderApi");
        // 按QPS限流
        leaderRule.setGrade(RuleConstant.FLOW_GRADE_QPS);
        // 每秒允许10个请求
        leaderRule.setCount(10);
        // 直接拒绝
        leaderRule.setControlBehavior(RuleConstant.CONTROL_BEHAVIOR_DEFAULT);
        rules.add(leaderRule);

        // 为资源 "selfRankApi" 配置流控规则
        FlowRule selfRankRule = new FlowRule();
        selfRankRule.setResource("selfRankApi");
        selfRankRule.setGrade(RuleConstant.FLOW_GRADE_QPS);
        selfRankRule.setCount(10);
        rules.add(selfRankRule);

        // 为资源 "selfAppropriateRankApi" 配置流控规则
        FlowRule selfAppropriateRankRule = new FlowRule();
        selfAppropriateRankRule.setResource("selfAppropriateRankApi");
        selfAppropriateRankRule.setGrade(RuleConstant.FLOW_GRADE_QPS);
        selfAppropriateRankRule.setCount(10);
        rules.add(selfAppropriateRankRule);


        FlowRuleManager.loadRules(rules);
        log.info("Sentinel rules loaded via code.");
    }
}