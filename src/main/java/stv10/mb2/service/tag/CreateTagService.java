package stv10.mb2.service.tag;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import stv10.mb2.model.Tag;
import stv10.mb2.repository.TagRepository;

@Service
@RequiredArgsConstructor
public class CreateTagService {

  private final TagRepository tagRepository;

  @Transactional
  public Tag createTag(Tag tag) {
    if (tag.getName() == null || tag.getName().trim().isEmpty()) {
      throw new IllegalArgumentException("El nombre de la etiqueta no puede estar vacío");
    }
    String trimmedName = tag.getName().trim();
    if (tagRepository.existsByNameIgnoreCase(trimmedName)) {
      throw new IllegalArgumentException("Ya existe una etiqueta con el nombre: " + trimmedName);
    }
    tag.setName(trimmedName);
    if (tag.getIcon() == null || tag.getIcon().trim().isEmpty()) {
      tag.setIcon("HelpCircle");
    } else {
      tag.setIcon(tag.getIcon().trim());
    }
    if (tag.getColor() == null || tag.getColor().trim().isEmpty()) {
      tag.setColor("#3b82f6");
    } else {
      tag.setColor(tag.getColor().trim());
    }
    return tagRepository.save(tag);
  }

}
