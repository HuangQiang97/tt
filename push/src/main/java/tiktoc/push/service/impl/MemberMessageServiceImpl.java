package tiktoc.push.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.apache.dubbo.config.annotation.DubboReference;
import org.apache.dubbo.rpc.RpcContext;
import org.apache.logging.log4j.util.Strings;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tiktoc.common.api.RouterCometService;
import tiktoc.common.component.ChannelProcessor;
import tiktoc.common.constant.DubboRouterKey;
import tiktoc.common.dto.message.PushMembersReq;
import tiktoc.push.config.CometConfig;
import tiktoc.push.service.MemberMessageService;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * 成员消息处理器
 *
 * @author huangqiang
 */
@Slf4j
@Component
public class MemberMessageServiceImpl implements MemberMessageService {

    // 消息数据源队列，chanSize个队列处理
    private final List<ArrayBlockingQueue<PushMembersReq>> memberChan;
    // 消息数据源队列索引
    private final AtomicInteger pushMemberIndex;
    // 队列数
    private final int chanSize;
    // 队列消费者，一个队列绑定一个消费者
    private final List<ChannelProcessor<PushMembersReq>> processors;
    // 监控指标
    private final AtomicLong droppedMessageCount = new AtomicLong(0);
    private final AtomicLong processedMessageCount = new AtomicLong(0);

    @DubboReference(check = false, protocol = "dubbo")
    private RouterCometService routerCometService;

    @Autowired
    public MemberMessageServiceImpl(CometConfig config) {
        this.chanSize = config.chanSize;
        this.memberChan = new ArrayList<>(chanSize);
        this.pushMemberIndex = new AtomicInteger(0);
        this.processors = new ArrayList<>(chanSize);

        // 消费者行为
        Consumer<PushMembersReq> memberChanConsumer = req -> {
            try {
                // 使用 RpcContext.getContext() 并在调用前设置
                RpcContext.getContext().setAttachment(DubboRouterKey.TARGET_SERVER_ID_KEY, req.getServerId());
                routerCometService.pushMembers(req);
                processedMessageCount.incrementAndGet();
            } catch (Exception e) {
                log.error("Failed to push members message: {}", e.getMessage(), e);
                // 不重新抛出异常，避免影响处理器运行
            } finally {
                // 清理 RpcContext，避免影响后续调用
                RpcContext.getContext().clearAttachments();
            }
        };

        // 初始化每个队列和他的消费者
        for (int i = 0; i < chanSize; i++) {
            ArrayBlockingQueue<PushMembersReq> queue = new ArrayBlockingQueue<>(config.chanCap);
            memberChan.add(queue);

            ChannelProcessor<PushMembersReq> processor =
                    new ChannelProcessor<>(queue, memberChanConsumer, "member-chan-processor:" + i);
            processor.start();
            processors.add(processor);
        }
    }

    @Override
    public void pushMembers(PushMembersReq payload) {
        if (payload == null || Strings.isBlank(payload.getMsg())) {
            return;
        }
        // round负载均衡
        int index = (pushMemberIndex.incrementAndGet() & Integer.MAX_VALUE) % chanSize;

        // 成员消息尽量不丢失，但限制重试次数避免死循环
        boolean offered = false;
        for (int i = 0; i < chanSize; i++) {
            int idx = (index + i) % chanSize;
            if (memberChan.get(idx).offer(payload)) {
                offered = true;
                break;
            }
        }

        if (!offered) {
            long dropped = droppedMessageCount.incrementAndGet();
            log.warn("All member queues are full, message dropped. Total dropped: {}", dropped);
        }
    }

    @Override
    public void destroy() {
        log.info("Stopping all member processors... Processed: {}, Dropped: {}",
                processedMessageCount.get(), droppedMessageCount.get());
        for (ChannelProcessor<PushMembersReq> processor : processors) {
            stopProcessor(processor);
        }
    }

    private void stopProcessor(ChannelProcessor<PushMembersReq> processor) {
        try {
            processor.stop();
            log.info("Stopped member processor: {}", processor.getProcessorName());
        } catch (Exception e) {
            log.error("Failed to stop member processor {}: {}",
                    processor.getProcessorName(), e.getMessage(), e);
        }
    }
}
