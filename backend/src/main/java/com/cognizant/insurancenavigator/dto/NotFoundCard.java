package com.cognizant.insurancenavigator.dto;

import lombok.Builder;

@Builder
public record NotFoundCard(
        String message,
        String supportPhone,
        String supportEmail,
        String suggestion
) {
}
