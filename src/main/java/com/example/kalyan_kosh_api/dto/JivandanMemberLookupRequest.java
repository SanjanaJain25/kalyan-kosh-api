package com.example.kalyan_kosh_api.dto.jivandan;

import lombok.Data;

@Data
public class JivandanMemberLookupRequest {

    // Either memberId OR mobileNumber is sufficient.
    // If both are provided, they must belong to the same member.
    private String memberId;

    private String mobileNumber;
}
