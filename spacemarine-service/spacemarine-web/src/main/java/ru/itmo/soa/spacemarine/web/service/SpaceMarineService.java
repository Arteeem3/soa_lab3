package ru.itmo.soa.spacemarine.web.service;

import ru.itmo.soa.spacemarine.api.dto.SpaceMarineDto;
import ru.itmo.soa.spacemarine.api.dto.SpaceMarineInputDto;
import ru.itmo.soa.spacemarine.api.dto.SpaceMarinesResponse;
import ru.itmo.soa.spacemarine.api.ejb.SpaceMarineRemote;

import javax.enterprise.context.ApplicationScoped;
import javax.inject.Inject;
import java.util.List;
import java.util.Map;

@ApplicationScoped
public class SpaceMarineService {

    @Inject
    private SpaceMarineRemote spaceMarineRemote;

    public SpaceMarinesResponse getAll(Map<String, String> filters,
                                       String sortBy,
                                       String sortOrder,
                                       Integer page,
                                       Integer pageSize) {
        return spaceMarineRemote.getAll(filters, sortBy, sortOrder, page, pageSize);
    }

    public SpaceMarineDto getById(Integer id) {
        return spaceMarineRemote.getById(id);
    }

    public SpaceMarineDto create(SpaceMarineInputDto inputDto) {
        return spaceMarineRemote.create(inputDto);
    }

    public SpaceMarineDto update(Integer id, SpaceMarineInputDto inputDto) {
        return spaceMarineRemote.update(id, inputDto);
    }

    public void delete(Integer id) {
        spaceMarineRemote.delete(id);
    }

    public Double getAverageHealth() {
        return spaceMarineRemote.getAverageHealth();
    }

    public List<SpaceMarineDto> searchByName(String substring) {
        return spaceMarineRemote.searchByName(substring);
    }

    public List<SpaceMarineDto> getByHealthGreaterThan(Double threshold) {
        return spaceMarineRemote.getByHealthGreaterThan(threshold);
    }

    public boolean isEjbAvailable() {
        return spaceMarineRemote != null;
    }
}
