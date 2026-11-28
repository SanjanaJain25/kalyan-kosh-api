package com.example.kalyan_kosh_api.dto.jivandan;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class JivandanSummaryResponse {
    private long totalMembers;
    private long jivandanCompleted;
    private long jivandanPending;
    private double completionPercentage;
    private int annualMembershipAmountPaise;
    private String currency;
}
