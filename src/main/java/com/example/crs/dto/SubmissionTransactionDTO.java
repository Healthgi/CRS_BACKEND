package com.example.crs.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SubmissionTransactionDTO {
    private Long tableId;
    private String fileId;
    private String fileName;
    private String senderId;
    private String receiverId;
    private String transactionDate;
    private Integer recordCount;
    private Boolean isDownloaded;
    private Integer isExtracted;
    private Long officeId;
}
