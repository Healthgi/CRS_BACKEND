package com.example.crs.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.crs.dto.DashboardDTO;
import com.example.crs.dto.DoctorListOverviewDTO;
import com.example.crs.dto.DoctorMedicalCptDenialSummaryOverviewDTO;
import com.example.crs.dto.DoctorMedicalDenialCodeSummaryOverviewDTO;
import com.example.crs.dto.DoctorMedicalInsuranceRejectionOverviewDTO;
import com.example.crs.dto.DoctorRejectionAnalysisOverviewDTO;
import com.example.crs.dto.DoctorRejectionRrSummaryOverviewDTO;
import com.example.crs.dto.FinancialRiskOverviewDTO;
import com.example.crs.dto.DoctorWiseRejectionOverviewDTO;
import com.example.crs.dto.IPOPDashboardDTO;
import com.example.crs.dto.InsuranceRejectionOverviewDTO;
import com.example.crs.dto.InsuranceRejectionPatientTypeOverviewDTO;
import com.example.crs.dto.MonthWiseDenialMatrixDTO;
import com.example.crs.dto.PayerBusinessContributionOverviewDTO;
import com.example.crs.dto.PayerPerformanceClaimSummaryOverviewDTO;
import com.example.crs.dto.PayerRejectionRankingOverviewDTO;
import com.example.crs.dto.SpecialtyWiseDenialSummaryOverviewDTO;
import com.example.crs.dto.SpecialtyMedicalDenialPercentOverviewDTO;
import com.example.crs.dto.TopDenialReasonTypeOverviewDTO;
import com.example.crs.dto.UnprocessedMonthDTO;
import com.example.crs.dto.WriteoffCategoryDTO;
import com.example.crs.dto.WriteoffMonthDTO;
import com.example.crs.service.DashboardService;
import com.example.crs.service.FinancialRiskService;
import com.example.crs.service.InsuranceRejectionOverviewService;
import com.example.crs.util.OfficeIdUtils;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
public class DashboardController {
    
    private final DashboardService dashboardService;
    private final InsuranceRejectionOverviewService insuranceRejectionOverviewService;
    private final FinancialRiskService financialRiskService;

    /**
     * Insurance rejection overview from activity_report: month-wise for the year + IP/OP by patient_type.
     * <p>
     * Metrics: claimed=NetAmt, processed=NetAmt−UnprocessedAmt, paid=RemittedAmt (payment),
     * initial rejected=InitialRejectedAmt, current rejected=RejectedAmt, unprocessed=UnprocessedAmt.
     * <p>
     * GET /api/dashboard/insurance-rejection-overview?year=2025&amp;searchOn=SubmissionTransactionDate&amp;officeId=1,2,6
     *
     * @param searchOn SubmissionTransactionDate | RemittanceTransactionDate | SettlementDate
     *                 | EncounterStartDate | EncounterEndDate
     */
    @GetMapping("/insurance-rejection-overview")
    public ResponseEntity<?> getInsuranceRejectionOverview(
            @RequestParam Integer year,
            @RequestParam String searchOn,
            @RequestParam(required = false) String officeId) {
        try {
            InsuranceRejectionOverviewDTO overview =
                    insuranceRejectionOverviewService.getOverview(
                            year, OfficeIdUtils.parseOptionalOfficeIds(officeId), searchOn);
            return ResponseEntity.ok(overview);
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(ex.getMessage());
        }
    }

    /**
     * Insurance rejection by patient type (IP / OP): each section has Jan–Dec + Total,
     * same metric columns as the overview.
     * <p>
     * GET /api/dashboard/insurance-rejection-overview/patient-types?year=2025&amp;searchOn=SubmissionTransactionDate&amp;officeId=1
     */
    @GetMapping("/insurance-rejection-overview/patient-types")
    public ResponseEntity<?> getInsuranceRejectionByPatientType(
            @RequestParam Integer year,
            @RequestParam String searchOn,
            @RequestParam(required = false) String officeId) {
        try {
            InsuranceRejectionPatientTypeOverviewDTO overview =
                    insuranceRejectionOverviewService.getPatientTypeOverview(
                            year, OfficeIdUtils.parseOptionalOfficeIds(officeId), searchOn);
            return ResponseEntity.ok(overview);
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(ex.getMessage());
        }
    }

