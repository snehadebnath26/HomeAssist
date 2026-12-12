package com.homeassist.maintenanceservice.dto;

import com.homeassist.maintenanceservice.entity.MaintenanceStatus;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class UpdateMaintenanceStatusRequest {
    @NotNull
    private MaintenanceStatus status;
}
