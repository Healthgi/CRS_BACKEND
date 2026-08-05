package com.example.crs.dto;

import java.util.ArrayList;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CptCodeCategoryImportResultDTO {

    private int inserted;
    private int updated;
    private int skipped;
    private List<String> errors = new ArrayList<>();
}
