package ru.itmo.soa.starship.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Tolerant Reader DTO for paginated spacemarine-service response.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class SpaceMarinesResponse {
    private List<SpaceMarineDto> spaceMarines;
    private Integer totalCount;
}
