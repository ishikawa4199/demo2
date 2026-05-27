// パッケージ宣言
package com.example.demo2.security;

// サーブレットの例外型
import jakarta.servlet.ServletException;
// サーブレットのフィルタチェイン (次のフィルタへ渡すための型)
import jakarta.servlet.FilterChain;
// HTTP リクエスト型
import jakarta.servlet.http.HttpServletRequest;
// HTTP レスポンス型
import jakarta.servlet.http.HttpServletResponse;
// IO 例外
import java.io.IOException;

// Spring Security の認証トークン (UserDetails + 権限を保持)
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
// SecurityContext (今リクエスト中の認証情報の入れ物) にアクセスするためのクラス
import org.springframework.security.core.context.SecurityContextHolder;
// ユーザ情報を表す型
import org.springframework.security.core.userdetails.UserDetails;
// ユーザ情報をロードするサービスのインタフェース
import org.springframework.security.core.userdetails.UserDetailsService;
// リクエストから補助情報 (IP など) を SecurityContext に詰めるためのソース
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
// Spring の Bean (DI 対象) として登録
import org.springframework.stereotype.Component;
// リクエストごとに1回だけ動くフィルタの基底クラス
import org.springframework.web.filter.OncePerRequestFilter;

// このクラスを Spring に管理させる (DI 可能にする)
@Component
// リクエストごとに1回だけ動くフィルタを継承
public class JwtAuthFilter extends OncePerRequestFilter {

    // JWT を扱うユーティリティ (DI で受け取る)
    private final JwtUtil jwtUtil;
    // ユーザ情報をロードするサービス (InMemoryUserDetailsManager が DI される)
    private final UserDetailsService userDetailsService;

    // コンストラクタで JwtUtil と UserDetailsService を受け取る (コンストラクタインジェクション)
    public JwtAuthFilter(JwtUtil jwtUtil, UserDetailsService userDetailsService) {
        // メンバ変数に保存
        this.jwtUtil = jwtUtil;
        // メンバ変数に保存
        this.userDetailsService = userDetailsService;
    }

    // リクエストごとに呼ばれるフィルタの本体メソッド
    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        // Authorization ヘッダを取得する (例: "Bearer xxxxx.yyyyy.zzzzz")
        String authHeader = request.getHeader("Authorization");

        // Authorization ヘッダがあり、かつ "Bearer " で始まっている場合のみ JWT を処理する
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            // "Bearer " の 7 文字を除いて、JWT 文字列だけ取り出す
            String token = authHeader.substring(7);

            // JWT が改ざん/期限切れでなく有効なら処理を続ける
            if (jwtUtil.validate(token)) {
                // JWT の sub クレームからユーザ名を取り出す
                String username = jwtUtil.getUsername(token);

                // ユーザ名から UserDetails (権限などを含むユーザ情報) を取得する
                UserDetails userDetails = userDetailsService.loadUserByUsername(username);

                // 認証済みトークンを作る (パスワードは要らないので null。権限は UserDetails から)
                UsernamePasswordAuthenticationToken auth =
                        new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());

                // リクエスト情報 (IP など) を補助情報として詰める
                auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));

                // SecurityContext に認証情報をセットする -> 以後 @PreAuthorize や認可が効く
                SecurityContextHolder.getContext().setAuthentication(auth);
            }
        }

        // 次のフィルタ (または最終的にコントローラ) に処理を渡す
        filterChain.doFilter(request, response);
    }
}
