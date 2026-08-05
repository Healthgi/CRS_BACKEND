package com.example.crs.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SenderDTO {

    @JsonProperty("id")
    private Long id;

    @JsonProperty("sender_id")
    @NotBlank(message = "Sender ID is required")
    @Size(max = 50, message = "Sender ID must not exceed 50 characters")
    private String senderId;

    @JsonProperty("sender_name")
    @NotBlank(message = "Sender name is required")
    @Size(max = 100, message = "Sender name must not exceed 100 characters")
    private String senderName;
}

