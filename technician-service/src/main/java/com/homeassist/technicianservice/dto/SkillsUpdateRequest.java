package com.homeassist.technicianservice.dto;

import com.homeassist.technicianservice.entity.TechnicianSkill;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.util.Set;

@Getter
@Setter
public class SkillsUpdateRequest {
    @NotEmpty
    private Set<@NotNull TechnicianSkill> skills;
}
