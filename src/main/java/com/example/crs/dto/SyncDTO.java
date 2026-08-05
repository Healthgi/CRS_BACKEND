package com.example.crs.dto;

import java.time.LocalDate;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class SyncDTO {

    @JsonProperty("table_id")
    private Long tableId;

    @JsonProperty("sync_time")
    @NotBlank(message = "sync_time is required")
    @Pattern(
            regexp = "^(0[1-9]|1[0-2]):[0-5][0-9](AM|PM)$",
            message = "sync_time must be in format hh:mmAM or hh:mmPM, e.g. 03:00AM")
    private String syncTime;

    /** Date of the most recent daily pipeline run (read-only, GET /latest). */
    @JsonProperty("sync_date")
    private LocalDate syncDate;

    /** Time of the most recent daily pipeline run, e.g. 03:00AM (read-only, GET /latest). */
    @JsonProperty("last_sync_time")
    private String lastSyncTime;
}
