// パッケージ宣言 (security フォルダ配下)
package com.example.demo2.security;

// JWT を組み立てる Jwts ファサード
import io.jsonwebtoken.Jwts;
// JWT の中身 (claims) を表す型
import io.jsonwebtoken.Claims;
// HMAC SHA で署名するための鍵を生成するヘルパー
import io.jsonwebtoken.security.Keys;
// HMAC-SHA 用の SecretKey 型
import javax.crypto.SecretKey;
// 秘密鍵文字列を UTF-8 バイト列にするため
import java.nio.charset.StandardCharsets;
// 有効期限の計算で使う Date 型
import java.util.Date;

// application.properties から値を注入するためのアノテーション
import org.springframework.beans.factory.annotation.Value;
// Spring に管理させる (DI 可能にする) ためのアノテーション。Bean 扱いになる
import org.springframework.stereotype.Component;

// このクラスを Spring の DI コンテナに登録する (他のクラスから @Autowired できる)
@Component
public class JwtUtil {

    // application.properties の app.jwt.secret の値を注入する
    @Value("${app.jwt.secret}")
    private String secret;

    // application.properties の app.jwt.expiration-ms の値を注入する (ミリ秒)
    @Value("${app.jwt.expiration-ms}")
    private long expirationMs;

    // 秘密鍵文字列から HMAC-SHA 用の SecretKey オブジェクトを作って返す
    private SecretKey getSigningKey() {
        // 秘密鍵文字列を UTF-8 バイト列に変換し、HMAC-SHA 用の鍵オブジェクトに変換
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    // ユーザ名から JWT 文字列を作って返す
    public String generateToken(String username) {
        // 現在時刻 (発行時刻 iat に使う)
        Date now = new Date();
        // 現在時刻 + 有効期限 (有効期限 exp に使う)
        Date expiry = new Date(now.getTime() + expirationMs);
        // JWT を組み立てる
        return Jwts.builder()
                // sub クレームにユーザ名を入れる (このトークンが誰のものか)
                .subject(username)
                // iat (issued at) クレームに発行時刻を入れる
                .issuedAt(now)
                // exp (expiration) クレームに有効期限を入れる
                .expiration(expiry)
                // 秘密鍵で署名する (HS256)
                .signWith(getSigningKey())
                // 最終的に "xxxxx.yyyyy.zzzzz" 形式の文字列にまとめる
                .compact();
        }

    // JWT を検証して中身 (Claims) を取り出す。改ざん/期限切れなら例外が飛ぶ
    public Claims parseClaims(String token) {
        // JWT パーサを組み立てる
        return Jwts.parser()
                // 署名検証に使う鍵を設定
                .verifyWith(getSigningKey())
                // パーサを完成させる
                .build()
                // 与えられたトークンを検証してペイロード(Claims)を取り出す
                .parseSignedClaims(token)
                // 取り出した Claims (中身) を返す
                .getPayload();
    }

    // JWT からユーザ名 (sub クレーム) を取り出す
    public String getUsername(String token) {
        // Claims を取り出し、sub クレームを返す
        return parseClaims(token).getSubject();
    }

    // JWT が正しく検証できるかを真偽値で返す (改ざん/期限切れなら false)
    public boolean validate(String token) {
        try {
            // 例外なく Claims を取り出せれば有効
            parseClaims(token);
            // 検証成功
            return true;
        } catch (Exception e) {
            // 署名不正/期限切れ/形式不正 などで例外が出たら無効
            return false;
        }
    }
}
