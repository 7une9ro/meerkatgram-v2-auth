package com.meerkatgramv2auth.global.cookie;

import com.meerkatgramv2auth.global.jwt.JwtConfig;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class CookieManager {
    private final JwtConfig jwtConfig;

    public void setRefreshTokenToCookie(HttpServletResponse response, String refreshToken) {
        this.setCookie(
            response
            , jwtConfig.refreshTokenCookieName()
            , refreshToken
            , jwtConfig.refreshTokenExpiry()
            , jwtConfig.reissueUri()
        );
    }

    public void removeRefreshTokenToCookie(HttpServletResponse response) {
        this.setCookie(
            response
            , jwtConfig.refreshTokenCookieName()
            , null
            , 0
            , jwtConfig.reissueUri()
        );
    }

    public Optional<String> getRefreshTokenToCookie(HttpServletRequest request) {
        return this.getCookie(request, jwtConfig.refreshTokenCookieName())
                    .map(Cookie::getValue);
    }

    public Optional<Cookie> getCookie(HttpServletRequest request, String name) {

        // 쿠키 존재 여부 확인
        if (request.getCookies() == null)
            return Optional.empty();

        // name과 일치하는 쿠키 획득
        return Arrays.stream(request.getCookies())
                .filter(cookie -> cookie.getName().equals(name))
                .findFirst();
    }

    public void setCookie(HttpServletResponse response, String name, String value, int maxAge, String path) {

        Cookie cookie = new Cookie(name, value);
        cookie.setPath(path);                       // 쿠키를 사용할 path 설정
        cookie.setMaxAge(maxAge);                   // 쿠키 유효시간 설정
        cookie.setHttpOnly(true);                   // XSS 공격 방지 설정
        cookie.setSecure(jwtConfig.secure());       // 보안 설정 (MITM 공격 방지)

        response.addCookie(cookie);                 // 응답 헤더에 완성된 쿠키 추가
    }
}
