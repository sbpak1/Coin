package com.example.coin.upbit;

import com.example.coin.dto.CandleDto;
import com.example.coin.dto.TickerDto;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.*;

@Component
public class UpbitRest {

    private final RestClient rest = RestClient.builder()
            .baseUrl("https://api.upbit.com")
            .defaultHeader("Accept", "application/json")
            .defaultHeader("User-Agent", "coin-sse-demo/1.0")
            .build();

    public List<TickerDto> tickers(List<String> markets) {
        if (markets == null || markets.isEmpty()) return List.of();
        String joined = String.join(",", markets);
        List<Map<String,Object>> arr = rest.get()
                .uri(uri -> uri.path("/v1/ticker")
                        .queryParam("markets", joined)
                        .build())
                .retrieve()
                .body(List.class);
        List<TickerDto> out = new ArrayList<>();
        for (Map<String,Object> o : arr) {
            out.add(TickerDto.builder()
                    .market(String.valueOf(o.get("market")))
                    .price(((Number)o.get("trade_price")).doubleValue())
                    .ts(((Number)o.get("timestamp")).longValue())
                    .source("UPBIT").build());
        }
        return out;
    }

    public List<CandleDto> candles(String market, String frame, int count) {
        // frame → pathSegments
        String[] seg;
        switch (frame) {
            case "1m"  -> seg = new String[]{"v1","candles","minutes","1"};
            case "5m"  -> seg = new String[]{"v1","candles","minutes","5"};
            case "15m" -> seg = new String[]{"v1","candles","minutes","15"};
            case "1h"  -> seg = new String[]{"v1","candles","minutes","60"};
            case "4h"  -> seg = new String[]{"v1","candles","minutes","240"};
            case "1d"  -> seg = new String[]{"v1","candles","days"};
            default    -> seg = new String[]{"v1","candles","minutes","1"};
        }

        try {
            List<Map<String,Object>> arr = rest.get()
                    .uri(uri -> uri.pathSegment(seg) // ★ 슬래시 인코딩 방지: 세그먼트로 붙임
                            .queryParam("market", market)
                            .queryParam("count", Math.min(count, 200))
                            .build())
                    .retrieve()
                    .body(List.class);

            if (arr == null || arr.isEmpty()) return List.of();

            // 최신→과거로 오므로 뒤집기
            Collections.reverse(arr);

            List<CandleDto> out = new ArrayList<>(arr.size());
            for (Map<String,Object> k : arr) {
                out.add(CandleDto.builder()
                        .market(market).frame(frame)
                        .t(((Number)k.get("timestamp")).longValue())
                        .o(Double.parseDouble(String.valueOf(k.get("opening_price"))))
                        .h(Double.parseDouble(String.valueOf(k.get("high_price"))))
                        .l(Double.parseDouble(String.valueOf(k.get("low_price"))))
                        .c(Double.parseDouble(String.valueOf(k.get("trade_price"))))
                        .v(0).build());
            }
            return out;
        } catch (org.springframework.web.reactive.function.client.WebClientResponseException ex) {
            // 업비트가 4xx/5xx 준 경우 → 메시지 포함
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.BAD_GATEWAY,
                    "Upbit API error: " + ex.getRawStatusCode() + " " + ex.getStatusText(), ex);
        } catch (Exception e) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.BAD_GATEWAY,
                    "Upbit API failure: " + e.getMessage(), e);
        }
    }
}