    /**
     * Month-wise Denial Matrix: OVERALL / OP / IP × Initial Rejection %, Current Rejection %,
     * Current Rejection Value ('000) for Jan–Dec + FY TOTAL.
     * <p>
     * GET /api/dashboard/month-wise-denial-matrix?year=2025&amp;searchOn=SubmissionTransactionDate&amp;officeId=1
     *
     * @param searchOn SubmissionTransactionDate | RemittanceTransactionDate | SettlementDate
     *                 | EncounterStartDate | EncounterEndDate
     */
    @GetMapping("/month-wise-denial-matrix")
    public ResponseEntity<?> getMonthWiseDenialMatrix(
            @RequestParam Integer year,
            @RequestParam String searchOn,
            @RequestParam(required = false) String officeId) {
        try {
            MonthWiseDenialMatrixDTO matrix =
                    insuranceRejectionOverviewService.getMonthWiseDenialMatrix(
                            year, OfficeIdUtils.parseOptionalOfficeIds(officeId), searchOn);
            return ResponseEntity.ok(matrix);
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(ex.getMessage());
        }
    }

    /**
     * Top 30 doctors by medical denial amount from activity_report.
     * Claimed = NetAmt; medical denial = RejectedAmt where DenialCategory = Medical;
     * specialty from clinicians.department_id → departments.department_name.
     * <p>
     * GET /api/dashboard/top-doctor-rejections?year=2025&amp;searchOn=SubmissionTransactionDate&amp;officeId=1
     */
    @GetMapping("/top-doctor-rejections")
    public ResponseEntity<?> getTopDoctorRejections(
            @RequestParam Integer year,
            @RequestParam String searchOn,
            @RequestParam(required = false) String officeId) {
        try {
            DoctorWiseRejectionOverviewDTO overview =
                    insuranceRejectionOverviewService.getTopDoctorRejections(
                            year, OfficeIdUtils.parseOptionalOfficeIds(officeId), searchOn);
            return ResponseEntity.ok(overview);
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(ex.getMessage());
        }
    }

    /**
     * Specialty-wise denial summary from activity_report.
     * Grouped by clinicians.department_id → departments.department_name.
     * Denials by DenialCategory: Medical, Technical, Admin &amp; Other (RejectedAmt).
     * <p>
     * GET /api/dashboard/specialty-denial-summary?year=2025&amp;searchOn=SubmissionTransactionDate&amp;officeId=1
     */
    @GetMapping("/specialty-denial-summary")
    public ResponseEntity<?> getSpecialtyDenialSummary(
            @RequestParam Integer year,
            @RequestParam String searchOn,
            @RequestParam(required = false) String officeId) {
        try {
            SpecialtyWiseDenialSummaryOverviewDTO summary =
                    insuranceRejectionOverviewService.getSpecialtyWiseDenialSummary(
                            year, OfficeIdUtils.parseOptionalOfficeIds(officeId), searchOn);
            return ResponseEntity.ok(summary);
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(ex.getMessage());
        }
    }

    /**
     * Specialty vs Medical Denial % chart — departments sorted by medical denial % DESC.
     * <p>
     * GET /api/dashboard/specialty-medical-denial-percent?year=2025&amp;searchOn=SubmissionTransactionDate&amp;officeId=1
     */
    @GetMapping("/specialty-medical-denial-percent")
    public ResponseEntity<?> getSpecialtyMedicalDenialPercent(
            @RequestParam Integer year,
            @RequestParam String searchOn,
            @RequestParam(required = false) String officeId) {
        try {
            SpecialtyMedicalDenialPercentOverviewDTO overview =
                    insuranceRejectionOverviewService.getSpecialtyMedicalDenialPercent(
                            year, OfficeIdUtils.parseOptionalOfficeIds(officeId), searchOn);
            return ResponseEntity.ok(overview);
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(ex.getMessage());
        }
    }

