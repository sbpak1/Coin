package com.example.coin.dto;
import lombok.*;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class CandleDto {
    private String market;
    private String frame; // 1m,5m,15m,1h,4h,1d
    private long t;       // slot start epoch ms
    private double o, h, l, c;
    private double v;     // (선택) 체결량 - 여기선 틱 기반이므로 0 유지
}
