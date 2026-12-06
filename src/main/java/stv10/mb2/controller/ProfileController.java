package stv10.mb2.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import stv10.mb2.dto.ChangePasswordRequest;
import stv10.mb2.dto.UpdateProfilePreferencesRequest;
import stv10.mb2.dto.UserProfileDTO;
import stv10.mb2.service.ProfileService;

@RestController
@RequestMapping("/api/profile")
@RequiredArgsConstructor
public class ProfileController {

  private final ProfileService profileService;

  @GetMapping
  public UserProfileDTO getProfile() {
    return profileService.getProfile();
  }

  @PatchMapping("/preferences")
  public UserProfileDTO updatePreferences(@RequestBody UpdateProfilePreferencesRequest request) {
    return profileService.updatePreferences(request.emailAlertsEnabled());
  }

  @PostMapping("/change-password")
  public ResponseEntity<Void> changePassword(@RequestBody ChangePasswordRequest request) {
    profileService.changePassword(request.currentPassword(), request.newPassword());
    return ResponseEntity.noContent().build();
  }
}
