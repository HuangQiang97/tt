package tiktoc.comet.ws;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.session.SaSession;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.handler.codec.http.*;
import io.netty.util.AsciiString;
import io.netty.util.CharsetUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.StringUtils;
import tiktoc.comet.service.ChannelManageService;
import tiktoc.comet.util.StpMemberUtil;
import tiktoc.common.constant.AuthCacheKey;
import tiktoc.common.constant.ResultCode;
import tiktoc.common.dto.member.MemberDto;
import tiktoc.common.exception.ApiException;

import java.util.List;
import java.util.Map;

/**
 * WebSocket握手阶段进行认证流程
 *
 * @author huangqiang 2025/5/14 下午9:56
 * @version 1.0
 * @since 1.0
 */
@Slf4j
public class WebSocketAuthHandler extends SimpleChannelInboundHandler<FullHttpRequest> {
    // ws握手请求中携带的Token参数名
    private static final String TOKEN_KEY = "token";
    // WebSocket握手请求的Upgrade头部值
    private static final AsciiString WEBSOCKET_VALUE = AsciiString.cached("websocket");
    // ws监听路径
    private final String websocketPath;
    private final ChannelManageService manageService;

    public WebSocketAuthHandler(String websocketPath, ChannelManageService manageService) {
        this.websocketPath = websocketPath;
        this.manageService = manageService;
    }

    /**
     * 处理 WebSocket 握手请求
     */
    @Override
    protected void channelRead0(ChannelHandlerContext ctx, FullHttpRequest request) {
        // ws://localhost:port/websocketPath?token=SA_TOKEN
        // 判断是否为 WebSocket 握手请求
        if (isWebSocketHandshake(request)) {
            try {
                auth(ctx, request);
                // 重置 request 的 URI，移除敏感信息 token query string
                request.setUri(websocketPath);
                // 确保request被正确传递
                ctx.fireChannelRead(request.retain());
                log.debug("WebSocket authentication successful for {}", ctx.channel().remoteAddress());
            } catch (ApiException e) {
                log.warn("Authentication failed for {}: {}", ctx.channel().remoteAddress(), e.getMessage());
                sendAuthErrorAndClose(ctx, e.getMessage(), HttpResponseStatus.UNAUTHORIZED);
            } catch (NotLoginException e) {
                log.warn("Login required for {}: {}", ctx.channel().remoteAddress(), e.getMessage());
                sendAuthErrorAndClose(ctx, "Authentication required: " + e.getMessage(), HttpResponseStatus.UNAUTHORIZED);
            } catch (Exception e) {
                log.error("Unexpected error during WebSocket authentication for {}", ctx.channel().remoteAddress(), e);
                sendAuthErrorAndClose(ctx, "Server error during authentication", HttpResponseStatus.INTERNAL_SERVER_ERROR);
            }
        } else {
            // 如果不是WebSocket握手请求，或者路径不匹配，则让其继续传播，由其他HTTP handler处理
            ctx.fireChannelRead(request.retain());
        }
    }

    /**
     * 根据请求中的token完成认证
     */
    private void auth(ChannelHandlerContext ctx, FullHttpRequest request) {
        // 从 QueryString 中提取 Token
        String token = extractToken(request);
        if (!StringUtils.hasText(token)) {
            throw new ApiException(ResultCode.MISSING_TOKEN);
        }

        // 使用 Sa-Token 校验 Token 并获取 LoginId
        String memberId = validateToken(token);
        if (!StringUtils.hasText(memberId)) {
            throw new ApiException(ResultCode.INVALID_TOKEN);
        }

        // 提取连接的platformKey
        String platformKey = extractPlatformKey(memberId);
        if (!StringUtils.hasText(platformKey)) {
            throw new ApiException(ResultCode.MISSING_PLATFORM_KEY);
        }

        // 认证成功，设置channel属性
        manageService.setChannelAttr(ctx, memberId, platformKey);

        log.info("WebSocket connection authenticated: user={}, platform={}, remote={}",
                memberId, platformKey, ctx.channel().remoteAddress());
    }

