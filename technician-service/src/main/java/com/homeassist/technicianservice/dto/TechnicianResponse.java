package com.homeassist.technicianservice.dto;

import com.homeassist.technicianservice.entity.TechnicianSkill;

import java.util.Set;

public record TechnicianResponse(
        Long id,
        String name,
        String email,
        String phone,
        Set<TechnicianSkill> skills,
        boolean available,
        int experience,
        String address
) {
}
