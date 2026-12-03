package ru.itmo.soa.starship.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Tolerant Reader DTO for spacemarine-service contract.
 * Reads only fields needed by starship-service without compile-time coupling to Service 1.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class SpaceMarineDto {
    private Integer id;
    private String name;
}
