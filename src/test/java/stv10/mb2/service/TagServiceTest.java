package stv10.mb2.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import stv10.mb2.dto.CreateTagDTO;
import stv10.mb2.dto.UpdateTagDTO;
import stv10.mb2.exception.ResourceNotFoundException;
import stv10.mb2.model.Tag;
import stv10.mb2.repository.ExpenseRepository;
import stv10.mb2.repository.FixedExpenseRepository;
import stv10.mb2.repository.MonthlyFixedExpenseRepository;
import stv10.mb2.repository.TagRepository;
import stv10.mb2.service.tag.CreateTagService;
import stv10.mb2.service.tag.TagService;
import stv10.mb2.service.tag.UpdateTagService;

import java.util.List;
import java.util.Optional;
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

  @Mock
  private CurrentUserService currentUserService;

  @InjectMocks
  private TagService tagService;

  private UUID userId;
  private UUID tagId;

  @BeforeEach
  void setUp() {
    userId = UUID.randomUUID();
    lenient().when(currentUserService.getCurrentUserId()).thenReturn(userId);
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
  void getAllTags_ReturnsOnlyCurrentUserTagsSortedByName() {
    Tag tag = Tag.builder().id(tagId).name("A").build();
    when(tagRepository.findAllByUserId(eq(userId), any(Sort.class))).thenReturn(List.of(tag));

    List<Tag> tags = tagService.getAllTags();

    assertEquals(List.of(tag), tags);
    verify(tagRepository).findAllByUserId(userId, Sort.by(Sort.Direction.ASC, "name"));
  }

  @Test
  void deleteTag_UnlinksAndDeletes() {
    Tag tag = Tag.builder().id(tagId).name("A").build();
    when(tagRepository.findByIdAndUserId(tagId, userId)).thenReturn(Optional.of(tag));

    tagService.deleteTag(tagId);

    verify(expenseRepository).unlinkTag(tagId);
    verify(fixedExpenseRepository).unlinkTag(tagId);
    verify(monthlyFixedExpenseRepository).unlinkTag(tagId);
    verify(tagRepository).delete(tag);
  }

  @Test
  void deleteTag_ThrowsNotFound_WhenMissingOrOwnedByAnotherUser() {
    when(tagRepository.findByIdAndUserId(tagId, userId)).thenReturn(Optional.empty());

    assertThrows(ResourceNotFoundException.class, () -> tagService.deleteTag(tagId));
    verify(tagRepository, never()).delete(any());
    verifyNoInteractions(expenseRepository, fixedExpenseRepository, monthlyFixedExpenseRepository);
  }
}
