package com.example.coin.upbit;

import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.socket.WebSocketMessage;
import org.springframework.web.reactive.socket.client.ReactorNettyWebSocketClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.util.retry.Retry;

import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class UpbitWsClient {

    private static final String UPBIT_WS_URL = "wss://api.upbit.com/websocket/v1";

    // 마켓별 공유 스트림 캐시
    private final ConcurrentHashMap<String, Flux<String>> marketStreamCache = new ConcurrentHashMap<>();

    /**
     * 마켓별 Ticker JSON 스트림을 공유 Flux로 반환.
     * - 첫 구독 시 WS 연결 후 메시지 방출
     * - 오류/종료 시 자동 재연결 (백오프)
     * - 구독자 0명이 되면 연결 해제
     */
    public Flux<String> subscribeTickerJson(String market) {
        return marketStreamCache.computeIfAbsent(market, this::buildSharedTickerStream);
    }

    // 공유 가능한(멀티 구독) 스트림 구성
    private Flux<String> buildSharedTickerStream(String market) {
        return Flux.defer(() -> connectOnce(market))
                .retryWhen(Retry.backoff(Long.MAX_VALUE, Duration.ofSeconds(2))
                        .maxBackoff(Duration.ofSeconds(10)))
                .publish()
                .refCount(1);
    }

    // 단일 연결 생명주기(한 번 연결 후 종료/에러 시 complete/error)
    private Flux<String> connectOnce(String market) {
        ReactorNettyWebSocketClient client = new ReactorNettyWebSocketClient();

        return Flux.create(sink ->
                client.execute(URI.create(UPBIT_WS_URL), session -> {
                            // 구독 메시지 (ticker)
                            String sub = String.format("[{\"ticket\":\"%s\"},{\"type\":\"ticker\",\"codes\":[\"%s\"]}]",
                                    "ws-" + market, market);

                            Mono<Void> send = session.send(Mono.just(session.textMessage(sub)));

                            Flux<String> receive = session.receive()
                                    .map(msg -> decodeMessage(msg))
                                    .doOnNext(sink::next);

                            return send.thenMany(receive).then();
                        })
                        .doOnError(sink::error)
                        .doOnTerminate(sink::complete)
                        .subscribe() // 실행
        );
    }

    // WebSocketMessage → UTF-8 String (TEXT/BINARY 모두 안전 처리)
    private static String decodeMessage(WebSocketMessage msg) {
        try {
            if (msg.getType() == WebSocketMessage.Type.TEXT) {
                // TEXT 프레임
                return msg.getPayloadAsText(StandardCharsets.UTF_8);
            } else {
                // BINARY 프레임 (업비트는 보통 이 형태)
                DataBuffer buf = msg.getPayload();
                try {
                    ByteBuffer bb = buf.asByteBuffer(); // Boot 3.x / Spring 6.x 에서 가능
                    byte[] bytes = new byte[bb.remaining()];
                    bb.get(bytes);
                    return new String(bytes, StandardCharsets.UTF_8);
                } finally {
                    DataBufferUtils.release(buf); // 메모리 릴리즈
                }
            }
        } finally {
            // WebSocketMessage 자체는 프레임워크가 정리하지만,
            // payload는 위에서 release 처리.
        }
    }
}
