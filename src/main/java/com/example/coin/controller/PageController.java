package com.example.coin.controller;


import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class PageController {

    // http://localhost:8080/ → 코인 페이지로 리다이렉트
    @GetMapping("/")
    public String home() {
        return "redirect:/coins";
    }

    // http://localhost:8080/coins → templates/coins.html 렌더
    @GetMapping("/coins")
    public String coinsPage() {
        return "coins"; // 확장자/경로 말고 "뷰이름"만!
    }
}
