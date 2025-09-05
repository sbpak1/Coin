package com.example.coin.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TickerDto {

    private String market; // KRW-BTC 등
    private double price;  // trade_price
    private long ts;       // timestamp (ms)
    private String source; // UPBIT

}
