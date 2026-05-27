# Spring Security + JWT 認証 — 処理の流れ

このプロジェクトは **Spring Security + JWT** を使った最小構成のログイン認証 API です。
データベースは使わず、`InMemoryUserDetailsManager` でメモリ上にユーザを 1 件だけ保持します。
React (別オリジン) から `fetch` / `axios` で叩いて連携できるよう、CORS と REST API で構成しています。

## 用意されているユーザ

| username | password | role |
| --- | --- | --- |
| `user` | `password` | `ROLE_USER` |

(設定場所: [SecurityConfig.java](src/main/java/com/example/demo2/config/SecurityConfig.java) の `userDetailsService` Bean)

## 公開しているエンドポイント

| メソッド | パス | 認証 | 用途 |
| --- | --- | --- | --- |
| `POST` | `/api/auth/login` | 不要 | ログイン (成功時に JWT を返す) |
| `GET` | `/api/hello` | **必要** (Bearer JWT) | 認証済みユーザへ挨拶を返す保護API |

## ファイル構成

```
src/main/java/com/example/demo2/
├── Demo2Application.java          … 起動クラス
├── config/
│   └── SecurityConfig.java        … セキュリティ全体の設定 (CORS, 認可, フィルタ組込み, InMemoryユーザ)
├── controller/
│   ├── AuthController.java        … POST /api/auth/login
│   └── HelloController.java       … GET  /api/hello (要JWT)
├── dto/
│   ├── LoginRequest.java          … リクエストJSONを受ける
│   └── JwtResponse.java           … レスポンスJSONを返す
└── security/
    ├── JwtUtil.java               … JWTの発行・検証
    └── JwtAuthFilter.java         … リクエストごとにJWTを検査し、認証状態を作る
```

---

## 全体像

```
[React] ──(1) POST /api/auth/login (username, password) ──▶ [Spring Boot]
                                                                 │
                                                  AuthenticationManager が
                                                  InMemoryUserDetailsManager と
                                                  BCryptPasswordEncoder で照合
                                                                 │
[React] ◀───── (2) 200 OK { token: "xxx.yyy.zzz", tokenType: "Bearer" } ──┘

[React] ──(3) GET /api/hello  Authorization: Bearer xxx.yyy.zzz ──▶ [Spring Boot]
                                                                 │
                                            JwtAuthFilter が JWT を検証 →
                                            SecurityContext に認証情報をセット
                                                                 │
[React] ◀───── (4) 200 OK { "message": "Hello, user!" } ────────────┘
```

---

## ① 起動時に何が起きるか

1. `Demo2Application` が `SpringApplication.run(...)` でアプリを起動する。
2. `@SpringBootApplication` により、配下のパッケージ (`com.example.demo2.*`) がコンポーネントスキャンされ、
   - `SecurityConfig` (`@Configuration`)
   - `JwtUtil` (`@Component`)
   - `JwtAuthFilter` (`@Component`)
   - `AuthController` / `HelloController` (`@RestController`)
   が DI コンテナに登録される。
3. `SecurityConfig` の `@Bean` メソッドが呼ばれて、
   - `PasswordEncoder` (BCrypt)
   - `InMemoryUserDetailsManager` (user / password の 1 件)
   - `AuthenticationManager`
   - `SecurityFilterChain` (= フィルタの順番ルール)
   - `UrlBasedCorsConfigurationSource` (CORS 設定)

   が生成される。
4. `SecurityFilterChain` の中で
   `addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class)`
   により、自作の `JwtAuthFilter` が標準のユーザ名/パスワード認証フィルタの**前**に差し込まれる。

---

## ② ログイン処理の流れ (`POST /api/auth/login`)

```
React
  │  fetch("/api/auth/login", {
  │    method: "POST",
  │    headers: { "Content-Type": "application/json" },
  │    body: JSON.stringify({ username: "user", password: "password" })
  │  })
  ▼
SecurityFilterChain
  │  /api/auth/** は permitAll なので素通り
  ▼
JwtAuthFilter
  │  Authorization ヘッダが無いので何もしないで素通り
  ▼
AuthController.login(LoginRequest)
  │  UsernamePasswordAuthenticationToken を作る
  ▼
AuthenticationManager.authenticate(token)
  │  ├─ InMemoryUserDetailsManager がユーザを取得 ("user")
  │  └─ BCryptPasswordEncoder で入力パスワードとハッシュを照合
  ▼
成功 → Authentication が返る
失敗 → AuthenticationException → 401 を返して終了
  │
  ▼
JwtUtil.generateToken(username)
  │  sub=ユーザ名 / iat=現在 / exp=現在+1時間 で署名 (HS256) して JWT 文字列を作る
  ▼
ResponseEntity.ok(new JwtResponse(token, "Bearer"))
  │
  ▼
React 側で受け取り、localStorage 等に保存しておく
```

