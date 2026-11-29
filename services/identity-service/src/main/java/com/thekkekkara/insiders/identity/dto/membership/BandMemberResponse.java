package com.thekkekkara.insiders.identity.dto.membership;

/** Band roster data only; private email, account security state and credentials are excluded. */
public record BandMemberResponse(Long userIdLong, String usernameString, String firstNameString, String lastNameString) {
}
