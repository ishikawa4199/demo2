// パッケージ宣言
package com.example.demo2.controller;

// 自作 DTO
import com.example.demo2.dto.JwtResponse;
import com.example.demo2.dto.LoginRequest;
// 自作 JWT ユーティリティ
import com.example.demo2.security.JwtUtil;

// HTTP レスポンスを組み立てる型
import org.springframework.http.ResponseEntity;
// 認証本体 (DI される)
import org.springframework.security.authentication.AuthenticationManager;
// ユーザ名/パスワードの認証要求トークン
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
// 認証失敗時に投げられる例外
import org.springframework.security.core.AuthenticationException;
// 認証結果 (成功時の認証情報)
import org.springframework.security.core.Authentication;
// REST 用コントローラのアノテーション群
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// このクラスは REST コントローラ (戻り値が JSON 化されてレスポンスになる)
@RestController
// ルートパス /api/auth (この下にエンドポイントを定義)
@RequestMapping("/api/auth")
public class AuthController {

    // 認証マネージャ (ユーザ名+パスワードの検証を行う)
    private final AuthenticationManager authenticationManager;
    // JWT 発行ユーティリティ
    private final JwtUtil jwtUtil;

    // コンストラクタインジェクション (Spring が自動で渡してくれる)
    public AuthController(AuthenticationManager authenticationManager, JwtUtil jwtUtil) {
        // メンバに保持
        this.authenticationManager = authenticationManager;
        // メンバに保持
        this.jwtUtil = jwtUtil;
    }

    // POST /api/auth/login で呼ばれるログインエンドポイント
    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest request) {
        try {
            // 入力された username/password から認証要求トークンを作る
            UsernamePasswordAuthenticationToken authRequest =
                    new UsernamePasswordAuthenticationToken(request.getUsername(), request.getPassword());

            // AuthenticationManager に検証させる
            // -> 中で InMemoryUserDetailsManager がユーザ取得、PasswordEncoder がハッシュ照合する
            // -> 失敗すると AuthenticationException (BadCredentialsException 等) が飛ぶ
            Authentication authentication = authenticationManager.authenticate(authRequest);

            // 認証成功なら、認証情報からユーザ名を取り出して JWT を発行する
            String token = jwtUtil.generateToken(authentication.getName());

            // 200 OK で { token, tokenType: "Bearer" } を返す
            return ResponseEntity.ok(new JwtResponse(token, "Bearer"));
        } catch (AuthenticationException e) {
            // 認証失敗 (ユーザなし/パスワード違い) は 401 Unauthorized で返す
            return ResponseEntity.status(401).body("Invalid username or password");
        }
    }
}
