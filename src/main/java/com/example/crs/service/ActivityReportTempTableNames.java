package com.example.crs.service;

/**
 * Session-scoped temp table names per office (avoids collisions across pooled connections).
 */
public record ActivityReportTempTableNames(
        String sr, String da, String inv, String rd, String rm, String rs, String rc, String cs, String irf, String rsa,
        String msa, String shr, String cact, String cinvc, String react, String rinvc, String vsub, String vsact,
        String fsup, String rscr, String rad) {

    public static ActivityReportTempTableNames forOffice(long officeId) {
        if (officeId <= 0) {
            throw new IllegalArgumentException("officeId must be positive");
        }
        String s = Long.toString(officeId);
        return new ActivityReportTempTableNames(
                "ar_sr_" + s,
                "ar_da_" + s,
                "ar_inv_" + s,
                "ar_rd_" + s,
                "ar_rm_" + s,
                "ar_rs_" + s,
                "ar_rc_" + s,
                "ar_cs_" + s,
                "ar_irf_" + s,
                "ar_rsa_" + s,
                "ar_msa_" + s,
                "ar_shr_" + s,
                "ar_cact_" + s,
                "ar_cinvc_" + s,
                "ar_react_" + s,
                "ar_rinvc_" + s,
                "ar_vsub_" + s,
                "ar_vsact_" + s,
                "ar_fsup_" + s,
                "ar_rscr_" + s,
                "ar_rad_" + s);
    }
}
