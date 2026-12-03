package ru.itmo.soa.spacemarine.api.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SpaceMarinesResponse implements Serializable {
    private static final long serialVersionUID = 1L;

    private List<SpaceMarineDto> spaceMarines;
    private Integer page;
    private Integer pageSize;
    private Integer totalPages;
    private Integer totalCount;
}
