package stv10.mb2.service.tag;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import stv10.mb2.model.Tag;
import stv10.mb2.repository.TagRepository;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UpdateTagService {

  private final TagRepository tagRepository;

  @Transactional
  public Tag updateTag(UUID id, Tag tagDetails) {
    Tag tag = tagRepository.findById(id)
      .orElseThrow(() -> new IllegalArgumentException("Etiqueta no encontrada con id: " + id));

    if (tagDetails.getName() == null || tagDetails.getName().trim().isEmpty()) {
      throw new IllegalArgumentException("El nombre de la etiqueta no puede estar vacío");
    }
    String trimmedName = tagDetails.getName().trim();
    tagRepository.findByNameIgnoreCase(trimmedName).ifPresent(existing -> {
      if (!existing.getId().equals(id)) {
        throw new IllegalArgumentException("Ya existe otra etiqueta con el nombre: " + trimmedName);
      }
    });

    tag.setName(trimmedName);
    if (tagDetails.getIcon() != null && !tagDetails.getIcon().trim().isEmpty()) {
      tag.setIcon(tagDetails.getIcon().trim());
    }
    if (tagDetails.getColor() != null && !tagDetails.getColor().trim().isEmpty()) {
      tag.setColor(tagDetails.getColor().trim());
    }
    return tagRepository.save(tag);
  }
}
