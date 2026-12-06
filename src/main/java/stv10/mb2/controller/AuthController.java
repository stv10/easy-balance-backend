package stv10.mb2.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import stv10.mb2.config.JwtTokenProvider;
import stv10.mb2.dto.AcceptInvitationRequest;
import stv10.mb2.dto.InvitationValidationDTO;
import stv10.mb2.dto.LoginRequest;
import stv10.mb2.dto.LoginResponse;
import stv10.mb2.model.Role;
import stv10.mb2.service.InvitationService;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

  private final AuthenticationManager authenticationManager;
  private final JwtTokenProvider tokenProvider;
  private final InvitationService invitationService;

  @PostMapping("/login")
  public ResponseEntity<LoginResponse> authenticateUser(@RequestBody LoginRequest loginRequest) {
    Authentication authentication = authenticationManager.authenticate(
        new UsernamePasswordAuthenticationToken(
            loginRequest.username(),
            loginRequest.password()
        )
    );

    SecurityContextHolder.getContext().setAuthentication(authentication);
    String jwt = tokenProvider.generateToken(authentication.getName());
    Role role = authentication.getAuthorities().stream()
        .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN")) ? Role.ADMIN : Role.USER;
    return ResponseEntity.ok(new LoginResponse(jwt, authentication.getName(), role));
  }

  @GetMapping("/invitations/{token}")
  public ResponseEntity<InvitationValidationDTO> validateInvitation(@PathVariable String token) {
    return ResponseEntity.ok(invitationService.validate(token));
  }

  @PostMapping("/accept-invitation")
  public ResponseEntity<LoginResponse> acceptInvitation(@RequestBody AcceptInvitationRequest request) {
    return ResponseEntity.ok(invitationService.accept(request));
  }
}
