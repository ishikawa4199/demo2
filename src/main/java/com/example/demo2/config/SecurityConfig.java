// パッケージ宣言
package com.example.demo2.config;

// JWT 検証フィルタ (自作)
import com.example.demo2.security.JwtAuthFilter;

// Bean 定義のためのアノテーション
import org.springframework.context.annotation.Bean;
// 設定クラスであることを示すアノテーション
import org.springframework.context.annotation.Configuration;
// HttpSecurity (セキュリティ DSL) の入り口
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
// Spring Security を有効にする
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
// AuthenticationManager (認証処理の本体) を Bean 化するためのヘルパー設定
import org.springframework.security.config.http.SessionCreationPolicy;
// AuthenticationManager を取り出すための設定型
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
// 認証マネージャ本体
import org.springframework.security.authentication.AuthenticationManager;
// UserDetails (ユーザ情報) を組み立てるビルダ
import org.springframework.security.core.userdetails.User;
// UserDetails 型
import org.springframework.security.core.userdetails.UserDetails;
// メモリ上にユーザを保持する UserDetailsService 実装
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
// パスワードのハッシュ化を行うインタフェース
import org.springframework.security.crypto.password.PasswordEncoder;
// BCrypt 実装
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
// 認可後のフィルタチェイン型
import org.springframework.security.web.SecurityFilterChain;
// 自作 JWT フィルタを差し込む際の基準位置として使う標準フィルタ
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
// CORS 設定オブジェクト
import org.springframework.web.cors.CorsConfiguration;
// CORS 設定をパスごとに振り分けるためのソース
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

// 1リクエストの処理時に作る java.util.List をスマートに作るための import
import java.util.List;

// このクラスは Spring の設定クラス
@Configuration
// Spring Security を有効化
@EnableWebSecurity
public class SecurityConfig {

    // 自作の JWT フィルタ (リクエストヘッダの JWT を見て認証状態を作るフィルタ)
    private final JwtAuthFilter jwtAuthFilter;

    // コンストラクタインジェクションで JwtAuthFilter を受け取る
    public SecurityConfig(JwtAuthFilter jwtAuthFilter) {
        // メンバに保持
        this.jwtAuthFilter = jwtAuthFilter;
    }

    // パスワードハッシュ化に使う PasswordEncoder を Bean 登録 (BCrypt を採用)
    @Bean
    public PasswordEncoder passwordEncoder() {
        // BCrypt は salt 付きで安全。生パスワードは絶対に保存しないこと
        return new BCryptPasswordEncoder();
    }

    // メモリ上にユーザを 1 件だけ保持する UserDetailsService を Bean 登録
    @Bean
    public InMemoryUserDetailsManager userDetailsService(PasswordEncoder encoder) {
        // ユーザ "user" / パスワード "password" / ロール USER を 1 件だけ用意する
        UserDetails user = User.builder()
                // ユーザ名を設定
                .username("user")
                // パスワードをハッシュ化して設定 (平文では保存しない)
                .password(encoder.encode("password"))
                // 付与するロールを設定 (内部的には ROLE_USER として扱われる)
                .roles("USER")
                // UserDetails を組み立てる
                .build();
        // 上で作ったユーザ 1 件を保持する InMemoryUserDetailsManager を返却
        return new InMemoryUserDetailsManager(user);
    }

    // ログイン処理で使う AuthenticationManager を Bean 化する
    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        // Spring Security が自動構築した AuthenticationManager を取り出して返す
        return config.getAuthenticationManager();
    }

    // セキュリティの本体設定 (どの URL を誰に許可するか、どのフィルタを使うか)
    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                // CORS を有効化 (React (別オリジン) からの呼び出しを許可するため)
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                // CSRF は JWT (ステートレス) なので不要 -> 無効化
                .csrf(csrf -> csrf.disable())
                // セッションは作らない (JWT で毎回認証する = ステートレス)
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // URL ごとの認可ルールを定義
                .authorizeHttpRequests(auth -> auth
                        // ログイン API は誰でも呼べる (未認証で OK)
                        .requestMatchers("/api/auth/**").permitAll()
                        // それ以外はすべて認証必須
                        .anyRequest().authenticated()
                )
                // 標準のユーザ名/パスワード認証フィルタの「前」に自作 JWT フィルタを差し込む
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

        // 上で組み立てた設定からフィルタチェインを生成して返す
        return http.build();
    }

    // CORS の具体設定 (React から叩けるようにする)
    @Bean
    public UrlBasedCorsConfigurationSource corsConfigurationSource() {
        // 1 リクエストあたりの CORS ルール
        CorsConfiguration config = new CorsConfiguration();
        // 許可するオリジン (React 開発サーバの URL を想定。本番では正しいドメインに絞ること)
        config.setAllowedOrigins(List.of("http://localhost:3000", "http://localhost:5173"));
        // 許可する HTTP メソッド
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        // 許可するヘッダ (Authorization を含めることで Bearer トークンを送れる)
        config.setAllowedHeaders(List.of("*"));
        // クッキー等の認証情報を含めて送ることを許可
        config.setAllowCredentials(true);

        // URL パターンごとに CORS ルールを割り当てるソース
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        // 全パス (/**) に対して上記設定を適用
        source.registerCorsConfiguration("/**", config);
        // ソースを返却
        return source;
    }
}
