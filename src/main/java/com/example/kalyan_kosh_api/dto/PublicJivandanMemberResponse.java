package com.example.kalyan_kosh_api.dto.jivandan;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.time.LocalDate;

@Data
@Builder
public class PublicJivandanMemberResponse {
    private String id;
    private String registrationNumber;
    private String name;
    private String surname;
    private String department;
    private String state;
    private String sambhag;
    private String district;
    private String block;
    private String schoolOfficeName;

    private boolean jivandanDone;
    private String membershipState;
    private LocalDate membershipStartDate;
    private LocalDate membershipEndDate;
    private LocalDate graceEndDate;
    private Integer continuityNumber;
    private Instant paidAt;
}
