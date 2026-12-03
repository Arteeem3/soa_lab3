package ru.itmo.soa.spacemarine.api.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CoordinatesDto implements Serializable {
    private static final long serialVersionUID = 1L;

    private Integer x;
    private Integer y;
}