    /**
     * Payer Performance — Insurance-wise Claim Summary from activity_report.
     * Grouped by ReceiverID + Receiver_Name. Claimed = NetAmt; processed = NetAmt − UnprocessedAmt.
     * <p>
     * GET /api/dashboard/payer-performance/insurance-claim-summary?year=2025&amp;searchOn=SubmissionTransactionDate&amp;officeId=1
     */
    @GetMapping("/payer-performance/insurance-claim-summary")
    public ResponseEntity<?> getPayerPerformanceClaimSummary(
            @RequestParam Integer year,
            @RequestParam String searchOn,
            @RequestParam(required = false) String officeId) {
        try {
            PayerPerformanceClaimSummaryOverviewDTO summary =
                    insuranceRejectionOverviewService.getPayerPerformanceClaimSummary(
                            year, OfficeIdUtils.parseOptionalOfficeIds(officeId), searchOn);
            return ResponseEntity.ok(summary);
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(ex.getMessage());
        }
    }

    /**
     * Payer Rejection % Ranking — top 10 payers by current rejection % from activity_report.
     * Current rejection % = RejectedAmt / NetAmt × 100.
     * <p>
     * GET /api/dashboard/payer-performance/rejection-ranking?year=2025&amp;searchOn=SubmissionTransactionDate&amp;officeId=1
     */
    @GetMapping("/payer-performance/rejection-ranking")
    public ResponseEntity<?> getPayerRejectionRanking(
            @RequestParam Integer year,
            @RequestParam String searchOn,
            @RequestParam(required = false) String officeId) {
        try {
            PayerRejectionRankingOverviewDTO ranking =
                    insuranceRejectionOverviewService.getPayerRejectionRanking(
                            year, OfficeIdUtils.parseOptionalOfficeIds(officeId), searchOn);
            return ResponseEntity.ok(ranking);
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(ex.getMessage());
        }
    }

    /**
     * Business Contribution — % of total claimed by payer from activity_report.
     * Claimed = NetAmt; contribution % = payer claimed / total claimed × 100.
     * <p>
     * GET /api/dashboard/payer-performance/business-contribution?year=2025&amp;searchOn=SubmissionTransactionDate&amp;officeId=1
     */
    @GetMapping("/payer-performance/business-contribution")
    public ResponseEntity<?> getPayerBusinessContribution(
            @RequestParam Integer year,
            @RequestParam String searchOn,
            @RequestParam(required = false) String officeId) {
        try {
            PayerBusinessContributionOverviewDTO contribution =
                    insuranceRejectionOverviewService.getPayerBusinessContribution(
                            year, OfficeIdUtils.parseOptionalOfficeIds(officeId), searchOn);
            return ResponseEntity.ok(contribution);
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(ex.getMessage());
        }
    }

    /**
     * Denial Analysis — Top Denial Reasons by DenialType from activity_report.
     * denial_category / category from denial_codes via LastDenialCode.
     * Current rejected = RejectedAmt; % = type amount / total current rejected × 100.
     * <p>
     * GET /api/dashboard/denial-analysis/top-denial-reason-types?year=2025&amp;searchOn=SubmissionTransactionDate&amp;officeId=1
     */
    @GetMapping("/denial-analysis/top-denial-reason-types")
    public ResponseEntity<?> getTopDenialReasonTypes(
            @RequestParam Integer year,
            @RequestParam String searchOn,
            @RequestParam(required = false) String officeId) {
        try {
            TopDenialReasonTypeOverviewDTO overview =
                    insuranceRejectionOverviewService.getTopDenialReasonTypes(
                            year, OfficeIdUtils.parseOptionalOfficeIds(officeId), searchOn);
            return ResponseEntity.ok(overview);
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(ex.getMessage());
        }
    }

    /**
     * List distinct doctors from activity_report for the filter:
     * clinician id, clinician name, department.
     * <p>
     * GET /api/dashboard/doctors?year=2026&amp;searchOn=SubmissionTransactionDate&amp;officeId=1,2
     *
     * @param searchOn SubmissionTransactionDate | RemittanceTransactionDate | SettlementDate
     *                 | EncounterStartDate | EncounterEndDate
     */
    @GetMapping("/doctors")
    public ResponseEntity<?> getDoctors(
            @RequestParam Integer year,
            @RequestParam String searchOn,
            @RequestParam(required = false) String officeId) {
        try {
            DoctorListOverviewDTO doctors = insuranceRejectionOverviewService.getDoctors(
                    year, OfficeIdUtils.parseOptionalOfficeIds(officeId), searchOn);
            return ResponseEntity.ok(doctors);
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(ex.getMessage());
        }
    }