    /**
     * 从请求中提取token
     */
    private String extractToken(FullHttpRequest request) {
        try {
            QueryStringDecoder queryStringDecoder = new QueryStringDecoder(request.uri());
            Map<String, List<String>> parameters = queryStringDecoder.parameters();

            if (parameters.containsKey(TOKEN_KEY) && !parameters.get(TOKEN_KEY).isEmpty()) {
                String token = parameters.get(TOKEN_KEY).get(0);
                return StringUtils.hasText(token) ? token.trim() : null;
            }
            return null;
        } catch (Exception e) {
            log.warn("Error extracting token from request", e);
            return null;
        }
    }

    /**
     * 验证token并获取memberId
     */
    private String validateToken(String token) {
        try {
            Object loginId = StpMemberUtil.getLoginIdByToken(token);
            return loginId != null ? loginId.toString() : null;
        } catch (NotLoginException e) {
            log.debug("Token validation failed: {}", e.getMessage());
            return null;
        } catch (Exception e) {
            log.warn("Unexpected error during token validation", e);
            return null;
        }
    }

    /**
     * 提取platformKey
     */
    private String extractPlatformKey(String memberId) {
        try {
            SaSession session = StpMemberUtil.getSessionByLoginId(memberId, false);
            if (session == null) {
                log.warn("No session found for memberId: {}", memberId);
                return null;
            }

            Object userInfo = session.get(AuthCacheKey.STP_MEMBER_INFO);
            if (!(userInfo instanceof MemberDto memberDto)) {
                log.warn("Invalid user info in session for memberId: {}", memberId);
                return null;
            }

            return memberDto.getPlatformKey();
        } catch (Exception e) {
            log.error("Error extracting platformKey for memberId: {}", memberId, e);
            return null;
        }
    }

    /**
     * 判断是否为 WebSocket 握手请求
     * 路径匹配 && HTTP Method 是为 GET && Header 中包含 "Upgrade: websocket"
     */
    private boolean isWebSocketHandshake(FullHttpRequest request) {
        return request.method() == HttpMethod.GET &&
                request.uri().startsWith(websocketPath) &&
                request.headers().contains(HttpHeaderNames.UPGRADE, WEBSOCKET_VALUE, true);
    }

    /**
     * 认证失败
     */
    private void sendAuthErrorAndClose(ChannelHandlerContext ctx, String message, HttpResponseStatus status) {
        try {
            String responseBody = String.format("{\"error\":\"%s\"}", message);
            byte[] content = responseBody.getBytes(CharsetUtil.UTF_8);

            FullHttpResponse response = new DefaultFullHttpResponse(
                    HttpVersion.HTTP_1_1,
                    status,
                    Unpooled.wrappedBuffer(content)
            );

            response.headers().set(HttpHeaderNames.CONTENT_TYPE, "application/json; charset=UTF-8");
            response.headers().set(HttpHeaderNames.CONTENT_LENGTH, content.length);
            response.headers().set(HttpHeaderNames.CONNECTION, HttpHeaderValues.CLOSE);

            // 发送后关闭连接
            ctx.writeAndFlush(response).addListener(ChannelFutureListener.CLOSE);

            log.warn("WebSocket authentication failed for {}: {}", ctx.channel().remoteAddress(), message);
        } catch (Exception e) {
            log.error("Error sending auth error response", e);
            ctx.close();
        }
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
        log.error("Exception in WebSocketAuthHandler for {}", ctx.channel().remoteAddress(), cause);
        try {
            sendAuthErrorAndClose(ctx, "Internal server error", HttpResponseStatus.INTERNAL_SERVER_ERROR);
        } catch (Exception e) {
            log.error("Error handling exception", e);
            ctx.close();
        }
    }

    @Override
    public void channelInactive(ChannelHandlerContext ctx) throws Exception {
        log.debug("Channel inactive in auth handler: {}", ctx.channel().remoteAddress());
        super.channelInactive(ctx);
    }
}

