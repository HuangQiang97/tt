package tiktoc.post.config;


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

        // 为资源 "publishPostApi" 配置流控规则
        FlowRule publishRule = new FlowRule();
        publishRule.setResource("publishPostApi");
        // 按QPS限流
        publishRule.setGrade(RuleConstant.FLOW_GRADE_QPS);
        // 每秒允许10个请求
        publishRule.setCount(10);
        // 直接拒绝
        publishRule.setControlBehavior(RuleConstant.CONTROL_BEHAVIOR_DEFAULT);
        rules.add(publishRule);

        // 为资源 "postInteractionApi" 配置流控规则
        FlowRule interactionRule = new FlowRule();
        interactionRule.setResource("postInteractionApi");
        interactionRule.setGrade(RuleConstant.FLOW_GRADE_QPS);
        // 互动接口允许更高的QPS
        interactionRule.setCount(50);
        interactionRule.setControlBehavior(RuleConstant.CONTROL_BEHAVIOR_DEFAULT);
        rules.add(interactionRule);

        // 为资源 "getPostApi" 配置流控规则
        FlowRule getPostRule = new FlowRule();
        getPostRule.setResource("getPostApi");
        getPostRule.setGrade(RuleConstant.FLOW_GRADE_QPS);
        // 获取单个帖子允许较高QPS
        getPostRule.setCount(100);
        getPostRule.setControlBehavior(RuleConstant.CONTROL_BEHAVIOR_DEFAULT);
        rules.add(getPostRule);

        // 为资源 "postFeedApi" 配置流控规则
        FlowRule feedRule = new FlowRule();
        feedRule.setResource("postFeedApi");
        feedRule.setGrade(RuleConstant.FLOW_GRADE_QPS);
        // Feed接口限制较低，避免频繁刷新
        feedRule.setCount(20);
        feedRule.setControlBehavior(RuleConstant.CONTROL_BEHAVIOR_DEFAULT);
        rules.add(feedRule);

        // 为资源 "postUnreadApi" 配置流控规则
        FlowRule unreadRule = new FlowRule();
        unreadRule.setResource("postUnreadApi");
        unreadRule.setGrade(RuleConstant.FLOW_GRADE_QPS);
        // 未读消息查询允许中等QPS
        unreadRule.setCount(30);
        unreadRule.setControlBehavior(RuleConstant.CONTROL_BEHAVIOR_DEFAULT);
        rules.add(unreadRule);

        // 为资源 "postHomepageApi" 配置流控规则
        FlowRule homePageRule = new FlowRule();
        homePageRule.setResource("postHomepageApi");
        homePageRule.setGrade(RuleConstant.FLOW_GRADE_QPS);
        // 未读消息查询允许中等QPS
        homePageRule.setCount(30);
        homePageRule.setControlBehavior(RuleConstant.CONTROL_BEHAVIOR_DEFAULT);
        rules.add(homePageRule);


        FlowRuleManager.loadRules(rules);
        log.info("Sentinel rules loaded via code.");
    }
}