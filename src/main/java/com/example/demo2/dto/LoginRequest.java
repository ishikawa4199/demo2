// パッケージ宣言
package com.example.demo2.dto;

// Lombok の getter/setter/コンストラクタ自動生成
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// React から送られてくるログインリクエストの JSON を受ける入れ物 (DTO)
// 例: { "username": "user", "password": "password" }
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class LoginRequest {
    // 入力されたユーザ名
    private String username;
    // 入力された平文パスワード (このフィールドは検証用に一時的に保持するだけ。DB保存はしない)
    private String password;
}
