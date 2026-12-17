package com.premis.domain.user.controller;

/*
 * 1216_백종민_GET /api/me 내 정보 조회 주소
 */

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.premis.domain.user.dto.UserResponse;
import com.premis.domain.user.service.UserService;
import com.premis.global.common.ApiResponse;

@RestController
@RequestMapping("/api")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/me")
    public ApiResponse<UserResponse> me(@AuthenticationPrincipal Jwt jwt) {
        return ApiResponse.ok(userService.getMe(jwt));
    }
}