    /**
     * Doctor Rejection Analysis — financial matrix for one clinician (Jan–Dec + Total).
     * Category split from {@code LastCategory}: MEDICAL / ADMIN / CONTRACTUAL / unknown.
     * <p>
     * GET /api/dashboard/doctor-rejection-analysis?year=2026&amp;searchOn=SubmissionTransactionDate&amp;officeId=1,2&amp;clinicianId=DHA-P-0078455
     *
     * @param searchOn SubmissionTransactionDate | RemittanceTransactionDate | SettlementDate
     *                 | EncounterStartDate | EncounterEndDate
     * @param clinicianId clinicians.clinicianno (same as doctors list clinician_id)
     */
    @GetMapping("/doctor-rejection-analysis")
    public ResponseEntity<?> getDoctorRejectionAnalysis(
            @RequestParam Integer year,
            @RequestParam String searchOn,
            @RequestParam String clinicianId,
            @RequestParam(required = false) String officeId) {
        try {
            DoctorRejectionAnalysisOverviewDTO analysis =
                    insuranceRejectionOverviewService.getDoctorRejectionAnalysis(
                            year,
                            OfficeIdUtils.parseOptionalOfficeIds(officeId),
                            searchOn,
                            clinicianId);
            return ResponseEntity.ok(analysis);
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(ex.getMessage());
        }
    }

    /**
     * Denial code wise summary (Medical) for one clinician.
     * Groups by {@code LastDenialCode} where {@code LastCategory} = MEDICAL.
     * <p>
     * GET /api/dashboard/doctor-medical-denial-code-summary?year=2026&amp;searchOn=SubmissionTransactionDate&amp;officeId=1,2&amp;clinicianId=DHA-P-0078455
     *
     * @param searchOn SubmissionTransactionDate | RemittanceTransactionDate | SettlementDate
     *                 | EncounterStartDate | EncounterEndDate
     * @param clinicianId clinicians.clinicianno (same as doctors list clinician_id)
     */
    @GetMapping("/doctor-medical-denial-code-summary")
    public ResponseEntity<?> getDoctorMedicalDenialCodeSummary(
            @RequestParam Integer year,
            @RequestParam String searchOn,
            @RequestParam String clinicianId,
            @RequestParam(required = false) String officeId) {
        try {
            DoctorMedicalDenialCodeSummaryOverviewDTO summary =
                    insuranceRejectionOverviewService.getDoctorMedicalDenialCodeSummary(
                            year,
                            OfficeIdUtils.parseOptionalOfficeIds(officeId),
                            searchOn,
                            clinicianId);
            return ResponseEntity.ok(summary);
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(ex.getMessage());
        }
    }

    /**
     * CPT wise rejections (Medical) for one clinician.
     * Groups by {@code CPTCode} where {@code LastCategory} = MEDICAL;
     * description from {@code cpt_code_categories.cpt_category}.
     * <p>
     * GET /api/dashboard/doctor-medical-cpt-denial-summary?year=2026&amp;searchOn=SubmissionTransactionDate&amp;officeId=1,2&amp;clinicianId=DHA-P-0078455
     *
     * @param searchOn SubmissionTransactionDate | RemittanceTransactionDate | SettlementDate
     *                 | EncounterStartDate | EncounterEndDate
     * @param clinicianId clinicians.clinicianno (same as doctors list clinician_id)
     */
    @GetMapping("/doctor-medical-cpt-denial-summary")
    public ResponseEntity<?> getDoctorMedicalCptDenialSummary(
            @RequestParam Integer year,
            @RequestParam String searchOn,
            @RequestParam String clinicianId,
            @RequestParam(required = false) String officeId) {
        try {
            DoctorMedicalCptDenialSummaryOverviewDTO summary =
                    insuranceRejectionOverviewService.getDoctorMedicalCptDenialSummary(
                            year,
                            OfficeIdUtils.parseOptionalOfficeIds(officeId),
                            searchOn,
                            clinicianId);
            return ResponseEntity.ok(summary);
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(ex.getMessage());
        }
    }

