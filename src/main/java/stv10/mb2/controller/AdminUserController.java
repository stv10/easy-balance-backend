package stv10.mb2.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import stv10.mb2.dto.AdminUserDTO;
import stv10.mb2.dto.CreateInvitationRequest;
import stv10.mb2.dto.InvitationDTO;
import stv10.mb2.dto.UpdateUserStatusRequest;
import stv10.mb2.service.AdminUserService;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminUserController {

  private final AdminUserService adminUserService;

  @GetMapping("/users")
  public List<AdminUserDTO> listUsers() {
    return adminUserService.listUsers();
  }

  @PatchMapping("/users/{id}/status")
  public AdminUserDTO updateUserStatus(@PathVariable UUID id, @RequestBody UpdateUserStatusRequest request) {
    return adminUserService.updateUserStatus(id, request.enabled());
  }

  @DeleteMapping("/users/{id}")
  public ResponseEntity<Void> deleteUser(@PathVariable UUID id) {
    adminUserService.deleteUser(id);
    return ResponseEntity.noContent().build();
  }

  @GetMapping("/invitations")
  public List<InvitationDTO> listInvitations() {
    return adminUserService.listPendingInvitations();
  }

  @PostMapping("/invitations")
  public ResponseEntity<InvitationDTO> createInvitation(@RequestBody CreateInvitationRequest request) {
    return ResponseEntity.status(HttpStatus.CREATED).body(adminUserService.createInvitation(request));
  }

  @PostMapping("/invitations/{id}/resend")
  public InvitationDTO resendInvitation(@PathVariable UUID id) {
    return adminUserService.resendInvitation(id);
  }

  @DeleteMapping("/invitations/{id}")
  public ResponseEntity<Void> deleteInvitation(@PathVariable UUID id) {
    adminUserService.deleteInvitation(id);
    return ResponseEntity.noContent().build();
  }
}
