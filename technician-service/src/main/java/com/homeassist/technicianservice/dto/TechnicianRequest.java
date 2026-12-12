package com.homeassist.technicianservice.dto;

import com.homeassist.technicianservice.entity.TechnicianSkill;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.util.Set;

@Getter
@Setter
public class TechnicianRequest {
    @NotBlank
    private String name;

    @NotBlank
    @Email
    private String email;

    @NotBlank
    private String phone;

    @NotEmpty
    private Set<@NotNull TechnicianSkill> skills;

    @NotNull
    @Min(0)
    private Integer experience;

    private String address;
}
