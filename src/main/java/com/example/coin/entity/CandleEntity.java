package com.example.coin.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "candles", indexes = {
        @Index(name="idx_candle_mkt_frame_t", columnList = "market, frame, t")
})
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class CandleEntity {
    @Id
    @Column(length = 64)
    private String id;        // market|frame|t  (ex: KRW-BTC|1m|1725436200000)

    @Column(nullable = false, length = 20)
    private String market;    // KRW-BTC

    @Column(nullable = false, length = 10)
    private String frame;     // 1m,5m,15m,1h,4h,1d

    @Column(nullable = false)
    private long t;           // 슬롯 시작 epoch ms

    @Column(nullable = false)
    private double o;
    @Column(nullable = false)
    private double h;
    @Column(nullable = false)
    private double l;
    @Column(nullable = false)
    private double c;

    @Column(nullable = false)
    private double v;         // 체결량(옵션: 일단 0)
}
