package stv10.mb2.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import stv10.mb2.dto.AcceptInvitationRequest;
import stv10.mb2.dto.InvitationValidationDTO;
import stv10.mb2.dto.LoginRequest;
import stv10.mb2.dto.LoginResponse;
import stv10.mb2.service.AuthService;
import stv10.mb2.service.InvitationService;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

  private final AuthService authService;
  private final InvitationService invitationService;

  @PostMapping("/login")
  public ResponseEntity<LoginResponse> authenticateUser(@RequestBody LoginRequest loginRequest) {
    return ResponseEntity.ok(authService.login(loginRequest));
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
