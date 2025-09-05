package com.example.coin.service;

import com.example.coin.dto.CandleDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
@RequiredArgsConstructor
public class CandleAggregator {

    private final CandleStoreService store; // ★ 추가

    private final Map<String, CandleDto> last = new ConcurrentHashMap<>();
    private final Map<String, Sinks.Many<CandleDto>> sinks = new ConcurrentHashMap<>();

    public static long minutesOf(String frame) {
        return switch (frame) {
            case "1m" -> 1; case "5m" -> 5; case "15m"-> 15;
            case "1h" -> 60; case "4h" -> 240; case "1d" -> 1440;
            default -> 1;
        };
    }

    public static long slotOf(long ts, String frame) {
        if ("1d".equals(frame)) {
            var cal = java.util.Calendar.getInstance();
            cal.setTimeInMillis(ts);
            cal.set(java.util.Calendar.HOUR_OF_DAY, 0);
            cal.set(java.util.Calendar.MINUTE, 0);
            cal.set(java.util.Calendar.SECOND, 0);
            cal.set(java.util.Calendar.MILLISECOND, 0);
            return cal.getTimeInMillis();
        }
        long unitMs = minutesOf(frame) * 60_000;
        return (ts / unitMs) * unitMs;
    }

    public Flux<CandleDto> stream(String market, String frame) {
        String key = market + "|" + frame;
        sinks.computeIfAbsent(key, k -> Sinks.many().multicast().onBackpressureBuffer());
        return sinks.get(key).asFlux().sample(Duration.ofMillis(200));
    }

    public void onTick(String market, String frame, long ts, double price) {
        String key = market + "|" + frame;
        long slot = slotOf(ts, frame);
        CandleDto cur = last.get(key);

        if (cur == null || cur.getT() != slot) {
            // 이전 봉 저장(있으면)
            if (cur != null) store.upsert(cur);

            // 새 봉 시작
            CandleDto n = CandleDto.builder()
                    .market(market).frame(frame).t(slot)
                    .o(price).h(price).l(price).c(price).v(0).build();
            last.put(key, n);
            sinks.get(key).tryEmitNext(n);
            store.upsert(n); // ★ 현재 봉도 반영
            return;
        }

        // 같은 슬롯이면 갱신
        cur.setH(Math.max(cur.getH(), price));
        cur.setL(Math.min(cur.getL(), price));
        cur.setC(price);
        sinks.get(key).tryEmitNext(cur);
        store.upsert(cur); // ★ upsert
    }
}
