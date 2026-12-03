package ru.itmo.soa.spacemarine.ejb.service;

import ru.itmo.soa.spacemarine.api.dto.SpaceMarineDto;
import ru.itmo.soa.spacemarine.api.dto.SpaceMarineInputDto;
import ru.itmo.soa.spacemarine.api.dto.SpaceMarinesResponse;
import ru.itmo.soa.spacemarine.api.ejb.SpaceMarineRemote;
import ru.itmo.soa.spacemarine.api.exception.NotFoundException;
import ru.itmo.soa.spacemarine.api.exception.ValidationException;
import ru.itmo.soa.spacemarine.ejb.converter.SpaceMarineConverter;
import ru.itmo.soa.spacemarine.ejb.entity.SpaceMarineEntity;
import ru.itmo.soa.spacemarine.ejb.repository.SpaceMarineRepository;

import javax.annotation.PostConstruct;
import javax.annotation.PreDestroy;
import javax.ejb.Remote;
import javax.ejb.Stateless;
import javax.ejb.TransactionAttribute;
import javax.ejb.TransactionAttributeType;
import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Logger;
import java.util.stream.Collectors;

@Stateless(name = "SpaceMarineEjbBean")
@Remote(SpaceMarineRemote.class)
public class SpaceMarineEjbBean implements SpaceMarineRemote {

    private static final Logger LOG = Logger.getLogger(SpaceMarineEjbBean.class.getName());
    private static final AtomicInteger CREATED_INSTANCES = new AtomicInteger(0);
    private static final AtomicInteger ACTIVE_INSTANCES = new AtomicInteger(0);

    @PersistenceContext(unitName = "SpaceMarinePU")
    private EntityManager em;

    private final SpaceMarineRepository repository = new SpaceMarineRepository();
    private final SpaceMarineConverter converter = new SpaceMarineConverter();

    private int instanceNumber;

    @PostConstruct
    public void onCreate() {
        instanceNumber = CREATED_INSTANCES.incrementAndGet();
        int active = ACTIVE_INSTANCES.incrementAndGet();
        LOG.info("SpaceMarineEjbBean pool: created instance #" + instanceNumber + " (active in pool: " + active + ")");
    }

    @PreDestroy
    public void onDestroy() {
        int active = ACTIVE_INSTANCES.decrementAndGet();
        LOG.info("SpaceMarineEjbBean pool: destroyed instance #" + instanceNumber + " (active in pool: " + active + ")");
    }

    @Override
    @TransactionAttribute(TransactionAttributeType.SUPPORTS)
    public SpaceMarinesResponse getAll(Map<String, String> filters,
                                       String sortBy,
                                       String sortOrder,
                                       Integer page,
                                       Integer pageSize) {
        if (page == null) page = 0;
        if (pageSize == null) pageSize = 10;

        if (page < 0) {
            throw new ValidationException(400, "Параметр 'page' должен быть неотрицательным числом");
        }
        if (pageSize < 1) {
            throw new ValidationException(400, "Параметр 'pageSize' должен быть больше 0");
        }

        if (sortBy != null && !repository.isValidSortField(sortBy)) {
            throw new ValidationException(400, "Недопустимое поле сортировки: " + sortBy);
        }

        if (sortOrder != null && !"asc".equalsIgnoreCase(sortOrder) && !"desc".equalsIgnoreCase(sortOrder)) {
            throw new ValidationException(400, "Недопустимый порядок сортировки: " + sortOrder + ". Допустимы: asc, desc");
        }

        long totalCount = repository.countFiltered(em, filters);
        int totalPages = totalCount == 0 ? 0 : (int) Math.ceil((double) totalCount / pageSize);

        List<SpaceMarineEntity> entities = repository.getAllFiltered(em, filters, sortBy, sortOrder, page, pageSize);
        List<SpaceMarineDto> dtos = entities.stream()
                .map(converter::toDto)
                .collect(Collectors.toList());

        return new SpaceMarinesResponse(dtos, page, pageSize, totalPages, (int) totalCount);
    }

    @Override
    @TransactionAttribute(TransactionAttributeType.SUPPORTS)
    public SpaceMarineDto getById(Integer id) {
        validateId(id);
        SpaceMarineEntity entity = repository.findById(em, id)
                .orElseThrow(() -> new NotFoundException("Космодесантник с ID=" + id + " не найден"));
        return converter.toDto(entity);
    }

