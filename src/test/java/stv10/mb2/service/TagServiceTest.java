package stv10.mb2.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import stv10.mb2.dto.CreateTagDTO;
import stv10.mb2.dto.UpdateTagDTO;
import stv10.mb2.model.Tag;
import stv10.mb2.repository.ExpenseRepository;
import stv10.mb2.repository.FixedExpenseRepository;
import stv10.mb2.repository.MonthlyFixedExpenseRepository;
import stv10.mb2.repository.TagRepository;
import stv10.mb2.service.tag.CreateTagService;
import stv10.mb2.service.tag.TagService;
import stv10.mb2.service.tag.UpdateTagService;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TagServiceTest {

  @Mock
  private TagRepository tagRepository;

  @Mock
  private ExpenseRepository expenseRepository;

  @Mock
  private FixedExpenseRepository fixedExpenseRepository;

  @Mock
  private MonthlyFixedExpenseRepository monthlyFixedExpenseRepository;

  @Mock
  private CreateTagService createTagService;

  @Mock
  private UpdateTagService updateTagService;

  @InjectMocks
  private TagService tagService;

  private UUID tagId;

  @BeforeEach
  void setUp() {
    tagId = UUID.randomUUID();
  }

  @Test
  void createTag_MapsDtoAndDelegatesToCreateTagService() {
    CreateTagDTO dto = new CreateTagDTO("Supermercado", "ShoppingCart", "#22c55e");
    Tag saved = Tag.builder().id(tagId).name("Supermercado").icon("ShoppingCart").color("#22c55e").build();
    when(createTagService.createTag(any(Tag.class))).thenReturn(saved);

    Tag created = tagService.createTag(dto);

    ArgumentCaptor<Tag> captor = ArgumentCaptor.forClass(Tag.class);
    verify(createTagService).createTag(captor.capture());
    Tag passed = captor.getValue();
    assertEquals("Supermercado", passed.getName());
    assertEquals("ShoppingCart", passed.getIcon());
    assertEquals("#22c55e", passed.getColor());
    assertSame(saved, created);
  }

  @Test
  void updateTag_MapsDtoAndDelegatesToUpdateTagService() {
    UpdateTagDTO dto = new UpdateTagDTO("Varios", "Box", "#f97316");
    Tag saved = Tag.builder().id(tagId).name("Varios").icon("Box").color("#f97316").build();
    when(updateTagService.updateTag(eq(tagId), any(Tag.class))).thenReturn(saved);

    Tag updated = tagService.updateTag(tagId, dto);

    ArgumentCaptor<Tag> captor = ArgumentCaptor.forClass(Tag.class);
    verify(updateTagService).updateTag(eq(tagId), captor.capture());
    Tag passed = captor.getValue();
    assertEquals("Varios", passed.getName());
    assertEquals("Box", passed.getIcon());
    assertEquals("#f97316", passed.getColor());
    assertSame(saved, updated);
  }

  @Test
  void deleteTag_UnlinksAndDeletes() {
    when(tagRepository.existsById(tagId)).thenReturn(true);

    tagService.deleteTag(tagId);

    verify(expenseRepository).unlinkTag(tagId);
    verify(fixedExpenseRepository).unlinkTag(tagId);
    verify(monthlyFixedExpenseRepository).unlinkTag(tagId);
    verify(tagRepository).deleteById(tagId);
  }

  @Test
  void deleteTag_ThrowsException_WhenNotFound() {
    when(tagRepository.existsById(tagId)).thenReturn(false);

    assertThrows(IllegalArgumentException.class, () -> tagService.deleteTag(tagId));
    verify(tagRepository, never()).deleteById(any());
  }
}
