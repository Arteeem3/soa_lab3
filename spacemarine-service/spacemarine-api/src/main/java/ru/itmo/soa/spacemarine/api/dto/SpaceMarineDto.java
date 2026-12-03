package ru.itmo.soa.spacemarine.api.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import ru.itmo.soa.spacemarine.api.enums.MeleeWeapon;
import ru.itmo.soa.spacemarine.api.enums.Weapon;

import java.io.Serializable;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SpaceMarineDto implements Serializable {
    private static final long serialVersionUID = 1L;

    private Integer id;
    private String name;
    private CoordinatesDto coordinates;
    private String creationDate;
    private double health;
    private Integer heartCount;
    private Weapon weaponType;
    private MeleeWeapon meleeWeapon;
    private ChapterDto chapter;
}