---

## ③ 保護 API を叩く流れ (`GET /api/hello`)

```
React
  │  fetch("/api/hello", {
  │    headers: { "Authorization": "Bearer " + savedToken }
  │  })
  ▼
SecurityFilterChain
  │  /api/hello は authenticated() なので認証必須
  ▼
JwtAuthFilter.doFilterInternal()
  │  ① Authorization ヘッダを取得
  │  ② "Bearer " で始まるなら 7 文字目以降を JWT として取り出す
  │  ③ JwtUtil.validate(token) で署名と期限を検証
  │  ④ OK なら JwtUtil.getUsername(token) で sub を取得
  │  ⑤ UserDetailsService.loadUserByUsername(name) で UserDetails を取得
  │  ⑥ UsernamePasswordAuthenticationToken を作って
  │     SecurityContextHolder.getContext().setAuthentication(auth) で認証済みにする
  ▼
認可チェック
  │  認証済み (authenticated()) なので OK
  ▼
HelloController.hello(Authentication)
  │  authentication.getName() でユーザ名を取り出して
  │  { "message": "Hello, user!" } を返す
  ▼
React に 200 OK で返却
```

JWT が無い / 改ざんされている / 期限切れの場合は `JwtAuthFilter` が認証情報をセットしないため、
認可で蹴られて **401 Unauthorized** が返ります。

---

## React からの呼び出し例

```js
// ログイン
const loginRes = await fetch("http://localhost:8080/api/auth/login", {
  method: "POST",
  headers: { "Content-Type": "application/json" },
  body: JSON.stringify({ username: "user", password: "password" }),
});
const { token } = await loginRes.json();
localStorage.setItem("token", token);

// 保護APIを叩く
const helloRes = await fetch("http://localhost:8080/api/hello", {
  headers: { "Authorization": "Bearer " + localStorage.getItem("token") },
});
console.log(await helloRes.json()); // { message: "Hello, user!" }
```

---

## 動作確認 (curl の場合)

```bash
# 1) ログイン → JWT を取得
curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"user","password":"password"}'

# レスポンス例:
# {"token":"eyJhbGciOi...","tokenType":"Bearer"}

# 2) JWT 無しで /api/hello → 401
curl -i http://localhost:8080/api/hello

# 3) JWT 付きで /api/hello → 200 OK
curl http://localhost:8080/api/hello \
  -H "Authorization: Bearer <ここに上で取得したtoken>"
```

---

## 各レイヤーの責務まとめ (なぜこの分割なのか)

| クラス | 責務 | 何のためか |
| --- | --- | --- |
| `SecurityConfig` | URL ごとの認可ルール / フィルタ順 / CORS / ユーザ定義 | 1ヶ所に集約して「何を許可するか」を一望できるようにする |
| `JwtUtil` | JWT の発行と検証だけを行う | 暗号鍵やライブラリ差し替えの影響を 1 クラスに閉じ込める |
| `JwtAuthFilter` | リクエストごとに JWT を見て認証状態を作る | コントローラから認証ロジックを切り離す (横断的関心事) |
| `AuthController` | ログイン API | 認証 = 業務エンドポイントとして公開する |
| `HelloController` | 認証済みユーザ向けの業務 API | JWT が効いていることを確認する見本 |

---

## 本番運用に向けて足りないもの (今回は最小構成のため省略)

- ユーザ情報の永続化 (DB + JPA)
- ユーザ登録 API (`/register`)
- リフレッシュトークン
- JWT の失効リスト (ログアウト)
- `app.jwt.secret` を環境変数から読み込む
- 例外ハンドラ (`@RestControllerAdvice`) でレスポンス形式を統一
- ロギング / レート制限
