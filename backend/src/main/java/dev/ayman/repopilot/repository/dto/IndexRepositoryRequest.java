package dev.ayman.repopilot.repository.dto;

import jakarta.validation.constraints.NotBlank;

public record IndexRepositoryRequest(@NotBlank String url) {
}