    /**
     * Current Rejection Insurance wise (Medical) for one clinician.
     * Groups by {@code ReceiverID} / {@code Receiver_Name} where {@code LastCategory} = MEDICAL.
     * <p>
     * GET /api/dashboard/doctor-medical-insurance-rejection-summary?year=2026&amp;searchOn=SubmissionTransactionDate&amp;officeId=1,2&amp;clinicianId=DHA-P-0078455
     *
     * @param searchOn SubmissionTransactionDate | RemittanceTransactionDate | SettlementDate
     *                 | EncounterStartDate | EncounterEndDate
     * @param clinicianId clinicians.clinicianno (same as doctors list clinician_id)
     */
    @GetMapping("/doctor-medical-insurance-rejection-summary")
    public ResponseEntity<?> getDoctorMedicalInsuranceRejectionSummary(
            @RequestParam Integer year,
            @RequestParam String searchOn,
            @RequestParam String clinicianId,
            @RequestParam(required = false) String officeId) {
        try {
            DoctorMedicalInsuranceRejectionOverviewDTO summary =
                    insuranceRejectionOverviewService.getDoctorMedicalInsuranceRejectionSummary(
                            year,
                            OfficeIdUtils.parseOptionalOfficeIds(officeId),
                            searchOn,
                            clinicianId);
            return ResponseEntity.ok(summary);
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(ex.getMessage());
        }
    }

    /**
     * Doctor-wise Rejection &amp; RR Summary from activity_report.
     * RR% = current rejected / processed; Medical RR% = medical denials / net.
     * <p>
     * GET /api/dashboard/doctor-rejection-rr-summary?year=2025&amp;searchOn=SubmissionTransactionDate&amp;officeId=1
     */
    @GetMapping("/doctor-rejection-rr-summary")
    public ResponseEntity<?> getDoctorRejectionRrSummary(
            @RequestParam Integer year,
            @RequestParam String searchOn,
            @RequestParam(required = false) String officeId) {
        try {
            DoctorRejectionRrSummaryOverviewDTO summary =
                    insuranceRejectionOverviewService.getDoctorRejectionRrSummary(
                            year, OfficeIdUtils.parseOptionalOfficeIds(officeId), searchOn);
            return ResponseEntity.ok(summary);
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(ex.getMessage());
        }
    }
    
    /**
     * Financial Risk dashboard: write-off by month/category, unprocessed amount trend,
     * and settlement tracking (paid vs outstanding) by month.
     * <p>
     * GET /api/dashboard/financial-risk?year=2025&amp;searchOn=SettlementDate&amp;officeId=1
     *
     * @param searchOn SubmissionTransactionDate | RemittanceTransactionDate | SettlementDate
     *                 | EncounterStartDate | EncounterEndDate
     */
    @GetMapping("/financial-risk")
    public ResponseEntity<?> getFinancialRisk(
            @RequestParam Integer year,
            @RequestParam String searchOn,
            @RequestParam(required = false) String officeId) {
        try {
            return ResponseEntity.ok(financialRiskService.getOverview(
                    year, OfficeIdUtils.parseOptionalOfficeIds(officeId), searchOn));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(ex.getMessage());
        }
    }

    /**
     * Service month reports - filtered by Activity Start Date, returns month-wise data for all months
     * GET /api/dashboard/service-month-reports
     */
    @GetMapping("/service-month-reports")
    public ResponseEntity<List<DashboardDTO>> getServiceMonthReports() {
        List<DashboardDTO> dashboard = dashboardService.getServiceMonthDashboard();
        return ResponseEntity.ok(dashboard);
    }
    
    /**
     * Payment reports - filtered by Settlement Date, returns month-wise data for all months
     * GET /api/dashboard/payment-reports
     */
    @GetMapping("/payment-reports")
    public ResponseEntity<List<DashboardDTO>> getPaymentReports() {
        List<DashboardDTO> dashboard = dashboardService.getPaymentDashboard();
        return ResponseEntity.ok(dashboard);
    }
    
