package com.example.crs.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;


@Entity
@Table(
    name = "offices",
    uniqueConstraints = {
        @UniqueConstraint(columnNames = "trn"),
        @UniqueConstraint(columnNames = "facility_id"),
        @UniqueConstraint(columnNames = "dhp_id")
    }
)

@Data
@NoArgsConstructor
@AllArgsConstructor
public class Office {

    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "office_id")
    private Long officeId;
    
    @Column(name = "office_name", length = 100)
    private String officeName;
    
    @Column(name = "office_code", length = 50)
    private String officeCode;

    @Column(name = "prefix", length = 100)
    private String prefix;

     @Column(name = "address_1", length = 250)
    private String address1;

    @Column(name = "address_2", length = 250)
    private String address2;

    @Column(name = "address_3", length = 250)
    private String address3;

    @Column(name = "office_tele", length = 50)
    private String officeTele;

    @Column(name = "office_mobile", length = 50)
    private String officeMobile;

    @Column(name = "pincode", length = 50)
    private String pincode;

    @Column(name = "trn", nullable = false, unique = true, length = 50)
    private String trn;

    @Column(name = "facility_id", nullable = false, unique = true, length = 50)
    private String facilityId;

    @Column(name = "dhp_id", nullable = false, unique = true, length = 100)
    private String dhpId;

    @Column(name = "dhp_password", nullable = false, length = 255)
    private String dhpPassword;
}

