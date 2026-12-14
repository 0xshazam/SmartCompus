package ma.smartcampus.controllers;

import jakarta.validation.Valid;
import ma.smartcampus.dto.LoginRequest;
import ma.smartcampus.dto.LoginResponse;
import ma.smartcampus.security.JwtTokenProvider;
import ma.smartcampus.security.UserPrincipal;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final JwtTokenProvider tokenProvider;

    public AuthController(AuthenticationManager authenticationManager, JwtTokenProvider tokenProvider) {
        this.authenticationManager = authenticationManager;
        this.tokenProvider = tokenProvider;
    }

    @PostMapping("/login")
    public ResponseEntity<?> authenticateUser(@Valid @RequestBody LoginRequest loginRequest) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        loginRequest.getEmail().trim(),
                        loginRequest.getPassword()
                )
        );

        String jwt = tokenProvider.generateToken(authentication);
        UserPrincipal userDetails = (UserPrincipal) authentication.getPrincipal();

        return ResponseEntity.ok(new LoginResponse(
                jwt,
                userDetails.getEmail(),
                userDetails.getAuthorities()
        ));
    }

    @PostMapping("/verifier_token")
    public Map<String, String> verifierToken() {
        // La chaîne de sécurité a déjà validé le jeton et le compte.
        return Map.of("message", "Token is valid");
    }
}
