CREATE TABLE IF NOT EXISTS activity_report (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,

    FacilityID VARCHAR(100),
    Facility_Name VARCHAR(255),
    InvoiceNo VARCHAR(100),
    PatientID VARCHAR(100),
    TransactionDate VARCHAR(50),
    ActivityStartDate VARCHAR(50),
    EncounterType VARCHAR(50),
    EncounterStartDate VARCHAR(50),
    EncounterEndDate VARCHAR(50),

    ClaimActivityNumber VARCHAR(100),
    CPTCode VARCHAR(100),
    CPTCategory VARCHAR(255),
    CPTType VARCHAR(50),
    Quantity DECIMAL(18,3),

    OrderingClinician VARCHAR(100),
    OrderingClinician_Name VARCHAR(255),
    Clinician VARCHAR(100),
    Clinician_Name VARCHAR(255),

    ReceiverID VARCHAR(100),
    Receiver_Name VARCHAR(255),
    PayerID VARCHAR(100),
    Payer_Name VARCHAR(255),

    MemberID VARCHAR(100),
    EmiratesIDNumber VARCHAR(100),
    IDPayer VARCHAR(100),

    PaymentReference VARCHAR(255),
    PriorAuthorizationID VARCHAR(255),

    NetAmt DECIMAL(18,3),
    InitialNetAmt DECIMAL(18,3),

    Diagnosis TEXT,
    PrimaryDiagnosis VARCHAR(100),

    LastResubmissionDate VARCHAR(50),
    FirstRemittanceDate VARCHAR(50),
    LastRemittanceDate VARCHAR(50),

    RemittedAmt DECIMAL(18,3),
    LastRemittedAmount DECIMAL(18,3),
    InitialRejectedAmt DECIMAL(18,3),
    RejectedAmt DECIMAL(18,3),
    UnprocessedAmt DECIMAL(18,3),
    RejectionPercentage DECIMAL(18,3),

    WriteOffAmt DECIMAL(18,3),
    WriteOffStatus VARCHAR(100),
    WriteOffComment TEXT,

    LastDenialCode VARCHAR(100),
    DenialComment TEXT,
    DenialCategory VARCHAR(255),
    DenialType VARCHAR(255),

    InitialDenialCode VARCHAR(100),
    InitialDenialComment TEXT,
    InitialDenialCategory VARCHAR(255),
    InitialDenialType VARCHAR(255),

    ResubmissionCount INT,
    RemittanceCount INT,

    RemittanceComment TEXT,
    ResubmissionComment TEXT,

    ClaimYear INT,
    ClaimMonth INT,

    AllSubmissionFiles TEXT,
    SubmissionAllTransactionIds TEXT,
    LastSubmissionFile VARCHAR(255),
    LastSubmissionTransactionId VARCHAR(255),
    LastRemittanceFile VARCHAR(255),
    LastRemittanceTransactionId VARCHAR(255),

    SettledAmt DECIMAL(18,3),
    ReceiptStatus VARCHAR(100),
    InitialDateSettlement VARCHAR(50),
    ClaimStatus VARCHAR(100),
    PaymentStatus VARCHAR(100),

    generated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,

    INDEX idx_activity_report_invoice_no (InvoiceNo),
    INDEX idx_activity_report_claim_year_month (ClaimYear, ClaimMonth),
    INDEX idx_activity_report_facility (FacilityID),
    INDEX idx_activity_report_payer (PayerID)
);
