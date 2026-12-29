package com.ilkeratik.genesys.sample.infrastructure.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request payload for adding a note to a customer record in the External CRM.
 */
public record CreateCrmNoteRequest(
        @NotBlank(message = "Note text is required")
        @Size(max = 1000, message = "Note text must not exceed 1000 characters")
        String text,
        @Size(max = 100, message = "Author must not exceed 100 characters")
        String author
) {
}
