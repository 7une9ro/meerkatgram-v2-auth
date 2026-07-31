package com.meerkatgramv2auth.domain.auth.service;

import com.meerkatgramv2auth.domain.auth.repository.AuthRepository;
import com.meerkatgramv2auth.domain.auth.request.LoginRequestDTO;
import com.meerkatgramv2auth.domain.auth.request.RegistrationRequestDTO;
import com.meerkatgramv2auth.domain.auth.response.AuthResponseDTO;
import com.meerkatgramv2auth.domain.user.entity.User;
import com.meerkatgramv2auth.global.config.jpa.JPAWithDeleted;
import com.meerkatgramv2auth.global.cookie.CookieManager;
import com.meerkatgramv2auth.global.error.custom.business.DuplicatedResourceException;
import com.meerkatgramv2auth.global.error.custom.business.InvalidTokenException;
import com.meerkatgramv2auth.global.error.custom.business.NotRegisteredException;
import com.meerkatgramv2auth.global.jwt.JwtProvider;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final AuthRepository authRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtProvider jwtProvider;
    private final CookieManager cookieManager;

    @Transactional(rollbackFor = Exception.class)
    public AuthResponseDTO login(HttpServletResponse response, LoginRequestDTO loginRequestDTO) {
        User user = authRepository.findByEmail(loginRequestDTO.email())
                .orElseThrow(() -> new NotRegisteredException("아이디와 비밀번호를 확인해주세요."));

        // 비밀번호 체크
        if (!passwordEncoder.matches(loginRequestDTO.password(), user.getPassword()))
            throw new NotRegisteredException("아이디와 비밀번호를 확인해주세요.");

        return this.generateAuthentication(response, user);
    }

    public AuthResponseDTO reissue(HttpServletRequest request, HttpServletResponse response) {
        // Cookie에서 Refresh Token 획득
        String refreshToken = cookieManager.getRefreshTokenToCookie(request)
                .orElseThrow(() -> new InvalidTokenException("리프레시 토큰 없음"));

        Long userId = Long.parseLong(jwtProvider.extractClaims(refreshToken).getSubject());

        // 유저 획득 및 가입 여부 확인
        User user = authRepository.findById(userId)
                .orElseThrow(() -> new InvalidTokenException("유효하지 않은 회원의 토큰입니다."));

        // 비로그인 상태 확인
        if (user.getRefreshToken() == null)
            throw new InvalidTokenException("비로그인 상태입니다.");

        // Refresh Token 일치 확인
        if (!refreshToken.equals(user.getRefreshToken()))
            throw new InvalidTokenException("토큰 불일치입니다.");

        // 인증 정보 생성 및 반환
        return this.generateAuthentication(response, user);
    }

    private AuthResponseDTO generateAuthentication(HttpServletResponse response, User user) {
        // 토큰 생성
        String accessToken = jwtProvider.generateAccessToken(user);
        String refreshToken = jwtProvider.generateRefreshToken(user);

        // refresh 토큰 -> DB 저장
        user.setRefreshToken(refreshToken);
        authRepository.save(user);

        // refresh 토큰 -> Cookie에 저장
        cookieManager.setRefreshTokenToCookie(response, refreshToken);

        // 리턴
        return AuthResponseDTO.from(user, accessToken);
    }

    @Transactional(rollbackFor = Exception.class)
    public void logout(HttpServletResponse response, Long userId) {
        // 유저 정보 획득
        User user = authRepository.findById(userId)
                .orElseThrow(() -> new InvalidTokenException("유호하지 않는 회원입니다."));

        // DB에 저장한 Refresh Token 파기
        user.setRefreshToken(null);
        authRepository.save(user);

        // Cookie에 저장한 Refresh Token 파기
        cookieManager.removeRefreshTokenToCookie(response);
    }

    @JPAWithDeleted
    @Transactional(rollbackFor = Exception.class)
    public void registration(RegistrationRequestDTO registrationRequestDTO) {
        if (authRepository.existsByEmail(registrationRequestDTO.email()))
            throw new DuplicatedResourceException("이미 회원가입된 유저입니다.");

        User newUser = new User();
        newUser.setEmail(registrationRequestDTO.email());
        newUser.setPassword(passwordEncoder.encode(registrationRequestDTO.password()));
        newUser.setNick(registrationRequestDTO.nick());
        newUser.setProfile(registrationRequestDTO.profile());

        authRepository.save(newUser);
    }
}