    @Override
    @TransactionAttribute(TransactionAttributeType.REQUIRED)
    public SpaceMarineDto create(SpaceMarineInputDto inputDto) {
        validateInput(inputDto);
        SpaceMarineEntity entity = converter.toEntity(inputDto);
        SpaceMarineEntity saved = repository.persist(em, entity);
        LOG.info("EJB #" + instanceNumber + " created SpaceMarine with id=" + saved.getId());
        return converter.toDto(saved);
    }

    @Override
    @TransactionAttribute(TransactionAttributeType.REQUIRED)
    public SpaceMarineDto update(Integer id, SpaceMarineInputDto inputDto) {
        validateId(id);
        validateInput(inputDto);

        SpaceMarineEntity entity = repository.findById(em, id)
                .orElseThrow(() -> new NotFoundException("Космодесантник с ID=" + id + " не найден"));

        converter.updateEntityFromDto(entity, inputDto);
        SpaceMarineEntity updated = repository.merge(em, entity);
        LOG.info("EJB #" + instanceNumber + " updated SpaceMarine with id=" + updated.getId());
        return converter.toDto(updated);
    }

    @Override
    @TransactionAttribute(TransactionAttributeType.REQUIRED)
    public void delete(Integer id) {
        validateId(id);
        SpaceMarineEntity entity = repository.findById(em, id)
                .orElseThrow(() -> new NotFoundException("Космодесантник с ID=" + id + " не найден"));
        repository.delete(em, entity);
        LOG.info("EJB #" + instanceNumber + " deleted SpaceMarine with id=" + id);
    }

    @Override
    @TransactionAttribute(TransactionAttributeType.SUPPORTS)
    public Double getAverageHealth() {
        return repository.getAverageHealth(em);
    }

    @Override
    @TransactionAttribute(TransactionAttributeType.SUPPORTS)
    public List<SpaceMarineDto> searchByName(String substring) {
        if (substring == null || substring.trim().isEmpty()) {
            throw new ValidationException(400, "Параметр 'substring' обязателен и не может быть пустым");
        }
        return repository.findByNameContaining(em, substring.trim()).stream()
                .map(converter::toDto)
                .collect(Collectors.toList());
    }

    @Override
    @TransactionAttribute(TransactionAttributeType.SUPPORTS)
    public List<SpaceMarineDto> getByHealthGreaterThan(Double threshold) {
        if (threshold == null) {
            throw new ValidationException(400, "Параметр 'threshold' обязателен");
        }
        return repository.findByHealthGreaterThan(em, threshold).stream()
                .map(converter::toDto)
                .collect(Collectors.toList());
    }

    private void validateId(Integer id) {
        if (id == null || id <= 0) {
            throw new ValidationException(400, "Идентификатор должен быть положительным числом (> 0)");
        }
    }

    private void validateInput(SpaceMarineInputDto input) {
        if (input == null) {
            throw new ValidationException(400, "Тело запроса не может быть пустым");
        }

        if (input.getName() == null || input.getName().trim().isEmpty()) {
            throw new ValidationException(422, "Поле 'name' не может быть пустым");
        }

        if (input.getCoordinates() == null) {
            throw new ValidationException(422, "Координаты обязательны");
        }
        if (input.getCoordinates().getX() == null) {
            throw new ValidationException(422, "Координата 'x' не может быть null");
        }
        if (input.getCoordinates().getX() > 811) {
            throw new ValidationException(422, "Координата 'x' не может превышать 811");
        }
        if (input.getCoordinates().getY() == null) {
            throw new ValidationException(422, "Координата 'y' не может быть null");
        }

        if (input.getHealth() <= 0) {
            throw new ValidationException(422, "Поле 'health' должно быть строго больше 0");
        }

        if (input.getHeartCount() != null && (input.getHeartCount() < 1 || input.getHeartCount() > 3)) {
            throw new ValidationException(422, "Поле 'heartCount' должно быть в диапазоне от 1 до 3");
        }

        if (input.getWeaponType() == null) {
            throw new ValidationException(422, "Поле 'weaponType' обязательно");
        }

        if (input.getChapter() != null) {
            if (input.getChapter().getName() == null || input.getChapter().getName().trim().isEmpty()) {
                throw new ValidationException(422, "Поле 'chapter.name' не может быть пустым, если указан chapter");
            }
        }
    }
}
