package stv10.mb2.service.tag;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import stv10.mb2.model.Tag;
import stv10.mb2.repository.TagRepository;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CreateTagServiceTest {

  @Mock
  private TagRepository tagRepository;

  @InjectMocks
  private CreateTagService createTagService;

  @Test
  void createTag_TrimsFieldsAndSaves() {
    when(tagRepository.existsByNameIgnoreCase("Supermercado")).thenReturn(false);
    when(tagRepository.save(any(Tag.class))).thenAnswer(invocation -> invocation.getArgument(0));
    Tag input = Tag.builder().name(" Supermercado ").icon(" ShoppingCart ").color(" #22c55e ").build();

    Tag created = createTagService.createTag(input);

    assertEquals("Supermercado", created.getName());
    assertEquals("ShoppingCart", created.getIcon());
    assertEquals("#22c55e", created.getColor());
    verify(tagRepository).save(input);
  }

  @Test
  void createTag_AppliesDefaults_WhenIconAndColorBlank() {
    when(tagRepository.existsByNameIgnoreCase("Varios")).thenReturn(false);
    when(tagRepository.save(any(Tag.class))).thenAnswer(invocation -> invocation.getArgument(0));
    Tag input = Tag.builder().name("Varios").icon("  ").build();

    Tag created = createTagService.createTag(input);

    assertEquals("HelpCircle", created.getIcon());
    assertEquals("#3b82f6", created.getColor());
  }

  @Test
  void createTag_ThrowsException_WhenDuplicate() {
    when(tagRepository.existsByNameIgnoreCase("Supermercado")).thenReturn(true);
    Tag input = Tag.builder().name("Supermercado").build();

    assertThrows(IllegalArgumentException.class, () -> createTagService.createTag(input));
    verify(tagRepository, never()).save(any());
  }

  @Test
  void createTag_ThrowsException_WhenNameBlank() {
    Tag input = Tag.builder().name("   ").build();

    assertThrows(IllegalArgumentException.class, () -> createTagService.createTag(input));
    verifyNoInteractions(tagRepository);
  }
}
