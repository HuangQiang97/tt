package tiktoc.message.config;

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
 */
@Slf4j
@Configuration
public class SentinelRuleConfig {

    @PostConstruct
    public void initRules() {
        List<FlowRule> rules = new ArrayList<>();

        // 为资源 "pushVideoRoomApi" 配置流控规则
        FlowRule pushVideoRule = new FlowRule();
        pushVideoRule.setResource("pushVideoRoomApi");
        // 按QPS限流
        pushVideoRule.setGrade(RuleConstant.FLOW_GRADE_QPS);
        // 视频房间消息推送限制，防止刷屏
        pushVideoRule.setCount(20000);
        // 直接拒绝
        pushVideoRule.setControlBehavior(RuleConstant.CONTROL_BEHAVIOR_DEFAULT);
        rules.add(pushVideoRule);

        // 为资源 "pushLiveRoomApi" 配置流控规则
        FlowRule pushLiveRule = new FlowRule();
        pushLiveRule.setResource("pushLiveRoomApi");
        pushLiveRule.setGrade(RuleConstant.FLOW_GRADE_QPS);
        // 直播room消息推送，允许更高频率
        pushLiveRule.setCount(200000);
        pushLiveRule.setControlBehavior(RuleConstant.CONTROL_BEHAVIOR_DEFAULT);
        rules.add(pushLiveRule);

        // 为资源 "pushMembersApi" 配置流控规则
        FlowRule pushMembersRule = new FlowRule();
        pushMembersRule.setResource("pushMembersApi");
        pushMembersRule.setGrade(RuleConstant.FLOW_GRADE_QPS);
        // 私聊消息推送，中等频率
        pushMembersRule.setCount(20000);
        pushMembersRule.setControlBehavior(RuleConstant.CONTROL_BEHAVIOR_DEFAULT);
        rules.add(pushMembersRule);

        // 为资源 "broadcastApi" 配置流控规则
        FlowRule broadcastRule = new FlowRule();
        broadcastRule.setResource("broadcastApi");
        broadcastRule.setGrade(RuleConstant.FLOW_GRADE_QPS);
        // 广播消息限制较严格，防止滥用
        broadcastRule.setCount(32);
        broadcastRule.setControlBehavior(RuleConstant.CONTROL_BEHAVIOR_DEFAULT);
        rules.add(broadcastRule);

        // 为资源 "getMessagesAtApi" 配置流控规则
        FlowRule getMessagesRule = new FlowRule();
        getMessagesRule.setResource("getMessagesAtApi");
        getMessagesRule.setGrade(RuleConstant.FLOW_GRADE_QPS);
        // 获取视频消息接口，允许较高QPS
        getMessagesRule.setCount(200000);
        getMessagesRule.setControlBehavior(RuleConstant.CONTROL_BEHAVIOR_DEFAULT);
        rules.add(getMessagesRule);

        // 为资源 "cometLoadBalanceApi" 配置流控规则
        FlowRule cometRule = new FlowRule();
        cometRule.setResource("cometLoadBalanceApi");
        cometRule.setGrade(RuleConstant.FLOW_GRADE_QPS);
        // Comet负载均衡接口，中等频率
        cometRule.setCount(20000);
        cometRule.setControlBehavior(RuleConstant.CONTROL_BEHAVIOR_DEFAULT);
        rules.add(cometRule);

        FlowRuleManager.loadRules(rules);
        log.info("Message service Sentinel rules loaded via code.");
    }
}