    /**
     * Service month reports for a specific office - filtered by Activity Start Date
     * GET /api/dashboard/service-month-reports/office/{officeId}
     */
    @GetMapping("/service-month-reports/office/{officeId}")
    public ResponseEntity<List<DashboardDTO>> getServiceMonthReportsByOffice(@PathVariable Long officeId) {
        List<DashboardDTO> dashboard = dashboardService.getServiceMonthDashboardByOffice(officeId);
        return ResponseEntity.ok(dashboard);
    }
    
    /**
     * Payment reports for a specific office - filtered by Settlement Date
     * GET /api/dashboard/payment-reports/office/{officeId}
     */
    @GetMapping("/payment-reports/office/{officeId}")
    public ResponseEntity<List<DashboardDTO>> getPaymentReportsByOffice(@PathVariable Long officeId) {
        List<DashboardDTO> dashboard = dashboardService.getPaymentDashboardByOffice(officeId);
        return ResponseEntity.ok(dashboard);
    }

    /**
     * Write-off by settlement month: processed_amount − paid_amount, latest claim row only per business claim_id.
     * GET /api/dashboard/writeoff-month-reports
     */
    @GetMapping("/writeoff-month-reports")
    public ResponseEntity<List<WriteoffMonthDTO>> getWriteoffMonthReports() {
        return ResponseEntity.ok(dashboardService.getWriteoffMonthBySettlement());
    }

    /**
     * Write-off by settlement month for a specific office.
     * GET /api/dashboard/writeoff-month-reports/office/{officeId}
     */
    @GetMapping("/writeoff-month-reports/office/{officeId}")
    public ResponseEntity<List<WriteoffMonthDTO>> getWriteoffMonthReportsByOffice(@PathVariable Long officeId) {
        return ResponseEntity.ok(dashboardService.getWriteoffMonthBySettlementByOffice(officeId));
    }

    /**
     * Unprocessed amount by settlement month: claimed − processed (Σ net − Σ net on processed lines),
     * latest {@code claims} row only per business {@code claim_id} (max internal id), same rules as payment dashboard activities.
     * GET /api/dashboard/unprocessed-amount-reports
     */
    @GetMapping("/unprocessed-amount-reports")
    public ResponseEntity<List<UnprocessedMonthDTO>> getUnprocessedAmountReports() {
        return ResponseEntity.ok(dashboardService.getUnprocessedAmountMonthBySettlement());
    }

    /**
     * GET /api/dashboard/unprocessed-amount-reports/office/{officeId}
     */
    @GetMapping("/unprocessed-amount-reports/office/{officeId}")
    public ResponseEntity<List<UnprocessedMonthDTO>> getUnprocessedAmountReportsByOffice(@PathVariable Long officeId) {
        return ResponseEntity.ok(dashboardService.getUnprocessedAmountMonthBySettlementByOffice(officeId));
    }

    /**
     * Full write-off by category (Medical, Technical, Administrative) + Total; not month-wise.
     * "Administrative" includes any "Other" classification.
     * GET /api/dashboard/writeoff-by-category
     */
    @GetMapping("/writeoff-by-category")
    public ResponseEntity<List<WriteoffCategoryDTO>> getWriteoffByCategory() {
        return ResponseEntity.ok(dashboardService.getWriteoffByCategory());
    }

    @GetMapping("/writeoff-by-category/office/{officeId}")
    public ResponseEntity<List<WriteoffCategoryDTO>> getWriteoffByCategoryByOffice(@PathVariable Long officeId) {
        return ResponseEntity.ok(dashboardService.getWriteoffByCategoryByOffice(officeId));
    }
    
    /**
     * IP/OP dashboard - categorizes claims as IP or OP based on claim_id pattern
     * Returns metrics for both IP and OP categories
     * GET /api/dashboard/ip-op
     */
    @GetMapping("/ip-op")
    public ResponseEntity<List<IPOPDashboardDTO>> getIPOPDashboard() {
        List<IPOPDashboardDTO> dashboard = dashboardService.getIPOPDashboard();
        return ResponseEntity.ok(dashboard);
    }
    
    /**
     * IP/OP dashboard for a specific office
     * GET /api/dashboard/ip-op/office/{officeId}
     */
    @GetMapping("/ip-op/office/{officeId}")
    public ResponseEntity<List<IPOPDashboardDTO>> getIPOPDashboardByOffice(@PathVariable Long officeId) {
        List<IPOPDashboardDTO> dashboard = dashboardService.getIPOPDashboardByOffice(officeId);
        return ResponseEntity.ok(dashboard);
    }
    
