package com.vacancyscout.dto;

import java.util.UUID;

/** Request body for generating (or regenerating) a cover letter for one vacancy. */
public record GenerateApplicationRequest(UUID vacancyId, UUID resumeId) {}
