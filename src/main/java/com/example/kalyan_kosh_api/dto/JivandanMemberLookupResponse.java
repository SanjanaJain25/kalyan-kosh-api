package com.example.kalyan_kosh_api.dto.jivandan;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;

@Data
@Builder
public class JivandanMemberLookupResponse {
    private String memberId;
    private String name;
    private String maskedMobileNumber;
    private String department;
    private String sambhag;
    private String district;
    private String block;

    private boolean jivandanDone;
    private String membershipState;
    private LocalDate membershipStartDate;
    private LocalDate membershipEndDate;
    private LocalDate graceEndDate;
    private Integer continuityNumber;

    private int amountPaise;
    private String currency;
}
