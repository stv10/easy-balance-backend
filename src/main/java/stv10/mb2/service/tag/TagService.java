package stv10.mb2.service.tag;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import stv10.mb2.dto.CreateTagDTO;
import stv10.mb2.dto.UpdateTagDTO;
import stv10.mb2.model.Tag;
import stv10.mb2.repository.ExpenseRepository;
import stv10.mb2.repository.FixedExpenseRepository;
import stv10.mb2.repository.MonthlyFixedExpenseRepository;
import stv10.mb2.repository.TagRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TagService {

    private final TagRepository tagRepository;
    private final ExpenseRepository expenseRepository;
    private final FixedExpenseRepository fixedExpenseRepository;
    private final MonthlyFixedExpenseRepository monthlyFixedExpenseRepository;
    private final CreateTagService createTagService;
    private final UpdateTagService updateTagService;

    public List<Tag> getAllTags() {
        return tagRepository.findAll(Sort.by(Sort.Direction.ASC, "name"));
    }

    public Optional<Tag> getTagById(UUID id) {
        return tagRepository.findById(id);
    }

    public Tag createTag(CreateTagDTO dto) {
        return createTagService.createTag(Tag.builder()
                .name(dto.name())
                .icon(dto.icon())
                .color(dto.color())
                .build());
    }

    @Transactional
    public Tag updateTag(UUID id, UpdateTagDTO dto) {
        return updateTagService.updateTag(id, Tag.builder()
                .name(dto.name())
                .icon(dto.icon())
                .color(dto.color())
                .build());
    }


    @Transactional
    public void deleteTag(UUID id) {
        if (!tagRepository.existsById(id)) {
            throw new IllegalArgumentException("Etiqueta no encontrada con id: " + id);
        }
        expenseRepository.unlinkTag(id);
        fixedExpenseRepository.unlinkTag(id);
        monthlyFixedExpenseRepository.unlinkTag(id);
        tagRepository.deleteById(id);
    }
}
