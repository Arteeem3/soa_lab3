package ru.itmo.soa.spacemarine.api.ejb;

import ru.itmo.soa.spacemarine.api.dto.SpaceMarineDto;
import ru.itmo.soa.spacemarine.api.dto.SpaceMarineInputDto;
import ru.itmo.soa.spacemarine.api.dto.SpaceMarinesResponse;

import javax.ejb.Remote;
import java.util.List;
import java.util.Map;

@Remote
public interface SpaceMarineRemote {

    SpaceMarinesResponse getAll(Map<String, String> filters,
                                String sortBy,
                                String sortOrder,
                                Integer page,
                                Integer pageSize);

    SpaceMarineDto getById(Integer id);

    SpaceMarineDto create(SpaceMarineInputDto inputDto);

    SpaceMarineDto update(Integer id, SpaceMarineInputDto inputDto);

    void delete(Integer id);

    Double getAverageHealth();

    List<SpaceMarineDto> searchByName(String substring);

    List<SpaceMarineDto> getByHealthGreaterThan(Double threshold);
}