    /**
     * IP Service month reports - filtered by Activity Start Date, returns month-wise data for IP only
     * GET /api/dashboard/ip-op/service-month-reports/ip
     */
    @GetMapping("/ip-op/service-month-reports/ip")
    public ResponseEntity<List<IPOPDashboardDTO>> getIPServiceMonthReports() {
        List<IPOPDashboardDTO> dashboard = dashboardService.getIPServiceMonthDashboard();
        return ResponseEntity.ok(dashboard);
    }
    
    /**
     * OP Service month reports - filtered by Activity Start Date, returns month-wise data for OP only
     * GET /api/dashboard/ip-op/service-month-reports/op
     */
    @GetMapping("/ip-op/service-month-reports/op")
    public ResponseEntity<List<IPOPDashboardDTO>> getOPServiceMonthReports() {
        List<IPOPDashboardDTO> dashboard = dashboardService.getOPServiceMonthDashboard();
        return ResponseEntity.ok(dashboard);
    }
    
    /**
     * IP Payment reports - filtered by Settlement Date, returns month-wise data for IP only
     * GET /api/dashboard/ip-op/payment-reports/ip
     */
    @GetMapping("/ip-op/payment-reports/ip")
    public ResponseEntity<List<IPOPDashboardDTO>> getIPPaymentReports() {
        List<IPOPDashboardDTO> dashboard = dashboardService.getIPPaymentDashboard();
        return ResponseEntity.ok(dashboard);
    }
    
    /**
     * OP Payment reports - filtered by Settlement Date, returns month-wise data for OP only
     * GET /api/dashboard/ip-op/payment-reports/op
     */
    @GetMapping("/ip-op/payment-reports/op")
    public ResponseEntity<List<IPOPDashboardDTO>> getOPPaymentReports() {
        List<IPOPDashboardDTO> dashboard = dashboardService.getOPPaymentDashboard();
        return ResponseEntity.ok(dashboard);
    }
    
    /**
     * IP Service month reports for a specific office
     * GET /api/dashboard/ip-op/service-month-reports/ip/office/{officeId}
     */
    @GetMapping("/ip-op/service-month-reports/ip/office/{officeId}")
    public ResponseEntity<List<IPOPDashboardDTO>> getIPServiceMonthReportsByOffice(@PathVariable Long officeId) {
        List<IPOPDashboardDTO> dashboard = dashboardService.getIPServiceMonthDashboardByOffice(officeId);
        return ResponseEntity.ok(dashboard);
    }
    
    /**
     * OP Service month reports for a specific office
     * GET /api/dashboard/ip-op/service-month-reports/op/office/{officeId}
     */
    @GetMapping("/ip-op/service-month-reports/op/office/{officeId}")
    public ResponseEntity<List<IPOPDashboardDTO>> getOPServiceMonthReportsByOffice(@PathVariable Long officeId) {
        List<IPOPDashboardDTO> dashboard = dashboardService.getOPServiceMonthDashboardByOffice(officeId);
        return ResponseEntity.ok(dashboard);
    }
    
    /**
     * IP Payment reports for a specific office
     * GET /api/dashboard/ip-op/payment-reports/ip/office/{officeId}
     */
    @GetMapping("/ip-op/payment-reports/ip/office/{officeId}")
    public ResponseEntity<List<IPOPDashboardDTO>> getIPPaymentReportsByOffice(@PathVariable Long officeId) {
        List<IPOPDashboardDTO> dashboard = dashboardService.getIPPaymentDashboardByOffice(officeId);
        return ResponseEntity.ok(dashboard);
    }
    
    /**
     * OP Payment reports for a specific office
     * GET /api/dashboard/ip-op/payment-reports/op/office/{officeId}
     */
    @GetMapping("/ip-op/payment-reports/op/office/{officeId}")
    public ResponseEntity<List<IPOPDashboardDTO>> getOPPaymentReportsByOffice(@PathVariable Long officeId) {
        List<IPOPDashboardDTO> dashboard = dashboardService.getOPPaymentDashboardByOffice(officeId);
        return ResponseEntity.ok(dashboard);
    }
}

