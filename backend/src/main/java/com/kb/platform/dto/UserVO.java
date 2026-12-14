package com.kb.platform.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * 用户信息（登录、当前用户、用户中心共用）。
 */
@Data
@NoArgsConstructor
@Schema(description = "用户信息")
public class UserVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;

    private String username;

    private String nickname;

    private String email;

    private List<String> roles;

    public UserVO(Long id, String username, String nickname, List<String> roles) {
        this.id = id;
        this.username = username;
        this.nickname = nickname;
        this.roles = roles;
    }
}
