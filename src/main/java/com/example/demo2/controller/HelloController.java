// パッケージ宣言
package com.example.demo2.controller;

// SecurityContext から認証情報を取り出す型
import org.springframework.security.core.Authentication;
// アノテーション一式
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

// REST コントローラ (戻り値の Map が JSON に変換されてレスポンスになる)
@RestController
// ルートパス /api
@RequestMapping("/api")
public class HelloController {

    // GET /api/hello (SecurityConfig で /api/auth/** 以外は要認証なので、JWT が必要)
    @GetMapping("/hello")
    public Map<String, String> hello(Authentication authentication) {
        // Authentication は Spring Security が自動で渡してくれる (JwtAuthFilter がセットしたもの)
        // 認証されたユーザ名を取り出して、挨拶メッセージを組み立てて返す
        return Map.of("message", "Hello, " + authentication.getName() + "!");
    }
}
