package stv10.mb2.service.tag;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import stv10.mb2.exception.ResourceNotFoundException;
import stv10.mb2.model.Tag;
import stv10.mb2.service.CurrentUserService;
import stv10.mb2.repository.TagRepository;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UpdateTagServiceTest {

  @Mock
  private TagRepository tagRepository;

  @Mock
  private CurrentUserService currentUserService;

  @InjectMocks
  private UpdateTagService updateTagService;

  private UUID userId;
  private UUID tagId;
  private Tag existingTag;

  @BeforeEach
  void setUp() {
    userId = UUID.randomUUID();
    lenient().when(currentUserService.getCurrentUserId()).thenReturn(userId);
    tagId = UUID.randomUUID();
    existingTag = Tag.builder()
        .id(tagId)
        .name("Super")
        .icon("ShoppingCart")
        .color("#3b82f6")
        .build();
  }

  @Test
  void updateTag_TrimsFieldsAndSaves() {
    when(tagRepository.findByIdAndUserId(tagId, userId)).thenReturn(Optional.of(existingTag));
    when(tagRepository.findByUserIdAndNameIgnoreCase(userId, "Supermercado")).thenReturn(Optional.empty());
    when(tagRepository.save(any(Tag.class))).thenAnswer(invocation -> invocation.getArgument(0));
    Tag details = Tag.builder().name(" Supermercado ").icon(" Store ").color(" #22c55e ").build();

    Tag updated = updateTagService.updateTag(tagId, details);

    assertEquals("Supermercado", updated.getName());
    assertEquals("Store", updated.getIcon());
    assertEquals("#22c55e", updated.getColor());
    verify(tagRepository).save(existingTag);
  }

  @Test
  void updateTag_AllowsSameName_WhenItBelongsToSameTag() {
    when(tagRepository.findByIdAndUserId(tagId, userId)).thenReturn(Optional.of(existingTag));
    when(tagRepository.findByUserIdAndNameIgnoreCase(userId, "Super")).thenReturn(Optional.of(existingTag));
    when(tagRepository.save(any(Tag.class))).thenAnswer(invocation -> invocation.getArgument(0));
    Tag details = Tag.builder().name("Super").icon("ShoppingCart").build();

    Tag updated = updateTagService.updateTag(tagId, details);

    assertEquals("Super", updated.getName());
    verify(tagRepository).save(existingTag);
  }

  @Test
  void updateTag_KeepsExistingIcon_WhenBlank() {
    when(tagRepository.findByIdAndUserId(tagId, userId)).thenReturn(Optional.of(existingTag));
    when(tagRepository.findByUserIdAndNameIgnoreCase(userId, "Super")).thenReturn(Optional.empty());
    when(tagRepository.save(any(Tag.class))).thenAnswer(invocation -> invocation.getArgument(0));
    Tag details = Tag.builder().name("Super").icon("  ").build();

    Tag updated = updateTagService.updateTag(tagId, details);

    assertEquals("ShoppingCart", updated.getIcon());
  }

  @Test
  void updateTag_KeepsExistingIcon_WhenNull() {
    when(tagRepository.findByIdAndUserId(tagId, userId)).thenReturn(Optional.of(existingTag));
    when(tagRepository.findByUserIdAndNameIgnoreCase(userId, "Super")).thenReturn(Optional.empty());
    when(tagRepository.save(any(Tag.class))).thenAnswer(invocation -> invocation.getArgument(0));
    // Explicit null overrides the @Builder.Default, matching how TagService maps a DTO without icon
    Tag details = Tag.builder().name("Super").icon(null).build();

    Tag updated = updateTagService.updateTag(tagId, details);

    assertEquals("ShoppingCart", updated.getIcon());
  }

  @Test
  void updateTag_KeepsExistingColor_WhenBlank() {
    when(tagRepository.findByIdAndUserId(tagId, userId)).thenReturn(Optional.of(existingTag));
    when(tagRepository.findByUserIdAndNameIgnoreCase(userId, "Super")).thenReturn(Optional.empty());
    when(tagRepository.save(any(Tag.class))).thenAnswer(invocation -> invocation.getArgument(0));
    Tag details = Tag.builder().name("Super").icon("ShoppingCart").color(" ").build();

    Tag updated = updateTagService.updateTag(tagId, details);

    assertEquals("#3b82f6", updated.getColor());
  }

  @Test
  void updateTag_ThrowsNotFound_WhenMissingOrOwnedByAnotherUser() {
    when(tagRepository.findByIdAndUserId(tagId, userId)).thenReturn(Optional.empty());
    Tag details = Tag.builder().name("Super").build();

    assertThrows(ResourceNotFoundException.class, () -> updateTagService.updateTag(tagId, details));
    verify(tagRepository, never()).save(any());
  }

  @Test
  void updateTag_ThrowsException_WhenNameBlank() {
    when(tagRepository.findByIdAndUserId(tagId, userId)).thenReturn(Optional.of(existingTag));
    Tag details = Tag.builder().name("   ").build();

    assertThrows(IllegalArgumentException.class, () -> updateTagService.updateTag(tagId, details));
    verify(tagRepository, never()).save(any());
  }

  @Test
  void updateTag_ThrowsException_WhenNameTakenByOtherTag() {
    Tag otherTag = Tag.builder().id(UUID.randomUUID()).name("Varios").build();
    when(tagRepository.findByIdAndUserId(tagId, userId)).thenReturn(Optional.of(existingTag));
    when(tagRepository.findByUserIdAndNameIgnoreCase(userId, "Varios")).thenReturn(Optional.of(otherTag));
    Tag details = Tag.builder().name("Varios").build();

    assertThrows(IllegalArgumentException.class, () -> updateTagService.updateTag(tagId, details));
    verify(tagRepository, never()).save(any());
  }
}
