// パッケージ宣言
package com.example.demo2.dto;

// Lombok の getter/setter/コンストラクタ自動生成
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// ログイン成功時に React に返す JSON の入れ物 (DTO)
// 例: { "token": "xxxxx.yyyyy.zzzzz", "tokenType": "Bearer" }
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class JwtResponse {
    // 発行した JWT 本体
    private String token;
    // トークン種別 (フロント側で "Bearer " + token として組み立てる目印)
    private String tokenType;
}
